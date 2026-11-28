package it.edoardo.mefood.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.edoardo.mefood.data.DayBalance
import it.edoardo.mefood.data.Settings
import it.edoardo.mefood.data.Totals
import it.edoardo.mefood.data.fmt0
import it.edoardo.mefood.data.fmt1
import it.edoardo.mefood.data.signed0
import it.edoardo.mefood.ui.theme.Green
import it.edoardo.mefood.ui.theme.NumberStyle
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
    val today = LocalDate.now()

    // Il saldo considera solo i giorni conclusi e registrati: oggi è ancora in corso.
    val closed = days.filter { it.logged && it.date.isBefore(today) }
    val count = closed.size
    val sumDiff = closed.fold(Totals()) { acc, d -> acc + d.diffNet }
    val avgDiff = sumDiff / count
    val avgGross = closed.fold(Totals()) { acc, d -> acc + d.gross } / count
    val freeInPeriod = closed.sumOf { it.freeMeals }
    // Totali del periodo (giorni conclusi)
    val grossSum = closed.fold(Totals()) { acc, d -> acc + d.gross }
    val netSum = closed.fold(Totals()) { acc, d -> acc + d.net }
    val goalSum = s.dailyGoal * count.toDouble()
    val freeWeight = grossSum - netSum
    val todayB = days.firstOrNull { it.date == today && it.logged }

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

        // Saldo del periodo
        item { PeriodBalanceCard(count, sumDiff, avgDiff, s, freeInPeriod, freeWeight) }

        // Bilancio completo: quanto ha pesato ogni valore nel periodo
        if (count > 0) {
            item { PeriodTotalsCard(count, grossSum, goalSum, freeWeight, sumDiff, freeInPeriod, todayB) }
        }

        // Andamento del saldo: se la linea torna verso lo zero, eccedenze e differenze si stanno pareggiando
        item {
            ChartCard(
                title = "Andamento del saldo calorico",
                subtitle = "Somma progressiva di eccedenze (sopra lo zero) e differenze (sotto). " +
                    "Se la linea torna verso lo zero, si stanno pareggiando.",
            ) {
                CumulativeChart(days.map { d -> if (d.logged && d.date.isBefore(today)) d.diffNet.kcal else null })
                DateAxis(days)
            }
        }

        item {
            ChartCard(
                title = "Calorie al giorno",
                subtitle = "Tratteggio: obiettivo ${s.goalKcal} kcal · arancio: eccedenza · chiaro: pasto libero non conteggiato",
            ) {
                KcalChart(days, s.goalKcal.toDouble())
                DateAxis(days)
            }
        }

        // Media per nutriente rispetto all'obiettivo
        item {
            ChartCard(title = "Media giornaliera dei nutrienti", subtitle = "Differenze al netto dei pasti liberi concessi") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val goal = s.dailyGoal
                    NutrientBar("Calorie", avgGross.kcal, goal.kcal, Green.Leaf, unit = "kcal", diff = avgDiff.kcal)
                    NutrientBar("Fibre", avgGross.fiber, goal.fiber, Green.Fiber, diff = avgDiff.fiber)
                    NutrientBar("Proteine", avgGross.protein, goal.protein, Green.Protein, diff = avgDiff.protein)
                    NutrientBar("Carboidrati", avgGross.carbs, goal.carbs, Green.Carbs, diff = avgDiff.carbs)
                    NutrientBar("Grassi", avgGross.fat, goal.fat, Green.Fat, diff = avgDiff.fat)
                }
            }
        }

        // Media per tipo di pasto
        item {
            ChartCard(title = "Per pasto (media al giorno)", subtitle = "Eccedenza o differenza media di ogni pasto rispetto al suo obiettivo") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    dayOrder.forEach { type ->
                        val grossTot = closed.fold(0.0) { acc, d -> acc + d.slots.first { it.type == type }.gross.kcal }
                        val grossAvg = grossTot / count.coerceAtLeast(1)
                        val slotTot = closed.fold(Totals()) { acc, d -> acc + d.slots.first { it.type == type }.gross }
                        val diffTot = closed.fold(Totals()) { acc, d -> acc + d.slots.first { it.type == type }.diffNet }
                        val diffAvg = closed.fold(Totals()) { acc, d -> acc + d.slots.first { it.type == type }.diffNet } / count
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(type.icon(), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(type.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Text(
                                    "${grossAvg.fmt0()} / ${s.mealGoal(type).kcal.fmt0()} kcal  ",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                DiffBadge(if (count > 0) diffAvg.kcal else 0.0, "kcal", tolerance = 5.0)
                            }
                            if (count > 0) {
                                MacroDiffLine(diffAvg, Modifier.padding(start = 28.dp, top = 2.dp))
                                Text(
                                    "Nel periodo: ${slotTot.kcal.fmt0()} kcal · P ${slotTot.protein.fmt0()} · " +
                                        "C ${slotTot.carbs.fmt0()} · G ${slotTot.fat.fmt0()} · Fibre ${slotTot.fiber.fmt0()} g" +
                                        " · saldo ${diffTot.kcal.signed0()} kcal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 28.dp, top = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Text("Giorni", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 4.dp)) }

        val logged = days.filter { it.logged }
        if (logged.isEmpty()) {
            item {
                Text("Ancora nessun pasto in questo periodo.", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(4.dp))
            }
        }
        items(logged.reversed(), key = { it.date.toString() }) { d ->
            Card(
                onClick = { onOpenDay(d.date) },
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                d.date.format(rowDate).replaceFirstChar { it.uppercase() } + if (d.date == today) " · in corso" else "",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                "${d.gross.kcal.fmt0()} kcal · P ${d.gross.protein.fmt0()} · C ${d.gross.carbs.fmt0()} · " +
                                    "G ${d.gross.fat.fmt0()} · Fibre ${d.gross.fiber.fmt1()} g · ${d.meals} past${if (d.meals == 1) "o" else "i"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (d.slots.any { it.hasAllowedFree }) {
                            FreeBadge()
                            Spacer(Modifier.width(6.dp))
                        }
                        DiffBadge(d.diffNet.kcal, "kcal", tolerance = 5.0)
                    }
                    Spacer(Modifier.height(4.dp))
                    MacroDiffLine(d.diffNet)
                    val fw = d.gross - d.net
                    if (fw.kcal > 0.5 || fw.kcal < -0.5) {
                        Text(
                            "Pasto libero: ${fw.kcal.signed0()} kcal non conteggiate nel saldo",
                            style = MaterialTheme.typography.labelSmall,
                            color = Green.Over,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodBalanceCard(count: Int, sum: Totals, avg: Totals, s: Settings, freeInPeriod: Int, freeWeight: Totals) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Green.headerBrush)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Balance, null, tint = Color.White)
            Spacer(Modifier.width(8.dp))
            Text("Saldo del periodo", style = MaterialTheme.typography.titleMedium, color = Color.White)
        }
        if (count == 0) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Il saldo compare dal primo giorno concluso con dei pasti registrati (oggi è ancora in corso).",
                style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f),
            )
            return@Column
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(sum.kcal.signed0(), style = NumberStyle, color = Color.White)
            Spacer(Modifier.width(6.dp))
            Text("kcal in $count giorn${if (count == 1) "o" else "i"}", style = MaterialTheme.typography.titleSmall,
                color = Color.White.copy(alpha = 0.85f), modifier = Modifier.padding(bottom = 8.dp))
        }
        Text(
            when {
                sum.kcal > 50 -> "Eccedenza: in media ${avg.kcal.signed0()} kcal al giorno oltre l'obiettivo"
                sum.kcal < -50 -> "Differenza: in media ${avg.kcal.signed0()} kcal al giorno sotto l'obiettivo"
                else -> "Eccedenze e differenze si stanno pareggiando"
            },
            style = MaterialTheme.typography.bodyMedium, color = Color.White,
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            PeriodValue("Proteine", sum.protein)
            PeriodValue("Carbo", sum.carbs)
            PeriodValue("Grassi", sum.fat)
            PeriodValue("Fibre", sum.fiber)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Calcolo al netto dei ${s.freeMealsPerWeek} pasti liberi concessi a settimana" +
                (if (freeInPeriod > 0) " ($freeInPeriod nel periodo, ${freeWeight.kcal.signed0()} kcal non conteggiate)" else "") +
                " · oggi escluso perché in corso",
            style = MaterialTheme.typography.labelSmall, color = Green.Mint,
        )
    }
}

@Composable
private fun PeriodValue(label: String, v: Double) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${v.signed0()} g", style = MaterialTheme.typography.titleSmall,
            color = if (v > 0.5) Color(0xFFFFD08A) else Color.White)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Green.Mint)
    }
}

@Composable
private fun ChartCard(title: String, subtitle: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(18.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun DateAxis(days: List<DayBalance>) {
    if (days.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(days.first().date.format(shortDate), style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("oggi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun rememberGrow(key: Any): Float {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(key) {
        anim.snapTo(0f)
        anim.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
    }
    return anim.value
}

/** Barre delle calorie (lordo): verde fino all'obiettivo, arancio per l'eccedenza, chiaro se è di un pasto libero. */
@Composable
private fun KcalChart(days: List<DayBalance>, goal: Double) {
    val grow = rememberGrow(days.map { it.gross.kcal })
    Canvas(Modifier.fillMaxWidth().height(170.dp)) {
        if (days.isEmpty()) return@Canvas
        val maxV = maxOf(days.maxOf { it.gross.kcal }, goal * 1.2).coerceAtLeast(1.0)
        val slot = size.width / days.size
        val barW = (slot * 0.62f).coerceAtLeast(1.5f)
        fun y(v: Double) = size.height - (v / maxV).toFloat() * size.height * grow
        val r = CornerRadius(minOf(barW / 2, 6.dp.toPx()))
        days.forEachIndexed { i, d ->
            val x = i * slot + (slot - barW) / 2
            val v = d.gross.kcal
            if (v <= 0.0) {
                drawRoundRect(Green.Mist, Offset(x, size.height - 4.dp.toPx()), Size(barW, 4.dp.toPx()), CornerRadius(barW / 2))
                return@forEachIndexed
            }
            // Parte conteggiata nel saldo e parte "condonata" dai pasti liberi
            val counted = d.net.kcal.coerceAtMost(v)
            val okTop = minOf(counted, goal)
            drawRoundRect(Green.Leaf, Offset(x, y(okTop)), Size(barW, size.height - y(okTop)), r)
            if (counted > goal) {
                drawRect(Green.Over, Offset(x, y(counted)), Size(barW, y(goal) - y(counted)))
            }
            if (v > counted) {
                val base = maxOf(counted, 0.0)
                drawRect(Green.Over.copy(alpha = 0.3f), Offset(x, y(v)), Size(barW, y(base) - y(v)))
            }
        }
        val gy = size.height - (goal / maxV).toFloat() * size.height
        drawLine(
            color = Green.Forest, start = Offset(0f, gy), end = Offset(size.width, gy),
            strokeWidth = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
        )
    }
}

/**
 * Saldo cumulativo giorno per giorno (null = giorno non conteggiato: il saldo resta invariato).
 * Sopra lo zero = eccedenza accumulata (arancio), sotto = differenza accumulata (verde).
 */
@Composable
private fun CumulativeChart(dailyDiffs: List<Double?>) {
    val grow = rememberGrow(dailyDiffs)
    var acc = 0.0
    val points = dailyDiffs.map { v -> acc += v ?: 0.0; acc }
    val any = dailyDiffs.any { it != null }
    Box {
        Canvas(Modifier.fillMaxWidth().height(150.dp)) {
            if (points.isEmpty()) return@Canvas
            val maxAbs = (points.maxOfOrNull { kotlin.math.abs(it) } ?: 0.0).coerceAtLeast(100.0) * 1.15
            val zeroY = size.height / 2
            fun y(v: Double) = zeroY - (v / maxAbs).toFloat() * (size.height / 2) * grow
            val step = if (points.size > 1) size.width / (points.size - 1) else size.width
            drawLine(Green.Muted.copy(alpha = 0.5f), Offset(0f, zeroY), Offset(size.width, zeroY), 1.dp.toPx())
            if (!any) return@Canvas
            // Area colorata sopra/sotto lo zero, segmento per segmento
            for (i in 1 until points.size) {
                val x0 = (i - 1) * step
                val x1 = i * step
                val a = points[i - 1]
                val b = points[i]
                val color = if ((a + b) / 2 >= 0) Green.Over else Green.Leaf
                val area = Path().apply {
                    moveTo(x0, zeroY); lineTo(x0, y(a)); lineTo(x1, y(b)); lineTo(x1, zeroY); close()
                }
                drawPath(area, color.copy(alpha = 0.18f))
                drawLine(color, Offset(x0, y(a)), Offset(x1, y(b)), 2.5.dp.toPx(), cap = StrokeCap.Round)
            }
            val last = points.last()
            drawCircle(if (last >= 0) Green.Over else Green.Leaf, 5.dp.toPx(), Offset((points.size - 1) * step, y(last)))
            drawCircle(Color.White, 2.dp.toPx(), Offset((points.size - 1) * step, y(last)), style = Stroke(1.dp.toPx()))
        }
        if (!any) {
            Text(
                "Nessun giorno concluso da mostrare",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center).clip(CircleShape).background(Color.White).padding(8.dp),
            )
        }
    }
}

/**
 * Tabella con i totali del periodo per ogni valore:
 * consumato, obiettivo, peso dei pasti liberi (escluso dal saldo) e saldo netto.
 */
@Composable
private fun PeriodTotalsCard(
    count: Int,
    gross: Totals,
    goal: Totals,
    freeWeight: Totals,
    netDiff: Totals,
    freeInPeriod: Int,
    today: DayBalance?,
) {
    ChartCard(
        title = "Totali del periodo",
        subtitle = "Quanto ha pesato ogni valore in $count giorn${if (count == 1) "o" else "i"} conclus${if (count == 1) "o" else "i"}",
    ) {
        val cols = listOf("kcal", "Prot. g", "Carbo g", "Grassi g", "Fibre g")
        fun Totals.cells() = listOf(kcal, protein, carbs, fat, fiber)
        TableRow("", cols, header = true)
        TableRow("Consumato", gross.cells().map { it.fmt0() }, bold = true)
        TableRow("Obiettivo", goal.cells().map { it.fmt0() })
        TableRow("Differenza totale", (gross - goal).cells().map { it.signed0() }, colorBySign = (gross - goal).cells())
        if (freeInPeriod > 0) {
            TableRow(
                "di cui pasti liberi ($freeInPeriod)",
                freeWeight.cells().map { it.signed0() },
                colorBySign = freeWeight.cells(),
            )
        }
        TableRow(
            "Saldo netto",
            netDiff.cells().map { it.signed0() },
            bold = true,
            colorBySign = netDiff.cells(),
        )
        TableRow("Media al giorno", (gross / count).cells().map { it.fmt0() })
        if (freeInPeriod > 0) {
            Text(
                "Saldo netto = differenza totale meno il peso dei pasti liberi concessi.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        if (today != null) {
            Text(
                "Oggi (in corso, non incluso): ${today.gross.kcal.fmt0()} kcal · P ${today.gross.protein.fmt0()} · " +
                    "C ${today.gross.carbs.fmt0()} · G ${today.gross.fat.fmt0()} · Fibre ${today.gross.fiber.fmt0()} g",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun TableRow(
    label: String,
    values: List<String>,
    header: Boolean = false,
    bold: Boolean = false,
    colorBySign: List<Double>? = null,
) {
    val style = when {
        header -> MaterialTheme.typography.labelSmall
        bold -> MaterialTheme.typography.labelLarge
        else -> MaterialTheme.typography.labelMedium
    }
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (bold) Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White) else Modifier)
            .padding(vertical = 5.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = style, modifier = Modifier.weight(1.6f),
            color = if (header) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
        values.forEachIndexed { i, v ->
            val sign = colorBySign?.getOrNull(i)
            Text(
                v,
                style = style,
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                color = when {
                    header -> MaterialTheme.colorScheme.onSurfaceVariant
                    sign != null && sign > 0.5 -> Green.Over
                    sign != null && sign < -0.5 -> Green.Under
                    else -> MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
