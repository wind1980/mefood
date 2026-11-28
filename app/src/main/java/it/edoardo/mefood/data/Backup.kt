package it.edoardo.mefood.data

import android.content.Context
import android.net.Uri
import it.edoardo.mefood.ai.Photos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Backup completo in un file .zip (dati + foto) e esportazione CSV.
 * Il file si salva tramite il selettore di Android: lì compaiono anche Google Drive e OneDrive.
 */
object Backup {
    private const val FORMAT_VERSION = 1

    suspend fun exportZip(context: Context, dao: MealDao, target: Uri): Int = withContext(Dispatchers.IO) {
        val meals = dao.allMeals()
        val arr = JSONArray()
        meals.forEach { m ->
            val items = JSONArray()
            m.items.forEach { i ->
                items.put(
                    JSONObject()
                        .put("name", i.name).put("grams", i.grams)
                        .put("kcal100", i.kcal100).put("protein100", i.protein100)
                        .put("carbs100", i.carbs100).put("sugar100", i.sugar100)
                        .put("fat100", i.fat100).put("fiber100", i.fiber100),
                )
            }
            arr.put(
                JSONObject()
                    .put("timestamp", m.meal.timestamp)
                    .put("mealType", m.meal.mealType)
                    .put("title", m.meal.title)
                    .put("photo", m.meal.photoPath?.let { File(it).name } ?: JSONObject.NULL)
                    .put("note", m.meal.note)
                    .put("confidence", m.meal.confidence)
                    .put("aiComment", m.meal.aiComment)
                    .put("isFree", m.meal.isFree)
                    .put("items", items),
            )
        }
        val root = JSONObject()
            .put("app", "MeFood")
            .put("format", FORMAT_VERSION)
            .put("exportedAt", Instant.now().toString())
            .put("meals", arr)

        context.contentResolver.openOutputStream(target, "wt")?.use { os ->
            ZipOutputStream(os.buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("mefood.json"))
                zip.write(root.toString(2).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                meals.mapNotNull { it.meal.photoPath }.map { File(it) }.filter { it.exists() }.forEach { f ->
                    zip.putNextEntry(ZipEntry("photos/${f.name}"))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        } ?: throw IllegalStateException("Impossibile scrivere il file")
        meals.size
    }

    /** Ripristina un backup sostituendo tutti i dati attuali. Restituisce il numero di pasti. */
    suspend fun importZip(context: Context, dao: MealDao, source: Uri): Int = withContext(Dispatchers.IO) {
        val photosDir = Photos.photosDir(context)
        var json: String? = null
        context.contentResolver.openInputStream(source)?.use { input ->
            ZipInputStream(input.buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    when {
                        entry.name == "mefood.json" -> json = zip.readBytes().toString(Charsets.UTF_8)
                        entry.name.startsWith("photos/") && !entry.isDirectory -> {
                            val name = File(entry.name).name
                            File(photosDir, name).outputStream().use { zip.copyTo(it) }
                        }
                    }
                    entry = zip.nextEntry
                }
            }
        } ?: throw IllegalStateException("Impossibile leggere il file")
        val root = JSONObject(json ?: throw IllegalStateException("Il file non è un backup di MeFood"))
        val arr = root.getJSONArray("meals")
        dao.deleteAllMeals()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val photo = if (o.isNull("photo")) null else File(photosDir, o.getString("photo")).absolutePath
            val meal = Meal(
                timestamp = o.getLong("timestamp"),
                mealType = o.optString("mealType", MealType.SNACK.key),
                title = o.optString("title", "Pasto"),
                photoPath = photo,
                note = o.optString("note", ""),
                confidence = o.optString("confidence", ""),
                aiComment = o.optString("aiComment", ""),
                isFree = o.optBoolean("isFree", false),
            )
            val itemsArr = o.optJSONArray("items") ?: JSONArray()
            val items = (0 until itemsArr.length()).map { j ->
                val x = itemsArr.getJSONObject(j)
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
            dao.saveMeal(meal, items)
        }
        arr.length()
    }

    /** Una riga per alimento: comodo da aprire in Excel o Google Fogli. */
    suspend fun exportCsv(context: Context, dao: MealDao, target: Uri): Int = withContext(Dispatchers.IO) {
        val meals = dao.allMeals()
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd;HH:mm")
        val sb = StringBuilder()
        sb.append("data;ora;pasto;pasto_libero;piatto;alimento;grammi;kcal;proteine_g;carboidrati_g;zuccheri_g;grassi_g;fibre_g\n")
        meals.forEach { m ->
            val dt = Instant.ofEpochMilli(m.meal.timestamp).atZone(zone).format(fmt)
            m.items.forEach { i ->
                val t = i.totals()
                sb.append(dt).append(';')
                    .append(MealType.of(m.meal.mealType).label).append(';')
                    .append(if (m.meal.isFree) "si" else "no").append(';')
                    .append(m.meal.title.csv()).append(';')
                    .append(i.name.csv()).append(';')
                    .append(i.grams.n()).append(';')
                    .append(t.kcal.n()).append(';')
                    .append(t.protein.n()).append(';')
                    .append(t.carbs.n()).append(';')
                    .append(t.sugar.n()).append(';')
                    .append(t.fat.n()).append(';')
                    .append(t.fiber.n()).append('\n')
            }
        }
        context.contentResolver.openOutputStream(target, "wt")?.use {
            // BOM: Excel riconosce gli accenti.
            it.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
            it.write(sb.toString().toByteArray(Charsets.UTF_8))
        } ?: throw IllegalStateException("Impossibile scrivere il file")
        meals.size
    }

    private fun String.csv() = replace(";", ",").replace("\n", " ")
    private fun Double.n() = String.format(java.util.Locale.ITALY, "%.1f", this)
}
