package it.edoardo.mefood.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.roundToInt

data class Totals(
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val sugar: Double = 0.0,
    val fat: Double = 0.0,
    val fiber: Double = 0.0,
) {
    operator fun plus(o: Totals) = Totals(
        kcal + o.kcal, protein + o.protein, carbs + o.carbs,
        sugar + o.sugar, fat + o.fat, fiber + o.fiber,
    )

    operator fun minus(o: Totals) = Totals(
        kcal - o.kcal, protein - o.protein, carbs - o.carbs,
        sugar - o.sugar, fat - o.fat, fiber - o.fiber,
    )

    operator fun times(f: Double) = Totals(kcal * f, protein * f, carbs * f, sugar * f, fat * f, fiber * f)

    operator fun div(n: Int): Totals = if (n <= 0) this else Totals(
        kcal / n, protein / n, carbs / n, sugar / n, fat / n, fiber / n,
    )
}

fun FoodItem.totals(): Totals {
    val f = grams / 100.0
    return Totals(kcal100 * f, protein100 * f, carbs100 * f, sugar100 * f, fat100 * f, fiber100 * f)
}

fun List<FoodItem>.totals(): Totals = fold(Totals()) { acc, i -> acc + i.totals() }

fun List<MealWithItems>.dayTotals(): Totals = fold(Totals()) { acc, m -> acc + m.items.totals() }

enum class MealType(val key: String, val label: String) {
    BREAKFAST("colazione", "Colazione"),
    LUNCH("pranzo", "Pranzo"),
    SNACK("spuntino", "Spuntino"),
    DINNER("cena", "Cena");

    companion object {
        fun of(key: String): MealType = entries.firstOrNull { it.key == key } ?: SNACK

        fun forTime(time: LocalTime): MealType = when {
            time.hour < 11 -> BREAKFAST
            time.hour < 15 -> LUNCH
            time.hour < 19 -> SNACK
            else -> DINNER
        }
    }
}

val zone: ZoneId get() = ZoneId.systemDefault()

fun LocalDate.startMillis(): Long = atStartOfDay(zone).toInstant().toEpochMilli()
fun LocalDate.endMillis(): Long = plusDays(1).startMillis()
fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()

fun Double.fmt0(): String = roundToInt().toString()
fun Double.fmt1(): String = if (this >= 10) roundToInt().toString() else String.format(java.util.Locale.ITALY, "%.1f", this)

/** Differenza con segno: "+120" / "−35" (zero come "0"). */
fun Double.signed0(): String {
    val r = kotlin.math.round(this).toInt()
    return when {
        r > 0 -> "+$r"
        r < 0 -> "−${-r}"
        else -> "0"
    }
}
