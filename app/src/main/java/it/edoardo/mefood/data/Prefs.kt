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
)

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
            .apply()
    }

    companion object {
        /** Alias di Google che punta sempre all'ultimo modello Flash: si può cambiare nelle impostazioni. */
        const val DEFAULT_MODEL = "gemini-flash-latest"
    }
}
