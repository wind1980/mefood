package it.edoardo.mefood.ai

import android.util.Base64
import it.edoardo.mefood.data.FoodItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Analysis(
    val title: String,
    val items: List<FoodItem>,
    val confidence: String,
    val comment: String,
)

class AiException(message: String) : Exception(message)

/** Valori estratti da un piano alimentare: vanno sempre fatti confermare a Edoardo prima di salvarli. */
data class PlanValues(
    val kcal: Int,
    val protein: Int,
    val carbs: Int,
    val fat: Int,
    val fiber: Int,
    val pctBreakfast: Int,
    val pctLunch: Int,
    val pctSnack: Int,
    val pctDinner: Int,
    val freeMealsPerWeek: Int,
    val notes: String,
)

/**
 * Client minimo per le API Gemini (REST, nessuna libreria esterna).
 * La parte AI è isolata qui: per usare un altro fornitore basta aggiungere un client con la stessa funzione `analyze`.
 */
object Gemini {
    private const val BASE = "https://generativelanguage.googleapis.com/v1beta"

    private val PROMPT = """
        Sei un nutrizionista esperto di cucina italiana. Analizza il pasto (foto e/o descrizione dell'utente).
        Individua ogni alimento visibile o descritto e stima i grammi effettivamente presenti nella porzione.
        Considera anche condimenti probabili (olio, burro, sughi, zucchero) come alimenti separati quando sono plausibili.
        Per ogni alimento fornisci i valori nutrizionali PER 100 GRAMMI, usando valori tipici di riferimento
        (tabelle CREA per i cibi italiani, USDA per gli altri). Le fibre devono essere la fibra alimentare totale.
        Se la descrizione dell'utente contraddice la foto, dai priorità alla descrizione.
        Rispondi SOLO con un oggetto JSON con questa struttura, senza testo aggiuntivo:
        {
          "piatto": "nome breve del pasto in italiano",
          "alimenti": [
            {"nome": "...", "grammi": 0, "kcal_100g": 0, "proteine_100g": 0, "carboidrati_100g": 0,
             "zuccheri_100g": 0, "grassi_100g": 0, "fibre_100g": 0}
          ],
          "affidabilita": "alta" | "media" | "bassa",
          "commento": "una frase breve su cosa è incerto nella stima"
        }
        Se nella foto non c'è cibo, restituisci "alimenti": [] e spiegalo nel commento.
    """.trimIndent()

    suspend fun analyze(apiKey: String, model: String, jpeg: ByteArray?, note: String): Analysis =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank()) throw AiException("Manca la chiave API: inseriscila nelle Impostazioni.")
            val parts = JSONArray()
            parts.put(JSONObject().put("text", PROMPT))
            if (note.isNotBlank()) parts.put(JSONObject().put("text", "Descrizione dell'utente: $note"))
            if (jpeg != null) {
                parts.put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", "image/jpeg")
                            .put("data", Base64.encodeToString(jpeg, Base64.NO_WRAP)),
                    ),
                )
            }
            val body = JSONObject()
                .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("temperature", 0.2)
                        .put("responseMimeType", "application/json"),
                )

            val response = request("POST", "$BASE/models/${model.trim()}:generateContent", apiKey, body.toString())
            val text = extractText(JSONObject(response))
            parse(text)
        }

    private val PLAN_PROMPT = """
        Sei un nutrizionista. Il documento è un piano alimentare settimanale.
        Calcola la MEDIA GIORNALIERA dei giorni con il piano completo, usando per ogni pasto la scelta principale
        (la prima indicata, non le alternative "o ..."), con le quantità indicate e valori nutrizionali tipici
        (tabelle CREA per i cibi italiani, etichette tipiche per i prodotti di marca). Verdure "non pesate" = 100 g.
        Escludi dalla media i pasti liberi e i giorni in cui ci sono pasti liberi.
        Ripartisci poi le calorie medie fra 4 categorie: colazione, pranzo, spuntini (metà mattina, merenda,
        dopo cena e ogni altro spuntino), cena. Le 4 percentuali devono sommare 100.
        Conta quanti pasti liberi sono previsti a settimana.
        Rispondi SOLO con JSON:
        {"kcal": 0, "proteine_g": 0, "carboidrati_g": 0, "grassi_g": 0, "fibre_g": 0,
         "pct_colazione": 0, "pct_pranzo": 0, "pct_spuntini": 0, "pct_cena": 0,
         "pasti_liberi_settimana": 0,
         "note": "2-3 frasi: quali giorni hai usato, ipotesi fatte, cosa è incerto"}
        Se il documento non è un piano alimentare, restituisci tutti zeri e spiegalo nelle note.
    """.trimIndent()

    /** Legge un piano alimentare (PDF o foto) e ne ricava obiettivi giornalieri e ripartizione per pasto. */
    suspend fun analyzePlan(apiKey: String, model: String, bytes: ByteArray, mime: String): PlanValues =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank()) throw AiException("Manca la chiave API: inseriscila qui sopra e salva.")
            val parts = JSONArray()
                .put(JSONObject().put("text", PLAN_PROMPT))
                .put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject().put("mime_type", mime).put("data", Base64.encodeToString(bytes, Base64.NO_WRAP)),
                    ),
                )
            val body = JSONObject()
                .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
                .put("generationConfig", JSONObject().put("temperature", 0.1).put("responseMimeType", "application/json"))
            val text = extractText(JSONObject(request("POST", "$BASE/models/${model.trim()}:generateContent", apiKey, body.toString())))
            val start = text.indexOf('{')
            val end = text.lastIndexOf('}')
            if (start < 0 || end <= start) throw AiException("Risposta dell'AI non leggibile.")
            val o = try {
                JSONObject(text.substring(start, end + 1))
            } catch (e: Exception) {
                throw AiException("Risposta dell'AI non leggibile.")
            }
            fun i(k: String) = kotlin.math.round(o.num(k)).toInt()
            PlanValues(
                kcal = i("kcal"), protein = i("proteine_g"), carbs = i("carboidrati_g"),
                fat = i("grassi_g"), fiber = i("fibre_g"),
                pctBreakfast = i("pct_colazione"), pctLunch = i("pct_pranzo"),
                pctSnack = i("pct_spuntini"), pctDinner = i("pct_cena"),
                freeMealsPerWeek = i("pasti_liberi_settimana"),
                notes = o.optString("note", ""),
            )
        }

    /** Elenca i modelli disponibili per la chiave, per sceglierne uno nelle impostazioni. */
    suspend fun listModels(apiKey: String): List<String> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) throw AiException("Inserisci prima la chiave API.")
        val json = JSONObject(request("GET", "$BASE/models?pageSize=200", apiKey, null))
        val arr = json.optJSONArray("models") ?: JSONArray()
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val m = arr.getJSONObject(i)
            val methods = m.optJSONArray("supportedGenerationMethods")?.toString() ?: ""
            val name = m.optString("name").removePrefix("models/")
            val excluded = listOf("tts", "image", "live", "embedding", "robotics", "omni", "audio", "transcribe", "translate", "computer")
            val usable = methods.contains("generateContent") &&
                name.startsWith("gemini") &&
                excluded.none { name.contains(it) }
            if (usable) out += name
        }
        // Prima gli alias "latest", poi i modelli Flash per versione (più recente in alto), Pro e Lite in fondo.
        out.distinct().sortedWith(
            compareBy<String>(
                { if (it.contains("latest")) 0 else 1 },
                { if (it.contains("preview") || it.contains("exp")) 1 else 0 },
                {
                    when {
                        it.contains("flash") && !it.contains("lite") -> 0
                        it.contains("lite") -> 2
                        else -> 1
                    }
                },
            ).thenByDescending { versionOf(it) },
        )
    }

    private fun versionOf(name: String): Double =
        Regex("""gemini-(\d+(?:\.\d+)?)""").find(name)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0

    private fun request(method: String, url: String, apiKey: String, body: String?): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 20_000
            readTimeout = 180_000
            setRequestProperty("x-goog-api-key", apiKey.trim())
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            if (body != null) doOutput = true
        }
        try {
            if (body != null) conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(text).getJSONObject("error").getString("message") }
                    .getOrDefault(text.take(300))
                throw AiException(
                    when (code) {
                        400, 403 -> "Chiave API non valida o non autorizzata ($code): $msg"
                        404 -> "Modello \"${url.substringAfter("/models/").substringBefore(":")}\" non trovato: sceglilo nelle Impostazioni."
                        429 -> "Limite di richieste raggiunto, riprova tra poco."
                        else -> "Errore $code: $msg"
                    },
                )
            }
            return text
        } catch (e: AiException) {
            throw e
        } catch (e: Exception) {
            throw AiException("Connessione non riuscita: ${e.message ?: e.javaClass.simpleName}")
        } finally {
            conn.disconnect()
        }
    }

    private fun extractText(json: JSONObject): String {
        val candidates = json.optJSONArray("candidates")
        if (candidates == null || candidates.length() == 0) {
            val reason = json.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
            throw AiException("Nessuna risposta dall'AI${if (reason.isNotBlank()) " ($reason)" else ""}.")
        }
        val parts = candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts")
            ?: throw AiException("Risposta vuota dall'AI.")
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val p = parts.getJSONObject(i)
            if (p.optBoolean("thought", false)) continue
            sb.append(p.optString("text"))
        }
        return sb.toString()
    }

    private fun parse(raw: String): Analysis {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) throw AiException("Risposta dell'AI non leggibile.")
        val o = try {
            JSONObject(raw.substring(start, end + 1))
        } catch (e: Exception) {
            throw AiException("Risposta dell'AI non leggibile.")
        }
        val arr = o.optJSONArray("alimenti") ?: JSONArray()
        val items = (0 until arr.length()).map { i ->
            val a = arr.getJSONObject(i)
            FoodItem(
                id = -(i + 1).toLong(),
                name = a.optString("nome", "Alimento").ifBlank { "Alimento" },
                grams = a.num("grammi"),
                kcal100 = a.num("kcal_100g"),
                protein100 = a.num("proteine_100g"),
                carbs100 = a.num("carboidrati_100g"),
                sugar100 = a.num("zuccheri_100g"),
                fat100 = a.num("grassi_100g"),
                fiber100 = a.num("fibre_100g"),
            )
        }
        return Analysis(
            title = o.optString("piatto", "Pasto").ifBlank { "Pasto" },
            items = items,
            confidence = o.optString("affidabilita", "media"),
            comment = o.optString("commento", ""),
        )
    }

    private fun JSONObject.num(key: String): Double {
        val v = opt(key)
        return when (v) {
            is Number -> v.toDouble()
            is String -> v.replace(",", ".").filter { it.isDigit() || it == '.' }.toDoubleOrNull() ?: 0.0
            else -> 0.0
        }.coerceAtLeast(0.0)
    }
}
