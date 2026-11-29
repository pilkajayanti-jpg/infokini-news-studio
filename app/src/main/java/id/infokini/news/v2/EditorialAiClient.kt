package id.infokini.news.v2

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class EditorialAiDraft(
    val headline: String,
    val ticker: String,
    val script: String,
    val verificationNotes: String
)

internal fun isSecureEditorialBackendUrl(value: String): Boolean = try {
    val url = URL(value.trim())
    url.protocol.equals("https", ignoreCase = true) && !url.host.isNullOrBlank()
} catch (_: Exception) {
    false
}

/**
 * Calls the user's own InfoKini editorial backend. API credentials stay on that backend,
 * never in the Android APK. The backend only drafts from facts supplied by the editor.
 */
internal suspend fun requestEditorialAiDraft(
    endpointBase: String,
    topic: String,
    facts: String,
    sourceUrls: List<String>
): EditorialAiDraft = withContext(Dispatchers.IO) {
    require(isSecureEditorialBackendUrl(endpointBase)) {
        "Masukkan alamat backend HTTPS yang valid."
    }
    require(topic.isNotBlank()) { "Topik berita wajib diisi." }
    require(facts.isNotBlank()) { "Catatan fakta redaksi wajib diisi." }
    require(sourceUrls.size <= 2) { "Maksimal dua URL sumber dikirim ke backend." }
    require(sourceUrls.all { isTraceableNewsUrl(it) }) { "Periksa kembali URL sumber." }

    val endpoint = URL(endpointBase.trim().trimEnd('/') + "/api/news-script")
    val payload = JSONObject().apply {
        put("topic", topic.trim().take(300))
        put("facts", facts.trim().take(12000))
        put("sources", JSONArray(sourceUrls.distinct().take(2)))
    }
    val connection = (endpoint.openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 15000
        readTimeout = 60000
        doOutput = true
        setRequestProperty("Content-Type", "application/json; charset=utf-8")
        setRequestProperty("Accept", "application/json")
    }
    try {
        connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        val json = try { JSONObject(raw) } catch (_: Exception) {
            throw IllegalStateException("Backend mengirim respons yang tidak dapat dibaca (HTTP $code).")
        }
        if (code !in 200..299) {
            throw IllegalStateException(json.optString("error").ifBlank { "Backend gagal (HTTP $code)." })
        }
        val script = json.optString("script").trim()
        require(script.isNotBlank()) { "Backend tidak menghasilkan naskah." }
        EditorialAiDraft(
            headline = json.optString("headline").trim(),
            ticker = json.optString("ticker").trim(),
            script = script,
            verificationNotes = json.optString("verification_notes").trim()
        )
    } finally {
        connection.disconnect()
    }
}
