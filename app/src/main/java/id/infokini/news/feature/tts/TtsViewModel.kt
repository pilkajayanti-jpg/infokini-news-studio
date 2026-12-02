package id.infokini.news.feature.tts

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.infokini.news.data.media.MediaExportManager
import id.infokini.news.data.model.SharedStudioBus
import id.infokini.news.data.model.TtsStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TtsUiState(
    val scriptText: String = "",
    val selectedStyle: TtsStyle = TtsStyle.FORMAL,
    val availableVoices: List<android.speech.tts.Voice> = emptyList(),
    val selectedVoiceName: String? = null,
    val isSynthesizing: Boolean = false,
    val lastGeneratedUri: Uri? = null,
    val statusMessage: String? = "Memuat mesin suara perangkat..."
)

class TtsViewModel(
    private val manager: TtsManager,
    private val exporter: MediaExportManager,
    private val sharedBus: SharedStudioBus
) : ViewModel() {
    private val _uiState = MutableStateFlow(TtsUiState())
    val uiState = _uiState.asStateFlow()
    init {
        manager.setOnReadyListener { voices ->
            _uiState.update { it.copy(availableVoices = voices, selectedVoiceName = it.selectedVoiceName ?: voices.firstOrNull()?.name,
                statusMessage = if (voices.isEmpty()) "Mesin TTS aktif, tetapi suara Indonesia tidak tersedia di perangkat." else "Mesin TTS siap.") }
        }
    }
    fun updateScript(value: String) = _uiState.update { it.copy(scriptText = value) }
    fun selectStyle(value: TtsStyle) = _uiState.update { it.copy(selectedStyle = value) }
    fun selectVoice(value: String) = _uiState.update { it.copy(selectedVoiceName = value) }
    fun previewVoice() {
        val s = _uiState.value
        if (s.scriptText.isBlank()) { _uiState.update { it.copy(statusMessage = "Tulis naskah terlebih dahulu.") }; return }
        manager.speakPreview(s.scriptText, s.selectedStyle, s.availableVoices.firstOrNull { it.name == s.selectedVoiceName })
    }
    fun stopPreview() = manager.stop()
    override fun onCleared() { manager.shutdown(); super.onCleared() }
    fun saveAndAttachToVideo(attach: Boolean) {
        val s = _uiState.value
        if (s.scriptText.isBlank()) { _uiState.update { it.copy(statusMessage = "Tulis naskah terlebih dahulu.") }; return }
        if (s.isSynthesizing) return
        val temp = runCatching { exporter.createTempFile("infokini_tts_", ".wav") }.getOrElse {
            _uiState.update { state -> state.copy(statusMessage = "Tidak dapat membuat file sementara: ${it.message}") }; return
        }
        _uiState.update { it.copy(isSynthesizing = true, statusMessage = "Membuat audio narasi...") }
        manager.synthesizeToWavFile(s.scriptText, s.selectedStyle,
            s.availableVoices.firstOrNull { it.name == s.selectedVoiceName }, temp) { result ->
            viewModelScope.launch {
                result.fold(
                    onSuccess = {
                        val saved = withContext(Dispatchers.IO) { exporter.saveAudioFileToMusic(temp) }
                        temp.delete()
                        saved.fold(
                            onSuccess = { uri ->
                                if (attach) sharedBus.setNarrationAudio(uri)
                                _uiState.update { it.copy(isSynthesizing = false, lastGeneratedUri = uri,
                                    statusMessage = if (attach) "Audio tersimpan dan dikirim ke Editor Video." else "Audio tersimpan di Music/InfoKiniStudio.") }
                            },
                            onFailure = { error -> _uiState.update { it.copy(isSynthesizing = false, statusMessage = "Gagal menyimpan audio: ${error.message}") } }
                        )
                    },
                    onFailure = { error -> temp.delete(); _uiState.update { it.copy(isSynthesizing = false, statusMessage = error.message) } }
                )
            }
        }
    }
}
