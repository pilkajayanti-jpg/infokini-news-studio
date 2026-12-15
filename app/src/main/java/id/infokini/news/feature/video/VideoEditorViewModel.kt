package id.infokini.news.feature.video

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.infokini.news.data.media.MediaExportManager
import id.infokini.news.data.model.InfoKiniTvNewsTemplate
import id.infokini.news.data.model.SharedStudioBus
import id.infokini.news.data.model.VideoAspectRatio
import id.infokini.news.data.model.VideoClipItem
import id.infokini.news.data.model.VideoEditorTool
import id.infokini.news.data.model.VideoFilterPreset
import id.infokini.news.data.model.VideoResolution
import id.infokini.news.data.model.VideoTransition
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class VideoEditorUiState(
    val clips: List<VideoClipItem> = emptyList(),
    val selectedClipIndex: Int = 0,
    val activeTool: VideoEditorTool = VideoEditorTool.EDIT,
    val playheadMs: Long = 0L,
    val isPlaying: Boolean = false,
    val tvTemplate: InfoKiniTvNewsTemplate = InfoKiniTvNewsTemplate.TV_BERITA_UTAMA,
    val headline: String = "",
    val showHeadline: Boolean = true,
    val showDescription: Boolean = true,
    val lowerThirdTitle: String = "",
    val lowerThirdSubtitle: String = "",
    val reporterPhotoUri: Uri? = null,
    val runningText: String = "",
    val showLogo: Boolean = true,
    val showClockAndDate: Boolean = true,
    val showWatermark: Boolean = false,
    val aspectRatio: VideoAspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
    val filterPreset: VideoFilterPreset = VideoFilterPreset.NORMAL,
    val musicUri: Uri? = null,
    val musicName: String = "",
    val narrationUri: Uri? = null,
    val narrationName: String = "",
    val videoVolume: Float = 1.0f,
    val musicVolume: Float = 0.45f,
    val narrationVolume: Float = 1.0f,
    val selectedResolution: VideoResolution = VideoResolution.HD_720P,
    val supports1080p: Boolean = false,
    val isExporting: Boolean = false,
    val exportedFile: java.io.File? = null,
    val statusMessage: String? = null
) {
    val totalTimelineDurationMs: Long
        get() = clips.sumOf { it.effectiveDurationMs }
}

class VideoEditorViewModel(
    context: Context,
    private val exportManager: MediaExportManager,
    private val sharedBus: SharedStudioBus
) : ViewModel() {

    private val appContext = context.applicationContext
    private val composer = VideoComposerEngine(appContext)
    private val _uiState = MutableStateFlow(
        VideoEditorUiState(
            supports1080p = exportManager.isResolutionSupported(VideoResolution.FHD_1080P)
        )
    )
    val uiState: StateFlow<VideoEditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sharedBus.narrationAudio.collect { audioUri ->
                if (audioUri != null) {
                    _uiState.update {
                        it.copy(
                            narrationUri = audioUri,
                            narrationName = "Narasi TTS InfoKini",
                            statusMessage = "Audio TTS siap digunakan sebagai narasi video."
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            sharedBus.approvedNews.collect { approved ->
                if (approved != null && approved.headline.isNotBlank()) {
                    _uiState.update {
                        it.copy(
                            headline = approved.headline,
                            lowerThirdSubtitle = approved.subtitle.ifBlank { it.lowerThirdSubtitle }
                        )
                    }
                }
            }
        }
    }

    fun selectTool(tool: VideoEditorTool) {
        _uiState.update { it.copy(activeTool = tool) }
    }

    fun updatePlayhead(ms: Long, playing: Boolean) {
        _uiState.update {
            it.copy(
                playheadMs = ms.coerceIn(0L, it.totalTimelineDurationMs),
                isPlaying = playing
            )
        }
    }

    fun addVideoClips(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _uiState.update { it.copy(statusMessage = "Membaca ${uris.size} video dari perangkat...") }
        viewModelScope.launch {
            // Metadata can be slow for large files or cloud-backed gallery providers.
            // Read it off the main thread so the editor remains responsive on Android 9 phones.
            val newClips = withContext(Dispatchers.IO) {
                uris.distinct().mapNotNull { uri ->
                    runCatching {
                        val duration = exportManager.getVideoDurationMs(uri)
                        if (duration < 500L) null else VideoClipItem(
                            uri = uri,
                            displayName = exportManager.getDisplayName(uri),
                            durationMs = duration,
                            trimStartMs = 0L,
                            trimEndMs = duration
                        )
                    }.getOrNull()
                }
            }
            if (newClips.isEmpty()) {
                _uiState.update { it.copy(statusMessage = "Video tidak dapat dibaca. Periksa izin akses atau pilih video lain.") }
                return@launch
            }
            _uiState.update {
                val clips = it.clips + newClips
                it.copy(
                    clips = clips,
                    selectedClipIndex = clips.lastIndex,
                    statusMessage = "${newClips.size} video berhasil ditambahkan ke timeline."
                )
            }
        }
    }

    fun selectClip(index: Int) {
        _uiState.update {
            it.copy(selectedClipIndex = index.coerceIn(0, (it.clips.size - 1).coerceAtLeast(0)))
        }
    }

    fun updateTrim(index: Int, startMs: Long, endMs: Long) {
        _uiState.update { state ->
            val clip = state.clips.getOrNull(index) ?: return@update state
            if (clip.durationMs < 500L) return@update state
            val safeStart = startMs.coerceIn(0L, clip.durationMs - 500L)
            val safeEnd = endMs.coerceIn(safeStart + 500L, clip.durationMs)
            val list = state.clips.toMutableList()
            list[index] = clip.copy(trimStartMs = safeStart, trimEndMs = safeEnd)
            state.copy(clips = list)
        }
    }

    fun splitClipAtPlayhead() {
        val state = _uiState.value
        if (state.clips.isEmpty()) return

        var timelineCursor = 0L
        var targetIndex = -1
        var localOffsetMs = 0L
        for (i in state.clips.indices) {
            val clip = state.clips[i]
            val clipDuration = clip.effectiveDurationMs
            if (state.playheadMs >= timelineCursor && state.playheadMs < timelineCursor + clipDuration) {
                targetIndex = i
                localOffsetMs = ((state.playheadMs - timelineCursor) * clip.speed).toLong()
                break
            }
            timelineCursor += clipDuration
        }
        if (targetIndex < 0) {
            _uiState.update { it.copy(statusMessage = "Geser playhead ke bagian klip yang ingin dipotong.") }
            return
        }

        val clip = state.clips[targetIndex]
        val splitPoint = (clip.trimStartMs + localOffsetMs)
            .coerceIn(clip.trimStartMs + 400L, clip.trimEndMs - 400L)
        if (splitPoint <= clip.trimStartMs || splitPoint >= clip.trimEndMs) {
            _uiState.update { it.copy(statusMessage = "Durasi klip terlalu pendek untuk dipotong.") }
            return
        }
        val firstHalf = clip.copy(trimEndMs = splitPoint)
        val secondHalf = clip.copy(
            id = UUID.randomUUID().toString(),
            displayName = "${clip.displayName} (Potongan)",
            trimStartMs = splitPoint
        )
        _uiState.update { current ->
            val list = current.clips.toMutableList()
            list[targetIndex] = firstHalf
            list.add(targetIndex + 1, secondHalf)
            current.copy(
                clips = list,
                selectedClipIndex = targetIndex + 1,
                statusMessage = "Klip dipotong pada posisi playhead."
            )
        }
    }

    fun duplicateClip(index: Int) {
        _uiState.update { state ->
            val clip = state.clips.getOrNull(index) ?: return@update state
            val list = state.clips.toMutableList()
            list.add(index + 1, clip.copy(
                id = UUID.randomUUID().toString(),
                displayName = "${clip.displayName} (Salinan)"
            ))
            state.copy(clips = list, selectedClipIndex = index + 1, statusMessage = "Klip diduplikasi.")
        }
    }

    fun setClipSpeed(index: Int, speed: Float) {
        _uiState.update { state ->
            val clip = state.clips.getOrNull(index) ?: return@update state
            val list = state.clips.toMutableList()
            list[index] = clip.copy(speed = speed.coerceIn(0.5f, 2.0f))
            state.copy(clips = list)
        }
    }

    fun toggleClipMute(index: Int) {
        _uiState.update { state ->
            val clip = state.clips.getOrNull(index) ?: return@update state
            val list = state.clips.toMutableList()
            list[index] = clip.copy(isMuted = !clip.isMuted)
            state.copy(clips = list)
        }
    }

    fun moveClip(index: Int, delta: Int) {
        _uiState.update { state ->
            val target = index + delta
            if (index !in state.clips.indices || target !in state.clips.indices) return@update state
            val list = state.clips.toMutableList()
            val moved = list.removeAt(index)
            list.add(target, moved)
            state.copy(clips = list, selectedClipIndex = target)
        }
    }

    fun removeClip(index: Int) {
        _uiState.update { state ->
            if (index !in state.clips.indices) return@update state
            val list = state.clips.toMutableList().apply { removeAt(index) }
            state.copy(
                clips = list,
                selectedClipIndex = state.selectedClipIndex.coerceAtMost((list.size - 1).coerceAtLeast(0)),
                playheadMs = state.playheadMs.coerceAtMost(list.sumOf { it.effectiveDurationMs })
            )
        }
    }

    fun setClipTransition(index: Int, transition: VideoTransition) {
        _uiState.update { state ->
            val clip = state.clips.getOrNull(index) ?: return@update state
            val list = state.clips.toMutableList()
            list[index] = clip.copy(transition = transition)
            state.copy(clips = list)
        }
    }

    fun selectTvTemplate(template: InfoKiniTvNewsTemplate) {
        _uiState.update { it.copy(tvTemplate = template) }
    }

    fun updateBroadcastOverlays(
        headline: String = _uiState.value.headline,
        lowerThirdTitle: String = _uiState.value.lowerThirdTitle,
        lowerThirdSubtitle: String = _uiState.value.lowerThirdSubtitle,
        runningText: String = _uiState.value.runningText,
        showLogo: Boolean = _uiState.value.showLogo,
        showHeadline: Boolean = _uiState.value.showHeadline,
        showDescription: Boolean = _uiState.value.showDescription,
        showClockAndDate: Boolean = _uiState.value.showClockAndDate,
        showWatermark: Boolean = _uiState.value.showWatermark
    ) {
        _uiState.update {
            it.copy(
                headline = headline,
                lowerThirdTitle = lowerThirdTitle,
                lowerThirdSubtitle = lowerThirdSubtitle,
                runningText = runningText,
                showLogo = showLogo,
                showHeadline = showHeadline,
                showDescription = showDescription,
                showClockAndDate = showClockAndDate,
                showWatermark = showWatermark
            )
        }
    }

    fun setReporterPhoto(uri: Uri?) {
        _uiState.update { it.copy(reporterPhotoUri = uri) }
    }

    fun setAspectRatio(ratio: VideoAspectRatio) {
        _uiState.update { it.copy(aspectRatio = ratio) }
    }

    fun setFilterPreset(preset: VideoFilterPreset) {
        _uiState.update { it.copy(filterPreset = preset) }
    }

    fun setMusic(uri: Uri?) {
        _uiState.update {
            it.copy(
                musicUri = uri,
                musicName = if (uri != null) exportManager.getDisplayName(uri) else ""
            )
        }
    }

    fun setNarration(uri: Uri?) {
        _uiState.update {
            it.copy(
                narrationUri = uri,
                narrationName = if (uri != null) exportManager.getDisplayName(uri) else ""
            )
        }
    }

    fun setVolumes(video: Float, music: Float, narration: Float) {
        _uiState.update {
            it.copy(
                videoVolume = video.coerceIn(0f, 1.5f),
                musicVolume = music.coerceIn(0f, 1.5f),
                narrationVolume = narration.coerceIn(0f, 1.5f)
            )
        }
    }

    fun setResolution(resolution: VideoResolution) {
        if (resolution == VideoResolution.FHD_1080P && !_uiState.value.supports1080p) {
            _uiState.update {
                it.copy(statusMessage = "Perangkat ini tidak mendukung encoder 1080p, gunakan 720p.")
            }
            return
        }
        _uiState.update { it.copy(selectedResolution = resolution) }
    }

    fun exportVideo() {
        val state = _uiState.value
        if (state.isExporting) return
        if (state.clips.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Impor minimal 1 klip video.") }
            return
        }
        _uiState.value.exportedFile?.delete()
        _uiState.update { it.copy(exportedFile = null) }
        val tempOut = runCatching {
            exportManager.createTempFile("infokini_capcut_render", ".mp4")
        }.getOrElse { error ->
            _uiState.update { it.copy(statusMessage = "Tidak dapat menyiapkan file MP4: ${error.message}") }
            return
        }
        _uiState.update {
            it.copy(
                isExporting = true,
                statusMessage = "Merender MP4 ${state.selectedResolution.label} (${state.aspectRatio.label})..."
            )
        }
        composer.exportComposition(
            clips = state.clips,
            resolution = state.selectedResolution,
            aspectRatio = state.aspectRatio,
            filterPreset = state.filterPreset,
            tvTemplate = state.tvTemplate,
            headline = state.headline,
            lowerThirdTitle = state.lowerThirdTitle,
            lowerThirdSubtitle = state.lowerThirdSubtitle,
            reporterPhotoUri = state.reporterPhotoUri,
            runningText = state.runningText,
            showLogo = state.showLogo,
            showHeadline = state.showHeadline,
            showDescription = state.showDescription,
            showClockAndDate = state.showClockAndDate,
            showWatermark = state.showWatermark,
            musicUri = state.musicUri,
            narrationUri = state.narrationUri,
            videoVolume = state.videoVolume,
            musicVolume = state.musicVolume,
            narrationVolume = state.narrationVolume,
            outputFile = tempOut,
            onCompleted = { file ->
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        exportedFile = file,
                        statusMessage = "Render MP4 selesai. Video siap ditinjau; simpan ke galeri hanya jika Anda memilihnya."
                    )
                }
            },
            onError = { message ->
                tempOut.delete()
                _uiState.update { it.copy(isExporting = false, statusMessage = message) }
            }
        )
    }

    fun saveExportedVideoToGallery() {
        val file = _uiState.value.exportedFile ?: run {
            _uiState.update { it.copy(statusMessage = "Belum ada video hasil ekspor.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(statusMessage = "Menyimpan video ke folder Movies/InfoKiniStudio...") }
            val saved = withContext(Dispatchers.IO) { exportManager.saveVideoFileToGallery(file) }
            _uiState.update {
                it.copy(statusMessage = saved.fold(
                    onSuccess = { "Video berhasil disimpan ke Galeri pada folder Movies/InfoKiniStudio." },
                    onFailure = { err -> "Gagal menyimpan video: ${err.message}" }
                ))
            }
        }
    }

    fun cancelExport() {
        composer.cancelExport()
        _uiState.update { it.copy(isExporting = false, statusMessage = "Ekspor dibatalkan.") }
    }

    override fun onCleared() {
        composer.cancelExport()
        super.onCleared()
    }
}
