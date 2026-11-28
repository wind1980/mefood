package it.edoardo.mefood.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import it.edoardo.mefood.App
import it.edoardo.mefood.ai.Gemini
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
    val loadingPhoto: Boolean = false,
    val analyzing: Boolean = false,
    val analyzed: Boolean = false,
    val error: String? = null,
)


@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    private val dao = app.db.mealDao()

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

    fun addItem(item: FoodItem) = _draft.update { d ->
        val newId = (d.items.minOfOrNull { it.id } ?: 0L).coerceAtMost(0L) - 1
        d.copy(items = d.items + item.copy(id = newId), analyzed = true, error = null)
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

    fun exportBackup(uri: Uri) = runBackup { "Backup salvato: ${Backup.exportZip(getApplication(), dao, uri)} pasti" }
    fun importBackup(uri: Uri) = runBackup { "Ripristinati ${Backup.importZip(getApplication(), dao, uri)} pasti" }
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
