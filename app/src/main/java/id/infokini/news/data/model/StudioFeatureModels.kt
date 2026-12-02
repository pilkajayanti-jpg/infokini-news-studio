package id.infokini.news.data.model

import android.net.Uri
import java.util.UUID

// Photo editor models
enum class PhotoFilter(val label: String) {
    ORIGINAL("Normal"),
    NEWSROOM_CRISP("Berita Tajam"),
    HIGH_CONTRAST_BW("Monokrom Pers"),
    WARM_BROADCAST("Hangat Studio"),
    COOL_STUDIO("Biru Siaran"),
    VIVID_SPORT("Olahraga Cerah")
}

enum class PhotoExportFormat(val label: String, val extension: String, val mimeType: String) {
    JPG("JPG", "jpg", "image/jpeg"),
    PNG("PNG", "png", "image/png")
}

// Video editor models
enum class VideoTransition(val label: String) {
    NONE("Tanpa Transisi"),
    CROSSFADE("Crossfade Halus"),
    SLIDE_LEFT("Geser Siaran"),
    NEWS_FLASH("Kilas Berita")
}

enum class VideoResolution(val label: String, val baseShortSide: Int) {
    HD_720P("720p HD", 720),
    FHD_1080P("1080p Full HD", 1080)
}

enum class VideoAspectRatio(val label: String, val ratioW: Int, val ratioH: Int) {
    LANDSCAPE_16_9("16:9 TV", 16, 9),
    PORTRAIT_9_16("9:16 Vertikal", 9, 16),
    SQUARE_1_1("1:1 Persegi", 1, 1);

    fun resolveDimensions(shortSide: Int): Pair<Int, Int> = when (this) {
        LANDSCAPE_16_9 -> if (shortSide >= 1080) 1920 to 1080 else 1280 to 720
        PORTRAIT_9_16 -> if (shortSide >= 1080) 1080 to 1920 else 720 to 1280
        SQUARE_1_1 -> shortSide to shortSide
    }
}

enum class VideoFilterPreset(val label: String) {
    NORMAL("Normal"),
    NEWSROOM_CRISP("Berita Tajam"),
    MONOCHROME_PRESS("Monokrom Pers"),
    WARM_BROADCAST("Hangat Studio"),
    COOL_STUDIO("Biru Siaran"),
    VIVID_SPORT("Olahraga Cerah")
}

enum class InfoKiniTvNewsTemplate(
    val label: String,
    val badgeText: String,
    val accentHex: Long,
    val showLiveDot: Boolean
) {
    TANPA_TEMPLATE("Tanpa Template", "", 0xFF06B6D4, false),
    TV_BERITA_UTAMA("TV Berita Utama", "BERITA UTAMA", 0xFF06B6D4, false),
    TV_BREAKING_NEWS("TV Breaking News", "BREAKING NEWS", 0xFFDC2626, true),
    TV_LAPORAN_LANGSUNG("TV Laporan Langsung", "LIVE REPORT", 0xFF0891B2, true),
    TV_BERITA_DAERAH("TV Berita Daerah", "BERITA DAERAH", 0xFF0284C7, false),
    TV_WAWANCARA("TV Wawancara", "WAWANCARA EKSKLUSIF", 0xFF334155, false),
    TV_INFOKINI_SPORT("TV InfoKini Sport", "INFOKINI SPORT", 0xFF16A34A, true)
}

enum class VideoEditorTool(val label: String) {
    EDIT("Edit Klip"),
    TEMPLATE_TV("Template TV"),
    AUDIO("Audio"),
    TEKS_LOGO("Teks & Logo"),
    FILTER_RASIO("Filter & Rasio"),
    EKSPOR("Ekspor MP4")
}

data class VideoClipItem(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val displayName: String,
    val durationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = durationMs,
    val speed: Float = 1.0f,
    val isMuted: Boolean = false,
    val transition: VideoTransition = VideoTransition.NONE
) {
    val effectiveDurationMs: Long
        get() = (((trimEndMs - trimStartMs).coerceAtLeast(300L)) /
            speed.coerceIn(0.25f, 4.0f)).toLong()
}

// TV news templates
enum class TvTemplate(
    val label: String,
    val badgeText: String,
    val accentHex: Long
) {
    BERITA_UTAMA("Berita Utama", "BERITA UTAMA", 0xFF06B6D4),
    BREAKING_NEWS("Breaking News", "BREAKING NEWS", 0xFFDC2626),
    BERITA_DAERAH("Berita Daerah", "BERITA DAERAH", 0xFF0284C7),
    LAPORAN_LANGSUNG("Laporan Langsung", "LIVE REPORT", 0xFF0891B2),
    WAWANCARA("Wawancara", "WAWANCARA EKSKLUSIF", 0xFF334155),
    BERITA_OLAHRAGA("Berita Olahraga", "INFOKINI SPORT", 0xFF16A34A)
}

// Sports graphics models
enum class MatchPeriod(val label: String) {
    PRE_MATCH("Pra Pertandingan"),
    FIRST_HALF("Babak 1"),
    HALF_TIME("Istirahat (HT)"),
    SECOND_HALF("Babak 2"),
    EXTRA_TIME("Perpanjangan Waktu"),
    PENALTIES("Adu Penalti"),
    FULL_TIME("Selesai (FT)")
}

data class SubstitutionEvent(
    val id: String = UUID.randomUUID().toString(),
    val teamName: String,
    val playerOut: String,
    val playerIn: String,
    val minute: Int
)

data class CardEvent(
    val id: String = UUID.randomUUID().toString(),
    val teamName: String,
    val playerName: String,
    val minute: Int,
    val isRed: Boolean
)

data class SportsOverlayState(
    val competitionName: String = "Liga Nusantara InfoKini",
    val competitionLogoUri: Uri? = null,
    val homeTeamName: String = "TIM A",
    val awayTeamName: String = "TIM B",
    val homeLogoUri: Uri? = null,
    val awayLogoUri: Uri? = null,
    val homeScore: Int = 0,
    val awayScore: Int = 0,
    val matchSeconds: Int = 0,
    val period: MatchPeriod = MatchPeriod.FIRST_HALF,
    val homeYellowCards: Int = 0,
    val awayYellowCards: Int = 0,
    val homeRedCards: Int = 0,
    val awayRedCards: Int = 0,
    val substitutions: List<SubstitutionEvent> = emptyList(),
    val cardEvents: List<CardEvent> = emptyList(),
    val showSportsOverlay: Boolean = true
)

// Streaming configuration models; these hold settings, not a streaming engine.
enum class StreamPlatform(
    val label: String,
    val defaultIngestUrl: String,
    val apiIntegrationNote: String
) {
    CUSTOM_RTMP(
        "RTMP Kustom",
        "rtmp://",
        "Mendukung server RTMP/RTMPS standar (Nginx-RTMP, SRS, Wowza)."
    ),
    YOUTUBE_LIVE(
        "YouTube Live",
        "rtmp://a.rtmp.youtube.com/live2/",
        "Persiapan RTMP YouTube Live. Gunakan Stream Key dari YouTube Studio atau OAuth YouTube Data API v3."
    ),
    FACEBOOK_LIVE(
        "Facebook Live",
        "rtmps://live-api-s.facebook.com:443/rtmp/",
        "Persiapan RTMPS Facebook Live. Masukkan Stream Key dari Facebook Live Producer / Meta Graph API resmi."
    ),
    TIKTOK_LIVE(
        "TikTok Live (Resmi)",
        "",
        "Hanya tersedia jika akun memiliki akses Server URL & Stream Key resmi dari TikTok Live Studio / Partner API."
    )
}

enum class ConnectionStatus(val label: String) {
    DISCONNECTED("Terputus"),
    CONNECTING("Menghubungkan..."),
    LIVE("SEDANG SIARAN (LIVE)"),
    ERROR("Gagal Terhubung")
}
