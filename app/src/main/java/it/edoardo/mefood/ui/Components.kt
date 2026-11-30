package it.edoardo.mefood.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.edoardo.mefood.data.fmt0
import it.edoardo.mefood.data.signed0
import it.edoardo.mefood.ui.theme.Green
import it.edoardo.mefood.ui.theme.NumberStyle

/** Anello animato delle calorie, pensato per stare sul fondo verde dell'intestazione. */
@Composable
fun CalorieRing(consumed: Double, goal: Int, modifier: Modifier = Modifier, size: Dp = 180.dp) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val target = if (goal > 0) (consumed / goal).toFloat() else 0f
    val progress by animateFloatAsState(
        targetValue = if (started) target.coerceIn(0f, 1.5f) else 0f,
        animationSpec = tween(1100, easing = FastOutSlowInEasing),
        label = "ring",
    )
    val shownKcal by animateFloatAsState(
        targetValue = if (started) consumed.toFloat() else 0f,
        animationSpec = tween(1100, easing = FastOutSlowInEasing),
        label = "kcal",
    )
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 16.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = Color.White.copy(alpha = 0.22f),
                startAngle = 135f, sweepAngle = 270f, useCenter = false,
                topLeft = Offset(inset, inset), size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = if (progress > 1f) Green.Lime else Color.White,
                startAngle = 135f, sweepAngle = 270f * progress.coerceAtMost(1f), useCenter = false,
                topLeft = Offset(inset, inset), size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(shownKcal.toDouble().fmt0(), style = NumberStyle, color = Color.White)
            Text("di $goal kcal", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
            val left = goal - consumed
            Text(
                if (left >= 0) "${left.fmt0()} rimaste" else "${(-left).fmt0()} oltre",
                style = MaterialTheme.typography.labelMedium,
                color = if (left >= 0) Green.Mint else Green.Lime,
            )
        }
    }
}

/**
 * Barra animata di un nutriente rispetto all'obiettivo.
 * Sotto l'obiettivo: parte piena verde. Oltre: verde fino all'obiettivo e arancio per l'eccedenza.
 */
@Composable
fun NutrientBar(
    label: String,
    value: Double,
    goal: Double,
    color: Color,
    unit: String = "g",
    modifier: Modifier = Modifier,
    /** Differenza da mostrare se diversa da valore − obiettivo (es. saldo al netto del pasto libero). */
    diff: Double = value - goal,
) {
    val over = goal > 0 && value > goal
    val scale = if (over) value else goal
    val okPart by animateFloatAsState(
        targetValue = if (scale > 0) (minOf(value, goal) / scale).toFloat().coerceIn(0f, 1f) else 0f,
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "bar",
    )
    val overPart by animateFloatAsState(
        targetValue = if (over) ((value - goal) / scale).toFloat().coerceIn(0f, 1f) else 0f,
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "over",
    )
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f))
            Text(
                "${value.fmt0()} / ${goal.fmt0()} $unit",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(6.dp))
            DiffBadge(diff, unit)
        }
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50))
                .background(color.copy(alpha = 0.15f)),
        ) {
            if (okPart > 0f) Box(Modifier.fillMaxWidth(okPart).height(10.dp).background(color))
            if (overPart > 0f) {
                Box(Modifier.width(2.dp).height(10.dp).background(Color.White))
                Box(Modifier.weight(1f).height(10.dp).background(Green.Over))
            }
        }
    }
}

/**
 * Eccedenza (+, arancio) o differenza (−, verde) rispetto all'obiettivo.
 * Entro il ±[tolerance] dell'unità viene mostrato come "in linea".
 */
@Composable
fun DiffBadge(diff: Double, unit: String, modifier: Modifier = Modifier, onDark: Boolean = false, tolerance: Double = 0.5) {
    val over = diff > tolerance
    val under = diff < -tolerance
    val fg = when {
        over -> if (onDark) Color.White else Green.Over
        under -> if (onDark) Color.White else Green.Under
        else -> if (onDark) Color.White else Green.Muted
    }
    val bg = when {
        over -> if (onDark) Green.Over else Green.OverBg
        under -> if (onDark) Color.White.copy(alpha = 0.18f) else Green.UnderBg
        else -> if (onDark) Color.White.copy(alpha = 0.12f) else Green.Mist
    }
    Text(
        if (!over && !under) "in linea" else "${diff.signed0()} $unit",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = fg,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** Pastiglia colorata con icona, per valori compatti. */
@Composable
fun StatPill(icon: ImageVector, text: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.SemiBold)
    }
}

/** Icona che pulsa durante l'analisi AI. */
@Composable
fun PulsingIcon(icon: ImageVector, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "pulse")
    val s by t.animateFloat(
        initialValue = 0.85f, targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scale",
    )
    Box(
        modifier
            .size(72.dp)
            .scale(s)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
    }
}

/**
 * Mantiene visibile un campo di testo quando si apre la tastiera:
 * appena il campo ha il focus e la tastiera è comparsa, scorre il contenuto fino al campo.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
fun Modifier.keepVisibleWhenFocused(): Modifier = composed {
    val requester = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val imeVisible = androidx.compose.foundation.layout.WindowInsets.isImeVisible
    LaunchedEffect(focused, imeVisible) {
        if (focused) {
            // Attende che la tastiera abbia finito di ridimensionare lo schermo
            kotlinx.coroutines.delay(if (imeVisible) 150 else 400)
            requester.bringIntoView()
        }
    }
    this
        .bringIntoViewRequester(requester)
        .onFocusChanged { focused = it.isFocused }
}
