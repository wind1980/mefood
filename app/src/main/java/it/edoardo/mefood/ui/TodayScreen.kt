package it.edoardo.mefood.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FreeBreakfast
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import it.edoardo.mefood.data.MealSlot
import it.edoardo.mefood.data.MealType
import it.edoardo.mefood.data.MealWithItems
import it.edoardo.mefood.data.Totals
import it.edoardo.mefood.data.fmt0
import it.edoardo.mefood.data.fmt1
import it.edoardo.mefood.data.signed0
import it.edoardo.mefood.data.totals
import it.edoardo.mefood.data.zone
import it.edoardo.mefood.ui.theme.Green
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFormat = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ITALIAN)
private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

fun MealType.icon(): ImageVector = when (this) {
    MealType.BREAKFAST -> Icons.Rounded.FreeBreakfast
    MealType.LUNCH -> Icons.Rounded.LunchDining
    MealType.SNACK -> Icons.Rounded.Cookie
    MealType.DINNER -> Icons.Rounded.DinnerDining
}

/** Ordine in cui i pasti compaiono nella giornata. */
val dayOrder = listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.SNACK, MealType.DINNER)

@Composable
fun TodayScreen(
    vm: MainViewModel,
    contentPadding: PaddingValues,
    onOpenMeal: (Long) -> Unit,
    onAddMeal: (MealType) -> Unit,
) {
    val day by vm.day.collectAsStateWithLifecycle()
    val b by vm.dayBalance.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val isToday = day == LocalDate.now()
    val hasFree = b.slots.any { it.hasAllowedFree }
    val g = b.gross
    val d = b.diffNet

    LazyColumn(
        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            // Intestazione verde: giorno, anello calorie, saldo del giorno
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
                    .background(Green.headerBrush)
                    .statusBarsPadding()
                    .padding(bottom = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { vm.shiftDay(-1) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Giorno precedente", tint = Color.White)
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (isToday) "Oggi" else day.format(dayFormat).replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.headlineSmall, color = Color.White,
                        )
                        if (isToday) {
                            Text(day.format(dayFormat), style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f))
                        }
                    }
                    IconButton(onClick = { vm.shiftDay(1) }, enabled = !isToday) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Giorno successivo",
                            tint = if (isToday) Color.White.copy(alpha = 0.3f) else Color.White,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                CalorieRing(consumed = g.kcal, goal = s.goalKcal)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Saldo del giorno ", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    DiffBadge(d.kcal, "kcal", onDark = true, tolerance = 5.0)
                }
                if (hasFree) {
                    Text(
                        "Al netto del pasto libero (${s.freeMealsPerWeek} concessi a settimana)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Green.Mint,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeaderChip("Proteine", g.protein, d.protein)
                    HeaderChip("Carbo", g.carbs, d.carbs)
                    HeaderChip("Grassi", g.fat, d.fat)
                    HeaderChip("Fibre", g.fiber, d.fiber)
                }
            }
        }

        item {
            Card(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Eco, null, tint = Green.Fiber)
                        Spacer(Modifier.width(8.dp))
                        Text("Nutrienti del giorno", style = MaterialTheme.typography.titleMedium)
                    }
                    val goal = b.goal
                    NutrientBar("Fibre", g.fiber, goal.fiber, Green.Fiber, diff = d.fiber)
                    NutrientBar("Proteine", g.protein, goal.protein, Green.Protein, diff = d.protein)
                    NutrientBar("Carboidrati", g.carbs, goal.carbs, Green.Carbs, diff = d.carbs)
                    NutrientBar("Grassi", g.fat, goal.fat, Green.Fat, diff = d.fat)
                    Text(
                        "di cui zuccheri ${g.sugar.fmt0()} g" +
                            if (hasFree) " · le differenze sono al netto del pasto libero" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            Text("Pasti", style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp))
        }

        items(dayOrder, key = { it.key }) { type ->
            val slot = b.slots.first { it.type == type }
            SlotCard(
                slot, s.freeMealsPerWeek,
                onOpenMeal = onOpenMeal,
                onAdd = { onAddMeal(type) },
                onToggleFree = vm::toggleFree,
            )
        }

        if (b.meals == 0) {
            item {
                Text(
                    "Tocca + su un pasto o \"Fotografa\": l'AI riconosce gli alimenti e calcola calorie, nutrienti e fibre.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp),
                )
            }
        }
    }
}

@Composable
private fun HeaderChip(label: String, value: Double, diff: Double) {
    Column(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("${value.fmt0()} g", style = MaterialTheme.typography.titleSmall, color = Color.White)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
        Text(
            if (kotlin.math.abs(diff) < 0.5) "in linea" else diff.signed0(),
            style = MaterialTheme.typography.labelSmall,
            color = if (diff > 0.5) Color(0xFFFFD08A) else Green.Mint,
        )
    }
}

/** Un tipo di pasto della giornata: totale degli inserimenti, obiettivo ed eccedenza/differenza. */
@Composable
private fun SlotCard(
    slot: MealSlot,
    freePerWeek: Int,
    onOpenMeal: (Long) -> Unit,
    onAdd: () -> Unit,
    onToggleFree: (Long, Boolean) -> Unit,
) {
    val empty = slot.meals.isEmpty()
    Card(
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) { Icon(slot.type.icon(), null, tint = MaterialTheme.colorScheme.primary) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(slot.type.label, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${slot.gross.kcal.fmt0()} / ${slot.goal.kcal.fmt0()} kcal",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!empty) {
                    if (slot.hasAllowedFree) FreeBadge() else DiffBadge(slot.diffNet.kcal, "kcal", tolerance = 5.0)
                }
                IconButton(onClick = onAdd) {
                    Icon(Icons.Rounded.AddCircle, "Aggiungi ${slot.type.label.lowercase()}", tint = MaterialTheme.colorScheme.primary)
                }
            }
            if (!empty) {
                Spacer(Modifier.height(6.dp))
                MacroDiffLine(if (slot.hasAllowedFree) null else slot.diffNet, Modifier.padding(start = 52.dp))
                if (slot.hasAllowedFree) {
                    Text(
                        "Pasto libero: ${slot.diffGross.kcal.signed0()} kcal sull'obiettivo, " +
                            "non conteggiate nel saldo ($freePerWeek concessi a settimana)",
                        style = MaterialTheme.typography.bodySmall,
                        color = Green.Over,
                        modifier = Modifier.padding(start = 52.dp, end = 8.dp, top = 2.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                slot.meals.forEachIndexed { i, m ->
                    if (i > 0) {
                        HorizontalDivider(
                            Modifier.padding(start = 52.dp, end = 8.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                    MealRow(m, onClick = { onOpenMeal(m.meal.id) }, onToggleFree = { f -> onToggleFree(m.meal.id, f) })
                }
            }
        }
    }
}

@Composable
fun FreeBadge() {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Green.OverBg).padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Celebration, null, tint = Green.Over, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text("libero", style = MaterialTheme.typography.labelMedium, color = Green.Over)
    }
}

/** Riga compatta con la differenza di ogni macronutriente: "P +5 g · C −12 g · G +3 g · Fibre −2 g". */
@Composable
fun MacroDiffLine(diff: Totals?, modifier: Modifier = Modifier) {
    if (diff == null) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MacroDiff("P", diff.protein)
        MacroDiff("C", diff.carbs)
        MacroDiff("G", diff.fat)
        MacroDiff("Fibre", diff.fiber)
    }
}

@Composable
private fun MacroDiff(label: String, v: Double) {
    val color = when {
        v > 0.5 -> Green.Over
        v < -0.5 -> Green.Under
        else -> Green.Muted
    }
    Text("$label ${v.signed0()} g", style = MaterialTheme.typography.labelMedium, color = color)
}

@Composable
private fun MealRow(m: MealWithItems, onClick: () -> Unit, onToggleFree: (Boolean) -> Unit) {
    val t = m.items.totals()
    val time = Instant.ofEpochMilli(m.meal.timestamp).atZone(zone).format(timeFormat)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (m.meal.photoPath != null) {
                AsyncImage(
                    model = File(m.meal.photoPath),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp),
                )
            } else {
                Icon(Icons.Rounded.Restaurant, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(m.meal.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "$time · ${t.kcal.fmt0()} kcal · fibre ${t.fiber.fmt1()} g",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Spunta "libero": segna o toglie il pasto libero senza aprire il pasto
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Checkbox(
                checked = m.meal.isFree,
                onCheckedChange = onToggleFree,
                colors = CheckboxDefaults.colors(checkedColor = Green.Over),
                modifier = Modifier.size(32.dp),
            )
            Text("libero", style = MaterialTheme.typography.labelSmall,
                color = if (m.meal.isFree) Green.Over else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onClick) {
            Icon(Icons.Rounded.Edit, "Modifica pasto", tint = MaterialTheme.colorScheme.primary)
        }
    }
}
