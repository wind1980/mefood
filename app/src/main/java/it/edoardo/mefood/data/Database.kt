package it.edoardo.mefood.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Un pasto registrato (una foto o una descrizione).
 * ATTENZIONE: se cambi le tabelle, aumenta `version` in [AppDatabase] e aggiungi una migrazione,
 * altrimenti lo storico di Edoardo va perso.
 */
@Entity(tableName = "meals")
data class Meal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val mealType: String,
    val title: String,
    val photoPath: String?,
    val note: String,
    val confidence: String,
    val aiComment: String,
    /** Pasto libero concesso dal piano: le calorie restano registrate ma non pesano sul saldo (vedi Balance.kt). */
    @ColumnInfo(defaultValue = "0") val isFree: Boolean = false,
)

/** Un alimento dentro un pasto. I valori nutrizionali sono per 100 g, i totali si ricavano dai grammi. */
@Entity(
    tableName = "food_items",
    foreignKeys = [
        ForeignKey(
            entity = Meal::class,
            parentColumns = ["id"],
            childColumns = ["mealId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("mealId")],
)
data class FoodItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mealId: Long = 0,
    val name: String,
    val grams: Double,
    val kcal100: Double,
    val protein100: Double,
    val carbs100: Double,
    val sugar100: Double,
    val fat100: Double,
    val fiber100: Double,
)

data class MealWithItems(
    @Embedded val meal: Meal,
    @Relation(parentColumn = "id", entityColumn = "mealId")
    val items: List<FoodItem>,
)

data class FreeMealRef(val id: Long, val timestamp: Long)

@Dao
abstract class MealDao {
    @Transaction
    @Query("SELECT * FROM meals WHERE timestamp >= :start AND timestamp < :end ORDER BY timestamp")
    abstract fun mealsBetween(start: Long, end: Long): Flow<List<MealWithItems>>

    @Transaction
    @Query("SELECT * FROM meals ORDER BY timestamp")
    abstract suspend fun allMeals(): List<MealWithItems>

    @Transaction
    @Query("SELECT * FROM meals WHERE id = :id")
    abstract suspend fun meal(id: Long): MealWithItems?

    @Insert
    abstract suspend fun insertMeal(meal: Meal): Long

    @Update
    abstract suspend fun updateMeal(meal: Meal)

    @Insert
    abstract suspend fun insertItems(items: List<FoodItem>)

    @Query("DELETE FROM food_items WHERE mealId = :mealId")
    abstract suspend fun deleteItemsOf(mealId: Long)

    @Query("DELETE FROM meals WHERE id = :id")
    abstract suspend fun deleteMeal(id: Long)

    @Query("DELETE FROM meals")
    abstract suspend fun deleteAllMeals()

    @Query("UPDATE meals SET isFree = :free WHERE id = :id")
    abstract suspend fun setFree(id: Long, free: Boolean)

    @Query("SELECT id, timestamp FROM meals WHERE isFree = 1 ORDER BY timestamp")
    abstract fun freeMeals(): Flow<List<FreeMealRef>>

    /** Salva un pasto nuovo o aggiorna uno esistente, sostituendo i suoi alimenti. */
    @Transaction
    open suspend fun saveMeal(meal: Meal, items: List<FoodItem>): Long {
        val id = if (meal.id == 0L) {
            insertMeal(meal)
        } else {
            updateMeal(meal)
            deleteItemsOf(meal.id)
            meal.id
        }
        insertItems(items.map { it.copy(id = 0, mealId = id) })
        return id
    }
}

@Database(entities = [Meal::class, FoodItem::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun mealDao(): MealDao

    companion object {
        /** 1 → 2 (0.2.0): aggiunto il flag "pasto libero". */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE meals ADD COLUMN isFree INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "mefood.db")
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
