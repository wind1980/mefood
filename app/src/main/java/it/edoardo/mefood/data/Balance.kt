package it.edoardo.mefood.data

import java.time.LocalDate
import java.time.temporal.WeekFields

/**
 * Calcolo di eccedenze e differenze rispetto agli obiettivi.
 *
 * Regola dei pasti liberi: i primi N pasti segnati come "liberi" in ogni settimana (lun-dom) sono concessi.
 * Le loro calorie restano visibili (lordo), ma nel saldo netto valgono esattamente l'obiettivo del loro
 * tipo di pasto, quindi non generano né eccedenza né differenza. Dal pasto libero N+1 in poi contano per intero.
 */
object Balance {
    /** Id dei pasti liberi concessi, settimana per settimana. */
    fun allowedFree(refs: List<FreeMealRef>, perWeek: Int): Set<Long> {
        if (perWeek <= 0) return emptySet()
        val wf = WeekFields.ISO
        return refs
            .groupBy {
                val d = it.timestamp.toLocalDate()
                d.get(wf.weekBasedYear()) * 100 + d.get(wf.weekOfWeekBasedYear())
            }
            .values
            .flatMap { week -> week.sortedBy { it.timestamp }.take(perWeek).map { it.id } }
            .toSet()
    }

    /** Totali che contano per il saldo: i pasti liberi concessi valgono quanto il loro obiettivo. */
    fun netTotals(m: MealWithItems, allowed: Set<Long>, s: Settings): Totals =
        if (m.meal.id in allowed) s.mealGoal(MealType.of(m.meal.mealType)) else m.items.totals()

    fun isAllowedFree(m: MealWithItems, allowed: Set<Long>) = m.meal.id in allowed
}

/** Situazione di un tipo di pasto in una giornata (tutti gli inserimenti di quel tipo sommati). */
data class MealSlot(
    val type: MealType,
    val meals: List<MealWithItems>,
    val gross: Totals,
    val net: Totals,
    val goal: Totals,
    val hasAllowedFree: Boolean,
) {
    val diffNet: Totals get() = net - goal
    val diffGross: Totals get() = gross - goal
}

/** Situazione di una giornata rispetto agli obiettivi. */
data class DayBalance(
    val date: LocalDate,
    val gross: Totals,
    val net: Totals,
    val goal: Totals,
    val meals: Int,
    val freeMeals: Int,
    val slots: List<MealSlot>,
) {
    val logged: Boolean get() = meals > 0
    val diffNet: Totals get() = net - goal
    val diffGross: Totals get() = gross - goal
}

fun buildDay(date: LocalDate, meals: List<MealWithItems>, allowed: Set<Long>, s: Settings): DayBalance {
    val slots = MealType.entries.map { type ->
        val ofType = meals.filter { MealType.of(it.meal.mealType) == type }
        MealSlot(
            type = type,
            meals = ofType,
            gross = ofType.fold(Totals()) { acc, m -> acc + m.items.totals() },
            net = ofType.fold(Totals()) { acc, m -> acc + Balance.netTotals(m, allowed, s) },
            goal = s.mealGoal(type),
            hasAllowedFree = ofType.any { it.meal.id in allowed },
        )
    }
    return DayBalance(
        date = date,
        gross = slots.fold(Totals()) { acc, sl -> acc + sl.gross },
        net = slots.fold(Totals()) { acc, sl -> acc + sl.net },
        goal = s.dailyGoal,
        meals = meals.size,
        freeMeals = meals.count { it.meal.isFree },
        slots = slots,
    )
}
