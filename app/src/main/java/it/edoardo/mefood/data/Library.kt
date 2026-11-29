package it.edoardo.mefood.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

/**
 * Archivio personale degli alimenti: si riempie da solo con ogni pasto salvato.
 * I valori sono per 100 g. Un alimento "verificato" (inserito a mano, da etichetta o da codice a barre,
 * oppure corretto nella schermata Archivio) non viene mai sovrascritto dalle stime dell'AI.
 * Modificare l'archivio NON cambia i pasti già registrati.
 */
@Entity(
    tableName = "library_foods",
    indices = [Index(value = ["normName"], unique = true), Index("barcode")],
)
data class LibraryFood(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val normName: String,
    val kcal100: Double,
    val protein100: Double,
    val carbs100: Double,
    val sugar100: Double,
    val fat100: Double,
    val fiber100: Double,
    /** Grammi dell'ultima volta: proposti quando lo aggiungi di nuovo. */
    val usualGrams: Double,
    val verified: Boolean,
    /** ai, manuale, codice, archivio */
    val source: String,
    val barcode: String?,
    val useCount: Int,
    val lastUsed: Long,
    val countBreakfast: Int = 0,
    val countLunch: Int = 0,
    val countSnack: Int = 0,
    val countDinner: Int = 0,
) {
    fun countFor(t: MealType) = when (t) {
        MealType.BREAKFAST -> countBreakfast
        MealType.LUNCH -> countLunch
        MealType.SNACK -> countSnack
        MealType.DINNER -> countDinner
    }

    fun withUse(t: MealType, grams: Double, now: Long) = copy(
        usualGrams = grams,
        useCount = useCount + 1,
        lastUsed = now,
        countBreakfast = countBreakfast + if (t == MealType.BREAKFAST) 1 else 0,
        countLunch = countLunch + if (t == MealType.LUNCH) 1 else 0,
        countSnack = countSnack + if (t == MealType.SNACK) 1 else 0,
        countDinner = countDinner + if (t == MealType.DINNER) 1 else 0,
    )

    fun toItem(grams: Double = usualGrams, tempId: Long = 0) = FoodItem(
        id = tempId, name = name, grams = grams,
        kcal100 = kcal100, protein100 = protein100, carbs100 = carbs100,
        sugar100 = sugar100, fat100 = fat100, fiber100 = fiber100,
    )

    fun sameValuesAs(i: FoodItem) =
        kotlin.math.abs(kcal100 - i.kcal100) < 0.5 && kotlin.math.abs(protein100 - i.protein100) < 0.1 &&
            kotlin.math.abs(carbs100 - i.carbs100) < 0.1 && kotlin.math.abs(fat100 - i.fat100) < 0.1 &&
            kotlin.math.abs(fiber100 - i.fiber100) < 0.1
}

/** Pasto preferito: una combinazione di alimenti da reinserire con un tocco. */
@Entity(tableName = "library_meals")
data class LibraryMeal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val mealType: String,
    /** Alimenti in JSON (nome, grammi, valori per 100 g). */
    val itemsJson: String,
    val useCount: Int,
    val lastUsed: Long,
) {
    fun items(): List<FoodItem> = itemsFromJson(itemsJson)
}

fun itemsToJson(items: List<FoodItem>): String {
    val arr = JSONArray()
    items.forEach { i ->
        arr.put(
            JSONObject()
                .put("name", i.name).put("grams", i.grams)
                .put("kcal100", i.kcal100).put("protein100", i.protein100)
                .put("carbs100", i.carbs100).put("sugar100", i.sugar100)
                .put("fat100", i.fat100).put("fiber100", i.fiber100),
        )
    }
    return arr.toString()
}

fun itemsFromJson(json: String): List<FoodItem> {
    val arr = runCatching { JSONArray(json) }.getOrDefault(JSONArray())
    return (0 until arr.length()).map { j ->
        val x = arr.getJSONObject(j)
        FoodItem(
            name = x.optString("name"),
            grams = x.optDouble("grams", 0.0),
            kcal100 = x.optDouble("kcal100", 0.0),
            protein100 = x.optDouble("protein100", 0.0),
            carbs100 = x.optDouble("carbs100", 0.0),
            sugar100 = x.optDouble("sugar100", 0.0),
            fat100 = x.optDouble("fat100", 0.0),
            fiber100 = x.optDouble("fiber100", 0.0),
        )
    }
}

@Dao
abstract class LibraryDao {
    @Query("SELECT * FROM library_foods ORDER BY useCount DESC, lastUsed DESC")
    abstract fun foods(): Flow<List<LibraryFood>>

    @Query("SELECT * FROM library_foods")
    abstract suspend fun allFoods(): List<LibraryFood>

    @Query("SELECT * FROM library_foods WHERE normName = :norm LIMIT 1")
    abstract suspend fun byNorm(norm: String): LibraryFood?

    @Query("SELECT * FROM library_foods WHERE id = :id")
    abstract suspend fun byId(id: Long): LibraryFood?

    @Query("SELECT * FROM library_foods WHERE barcode = :code LIMIT 1")
    abstract suspend fun byBarcode(code: String): LibraryFood?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertFood(f: LibraryFood): Long

    @Update
    abstract suspend fun updateFood(f: LibraryFood)

    @Query("DELETE FROM library_foods WHERE id = :id")
    abstract suspend fun deleteFood(id: Long)

    @Query("DELETE FROM library_foods")
    abstract suspend fun deleteAllFoods()

    @Query("SELECT * FROM library_meals ORDER BY useCount DESC, lastUsed DESC")
    abstract fun meals(): Flow<List<LibraryMeal>>

    @Query("SELECT * FROM library_meals")
    abstract suspend fun allMeals(): List<LibraryMeal>

    @Insert
    abstract suspend fun insertMeal(m: LibraryMeal): Long

    @Update
    abstract suspend fun updateMeal(m: LibraryMeal)

    @Query("DELETE FROM library_meals WHERE id = :id")
    abstract suspend fun deleteMeal(id: Long)

    @Query("DELETE FROM library_meals")
    abstract suspend fun deleteAllMeals()
}

/** Riconoscimento degli alimenti già in archivio, anche con nomi scritti in modo leggermente diverso. */
object FoodMatch {
    private val stop = setOf("di", "al", "alla", "allo", "ai", "agli", "alle", "con", "e", "il", "la", "lo", "i", "gli", "le", "in", "da", "del", "della")

    fun norm(s: String): String {
        val noAccents = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
        return noAccents.replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()
    }

    private fun tokens(s: String) = norm(s).split(' ').filter { it.length > 1 && it !in stop }.toSet()

    /** Somiglianza 0..1 tra due nomi. */
    fun score(a: String, b: String): Double {
        val na = norm(a)
        val nb = norm(b)
        if (na.isEmpty() || nb.isEmpty()) return 0.0
        if (na == nb) return 1.0
        val ta = tokens(a)
        val tb = tokens(b)
        if (ta.isEmpty() || tb.isEmpty()) return 0.0
        val inter = ta.intersect(tb).size.toDouble()
        val jaccard = inter / ta.union(tb).size
        // "pasta" contenuto in "pasta di semola": buona somiglianza se la parola corta è tutta compresa
        val containment = inter / minOf(ta.size, tb.size)
        return maxOf(jaccard, containment * 0.85)
    }

    fun best(name: String, foods: List<LibraryFood>, threshold: Double = 0.75): LibraryFood? =
        foods.map { it to score(name, it.name) }
            .filter { it.second >= threshold }
            .maxWithOrNull(compareBy<Pair<LibraryFood, Double>> { it.second }.thenBy { if (it.first.verified) 1 else 0 }.thenBy { it.first.useCount })
            ?.first

    /** Ricerca libera nell'archivio. */
    fun search(query: String, foods: List<LibraryFood>): List<LibraryFood> {
        val q = norm(query)
        if (q.isEmpty()) return foods
        val qt = q.split(' ').filter { it.isNotEmpty() }
        return foods.filter { f -> qt.all { f.normName.contains(it) } || score(query, f.name) >= 0.5 }
    }
}
