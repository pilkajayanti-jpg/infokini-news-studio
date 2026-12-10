package id.infokini.news.data.model

enum class AiTaskType(val label: String) {
    HEADLINE("Judul"),
    ARTICLE("Naskah Berita"),
    PRESENTER_SCRIPT("Naskah Presenter"),
    TOPIC_SEARCH("Cari Topik"),
    FACT_CHECK("Cek Fakta")
}

data class GroundingSource(val title: String, val url: String)

data class AiEditorialDraft(
    val taskType: AiTaskType,
    val headline: String = "",
    val bodyText: String = "",
    val presenterCue: String = "",
    val factCheckVerdict: String = "",
    val sources: List<GroundingSource> = emptyList(),
    val disclaimer: String = "",
    val isApprovedByUser: Boolean = false
)

enum class TtsStyle(val label: String, val rate: Float, val pitch: Float) {
    FORMAL("Formal", 0.90f, 0.96f),
    CASUAL("Santai", 1.02f, 1.04f)
}
