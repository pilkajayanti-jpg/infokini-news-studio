package id.infokini.news.feature.tvstudio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.infokini.news.R
import id.infokini.news.data.media.MediaExportManager
import id.infokini.news.data.model.PhotoExportFormat
import id.infokini.news.data.model.SharedStudioBus
import id.infokini.news.data.model.TvTemplate
import id.infokini.news.feature.photo.BitmapProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TvStudioUiState(
    val selectedTemplate: TvTemplate = TvTemplate.BERITA_UTAMA,
    val headline: String = "SIARAN BERITA TERKINI INFOKINI",
    val lowerThirdTitle: String = "Reporter Lapangan",
    val lowerThirdSubtitle: String = "InfoKini News Studio",
    val runningText: String = "", // Kosong secara default sesuai ketentuan
    val showClockAndDate: Boolean = true,
    val useLiveCamera: Boolean = true,
    val backgroundPhotoUri: Uri? = null,
    val statusMessage: String? = null
)

class TvStudioViewModel(
    private val exportManager: MediaExportManager,
    private val sharedBus: SharedStudioBus
) : ViewModel() {

    private val _uiState = MutableStateFlow(TvStudioUiState())
    val uiState: StateFlow<TvStudioUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sharedBus.pendingBroadcastHeadline.collect { headline ->
                if (headline.isNotBlank()) {
                    _uiState.update { it.copy(headline = headline) }
                }
            }
        }
        viewModelScope.launch {
            sharedBus.pendingBroadcastLowerThird.collect { lowerThird ->
                if (lowerThird.isNotBlank()) {
                    _uiState.update { it.copy(lowerThirdSubtitle = lowerThird) }
                }
            }
        }
    }

    fun selectTemplate(template: TvTemplate) {
        _uiState.update { it.copy(selectedTemplate = template) }
    }

    fun updateTexts(
        headline: String = _uiState.value.headline,
        lowerThirdTitle: String = _uiState.value.lowerThirdTitle,
        lowerThirdSubtitle: String = _uiState.value.lowerThirdSubtitle,
        runningText: String = _uiState.value.runningText
    ) {
        _uiState.update {
            it.copy(
                headline = headline,
                lowerThirdTitle = lowerThirdTitle,
                lowerThirdSubtitle = lowerThirdSubtitle,
                runningText = runningText
            )
        }
    }

    fun toggleClock(show: Boolean) {
        _uiState.update { it.copy(showClockAndDate = show) }
    }

    fun setBackgroundMode(useCamera: Boolean, photoUri: Uri? = _uiState.value.backgroundPhotoUri) {
        _uiState.update {
            it.copy(
                useLiveCamera = useCamera,
                backgroundPhotoUri = photoUri
            )
        }
    }

    fun exportBroadcastFrame(context: Context) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(statusMessage = "Merender pratinjau siaran TV...") }
            val rendered = withContext(Dispatchers.Default) {
                val width = 1280
                val height = 720
                val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(out)

                val bgUri = state.backgroundPhotoUri
                val bgBmp = if (!state.useLiveCamera && bgUri != null) {
                    BitmapProcessor.loadSampledBitmap(context, bgUri, 1280)
                } else null

                if (bgBmp != null) {
                    val scaled = Bitmap.createScaledBitmap(bgBmp, width, height, true)
                    canvas.drawBitmap(scaled, 0f, 0f, null)
                } else {
                    val studioPaint = Paint().apply { color = Color.rgb(11, 22, 44) }
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), studioPaint)
                }

                val logo = ContextCompat.getDrawable(context, R.drawable.ic_infokini_logo)
                logo?.setBounds(width - 96, 24, width - 24, 96)
                logo?.draw(canvas)

                if (state.showClockAndDate) {
                    val now = Date()
                    val stamp = SimpleDateFormat("dd MMM yyyy · HH:mm:ss 'WIB'", Locale("id", "ID")).format(now)
                    val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(103, 232, 249)
                        textSize = 20f
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        textAlign = Paint.Align.RIGHT
                    }
                    canvas.drawText(stamp, width - 24f, 124f, clockPaint)
                }

                val accent = (state.selectedTemplate.accentHex and 0xFFFFFFFFL).toInt()
                val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
                val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 11, 22, 44) }
                val whiteBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(245, 255, 255, 255) }

                canvas.drawRect(40f, 470f, 340f, 512f, badgePaint)
                val badgeTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 22f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                canvas.drawText(state.selectedTemplate.badgeText, 54f, 498f, badgeTxt)

                canvas.drawRect(40f, 512f, width - 40f, 594f, barPaint)
                val headTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 34f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                canvas.drawText(state.headline.take(56), 56f, 564f, headTxt)

                canvas.drawRect(40f, 594f, width - 40f, 650f, whiteBarPaint)
                val ltTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(7, 15, 30)
                    textSize = 22f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                canvas.drawText(
                    "${state.lowerThirdTitle} — ${state.lowerThirdSubtitle}".take(76),
                    56f,
                    630f,
                    ltTxt
                )

                if (state.runningText.isNotBlank()) {
                    val tickerBg = Paint().apply { color = Color.rgb(7, 15, 30) }
                    val tickerTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        textSize = 22f
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                    canvas.drawRect(0f, 676f, width.toFloat(), height.toFloat(), tickerBg)
                    canvas.drawText("INFOKINI: ${state.runningText}", 24f, 706f, tickerTxt)
                }

                out
            }

            val saved = exportManager.saveBitmapToGallery(
                rendered,
                PhotoExportFormat.PNG,
                "InfoKini_TV_Studio"
            )
            _uiState.update {
                it.copy(
                    statusMessage = saved.fold(
                        onSuccess = { uri -> "Grafis Studio TV diekspor ke Galeri ($uri)" },
                        onFailure = { err -> "Gagal ekspor: ${err.message}" }
                    )
                )
            }
        }
    }
}
