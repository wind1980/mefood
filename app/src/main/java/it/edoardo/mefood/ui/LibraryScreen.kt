package it.edoardo.mefood.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.QrCode
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.edoardo.mefood.data.FoodMatch
import it.edoardo.mefood.data.LibraryFood
import it.edoardo.mefood.data.LibraryMeal
import it.edoardo.mefood.data.MealType
import it.edoardo.mefood.data.fmt0
import it.edoardo.mefood.data.fmt1
import it.edoardo.mefood.data.totals
import it.edoardo.mefood.ui.theme.Green

/** Gestione dell'archivio: correggere, unire i doppioni, eliminare. Le modifiche non toccano i pasti già registrati. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(vm: MainViewModel, onBack: () -> Unit) {
    val foods by vm.libraryFoods.collectAsStateWithLifecycle()
    val meals by vm.libraryMeals.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf<LibraryFood?>(null) }
    var merging by remember { mutableStateOf<LibraryFood?>(null) }
    var deletingMeal by remember { mutableStateOf<LibraryMeal?>(null) }

    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = Color.White,
        topBar = {
            TopAppBar(
                title = { Text("Archivio") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Indietro") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(
                    "Si riempie da solo con i pasti che salvi. Toccando un alimento puoi correggerlo (diventa verificato " +
                        "e avrà la precedenza sulle stime dell'AI), unirlo a un doppione o eliminarlo. " +
                        "Le modifiche valgono per i prossimi pasti: lo storico resta com'è.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    placeholder = { Text("Cerca") }, singleLine = true,
                    shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Alimenti (${foods.size})", "Pasti preferiti (${meals.size})").forEachIndexed { i, label ->
                        FilterChip(
                            selected = tab == i, onClick = { tab = i }, label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                }
            }
            if (tab == 0) {
                val list = FoodMatch.search(query, foods).sortedBy { it.normName }
                if (list.isEmpty()) item { Text("Nessun alimento.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(list, key = { it.id }) { f ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .clickable { editing = f }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(f.name, style = MaterialTheme.typography.titleSmall, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                if (f.verified) {
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Rounded.Verified, "Verificato", tint = Green.Forest, modifier = Modifier.size(14.dp))
                                }
                                if (f.barcode != null) {
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Rounded.QrCode, "Con codice a barre", tint = Green.Muted, modifier = Modifier.size(14.dp))
                                }
                            }
                            Text(
                                "Per 100 g: ${f.kcal100.fmt0()} kcal · P ${f.protein100.fmt1()} · C ${f.carbs100.fmt1()} · " +
                                    "G ${f.fat100.fmt1()} · Fibre ${f.fiber100.fmt1()} · di solito ${f.usualGrams.fmt0()} g",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                val q = FoodMatch.norm(query)
                val list = meals.filter { q.isEmpty() || FoodMatch.norm(it.name).contains(q) }
                if (list.isEmpty()) {
                    item {
                        Text(
                            "Nessun pasto preferito. Si salvano con la stella in alto nella scheda di un pasto.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(list, key = { it.id }) { m ->
                    val its = m.items()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(start = 14.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Star, null, tint = Green.Lime)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(m.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${MealType.of(m.mealType).label} · ${its.totals().kcal.fmt0()} kcal · " +
                                    its.joinToString(", ") { "${it.name} ${it.grams.fmt0()} g" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { deletingMeal = m }) { Icon(Icons.Rounded.Delete, "Elimina") }
                    }
                }
            }
        }
    }

    editing?.let { f ->
        EditFoodDialog(
            food = f,
            onDismiss = { editing = null },
            onSave = { vm.updateLibraryFood(it); editing = null },
            onDelete = { vm.deleteLibraryFood(f.id); editing = null },
            onMerge = { merging = f; editing = null },
        )
    }
    merging?.let { from ->
        MergeDialog(
            from = from,
            foods = foods.filter { it.id != from.id },
            onDismiss = { merging = null },
            onPick = { into -> vm.mergeLibraryFoods(from.id, into.id); merging = null },
        )
    }
    deletingMeal?.let { m ->
        AlertDialog(
            onDismissRequest = { deletingMeal = null },
            title = { Text("Eliminare \"${m.name}\"?") },
            text = { Text("Il pasto preferito sparisce dall'archivio; i pasti già registrati restano.") },
            confirmButton = { TextButton(onClick = { vm.deleteSavedMeal(m.id); deletingMeal = null }) { Text("Elimina") } },
            dismissButton = { TextButton(onClick = { deletingMeal = null }) { Text("Annulla") } },
        )
    }
}

@Composable
private fun EditFoodDialog(
    food: LibraryFood,
    onDismiss: () -> Unit,
    onSave: (LibraryFood) -> Unit,
    onDelete: () -> Unit,
    onMerge: () -> Unit,
) {
    fun Double.t() = if (this % 1.0 == 0.0) toLong().toString() else String.format(java.util.Locale.ROOT, "%.1f", this)
    var name by remember { mutableStateOf(food.name) }
    var grams by remember { mutableStateOf(food.usualGrams.t()) }
    var kcal by remember { mutableStateOf(food.kcal100.t()) }
    var prot by remember { mutableStateOf(food.protein100.t()) }
    var carb by remember { mutableStateOf(food.carbs100.t()) }
    var sug by remember { mutableStateOf(food.sugar100.t()) }
    var fat by remember { mutableStateOf(food.fat100.t()) }
    var fib by remember { mutableStateOf(food.fiber100.t()) }
    var confirmDelete by remember { mutableStateOf(false) }
    fun String.n() = replace(",", ".").toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modifica alimento") },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Nome") }, singleLine = true)
                Field("Porzione abituale (g)", grams) { grams = it }
                Text("Valori per 100 g", style = MaterialTheme.typography.labelMedium)
                Field("Kcal", kcal) { kcal = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Proteine", prot, Modifier.weight(1f)) { prot = it }
                    Field("Carbo", carb, Modifier.weight(1f)) { carb = it }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Grassi", fat, Modifier.weight(1f)) { fat = it }
                    Field("Fibre", fib, Modifier.weight(1f)) { fib = it }
                }
                Field("di cui zuccheri", sug) { sug = it }
                food.barcode?.let { Text("Codice a barre: $it", style = MaterialTheme.typography.bodySmall) }
                Row {
                    TextButton(onClick = onMerge) { Text("Unisci a un altro…") }
                    TextButton(onClick = { confirmDelete = true }) { Text("Elimina", color = MaterialTheme.colorScheme.error) }
                }
                if (confirmDelete) {
                    Text("Tocca di nuovo per confermare l'eliminazione.", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = onDelete) { Text("Sì, elimina dall'archivio", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        food.copy(
                            name = name, usualGrams = grams.n(), kcal100 = kcal.n(), protein100 = prot.n(),
                            carbs100 = carb.n(), sugar100 = sug.n(), fat100 = fat.n(), fiber100 = fib.n(),
                        ),
                    )
                },
            ) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}

@Composable
private fun Field(label: String, value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true, modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

@Composable
private fun MergeDialog(from: LibraryFood, foods: List<LibraryFood>, onDismiss: () -> Unit, onPick: (LibraryFood) -> Unit) {
    var query by remember { mutableStateOf("") }
    val list = FoodMatch.search(query, foods)
        .sortedByDescending { FoodMatch.score(from.name, it.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Unisci \"${from.name}\" a…") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Resta la voce che scegli, con i suoi valori; \"${from.name}\" viene eliminata.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(query, { query = it }, placeholder = { Text("Cerca") }, singleLine = true)
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    list.forEach { f ->
                        Text(
                            f.name + if (f.verified) "  ✓" else "",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth().clickable { onPick(f) }.padding(vertical = 10.dp),
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}
