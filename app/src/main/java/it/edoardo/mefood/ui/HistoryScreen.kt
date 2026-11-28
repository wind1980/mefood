package it.edoardo.mefood.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.edoardo.mefood.data.Totals
import it.edoardo.mefood.data.fmt0
import it.edoardo.mefood.data.fmt1
import it.edoardo.mefood.ui.theme.Green
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val rowDate = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ITALIAN)
private val shortDate = DateTimeFormatter.ofPattern("d/M", Locale.ITALIAN)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(vm: MainViewModel, contentPadding: PaddingValues, onOpenDay: (LocalDate) -> Unit) {
    val n by vm.historyDays.collectAsStateWithLifecycle()
    val days by vm.history.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val logged = days.filter { it.meals > 0 }
    val avg = logged.fold(Totals()) { acc, d -> acc + d.totals } / logged.size

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = contentPadding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.statusBarsPadding(),
    ) {
        item {
            Text("Storico", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 16.dp, start = 4.dp))
        }
        item {
            val options = listOf(7 to "7 giorni", 30 to "30 giorni", 90 to "3 mesi", 365 to "1 anno")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                options.forEachIndexed { i, (value, label) ->
                    SegmentedButton(
                        selected = n == value,
                        onClick = { vm.setHistoryDays(value) },
                        shape = SegmentedButtonDefaults.itemShape(i, options.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primary,
                            activeContentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        icon = {},
                    ) { Text(label, style = MaterialTheme.typography.labelMedium) }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(18.dp)) {
                    Text("Calorie al giorno", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Linea tratteggiata: obiettivo ${s.goalKcal} kcal",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(14.dp))
                    KcalChart(days.map { it.totals.kcal }, s.goalKcal)
                    if (days.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(days.first().date.format(shortDate), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("oggi", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Green.headerBrush, RoundedCornerShape(28.dp))
                        .padding(18.dp),
                ) {
                    Text(
                        "Media dei giorni registrati (${logged.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = androidx.compose.ui.graphics.Color.White,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        AvgValue("kcal", avg.kcal.fmt0())
                        AvgValue("Proteine", "${avg.protein.fmt0()} g")
                        AvgValue("Carbo", "${avg.carbs.fmt0()} g")
                        AvgValue("Grassi", "${avg.fat.fmt0()} g")
                        AvgValue("Fibre", "${avg.fiber.fmt1()} g")
                    }
                }
            }
        }

        item { Text("Giorni", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 4.dp)) }

        if (logged.isEmpty()) {
            item {
                Text(
                    "Ancora nessun pasto in questo periodo.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(4.dp),
                )
            }
        }
        items(logged.reversed(), key = { it.date.toString() }) { d ->
            Card(
                onClick = { onOpenDay(d.date) },
                colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(d.date.format(rowDate).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${d.meals} past${if (d.meals == 1) "o" else "i"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatPill(Icons.Rounded.LocalFireDepartment, "${d.totals.kcal.fmt0()} kcal", Green.Forest)
                    Spacer(Modifier.width(6.dp))
                    StatPill(Icons.Rounded.Eco, "${d.totals.fiber.fmt1()} g", Green.Leaf)
                }
            }
        }
    }
}

@Composable
private fun AvgValue(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = androidx.compose.ui.graphics.Color.White)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Green.Mint)
    }
}

/** Grafico a barre animato delle calorie giornaliere con la linea dell'obiettivo. */
@Composable
private fun KcalChart(values: List<Double>, goal: Int) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(values) {
        anim.snapTo(0f)
        anim.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
    }
    val barColor = Green.Leaf
    val overColor = Green.Lime
    val emptyColor = Green.Mist
    val goalColor = Green.Forest
    Canvas(Modifier.fillMaxWidth().height(180.dp)) {
        if (values.isEmpty()) return@Canvas
        val maxV = maxOf(values.maxOrNull() ?: 0.0, goal * 1.2).coerceAtLeast(1.0)
        val slot = size.width / values.size
        val barW = (slot * 0.62f).coerceAtLeast(1.5f)
        values.forEachIndexed { i, v ->
            val h = (v / maxV).toFloat() * size.height * anim.value
            val x = i * slot + (slot - barW) / 2
            if (v <= 0.0) {
                drawRoundRect(
                    color = emptyColor,
                    topLeft = Offset(x, size.height - 4.dp.toPx()),
                    size = Size(barW, 4.dp.toPx()),
                    cornerRadius = CornerRadius(barW / 2),
                )
            } else {
                drawRoundRect(
                    color = if (v > goal) overColor else barColor,
                    topLeft = Offset(x, size.height - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(minOf(barW / 2, 8.dp.toPx())),
                )
            }
        }
        val gy = size.height - (goal / maxV).toFloat() * size.height
        drawLine(
            color = goalColor,
            start = Offset(0f, gy),
            end = Offset(size.width, gy),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
        )
    }
}
