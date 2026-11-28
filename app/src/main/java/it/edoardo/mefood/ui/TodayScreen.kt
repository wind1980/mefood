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
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import it.edoardo.mefood.data.MealType
import it.edoardo.mefood.data.MealWithItems
import it.edoardo.mefood.data.dayTotals
import it.edoardo.mefood.data.fmt0
import it.edoardo.mefood.data.fmt1
import it.edoardo.mefood.data.totals
import it.edoardo.mefood.data.zone
import it.edoardo.mefood.ui.theme.Green
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFormat = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ITALIAN)
private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun TodayScreen(vm: MainViewModel, contentPadding: PaddingValues, onOpenMeal: (Long) -> Unit) {
    val day by vm.day.collectAsStateWithLifecycle()
    val meals by vm.dayMeals.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val t = meals.dayTotals()
    val isToday = day == LocalDate.now()

    LazyColumn(
        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            // Intestazione verde con data e anello calorie
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
                    .background(Green.headerBrush)
                    .statusBarsPadding()
                    .padding(bottom = 24.dp),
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
                            Text(
                                day.format(dayFormat),
                                style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f),
                            )
                        }
                    }
                    IconButton(onClick = { vm.shiftDay(1) }, enabled = !isToday) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Giorno successivo",
                            tint = if (isToday) Color.White.copy(alpha = 0.3f) else Color.White,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                CalorieRing(consumed = t.kcal, goal = s.goalKcal)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HeaderChip("Proteine", "${t.protein.fmt0()} g")
                    HeaderChip("Carboidrati", "${t.carbs.fmt0()} g")
                    HeaderChip("Grassi", "${t.fat.fmt0()} g")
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
                    NutrientBar("Fibre", t.fiber, s.goalFiber, Green.Fiber)
                    NutrientBar("Proteine", t.protein, s.goalProtein, Green.Protein)
                    NutrientBar("Carboidrati", t.carbs, s.goalCarbs, Green.Carbs)
                    NutrientBar("Grassi", t.fat, s.goalFat, Green.Fat)
                    Text(
                        "di cui zuccheri ${t.sugar.fmt0()} g",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            Text(
                "Pasti",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }

        if (meals.isEmpty()) {
            item { EmptyMeals(isToday) }
        } else {
            items(meals, key = { it.meal.id }) { m ->
                Box(Modifier.animateItem()) {
                    MealRow(m, onClick = { onOpenMeal(m.meal.id) })
                }
            }
        }
    }
}

@Composable
private fun HeaderChip(label: String, value: String) {
    Column(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.16f))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = Color.White)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
    }
}

@Composable
private fun MealRow(m: MealWithItems, onClick: () -> Unit) {
    val t = m.items.totals()
    val time = java.time.Instant.ofEpochMilli(m.meal.timestamp).atZone(zone).format(timeFormat)
    Card(
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                if (m.meal.photoPath != null) {
                    AsyncImage(
                        model = File(m.meal.photoPath),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(64.dp),
                    )
                } else {
                    Icon(Icons.Rounded.Restaurant, null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "${MealType.of(m.meal.mealType).label} · $time",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    m.meal.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatPill(Icons.Rounded.LocalFireDepartment, "${t.kcal.fmt0()} kcal", Green.Forest)
                    StatPill(Icons.Rounded.Eco, "${t.fiber.fmt1()} g fibre", Green.Leaf)
                }
            }
        }
    }
}

@Composable
private fun EmptyMeals(isToday: Boolean) {
    Column(
        Modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(80.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Restaurant, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(
            if (isToday) "Nessun pasto ancora" else "Nessun pasto in questo giorno",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            "Fotografa il piatto: l'AI riconosce gli alimenti e calcola calorie, nutrienti e fibre.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}
