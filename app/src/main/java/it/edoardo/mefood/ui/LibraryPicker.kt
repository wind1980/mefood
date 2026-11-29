package it.edoardo.mefood.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import it.edoardo.mefood.data.FoodMatch
import it.edoardo.mefood.data.LibraryFood
import it.edoardo.mefood.data.LibraryMeal
import it.edoardo.mefood.data.MealType
import it.edoardo.mefood.data.fmt0
import it.edoardo.mefood.data.totals
import it.edoardo.mefood.ui.theme.Green

/**
 * Scelta dall'archivio: in cima gli alimenti che usi più spesso per il pasto scelto,
 * poi tutti gli altri; ricerca per nome. Si possono aggiungere più voci prima di chiudere.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryPickerDialog(
    foods: List<LibraryFood>,
    meals: List<LibraryMeal>,
    mealType: MealType,
    onPickFood: (LibraryFood) -> Unit,
    onPickMeal: (LibraryMeal) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(0) }
    var added by remember { mutableStateOf(0) }
    var addedFoods by remember { mutableStateOf(setOf<Long>()) }
    var addedMeals by remember { mutableStateOf(setOf<Long>()) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Color.White) {
            Column(Modifier.statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Inventory2, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text("Dal mio archivio", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Chiudi") }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    placeholder = { Text("Cerca un alimento o un pasto") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                )
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Alimenti (${foods.size})", "Pasti preferiti (${meals.size})").forEachIndexed { i, label ->
                        FilterChip(
                            selected = tab == i,
                            onClick = { tab = i },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                }

                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (tab == 0) {
                        if (foods.isEmpty()) {
                            item { EmptyNote("L'archivio si riempie da solo ogni volta che salvi un pasto.") }
                        }
                        val found = FoodMatch.search(query, foods)
                        val usual = if (query.isBlank()) {
                            found.filter { it.countFor(mealType) > 0 }
                                .sortedWith(compareByDescending<LibraryFood> { it.countFor(mealType) }.thenByDescending { it.lastUsed })
                                .take(8)
                        } else emptyList()
                        if (usual.isNotEmpty()) {
                            item { SectionLabel("Di solito a ${mealType.label.lowercase()}") }
                            items(usual, key = { "u${it.id}" }) { f ->
                                FoodRow(f, f.id in addedFoods) {
                                    onPickFood(f); addedFoods = addedFoods + f.id; added++
                                }
                            }
                            item { SectionLabel("Tutti gli alimenti") }
                        }
                        items(found, key = { "f${it.id}" }) { f ->
                            FoodRow(f, f.id in addedFoods) {
                                onPickFood(f); addedFoods = addedFoods + f.id; added++
                            }
                        }
                        if (foods.isNotEmpty() && found.isEmpty()) item { EmptyNote("Nessun alimento trovato.") }
                    } else {
                        val q = FoodMatch.norm(query)
                        val found = meals.filter { q.isEmpty() || FoodMatch.norm(it.name).contains(q) }
                            .sortedWith(compareByDescending<LibraryMeal> { if (it.mealType == mealType.key) 1 else 0 }.thenByDescending { it.useCount })
                        if (meals.isEmpty()) {
                            item { EmptyNote("Salva un pasto con la stella in alto nella scheda del pasto per ritrovarlo qui.") }
                        }
                        items(found, key = { "m${it.id}" }) { m ->
                            MealRowPick(m, m.id in addedMeals) {
                                onPickMeal(m); addedMeals = addedMeals + m.id; added++
                            }
                        }
                    }
                }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp),
                ) { Text(if (added > 0) "Fatto · $added aggiunt${if (added == 1) "o" else "i"}" else "Chiudi") }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 6.dp, start = 4.dp))
}

@Composable
private fun EmptyNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(8.dp))
}

@Composable
private fun FoodRow(f: LibraryFood, added: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(if (added) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(f.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false))
                if (f.verified) {
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Rounded.Verified, "Verificato", tint = Green.Forest, modifier = Modifier.size(14.dp))
                }
            }
            val portion = f.toItem().totals()
            Text(
                "${f.usualGrams.fmt0()} g · ${portion.kcal.fmt0()} kcal · ${f.kcal100.fmt0()} kcal/100 g · usato ${f.useCount} volt${if (f.useCount == 1) "a" else "e"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (added) Icon(Icons.Rounded.CheckCircle, "Aggiunto", tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun MealRowPick(m: LibraryMeal, added: Boolean, onClick: () -> Unit) {
    val items = m.items()
    val t = items.totals()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (added) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Star, null, tint = Green.Lime)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(m.name, style = MaterialTheme.typography.titleSmall)
            Text(
                "${MealType.of(m.mealType).label} · ${t.kcal.fmt0()} kcal · " + items.joinToString(", ") { it.name },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        if (added) Icon(Icons.Rounded.CheckCircle, "Aggiunto", tint = MaterialTheme.colorScheme.primary)
    }
}
