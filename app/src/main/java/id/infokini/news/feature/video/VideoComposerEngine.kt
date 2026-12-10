package id.infokini.news.feature.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.SpannableString
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.Effect
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Contrast
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import id.infokini.news.R
import id.infokini.news.data.model.InfoKiniTvNewsTemplate
import id.infokini.news.data.model.VideoAspectRatio
import id.infokini.news.data.model.VideoClipItem
import id.infokini.news.data.model.VideoFilterPreset
import id.infokini.news.data.model.VideoResolution
import id.infokini.news.data.model.VideoTransition
import java.io.File
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(UnstableApi::class)
class VolumeAudioProcessor(private val volume: Float) : BaseAudioProcessor() {
    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat = inputAudioFormat

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val out = replaceOutputBuffer(remaining)
        val gain = volume.coerceIn(0f, 1.5f)
        while (inputBuffer.remaining() >= 2) {
            val sample = inputBuffer.short
            val scaled = (sample * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out.putShort(scaled.toShort())
        }
        while (inputBuffer.hasRemaining()) out.put(inputBuffer.get())
        out.flip()
    }
}

@OptIn(UnstableApi::class)
class VideoComposerEngine(private val context: Context) {
    private var activeTransformer: Transformer? = null

    fun exportComposition(
        clips: List<VideoClipItem>,
        resolution: VideoResolution,
        aspectRatio: VideoAspectRatio,
        filterPreset: VideoFilterPreset,
        tvTemplate: InfoKiniTvNewsTemplate,
        headline: String,
        lowerThirdTitle: String,
        lowerThirdSubtitle: String,
        reporterPhotoUri: Uri?,
        runningText: String,
        showLogo: Boolean,
        showHeadline: Boolean,
        showDescription: Boolean,
        showClockAndDate: Boolean,
        showWatermark: Boolean,
        musicUri: Uri?,
        narrationUri: Uri?,
        videoVolume: Float,
        musicVolume: Float,
        narrationVolume: Float,
        outputFile: File,
        onCompleted: (File) -> Unit,
        onError: (String) -> Unit
    ) {
        if (clips.isEmpty()) {
            onError("Tambahkan minimal 1 klip video untuk diekspor.")
            return
        }
        if (activeTransformer != null) {
            onError("Proses ekspor sebelumnya masih berjalan.")
            return
        }
        try {
            outputFile.parentFile?.mkdirs()
            val (targetWidth, targetHeight) = aspectRatio.resolveDimensions(resolution.baseShortSide)
            val overlayBitmap = createInfoKiniTvOverlayBitmap(
                targetWidth, targetHeight, tvTemplate, headline, lowerThirdTitle,
                lowerThirdSubtitle, reporterPhotoUri, runningText, showLogo, showHeadline, showDescription, showClockAndDate, showWatermark
            )
            val baseVideoEffects = mutableListOf<Effect>(
                Presentation.createForWidthAndHeight(
                    targetWidth, targetHeight, Presentation.LAYOUT_SCALE_TO_FIT
                )
            )
            when (filterPreset) {
                VideoFilterPreset.NORMAL -> Unit
                VideoFilterPreset.NEWSROOM_CRISP -> baseVideoEffects.add(Contrast(0.18f))
                VideoFilterPreset.MONOCHROME_PRESS -> {
                    baseVideoEffects.add(RgbFilter.createGrayscaleFilter())
                    baseVideoEffects.add(Contrast(0.22f))
                }
                VideoFilterPreset.WARM_BROADCAST -> baseVideoEffects.add(
                    RgbAdjustment.Builder().setRedScale(1.12f).setGreenScale(1.02f).setBlueScale(0.90f).build()
                )
                VideoFilterPreset.COOL_STUDIO -> baseVideoEffects.add(
                    RgbAdjustment.Builder().setRedScale(0.92f).setGreenScale(1.02f).setBlueScale(1.15f).build()
                )
                VideoFilterPreset.VIVID_SPORT -> baseVideoEffects.add(Contrast(0.26f))
            }
            baseVideoEffects.add(
                OverlayEffect(listOf<TextureOverlay>(BitmapOverlay.createStaticBitmapOverlay(overlayBitmap)))
            )
            val editedVideoClips = clips.map { clip ->
                val endMs = clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 500L)
                val mediaItem = MediaItem.Builder().setUri(clip.uri)
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                            .setEndPositionMs(endMs)
                            .build()
                    ).build()
                // Keep audio and video timestamps in sync while applying the selected
                // per-clip speed. Media3 1.5 exposes this linked processor/effect pair
                // through the experimental helper; the app's @OptIn above covers it.
                val speedProvider = object : SpeedProvider {
                    override fun getSpeed(presentationTimeUs: Long): Float = clip.speed.coerceIn(0.5f, 2.0f)
                    override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
                }
                val speedEffects = Effects.createExperimentalSpeedChangingEffect(speedProvider)
                val audioProcessors = listOf<AudioProcessor>(
                    speedEffects.first,
                    VolumeAudioProcessor(if (clip.isMuted) 0f else videoVolume)
                )
                val videoEffects = baseVideoEffects.toMutableList().apply { add(speedEffects.second) }
                EditedMediaItem.Builder(mediaItem)
                    .setEffects(Effects(audioProcessors, videoEffects))
                    .build()
            }
            val sequences = mutableListOf(
                EditedMediaItemSequence.Builder(editedVideoClips).build()
            )
            if (musicUri != null) {
                val musicItem = EditedMediaItem.Builder(MediaItem.fromUri(musicUri))
                    .setRemoveVideo(true)
                    .setEffects(Effects(listOf(VolumeAudioProcessor(musicVolume)), emptyList()))
                    .build()
                sequences.add(EditedMediaItemSequence.Builder(listOf(musicItem)).setIsLooping(true).build())
            }
            if (narrationUri != null) {
                val narrationItem = EditedMediaItem.Builder(MediaItem.fromUri(narrationUri))
                    .setRemoveVideo(true)
                    .setEffects(Effects(listOf(VolumeAudioProcessor(narrationVolume)), emptyList()))
                    .build()
                sequences.add(EditedMediaItemSequence.Builder(listOf(narrationItem)).build())
            }
            val composition = Composition.Builder(sequences).build()
            val transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        activeTransformer = null
                        if (outputFile.exists() && outputFile.length() > 0L) onCompleted(outputFile)
                        else onError("Ekspor selesai tetapi file MP4 tidak ditemukan.")
                    }
                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        activeTransformer = null
                        onError(exportException.localizedMessage ?: "Gagal memproses ekspor video MP4")
                    }
                }).build()
            activeTransformer = transformer
            transformer.start(composition, outputFile.absolutePath)
        } catch (e: Exception) {
            activeTransformer = null
            onError(e.localizedMessage ?: "Terjadi kesalahan saat menyiapkan ekspor video.")
        }
    }

    fun cancelExport() {
        activeTransformer?.cancel()
        activeTransformer = null
    }

    private fun createInfoKiniTvOverlayBitmap(
        width: Int,
        height: Int,
        tvTemplate: InfoKiniTvNewsTemplate,
        headline: String,
        lowerThirdTitle: String,
        lowerThirdSubtitle: String,
        reporterPhotoUri: Uri?,
        runningText: String,
        showLogo: Boolean,
        showHeadline: Boolean,
        showDescription: Boolean,
        showClockAndDate: Boolean,
        showWatermark: Boolean
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val reporterBitmap = reporterPhotoUri?.let { uri ->
            runCatching { context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }.getOrNull()
        }
        val scale = minOf(width, height) / 720f
        if (showWatermark) {
            val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(185, 255, 255, 255)
                textSize = 18f * scale
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                setShadowLayer(4f, 1f, 1f, Color.BLACK)
            }
            canvas.drawText("InfoKini Studio powered by Wandi Azis", 24f * scale, 38f * scale, wmPaint)
        }
        if (reporterBitmap != null) {
            val photoRect = RectF(width - 96f * scale, 18f * scale, width - 24f * scale, 88f * scale)
            val photoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(reporterBitmap, null, photoRect, photoPaint)
            val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 3f * scale
            }
            canvas.drawRect(photoRect, framePaint)
            reporterBitmap.recycle()
        }
        if (showLogo || tvTemplate != InfoKiniTvNewsTemplate.TANPA_TEMPLATE) {
            val bugW = 190f * scale
            val bugH = 44f * scale
            val bugLeft = width - bugW - 24f * scale
            val bugTop = 22f * scale
            val bugRect = RectF(bugLeft, bugTop, bugLeft + bugW, bugTop + bugH)
            val bugBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, 11, 22, 44) }
            val bugBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(6, 182, 212)
                style = Paint.Style.STROKE
                strokeWidth = 2f * scale
            }
            canvas.drawRoundRect(bugRect, 8f * scale, 8f * scale, bugBg)
            canvas.drawRoundRect(bugRect, 8f * scale, 8f * scale, bugBorder)
            val logo = ContextCompat.getDrawable(context, R.drawable.ic_infokini_logo)
            val iconSize = (28f * scale).toInt()
            logo?.setBounds(
                (bugLeft + 10f * scale).toInt(), (bugTop + 8f * scale).toInt(),
                (bugLeft + 10f * scale).toInt() + iconSize, (bugTop + 8f * scale).toInt() + iconSize
            )
            logo?.draw(canvas)
            val bugText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 19f * scale
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText("INFOKINI TV", bugLeft + 46f * scale, bugTop + 29f * scale, bugText)
            if (showClockAndDate) {
                val stamp = SimpleDateFormat("dd MMM yyyy · HH:mm 'WIB'", Locale("id", "ID")).format(Date())
                val clockRect = RectF(bugLeft, bugTop + bugH + 5f * scale, bugLeft + bugW, bugTop + bugH + 28f * scale)
                val clockBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 7, 15, 30) }
                val clockTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(103, 232, 249)
                    textSize = 13f * scale
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawRoundRect(clockRect, 4f * scale, 4f * scale, clockBg)
                canvas.drawText(stamp, clockRect.centerX(), clockRect.bottom - 6f * scale, clockTxt)
            }
        }
        val hasTemplate = tvTemplate != InfoKiniTvNewsTemplate.TANPA_TEMPLATE
        val visibleHeadline = if (showHeadline) headline else ""
        val visibleLowerTitle = if (showDescription) lowerThirdTitle else ""
        val visibleLowerSubtitle = if (showDescription) lowerThirdSubtitle else ""
        val hasTitle = visibleHeadline.isNotBlank() || visibleLowerTitle.isNotBlank() || visibleLowerSubtitle.isNotBlank()
        val accentColor = (tvTemplate.accentHex and 0xFFFFFFFFL).toInt()
        if (hasTemplate || hasTitle) {
            val tickerReserve = if (runningText.isNotBlank()) 46f * scale else 16f * scale
            val ltHeight = if (visibleLowerTitle.isNotBlank() || visibleLowerSubtitle.isNotBlank()) 42f * scale else 0f
            val headlineHeight = if (visibleHeadline.isNotBlank()) 56f * scale else 0f
            val badgeHeight = if (hasTemplate) 30f * scale else 0f
            val bottomAnchor = height - tickerReserve
            val ltTop = bottomAnchor - ltHeight
            val headlineTop = ltTop - headlineHeight
            val badgeTop = headlineTop - badgeHeight
            if (hasTemplate && tvTemplate.badgeText.isNotBlank()) {
                val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
                val badgeWidth = 260f * scale
                canvas.drawRoundRect(
                    RectF(28f * scale, badgeTop, 28f * scale + badgeWidth, headlineTop + 4f * scale),
                    6f * scale, 6f * scale, badgePaint
                )
                val badgeTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 16f * scale
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val prefix = if (tvTemplate.showLiveDot) "● " else ""
                canvas.drawText("$prefix${tvTemplate.badgeText}", 42f * scale, badgeTop + 21f * scale, badgeTxt)
            }
            if (visibleHeadline.isNotBlank()) {
                val gradPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        28f * scale, headlineTop, width - 28f * scale, ltTop,
                        Color.argb(242, 11, 22, 44), Color.argb(228, 18, 34, 64), Shader.TileMode.CLAMP
                    )
                }
                val topLinePaint = Paint().apply { color = accentColor }
                canvas.drawRect(28f * scale, headlineTop, width - 28f * scale, ltTop, gradPaint)
                canvas.drawRect(28f * scale, headlineTop, width - 28f * scale, headlineTop + 4f * scale, topLinePaint)
                val hPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 27f * scale
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                canvas.drawText(visibleHeadline.take(58), 44f * scale, headlineTop + 38f * scale, hPaint)
            }
            if (ltHeight > 0f) {
                val whiteBar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(245, 255, 255, 255) }
                val accentBar = Paint().apply { color = accentColor }
                canvas.drawRect(28f * scale, ltTop, width - 28f * scale, bottomAnchor, whiteBar)
                canvas.drawRect(28f * scale, ltTop, 36f * scale, bottomAnchor, accentBar)
                val ltTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(7, 15, 30)
                    textSize = 19f * scale
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val combined = listOf(visibleLowerTitle, visibleLowerSubtitle).filter { it.isNotBlank() }.joinToString(" — ")
                canvas.drawText(combined.take(72), 48f * scale, ltTop + 27f * scale, ltTxt)
            }
        }
        if (runningText.isNotBlank()) {
            val tickerTop = height - 40f * scale
            val tickerBg = Paint().apply { color = Color.argb(245, 7, 15, 30) }
            val tickerTag = Paint().apply { color = Color.rgb(6, 182, 212) }
            val tagTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(7, 15, 30)
                textSize = 16f * scale
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val tickerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f * scale
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawRect(0f, tickerTop, width.toFloat(), height.toFloat(), tickerBg)
            canvas.drawRect(0f, tickerTop, 132f * scale, height.toFloat(), tickerTag)
            canvas.drawText("INFO KINI", 18f * scale, height - 13f * scale, tagTxt)
            canvas.drawText(SpannableString(runningText).toString(), 148f * scale, height - 13f * scale, tickerText)
        }
        return bitmap
    }
}
