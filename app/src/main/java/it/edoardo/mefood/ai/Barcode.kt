package it.edoardo.mefood.ai

import android.content.Context
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import it.edoardo.mefood.data.FoodItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Lettura del codice a barre con lo scanner di Google Play Services:
 * nessun permesso fotocamera nell'app, la scansione la gestisce Google.
 * Restituisce null se l'utente annulla.
 */
suspend fun scanBarcode(context: Context): String? = suspendCancellableCoroutine { cont ->
    val options = GmsBarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
        .build()
    GmsBarcodeScanning.getClient(context, options).startScan()
        .addOnSuccessListener { if (cont.isActive) cont.resume(it.rawValue) }
        .addOnCanceledListener { if (cont.isActive) cont.resume(null) }
        .addOnFailureListener { if (cont.isActive) cont.resumeWithException(AiException("Scanner non disponibile: ${it.message}")) }
}

/** Prodotto trovato su Open Food Facts (valori per 100 g). */
data class OffProduct(val code: String, val name: String, val item: FoodItem, val servingGrams: Double?)

/** Banca dati aperta dei prodotti confezionati: https://world.openfoodfacts.org */
object OpenFoodFacts {
    suspend fun lookup(code: String): OffProduct? = withContext(Dispatchers.IO) {
        val url = URL(
            "https://world.openfoodfacts.org/api/v2/product/$code.json" +
                "?fields=product_name,product_name_it,brands,nutriments,serving_quantity",
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("User-Agent", "MeFood/0.3 (app personale Android)")
        }
        try {
            val code200 = conn.responseCode
            if (code200 == 404) return@withContext null
            if (code200 !in 200..299) throw AiException("Open Food Facts non risponde (errore $code200)")
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            if (json.optInt("status", 0) != 1) return@withContext null
            val p = json.getJSONObject("product")
            val n = p.optJSONObject("nutriments") ?: JSONObject()
            fun v(key: String) = n.optDouble(key, 0.0).let { if (it.isNaN()) 0.0 else it }
            val kcal = v("energy-kcal_100g").takeIf { it > 0 } ?: (v("energy_100g") / 4.184)
            val name = listOf(p.optString("product_name_it"), p.optString("product_name"))
                .firstOrNull { it.isNotBlank() } ?: "Prodotto $code"
            val brand = p.optString("brands").split(',').firstOrNull()?.trim().orEmpty()
            val fullName = if (brand.isNotBlank() && !name.contains(brand, ignoreCase = true)) "$name $brand" else name
            OffProduct(
                code = code,
                name = fullName,
                item = FoodItem(
                    name = fullName, grams = 100.0,
                    kcal100 = kcal, protein100 = v("proteins_100g"), carbs100 = v("carbohydrates_100g"),
                    sugar100 = v("sugars_100g"), fat100 = v("fat_100g"), fiber100 = v("fiber_100g"),
                ),
                servingGrams = p.optDouble("serving_quantity", 0.0).takeIf { !it.isNaN() && it > 0 },
            )
        } catch (e: AiException) {
            throw e
        } catch (e: Exception) {
            throw AiException("Connessione a Open Food Facts non riuscita: ${e.message}")
        } finally {
            conn.disconnect()
        }
    }
}
