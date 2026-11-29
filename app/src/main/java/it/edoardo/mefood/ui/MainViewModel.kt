package it.edoardo.mefood.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import it.edoardo.mefood.App
import it.edoardo.mefood.ai.Gemini
import it.edoardo.mefood.ai.OffProduct
import it.edoardo.mefood.ai.OpenFoodFacts
import it.edoardo.mefood.data.FoodMatch
import it.edoardo.mefood.data.LibraryFood
import it.edoardo.mefood.data.LibraryMeal
import it.edoardo.mefood.data.itemsToJson
import it.edoardo.mefood.ai.PlanValues
import it.edoardo.mefood.data.Balance
import it.edoardo.mefood.data.DayBalance
import it.edoardo.mefood.data.buildDay
import it.edoardo.mefood.ai.Photos
import it.edoardo.mefood.data.Backup
import it.edoardo.mefood.data.FoodItem
import it.edoardo.mefood.data.Meal
import it.edoardo.mefood.data.MealType
import it.edoardo.mefood.data.MealWithItems
import it.edoardo.mefood.data.Settings
import it.edoardo.mefood.data.Totals
import it.edoardo.mefood.data.dayTotals
import it.edoardo.mefood.data.endMillis
import it.edoardo.mefood.data.startMillis
import it.edoardo.mefood.data.toLocalDate
import it.edoardo.mefood.data.zone
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Il pasto in preparazione (nuovo o in modifica) mostrato nella schermata di revisione. */
data class Draft(
    val mealId: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val mealType: MealType = MealType.forTime(LocalTime.now()),
    val photoPath: String? = null,
    val note: String = "",
    val title: String = "",
    val items: List<FoodItem> = emptyList(),
    val confidence: String = "",
    val aiComment: String = "",
    val isFree: Boolean = false,
    /** Provenienza di ogni alimento (per id): ai, manuale, codice:<ean>, archivio:<id>. */
    val sources: Map<Long, String> = emptyMap(),
    /** Alimenti dell'AI che somigliano a uno dell'archivio: in attesa di conferma (id alimento → id archivio). */
    val matches: Map<Long, Long> = emptyMap(),
    /** Azione da avviare all'apertura della scheda: "archivio" o "codice". */
    val pendingAction: String? = null,
    val loadingPhoto: Boolean = false,
    val analyzing: Boolean = false,
    val analyzed: Boolean = false,
    val error: String? = null,
)


@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    private val dao = app.db.mealDao()
    private val lib = app.db.libraryDao()

    /** Archivio personale: alimenti (più usati prima) e pasti preferiti. */
    val libraryFoods: StateFlow<List<LibraryFood>> = lib.foods()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val libraryMeals: StateFlow<List<LibraryMeal>> = lib.meals()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _settings = MutableStateFlow(app.prefs.load())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private val _day = MutableStateFlow(LocalDate.now())
    val day: StateFlow<LocalDate> = _day.asStateFlow()

    val dayMeals: StateFlow<List<MealWithItems>> = _day
        .flatMapLatest { d -> dao.mealsBetween(d.startMillis(), d.endMillis()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Pasti liberi concessi (i primi N di ogni settimana). */
    val allowedFree: StateFlow<Set<Long>> = combine(dao.freeMeals(), _settings) { refs, s ->
        Balance.allowedFree(refs, s.freeMealsPerWeek)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val dayBalance: StateFlow<DayBalance> = combine(_day, dayMeals, allowedFree, _settings) { d, meals, allowed, s ->
        buildDay(d, meals, allowed, s)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), buildDay(LocalDate.now(), emptyList(), emptySet(), app.prefs.load()))

    private val _historyDays = MutableStateFlow(7)
    val historyDays: StateFlow<Int> = _historyDays.asStateFlow()

    private val historyMeals = _historyDays.flatMapLatest { n ->
        val today = LocalDate.now()
        dao.mealsBetween(today.minusDays((n - 1).toLong()).startMillis(), today.endMillis())
    }

    /** Situazione giorno per giorno, dal più vecchio al più recente (giorni vuoti inclusi). */
    val history: StateFlow<List<DayBalance>> = combine(_historyDays, historyMeals, allowedFree, _settings) { n, meals, allowed, s ->
        val today = LocalDate.now()
        val first = today.minusDays((n - 1).toLong())
        val byDay = meals.groupBy { it.meal.timestamp.toLocalDate() }
        (0 until n).map { i ->
            val d = first.plusDays(i.toLong())
            buildDay(d, byDay[d].orEmpty(), allowed, s)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _draft = MutableStateFlow(Draft())
    val draft: StateFlow<Draft> = _draft.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun consumeMessage() { _message.value = null }

    // ---- Giorno selezionato ----

    fun selectDay(d: LocalDate) { _day.value = if (d.isAfter(LocalDate.now())) LocalDate.now() else d }
    fun shiftDay(delta: Long) = selectDay(_day.value.plusDays(delta))
    fun setHistoryDays(n: Int) { _historyDays.value = n }

    // ---- Nuovo pasto ----

    private fun newTimestamp(): Long {
        val d = _day.value
        val time = LocalTime.now()
        return LocalDateTime.of(d, time).atZone(zone).toInstant().toEpochMilli()
    }

    private fun typeFor(preset: MealType?) = preset ?: MealType.forTime(LocalTime.now())

    fun startFromPhoto(uri: Uri, preset: MealType? = null) {
        _draft.value = Draft(timestamp = newTimestamp(), mealType = typeFor(preset), loadingPhoto = true)
        viewModelScope.launch {
            try {
                val path = Photos.importPhoto(getApplication(), uri)
                _draft.update { it.copy(photoPath = path, loadingPhoto = false) }
                analyze()
            } catch (e: Exception) {
                _draft.update { it.copy(loadingPhoto = false, error = "Foto non leggibile: ${e.message}") }
            }
        }
    }

    fun startFromText(preset: MealType? = null) {
        _draft.value = Draft(timestamp = newTimestamp(), mealType = typeFor(preset))
    }

    fun editMeal(id: Long) {
        viewModelScope.launch {
            val m = dao.meal(id) ?: return@launch
            _draft.value = Draft(
                mealId = m.meal.id,
                timestamp = m.meal.timestamp,
                mealType = MealType.of(m.meal.mealType),
                photoPath = m.meal.photoPath,
                note = m.meal.note,
                title = m.meal.title,
                items = m.items,
                confidence = m.meal.confidence,
                aiComment = m.meal.aiComment,
                isFree = m.meal.isFree,
                analyzed = true,
            )
        }
    }

    fun analyze() {
        val d = _draft.value
        if (d.analyzing) return
        if (d.photoPath == null && d.note.isBlank()) {
            _draft.update { it.copy(error = "Scrivi cosa hai mangiato o scatta una foto.") }
            return
        }
        val s = _settings.value
        _draft.update { it.copy(analyzing = true, error = null) }
        viewModelScope.launch {
            try {
                val jpeg = d.photoPath?.let { Photos.jpegForAi(it) }
                val res = Gemini.analyze(s.apiKey, s.model, jpeg, d.note)
                _draft.update {
                    it.copy(
                        analyzing = false,
                        analyzed = true,
                        title = res.title,
                        items = res.items,
                        sources = res.items.associate { i -> i.id to "ai" },
                        matches = findMatches(res.items),
                        confidence = res.confidence,
                        aiComment = res.comment,
                        error = if (res.items.isEmpty()) res.comment.ifBlank { "Nessun alimento riconosciuto." } else null,
                    )
                }
            } catch (e: Exception) {
                _draft.update { it.copy(analyzing = false, error = e.message ?: "Analisi non riuscita") }
            }
        }
    }

    fun setNote(v: String) = _draft.update { it.copy(note = v) }
    fun setTitle(v: String) = _draft.update { it.copy(title = v) }
    fun setMealType(t: MealType) = _draft.update { it.copy(mealType = t) }
    fun setFree(v: Boolean) = _draft.update { it.copy(isFree = v) }
    fun setTimestamp(ts: Long) = _draft.update { it.copy(timestamp = ts) }

    fun setItemName(itemId: Long, name: String) = _draft.update { d ->
        d.copy(items = d.items.map { if (it.id == itemId) it.copy(name = name) else it })
    }

    /** Spunta "pasto libero" direttamente dal Diario, senza aprire il pasto. */
    fun toggleFree(mealId: Long, free: Boolean) {
        viewModelScope.launch {
            dao.setFree(mealId, free)
            _message.value = if (free) "Segnato come pasto libero" else "Non più pasto libero"
        }
    }

    fun setGrams(itemId: Long, grams: Double) = _draft.update { d ->
        d.copy(items = d.items.map { if (it.id == itemId) it.copy(grams = grams.coerceIn(0.0, 5000.0)) else it })
    }

    fun removeItem(itemId: Long) = _draft.update { d -> d.copy(items = d.items.filterNot { it.id == itemId }) }

    fun addItem(item: FoodItem, source: String = "manuale") = _draft.update { d ->
        val newId = (d.items.minOfOrNull { it.id } ?: 0L).coerceAtMost(0L) - 1
        d.copy(
            items = d.items + item.copy(id = newId),
            sources = d.sources + (newId to source),
            analyzed = true,
            error = null,
        )
    }

    // ---- Archivio ----

    /** Per ogni alimento stimato dall'AI cerca un alimento simile già in archivio con valori diversi. */
    private fun findMatches(items: List<FoodItem>): Map<Long, Long> {
        val foods = libraryFoods.value
        return items.mapNotNull { i ->
            FoodMatch.best(i.name, foods)?.takeIf { !it.sameValuesAs(i) }?.let { i.id to it.id }
        }.toMap()
    }

    /** Conferma: l'alimento prende nome e valori dell'archivio, i grammi restano quelli stimati. */
    fun acceptMatch(itemId: Long) = _draft.update { d ->
        val food = libraryFoods.value.firstOrNull { it.id == d.matches[itemId] } ?: return@update d.copy(matches = d.matches - itemId)
        d.copy(
            items = d.items.map { if (it.id == itemId) food.toItem(grams = it.grams, tempId = it.id) else it },
            sources = d.sources + (itemId to "archivio:${food.id}"),
            matches = d.matches - itemId,
        )
    }

    fun acceptAllMatches() = _draft.value.matches.keys.toList().forEach { acceptMatch(it) }
    fun ignoreMatch(itemId: Long) = _draft.update { it.copy(matches = it.matches - itemId) }

    fun addFromLibrary(food: LibraryFood) = addItem(food.toItem(), "archivio:${food.id}")

    fun addSavedMeal(m: LibraryMeal) {
        m.items().forEach { i ->
            val match = libraryFoods.value.firstOrNull { it.normName == FoodMatch.norm(i.name) }
            addItem(i, if (match != null) "archivio:${match.id}" else "manuale")
        }
        _draft.update { if (it.title.isBlank()) it.copy(title = m.name) else it }
        viewModelScope.launch { lib.updateMeal(m.copy(useCount = m.useCount + 1, lastUsed = System.currentTimeMillis())) }
    }

    fun startFromLibrary(preset: MealType? = null, action: String = "archivio") {
        _draft.value = Draft(timestamp = newTimestamp(), mealType = typeFor(preset), pendingAction = action)
    }

    fun requestAction(action: String) = _draft.update { it.copy(pendingAction = action) }
    fun clearPendingAction() = _draft.update { it.copy(pendingAction = null) }

    /** Codice a barre: prima l'archivio, poi Open Food Facts. */
    suspend fun lookupBarcode(code: String): Pair<LibraryFood?, OffProduct?> {
        lib.byBarcode(code)?.let { return it to null }
        return null to OpenFoodFacts.lookup(code)
    }

    fun saveFavorite(name: String) {
        val d = _draft.value
        if (d.items.isEmpty()) return
        viewModelScope.launch {
            lib.insertMeal(
                LibraryMeal(
                    name = name.ifBlank { d.title.ifBlank { "Pasto preferito" } },
                    mealType = d.mealType.key,
                    itemsJson = itemsToJson(d.items),
                    useCount = 0,
                    lastUsed = System.currentTimeMillis(),
                ),
            )
            _message.value = "Salvato tra i pasti preferiti"
        }
    }

    /**
     * Aggiorna l'archivio con gli alimenti di un pasto salvato.
     * - Alimento nuovo: entra in archivio (verificato se inserito a mano o da codice a barre).
     * - Alimento già presente: si aggiornano grammi abituali e frequenza; i valori cambiano solo se
     *   il nuovo dato è verificato (manuale/codice), mai per una stima dell'AI.
     */
    private suspend fun updateLibrary(d: Draft) {
        val now = System.currentTimeMillis()
        val isNew = d.mealId == 0L
        for (item in d.items) {
            if (item.name.isBlank()) continue
            val src = d.sources[item.id] ?: "pasto"
            val verifiedNow = src == "manuale" || src.startsWith("codice:")
            val code = if (src.startsWith("codice:")) src.removePrefix("codice:") else null
            val libId = if (src.startsWith("archivio:")) src.removePrefix("archivio:").toLongOrNull() else null
            val norm = FoodMatch.norm(item.name)
            val existing = libId?.let { lib.byId(it) } ?: lib.byNorm(norm)
            if (existing == null) {
                lib.insertFood(
                    LibraryFood(
                        name = item.name.trim(), normName = norm,
                        kcal100 = item.kcal100, protein100 = item.protein100, carbs100 = item.carbs100,
                        sugar100 = item.sugar100, fat100 = item.fat100, fiber100 = item.fiber100,
                        usualGrams = item.grams, verified = verifiedNow,
                        source = when {
                            code != null -> "codice"
                            src == "manuale" -> "manuale"
                            else -> "ai"
                        },
                        barcode = code, useCount = 0, lastUsed = now,
                    ).withUse(d.mealType, item.grams, now),
                )
            } else {
                var f = existing
                if (verifiedNow && !existing.sameValuesAs(item)) {
                    f = f.copy(
                        kcal100 = item.kcal100, protein100 = item.protein100, carbs100 = item.carbs100,
                        sugar100 = item.sugar100, fat100 = item.fat100, fiber100 = item.fiber100,
                        verified = true,
                    )
                }
                if (verifiedNow) f = f.copy(verified = true)
                if (code != null && f.barcode == null) f = f.copy(barcode = code)
                if (isNew) f = f.withUse(d.mealType, item.grams, now)
                lib.updateFood(f)
            }
        }
    }

    fun updateLibraryFood(f: LibraryFood) = viewModelScope.launch {
        val norm = FoodMatch.norm(f.name)
        val clash = lib.byNorm(norm)
        if (clash != null && clash.id != f.id) {
            _message.value = "Esiste già \"${clash.name}\": usa \"Unisci a un altro\""
            return@launch
        }
        lib.updateFood(f.copy(name = f.name.trim(), normName = norm, verified = true))
        _message.value = "Alimento aggiornato"
    }

    fun deleteLibraryFood(id: Long) = viewModelScope.launch {
        lib.deleteFood(id)
        _message.value = "Alimento eliminato dall'archivio"
    }

    /** Unisce due voci doppie: resta [into], con le frequenze sommate. */
    fun mergeLibraryFoods(fromId: Long, intoId: Long) = viewModelScope.launch {
        val from = lib.byId(fromId) ?: return@launch
        val into = lib.byId(intoId) ?: return@launch
        lib.updateFood(
            into.copy(
                useCount = into.useCount + from.useCount,
                lastUsed = maxOf(into.lastUsed, from.lastUsed),
                countBreakfast = into.countBreakfast + from.countBreakfast,
                countLunch = into.countLunch + from.countLunch,
                countSnack = into.countSnack + from.countSnack,
                countDinner = into.countDinner + from.countDinner,
                barcode = into.barcode ?: from.barcode,
            ),
        )
        lib.deleteFood(fromId)
        _message.value = "Unito a \"${into.name}\""
    }

    fun deleteSavedMeal(id: Long) = viewModelScope.launch {
        lib.deleteMeal(id)
        _message.value = "Pasto preferito eliminato"
    }

    fun saveDraft(onDone: () -> Unit) {
        val d = _draft.value
        if (d.items.isEmpty()) {
            _draft.update { it.copy(error = "Aggiungi almeno un alimento prima di salvare.") }
            return
        }
        viewModelScope.launch {
            dao.saveMeal(
                Meal(
                    id = d.mealId,
                    timestamp = d.timestamp,
                    mealType = d.mealType.key,
                    title = d.title.ifBlank { d.items.joinToString(", ") { it.name }.take(60) },
                    photoPath = d.photoPath,
                    note = d.note,
                    confidence = d.confidence,
                    aiComment = d.aiComment,
                    isFree = d.isFree,
                ),
                d.items,
            )
            runCatching { updateLibrary(d) }
            _message.value = if (d.mealId == 0L) "Pasto salvato" else "Pasto aggiornato"
            onDone()
        }
    }

    fun deleteDraftMeal(onDone: () -> Unit) {
        val d = _draft.value
        viewModelScope.launch {
            if (d.mealId != 0L) dao.deleteMeal(d.mealId)
            d.photoPath?.let { runCatching { File(it).delete() } }
            _message.value = "Pasto eliminato"
            onDone()
        }
    }

    /** Uscendo da un pasto nuovo senza salvarlo, la foto copiata non serve più. */
    fun discardDraft() {
        val d = _draft.value
        if (d.mealId == 0L) d.photoPath?.let { runCatching { File(it).delete() } }
        _draft.value = Draft()
    }

    // ---- Impostazioni e backup ----

    fun saveSettings(s: Settings) {
        app.prefs.save(s)
        _settings.value = app.prefs.load()
        _message.value = "Impostazioni salvate"
    }

    suspend fun listModels(apiKey: String): List<String> = Gemini.listModels(apiKey)

    /** Legge un piano alimentare (PDF o foto) con l'AI. I valori vanno confermati prima di salvarli. */
    suspend fun analyzePlan(uri: Uri): PlanValues {
        val ctx = getApplication<App>()
        val mime = ctx.contentResolver.getType(uri) ?: "application/pdf"
        val bytes = withContext(Dispatchers.IO) {
            ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } ?: throw IllegalStateException("File non leggibile")
        if (bytes.size > 18 * 1024 * 1024) throw IllegalStateException("File troppo grande (massimo 18 MB)")
        val s = _settings.value
        return Gemini.analyzePlan(s.apiKey, s.model, bytes, mime)
    }

    fun exportBackup(uri: Uri) = runBackup { "Backup salvato: ${Backup.exportZip(getApplication(), app.db, uri)} pasti" }
    fun importBackup(uri: Uri) = runBackup { "Ripristinati ${Backup.importZip(getApplication(), app.db, uri)} pasti" }
    fun exportCsv(uri: Uri) = runBackup { "CSV esportato: ${Backup.exportCsv(getApplication(), dao, uri)} pasti" }

    private fun runBackup(block: suspend () -> String) {
        viewModelScope.launch {
            _message.value = try {
                block()
            } catch (e: Exception) {
                "Operazione non riuscita: ${e.message}"
            }
        }
    }
}
