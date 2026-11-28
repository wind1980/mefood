package it.edoardo.mefood.data

import android.content.Context

data class Settings(
    val apiKey: String = "",
    val model: String = Prefs.DEFAULT_MODEL,
    val goalKcal: Int = 2000,
    val goalProtein: Int = 90,
    val goalCarbs: Int = 250,
    val goalFat: Int = 70,
    val goalFiber: Int = 30,
    // Ripartizione degli obiettivi giornalieri tra i pasti, in percentuale.
    // Predefiniti presi dal piano del nutrizionista di Edoardo (media lun-ven).
    val pctBreakfast: Int = 11,
    val pctLunch: Int = 41,
    val pctSnack: Int = 19,
    val pctDinner: Int = 29,
    /** Pasti liberi concessi a settimana: non pesano sul saldo. */
    val freeMealsPerWeek: Int = 2,
) {
    val dailyGoal: Totals
        get() = Totals(
            kcal = goalKcal.toDouble(),
            protein = goalProtein.toDouble(),
            carbs = goalCarbs.toDouble(),
            fat = goalFat.toDouble(),
            fiber = goalFiber.toDouble(),
        )

    fun pct(type: MealType): Int = when (type) {
        MealType.BREAKFAST -> pctBreakfast
        MealType.LUNCH -> pctLunch
        MealType.SNACK -> pctSnack
        MealType.DINNER -> pctDinner
    }

    val pctSum: Int get() = pctBreakfast + pctLunch + pctSnack + pctDinner

    /** Obiettivo di un tipo di pasto (somma di tutti gli inserimenti di quel tipo nella giornata). */
    fun mealGoal(type: MealType): Totals = dailyGoal * (pct(type) / 100.0)
}

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("mefood", Context.MODE_PRIVATE)

    fun load() = Settings(
        apiKey = sp.getString("apiKey", "") ?: "",
        model = sp.getString("model", DEFAULT_MODEL)?.ifBlank { DEFAULT_MODEL } ?: DEFAULT_MODEL,
        goalKcal = sp.getInt("goalKcal", 2000),
        goalProtein = sp.getInt("goalProtein", 90),
        goalCarbs = sp.getInt("goalCarbs", 250),
        goalFat = sp.getInt("goalFat", 70),
        goalFiber = sp.getInt("goalFiber", 30),
        pctBreakfast = sp.getInt("pctBreakfast", 11),
        pctLunch = sp.getInt("pctLunch", 41),
        pctSnack = sp.getInt("pctSnack", 19),
        pctDinner = sp.getInt("pctDinner", 29),
        freeMealsPerWeek = sp.getInt("freeMealsPerWeek", 2),
    )

    fun save(s: Settings) {
        sp.edit()
            .putString("apiKey", s.apiKey.trim())
            .putString("model", s.model.trim())
            .putInt("goalKcal", s.goalKcal)
            .putInt("goalProtein", s.goalProtein)
            .putInt("goalCarbs", s.goalCarbs)
            .putInt("goalFat", s.goalFat)
            .putInt("goalFiber", s.goalFiber)
            .putInt("pctBreakfast", s.pctBreakfast)
            .putInt("pctLunch", s.pctLunch)
            .putInt("pctSnack", s.pctSnack)
            .putInt("pctDinner", s.pctDinner)
            .putInt("freeMealsPerWeek", s.freeMealsPerWeek)
            .apply()
    }

    companion object {
        /** Alias di Google che punta sempre all'ultimo modello Flash: si può cambiare nelle impostazioni. */
        const val DEFAULT_MODEL = "gemini-flash-latest"
    }
}
