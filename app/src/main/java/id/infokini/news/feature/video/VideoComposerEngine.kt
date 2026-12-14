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
        val hasTemplate = tvTemplate != InfoKiniTvNewsTemplate.TANPA_TEMPLATE
        val visibleHeadline = if (showHeadline) headline else ""
        val visibleLowerTitle = if (showDescription) lowerThirdTitle else ""
        val visibleLowerSubtitle = if (showDescription) lowerThirdSubtitle else ""
        val hasAnyText = visibleHeadline.isNotBlank() || visibleLowerTitle.isNotBlank() ||
            visibleLowerSubtitle.isNotBlank() || runningText.isNotBlank()
        if (hasTemplate || hasAnyText || showLogo) {
            // Transparent broadcast lower-third inspired by the user's supplied reference:
            // InfoKini logo left, silver editable headline panel center, reporter photo right.
            val margin = 18f * scale
            val bottomBandH = 22f * scale
            val mainH = 58f * scale
            val photoW = 82f * scale
            val logoW = 166f * scale
            val mainTop = height - margin - bottomBandH - mainH
            val mainBottom = mainTop + mainH
            val left = margin
            val right = width - margin
            val photoLeft = right - photoW
            val logoRight = left + logoW
            val titleLeft = logoRight + 8f * scale
            val titleRight = photoLeft - 8f * scale
            val blue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(left, mainTop, right, mainBottom,
                    Color.rgb(5, 25, 91), Color.rgb(0, 111, 255), Shader.TileMode.CLAMP)
            }
            val blueEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(0, 190, 255); style = Paint.Style.STROKE; strokeWidth = 2f * scale
            }
            val silver = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(titleLeft, mainTop, titleLeft, mainBottom,
                    Color.rgb(250, 253, 255), Color.rgb(183, 203, 226), Shader.TileMode.CLAMP)
            }
            val silverEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 2f * scale
            }
            canvas.drawRoundRect(RectF(left, mainTop, right, mainBottom), 5f * scale, 5f * scale, blue)
            canvas.drawRoundRect(RectF(left, mainTop, right, mainBottom), 5f * scale, 5f * scale, blueEdge)
            canvas.drawRect(RectF(titleLeft, mainTop + 4f * scale, titleRight, mainBottom - 4f * scale), silver)
            canvas.drawRect(RectF(titleLeft, mainTop + 4f * scale, titleRight, mainBottom - 4f * scale), silverEdge)

            if (showLogo || hasTemplate) {
                val logo = ContextCompat.getDrawable(context, R.drawable.ic_infokini_logo)
                val iconSize = (34f * scale).toInt().coerceAtLeast(1)
                logo?.setBounds((left + 8f * scale).toInt(), (mainTop + 11f * scale).toInt(),
                    (left + 8f * scale).toInt() + iconSize, (mainTop + 11f * scale).toInt() + iconSize)
                logo?.draw(canvas)
                val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = 19f * scale
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                canvas.drawText("infokini", left + 48f * scale, mainTop + 36f * scale, brandPaint)
            }

            if (visibleHeadline.isNotBlank()) {
                val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(7, 26, 60); textSize = 20f * scale
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val maxWidth = (titleRight - titleLeft - 22f * scale).coerceAtLeast(1f)
                val words = visibleHeadline.trim().split(Regex("\\s+"))
                val lines = mutableListOf<String>()
                var line = ""
                for (word in words) {
                    val candidate = if (line.isEmpty()) word else "$line $word"
                    if (titlePaint.measureText(candidate) <= maxWidth || line.isEmpty()) line = candidate
                    else { lines.add(line); line = word }
                    if (lines.size == 2) break
                }
                if (line.isNotEmpty() && lines.size < 2) lines.add(line)
                val lineHeight = 22f * scale
                val textTop = mainTop + (mainH - lines.size * lineHeight) / 2f + 17f * scale
                lines.take(2).forEachIndexed { index, value ->
                    canvas.drawText(value, titleLeft + 12f * scale, textTop + index * lineHeight, titlePaint)
                }
            }

            if (reporterBitmap != null) {
                val photoRect = RectF(photoLeft, mainTop, right, mainBottom)
                canvas.drawBitmap(reporterBitmap, null, photoRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                reporterBitmap.recycle()
            }
            val photoFrame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 2f * scale
            }
            canvas.drawRect(RectF(photoLeft, mainTop, right, mainBottom), photoFrame)

            val bandTop = mainBottom + 3f * scale
            val bandBottom = bandTop + bottomBandH
            val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(left, bandTop, right, bandBottom,
                    Color.rgb(4, 18, 58), Color.rgb(4, 42, 111), Shader.TileMode.CLAMP)
            }
            canvas.drawRect(left, bandTop, right, bandBottom, bandPaint)
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(0, 137, 255)
            }
            canvas.drawRect(left, bandTop, left + 82f * scale, bandBottom, labelPaint)
            val bandText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = 11f * scale
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText("INFO KINI", left + 8f * scale, bandTop + 15f * scale, bandText)
            val subline = listOf(visibleLowerTitle, visibleLowerSubtitle)
                .filter { it.isNotBlank() }.joinToString(" • ")
            val bandContent = listOf(subline, runningText)
                .filter { it.isNotBlank() }.joinToString("   •   ")
            if (bandContent.isNotBlank()) {
                val bandContentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = 10f * scale
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val availableWidth = (right - left - 190f * scale).coerceAtLeast(1f)
                var visibleContent = bandContent
                while (visibleContent.isNotEmpty() &&
                    bandContentPaint.measureText(visibleContent) > availableWidth
                ) {
                    visibleContent = visibleContent.dropLast(1)
                }
                canvas.drawText(visibleContent, left + 92f * scale, bandTop + 15f * scale, bandContentPaint)
            }
            if (showClockAndDate) {
                val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(103, 232, 249); textSize = 9f * scale
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.RIGHT
                }
                val stamp = SimpleDateFormat("dd MMM yyyy · HH:mm 'WIB'", Locale("id", "ID")).format(Date())
                canvas.drawText(stamp, right - 8f * scale, bandTop + 15f * scale, clockPaint)
            }
        }
        return bitmap
    }
}
