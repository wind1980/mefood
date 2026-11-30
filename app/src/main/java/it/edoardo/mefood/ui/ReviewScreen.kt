package it.edoardo.mefood.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import it.edoardo.mefood.ai.scanBarcode
import it.edoardo.mefood.data.LibraryFood
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import it.edoardo.mefood.data.FoodItem
import it.edoardo.mefood.data.MealSlot
import it.edoardo.mefood.data.Totals
import it.edoardo.mefood.data.signed0
import it.edoardo.mefood.data.zone
import it.edoardo.mefood.data.MealType
import it.edoardo.mefood.data.fmt0
import it.edoardo.mefood.data.fmt1
import it.edoardo.mefood.data.totals
import it.edoardo.mefood.ui.theme.Green
import it.edoardo.mefood.ui.theme.NumberStyle
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReviewScreen(vm: MainViewModel, onClose: () -> Unit) {
    val d by vm.draft.collectAsStateWithLifecycle()
    val dayB by vm.dayBalance.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var showFavorite by remember { mutableStateOf(false) }
    var scanning by remember { mutableStateOf(false) }
    // Risultato del codice a barre da confermare: (titolo, alimento precompilato, sorgente)
    var barcodeItem by remember { mutableStateOf<Triple<String, FoodItem, String>?>(null) }
    var barcodeNote by remember { mutableStateOf<String?>(null) }
    val foods by vm.libraryFoods.collectAsStateWithLifecycle()
    val savedMeals by vm.libraryMeals.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun startScan() {
        scope.launch {
            try {
                val code = scanBarcode(context) ?: return@launch
                scanning = true
                val (libFood, off) = vm.lookupBarcode(code)
                when {
                    libFood != null -> barcodeItem = Triple("Già nel tuo archivio", libFood.toItem(), "archivio:${libFood.id}")
                    off != null -> barcodeItem = Triple(
                        "Trovato su Open Food Facts",
                        off.item.copy(grams = off.servingGrams ?: 100.0),
                        "codice:$code",
                    )
                    else -> {
                        barcodeNote = "Codice $code non trovato su Open Food Facts: inserisci i valori dall'etichetta."
                        barcodeItem = Triple("Prodotto non trovato", FoodItem(name = "", grams = 100.0, kcal100 = 0.0,
                            protein100 = 0.0, carbs100 = 0.0, sugar100 = 0.0, fat100 = 0.0, fiber100 = 0.0), "codice:$code")
                    }
                }
            } catch (e: Exception) {
                barcodeNote = e.message ?: "Lettura non riuscita"
            } finally {
                scanning = false
            }
        }
    }

    // Azione richiesta da fuori (pulsanti del Diario): apri archivio o scanner appena la scheda è pronta
    LaunchedEffect(d.pendingAction) {
        when (d.pendingAction) {
            "archivio" -> showPicker = true
            "codice" -> startScan()
        }
        if (d.pendingAction != null) vm.clearPendingAction()
    }

    val close = {
        vm.discardDraft()
        onClose()
    }
    BackHandler { close() }

    // La scheda si accorcia sopra la tastiera; il pulsante Salva si nasconde mentre si scrive
    val imeVisible = WindowInsets.isImeVisible
    val noteFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        // "Descrivi a parole": cursore subito nel campo descrizione
        if (d.mealId == 0L && d.photoPath == null && !d.loadingPhoto && d.items.isEmpty() && d.pendingAction == null) {
            runCatching { noteFocus.requestFocus() }
        }
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = Color.White,
        topBar = {
            TopAppBar(
                title = { Text(if (d.mealId == 0L) "Nuovo pasto" else "Modifica pasto") },
                navigationIcon = {
                    IconButton(onClick = close) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Indietro") }
                },
                actions = {
                    if (d.items.isNotEmpty()) {
                        IconButton(onClick = { showFavorite = true }) {
                            Icon(Icons.Rounded.StarBorder, "Salva tra i pasti preferiti")
                        }
                    }
                    if (d.mealId != 0L) {
                        IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, "Elimina") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
            )
        },
        bottomBar = {
            AnimatedVisibility(visible = d.items.isNotEmpty() && !imeVisible, enter = fadeIn(), exit = fadeOut()) {
                Box(Modifier.background(Color.White).navigationBarsPadding().padding(16.dp)) {
                    Button(
                        onClick = { vm.saveDraft { onClose() } },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        enabled = !d.analyzing,
                    ) {
                        Icon(Icons.Rounded.Check, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Salva pasto · ${d.items.totals().kcal.fmt0()} kcal")
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Tipo di pasto: la prima scelta, con quanto resta di ogni pasto nella giornata
            item {
                Text("Che pasto è?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
                MealTypePicker(
                    selected = d.mealType,
                    slots = dayB.slots,
                    excludeMealId = d.mealId,
                    onSelect = vm::setMealType,
                )
                Spacer(Modifier.height(10.dp))
                FreeMealSwitch(d.isFree, freePerWeek = settings.freeMealsPerWeek, onChange = vm::setFree)
                Spacer(Modifier.height(10.dp))
                DateTimeRow(d.timestamp, onChange = vm::setTimestamp)
            }

            // Foto
            if (d.photoPath != null || d.loadingPhoto) {
                item {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (d.photoPath != null) {
                            AsyncImage(
                                model = File(d.photoPath!!),
                                contentDescription = "Foto del pasto",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(240.dp),
                            )
                        } else {
                            CircularProgressIndicator()
                        }
                    }
                }
            }

            // Descrizione e analisi
            item {
                OutlinedTextField(
                    value = d.note,
                    onValueChange = vm::setNote,
                    modifier = Modifier.fillMaxWidth().focusRequester(noteFocus).keepVisibleWhenFocused(),
                    label = { Text(if (d.photoPath == null) "Cosa hai mangiato?" else "Dettagli per l'AI (facoltativo)") },
                    placeholder = { Text("es. pasta al pomodoro, porzione abbondante, con parmigiano") },
                    minLines = 2,
                    shape = MaterialTheme.shapes.medium,
                )
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = vm::analyze,
                    enabled = !d.analyzing && !d.loadingPhoto,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (d.analyzed) "Rianalizza con l'AI" else "Analizza con l'AI")
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Inventory2, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Dal mio archivio")
                    }
                    OutlinedButton(onClick = { startScan() }, enabled = !scanning, modifier = Modifier.weight(1f)) {
                        if (scanning) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.QrCodeScanner, null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Codice a barre")
                    }
                }
                barcodeNote?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Green.Muted, modifier = Modifier.padding(top = 6.dp))
                }
            }

            // Stato: analisi in corso / errore
            item {
                AnimatedContent(
                    targetState = when {
                        d.analyzing -> 1
                        d.error != null -> 2
                        else -> 0
                    },
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "stato",
                ) { state ->
                    when (state) {
                        1 -> Column(
                            Modifier.fillMaxWidth().padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            PulsingIcon(Icons.Rounded.AutoAwesome)
                            Spacer(Modifier.height(12.dp))
                            Text("Sto analizzando il piatto…", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Riconosco gli alimenti e stimo le porzioni",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        2 -> Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF4F2)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
                                Spacer(Modifier.width(10.dp))
                                Text(d.error ?: "", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        else -> Spacer(Modifier.height(0.dp))
                    }
                }
            }

            if (d.items.isNotEmpty() && !d.analyzing) {
                item {
                    val slot = dayB.slots.first { it.type == d.mealType }
                    val others = slot.meals.filter { it.meal.id != d.mealId }
                        .fold(Totals()) { acc, m -> acc + m.items.totals() }
                    SummaryCard(
                        d.title, d.items, d.confidence, d.aiComment, vm::setTitle,
                        slotLabel = d.mealType.label,
                        slotDiff = others + d.items.totals() - slot.goal,
                        hasOthers = others.kcal > 0,
                        isFree = d.isFree,
                        freePerWeek = settings.freeMealsPerWeek,
                    )
                }
                if (d.matches.isNotEmpty()) {
                    item {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Inventory2, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "${d.matches.size} aliment${if (d.matches.size == 1) "o è" else "i sono"} nel tuo archivio: " +
                                    "vuoi usare i tuoi valori?",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = vm::acceptAllMatches) { Text("Usa tutti") }
                        }
                    }
                }
                items(d.items, key = { it.id }) { item ->
                    Box(Modifier.animateItem()) {
                        ItemCard(
                            item = item,
                            source = d.sources[item.id],
                            match = d.matches[item.id]?.let { id -> foods.firstOrNull { it.id == id } },
                            onUseMatch = { vm.acceptMatch(item.id) },
                            onIgnoreMatch = { vm.ignoreMatch(item.id) },
                            onGrams = { g -> vm.setGrams(item.id, g) },
                            onName = { n -> vm.setItemName(item.id, n) },
                            onRemove = { vm.removeItem(item.id) },
                        )
                    }
                }
            }

            if (d.analyzed || d.items.isNotEmpty()) {
                item {
                    TextButton(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Add, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Aggiungi alimento a mano")
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddItemDialog(onDismiss = { showAdd = false }, onAdd = { vm.addItem(it, "manuale"); showAdd = false })
    }
    barcodeItem?.let { (title, item, source) ->
        AddItemDialog(
            title = title,
            initial = item,
            note = if (source.startsWith("codice:")) "Codice ${source.removePrefix("codice:")} · i valori si salvano come verificati" else "Valori del tuo archivio",
            onDismiss = { barcodeItem = null },
            onAdd = { vm.addItem(it, source); barcodeItem = null; barcodeNote = null },
        )
    }
    if (showPicker) {
        LibraryPickerDialog(
            foods = foods,
            meals = savedMeals,
            mealType = d.mealType,
            onPickFood = vm::addFromLibrary,
            onPickMeal = vm::addSavedMeal,
            onDismiss = { showPicker = false },
        )
    }
    if (showFavorite) {
        var favName by remember { mutableStateOf(d.title) }
        AlertDialog(
            onDismissRequest = { showFavorite = false },
            title = { Text("Salva tra i pasti preferiti") },
            text = {
                Column {
                    Text(
                        "Lo ritrovi in \"Dal mio archivio\" e lo reinserisci con un tocco.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(favName, { favName = it }, label = { Text("Nome") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.saveFavorite(favName); showFavorite = false }) { Text("Salva") }
            },
            dismissButton = { TextButton(onClick = { showFavorite = false }) { Text("Annulla") } },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Eliminare il pasto?") },
            text = { Text("Il pasto e la sua foto verranno cancellati.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; vm.deleteDraftMeal { onClose() } }) { Text("Elimina") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annulla") } },
        )
    }
}

@Composable
private fun SummaryCard(
    title: String,
    items: List<FoodItem>,
    confidence: String,
    comment: String,
    onTitle: (String) -> Unit,
    slotLabel: String,
    slotDiff: Totals,
    hasOthers: Boolean,
    isFree: Boolean,
    freePerWeek: Int,
) {
    val t = items.totals()
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .background(Green.headerBrush)
                .padding(18.dp),
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = onTitle,
                modifier = Modifier.fillMaxWidth().keepVisibleWhenFocused(),
                singleLine = true,
                label = { Text("Nome del pasto", color = Color.White.copy(alpha = 0.8f)) },
                textStyle = MaterialTheme.typography.titleMedium.copy(color = Color.White),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.5f),
                    cursorColor = Color.White,
                ),
                shape = MaterialTheme.shapes.medium,
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(t.kcal.fmt0(), style = NumberStyle, color = Color.White)
                Spacer(Modifier.width(6.dp))
                Text("kcal", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.padding(bottom = 8.dp))
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Macro("Proteine", t.protein)
                Macro("Carbo", t.carbs)
                Macro("Grassi", t.fat)
                Macro("Fibre", t.fiber)
            }
            Spacer(Modifier.height(14.dp))
            // Confronto con l'obiettivo del tipo di pasto
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(Color.White)
                    .padding(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "$slotLabel rispetto all'obiettivo" + if (hasOthers) " (con gli altri inserimenti)" else "",
                        style = MaterialTheme.typography.labelLarge,
                        color = Green.Ink,
                        modifier = Modifier.weight(1f),
                    )
                    if (isFree) FreeBadge() else DiffBadge(slotDiff.kcal, "kcal", tolerance = 5.0)
                }
                Spacer(Modifier.height(6.dp))
                if (isFree) {
                    Text(
                        "${slotDiff.kcal.signed0()} kcal sull'obiettivo: come pasto libero non pesano sul saldo " +
                            "(fino a $freePerWeek a settimana).",
                        style = MaterialTheme.typography.bodySmall,
                        color = Green.Over,
                    )
                } else {
                    MacroDiffLine(slotDiff)
                }
            }
            if (confidence.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Verified, null, tint = Green.Mint, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Affidabilità $confidence" + if (comment.isNotBlank()) " · $comment" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                }
            }
        }
    }
}

@Composable
private fun Macro(label: String, grams: Double) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${grams.fmt1()} g", style = MaterialTheme.typography.titleMedium, color = Color.White)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
    }
}

private fun Double.gramsText(): String = if (this % 1.0 == 0.0) this.toLong().toString() else this.fmt1()

@Composable
private fun ItemCard(
    item: FoodItem,
    source: String?,
    match: LibraryFood?,
    onUseMatch: () -> Unit,
    onIgnoreMatch: () -> Unit,
    onGrams: (Double) -> Unit,
    onName: (String) -> Unit,
    onRemove: () -> Unit,
) {
    val t = item.totals()
    var text by remember(item.id, item.grams) { mutableStateOf(item.grams.gramsText()) }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    BasicTextField(
                        value = item.name,
                        onValueChange = onName,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth().keepVisibleWhenFocused(),
                    )
                    Text(
                        "${t.kcal.fmt0()} kcal · P ${t.protein.fmt1()} · C ${t.carbs.fmt1()} · G ${t.fat.fmt1()} · Fibre ${t.fiber.fmt1()} g",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Rounded.Close, "Rimuovi", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            SourceChip(source)
            if (match != null) {
                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(Color.White)
                        .padding(10.dp),
                ) {
                    Text(
                        "Nel tuo archivio: ${match.name}" + if (match.verified) " (verificato)" else "",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        "Tuoi valori per 100 g: ${match.kcal100.fmt0()} kcal · P ${match.protein100.fmt1()} · " +
                            "C ${match.carbs100.fmt1()} · G ${match.fat100.fmt1()} · Fibre ${match.fiber100.fmt1()}\n" +
                            "Stima AI: ${item.kcal100.fmt0()} kcal · P ${item.protein100.fmt1()} · " +
                            "C ${item.carbs100.fmt1()} · G ${item.fat100.fmt1()} · Fibre ${item.fiber100.fmt1()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row {
                        TextButton(onClick = onUseMatch) { Text("Usa i miei valori") }
                        TextButton(onClick = onIgnoreMatch) { Text("Tieni la stima") }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(onClick = { onGrams((item.grams - 10).coerceAtLeast(0.0)) }) {
                    Icon(Icons.Rounded.Remove, "Meno 10 g")
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { v ->
                        text = v
                        v.replace(",", ".").toDoubleOrNull()?.let(onGrams)
                    },
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp).keepVisibleWhenFocused(),
                    singleLine = true,
                    suffix = { Text("g") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = MaterialTheme.shapes.small,
                )
                FilledTonalIconButton(onClick = { onGrams(item.grams + 10) }) {
                    Icon(Icons.Rounded.Add, "Più 10 g")
                }
            }
        }
    }
}

@Composable
private fun AddItemDialog(
    onDismiss: () -> Unit,
    onAdd: (FoodItem) -> Unit,
    title: String = "Aggiungi alimento",
    initial: FoodItem? = null,
    note: String? = null,
) {
    fun Double.input() = if (this == 0.0) "" else gramsText()
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var grams by remember { mutableStateOf(initial?.grams?.gramsText() ?: "100") }
    var kcal by remember { mutableStateOf(initial?.kcal100?.input() ?: "") }
    var prot by remember { mutableStateOf(initial?.protein100?.input() ?: "") }
    var carb by remember { mutableStateOf(initial?.carbs100?.input() ?: "") }
    var sug by remember { mutableStateOf(initial?.sugar100?.input() ?: "") }
    var fat by remember { mutableStateOf(initial?.fat100?.input() ?: "") }
    var fib by remember { mutableStateOf(initial?.fiber100?.input() ?: "") }
    fun String.num() = replace(",", ".").toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                OutlinedTextField(name, { name = it }, label = { Text("Nome") }, singleLine = true)
                NumField("Grammi", grams) { grams = it }
                Text("Valori per 100 g (dall'etichetta)", style = MaterialTheme.typography.labelMedium)
                NumField("Kcal", kcal) { kcal = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("Proteine", prot, Modifier.weight(1f)) { prot = it }
                    NumField("Carbo", carb, Modifier.weight(1f)) { carb = it }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("Grassi", fat, Modifier.weight(1f)) { fat = it }
                    NumField("Fibre", fib, Modifier.weight(1f)) { fib = it }
                }
                NumField("di cui zuccheri", sug) { sug = it }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onAdd(
                        FoodItem(
                            name = name.trim(), grams = grams.num(), kcal100 = kcal.num(),
                            protein100 = prot.num(), carbs100 = carb.num(), sugar100 = sug.num(),
                            fat100 = fat.num(), fiber100 = fib.num(),
                        ),
                    )
                },
            ) { Text("Aggiungi") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}

@Composable
private fun NumField(label: String, value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

/** Griglia 2×2 dei tipi di pasto: ognuno si può usare più volte al giorno, si vede quanto ne resta. */
@Composable
private fun MealTypePicker(selected: MealType, slots: List<MealSlot>, excludeMealId: Long, onSelect: (MealType) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        dayOrder.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { type ->
                    val slot = slots.firstOrNull { it.type == type }
                    val used = slot?.meals?.filter { it.meal.id != excludeMealId }
                        ?.fold(0.0) { acc, m -> acc + m.items.totals().kcal } ?: 0.0
                    val count = slot?.meals?.count { it.meal.id != excludeMealId } ?: 0
                    val left = (slot?.goal?.kcal ?: 0.0) - used
                    val isSel = type == selected
                    Row(
                        Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.medium)
                            .background(if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { onSelect(type) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(type.icon(), null, tint = if (isSel) Color.White else MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                type.label + if (count > 0) " ·  già $count" else "",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isSel) Color.White else Green.Ink,
                            )
                            Text(
                                if (left >= 0) "restano ${left.fmt0()} kcal" else "${(-left).fmt0()} kcal oltre",
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    isSel -> Color.White.copy(alpha = 0.85f)
                                    left < 0 -> Green.Over
                                    else -> Green.Muted
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FreeMealSwitch(checked: Boolean, freePerWeek: Int, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(if (checked) Green.OverBg else MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable { onChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Celebration, null, tint = if (checked) Green.Over else Green.Muted)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Pasto libero", style = MaterialTheme.typography.titleSmall)
            Text(
                "Le calorie restano registrate ma non pesano sul saldo ($freePerWeek concessi a settimana)",
                style = MaterialTheme.typography.labelSmall,
                color = Green.Muted,
            )
        }
        Checkbox(checked = checked, onCheckedChange = onChange)
    }
}

private val dateTimeFormat = java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM · HH:mm", java.util.Locale.ITALIAN)

/** Data e ora del pasto, modificabili (per correggere un inserimento o registrare un pasto dimenticato). */
@Composable
private fun DateTimeRow(timestamp: Long, onChange: (Long) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val dt = java.time.Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDateTime()
    fun emit(v: java.time.LocalDateTime) = onChange(v.atZone(zone).toInstant().toEpochMilli())
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Schedule, null, tint = Green.Muted)
        Spacer(Modifier.width(10.dp))
        Text(dt.format(dateTimeFormat).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f))
        TextButton(onClick = {
            android.app.DatePickerDialog(context, { _, y, m, day ->
                val nd = dt.withYear(y).withMonth(m + 1).withDayOfMonth(day)
                emit(if (nd.toLocalDate().isAfter(java.time.LocalDate.now())) dt else nd)
            }, dt.year, dt.monthValue - 1, dt.dayOfMonth).show()
        }) { Text("Data") }
        TextButton(onClick = {
            android.app.TimePickerDialog(context, { _, h, min -> emit(dt.withHour(h).withMinute(min)) },
                dt.hour, dt.minute, true).show()
        }) { Text("Ora") }
    }
}

/** Da dove arrivano i valori dell'alimento. */
@Composable
private fun SourceChip(source: String?) {
    val (label, color) = when {
        source == null || source == "ai" || source == "pasto" -> return
        source.startsWith("archivio:") -> "dal tuo archivio" to MaterialTheme.colorScheme.primary
        source.startsWith("codice:") -> "codice a barre · verificato" to Green.Forest
        source == "manuale" -> "inserito a mano · verificato" to Green.Forest
        else -> return
    }
    Text(
        label,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = Modifier.padding(top = 2.dp),
    )
}
