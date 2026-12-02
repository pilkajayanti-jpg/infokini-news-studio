package id.infokini.news.feature.ai

import id.infokini.news.data.model.AiEditorialDraft
import id.infokini.news.data.model.AiTaskType
import id.infokini.news.data.model.GroundingSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class AiNewsRepository(private var baseUrl: String) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
    private val mediaType = "application/json; charset=utf-8".toMediaType()

    fun updateBaseUrl(value: String) { baseUrl = value.trim().trimEnd('/') }

    suspend fun runEditorialTask(taskType: AiTaskType, query: String, regionScope: String): Result<AiEditorialDraft> =
        withContext(Dispatchers.IO) {
            runCatching {
                val base = baseUrl.trim().trimEnd('/')
                require(base.startsWith("https://")) { "Isi URL backend AI HTTPS terlebih dahulu pada menu AI Redaktur." }
                val endpoint = when (taskType) {
                    AiTaskType.TOPIC_SEARCH -> "/api/news/discover"
                    AiTaskType.FACT_CHECK -> "/api/news/fact-check"
                    else -> "/api/news/draft"
                }
                val payload = JSONObject().apply {
                    put("taskType", taskType.name)
                    put("query", query)
                    put("regionScope", regionScope)
                }
                val request = Request.Builder().url(base + endpoint)
                    .post(payload.toString().toRequestBody(mediaType)).build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val message = runCatching { JSONObject(body).optString("error") }.getOrNull()
                        error(message?.takeIf { it.isNotBlank() } ?: "Server AI mengembalikan HTTP ${response.code}.")
                    }
                    val json = JSONObject(body)
                    val sourceArray = json.optJSONArray("sources")
                    val sources = buildList {
                        if (sourceArray != null) for (i in 0 until sourceArray.length()) {
                            val item = sourceArray.optJSONObject(i) ?: continue
                            val url = item.optString("url")
                            if (url.startsWith("https://") || url.startsWith("http://")) {
                                add(GroundingSource(item.optString("title").ifBlank { url }, url))
                            }
                        }
                    }
                    AiEditorialDraft(
                        taskType = taskType,
                        headline = json.optString("headline"),
                        bodyText = json.optString("bodyText"),
                        presenterCue = json.optString("presenterCue"),
                        factCheckVerdict = json.optString("factCheckVerdict"),
                        sources = sources,
                        disclaimer = json.optString("disclaimer", "Periksa semua fakta dan sumber sebelum publikasi."),
                        isApprovedByUser = false
                    )
                }
            }
        }
}
