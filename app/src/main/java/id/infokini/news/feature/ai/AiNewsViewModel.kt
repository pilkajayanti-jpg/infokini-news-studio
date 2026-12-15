package id.infokini.news.feature.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.infokini.news.data.model.AiEditorialDraft
import id.infokini.news.data.model.AiTaskType
import id.infokini.news.data.model.SharedStudioBus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.URI

data class AiNewsUiState(
    val selectedTask: AiTaskType = AiTaskType.HEADLINE,
    val promptInput: String = "",
    val regionScope: String = "Nasional Indonesia",
    val backendUrl: String = "",
    val isLoading: Boolean = false,
    val draft: AiEditorialDraft? = null,
    val statusMessage: String? = null
)

class AiNewsViewModel(
    private val repository: AiNewsRepository,
    private val sharedBus: SharedStudioBus
) : ViewModel() {
    private val _uiState = MutableStateFlow(AiNewsUiState())
    val uiState = _uiState.asStateFlow()

    fun updateBackendUrl(value: String) {
        repository.updateBaseUrl(value)
        _uiState.update { it.copy(backendUrl = value, draft = null, statusMessage = null) }
    }
    fun selectTask(task: AiTaskType) = _uiState.update {
        it.copy(selectedTask = task, draft = null, statusMessage = null)
    }
    fun updateInput(prompt: String, region: String = _uiState.value.regionScope) =
        _uiState.update { it.copy(promptInput = prompt, regionScope = region, draft = null) }

    fun submitToRedaktur() {
        val snapshot = _uiState.value
        if (snapshot.promptInput.isBlank()) {
            _uiState.update { it.copy(statusMessage = "Masukkan topik atau fakta liputan terlebih dahulu.") }
            return
        }
        if (!snapshot.backendUrl.startsWith("https://")) {
            _uiState.update { it.copy(statusMessage = "Backend belum dikonfigurasi. Deploy server dan masukkan URL HTTPS terlebih dahulu.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, draft = null, statusMessage = "Menghubungi server AI...") }
            val result = repository.runEditorialTask(snapshot.selectedTask, snapshot.promptInput, snapshot.regionScope)
            _uiState.update { current ->
                result.fold(
                    onSuccess = { draft ->
                        current.copy(isLoading = false, draft = draft,
                            statusMessage = if (draft.sources.mapNotNull { sourceHost(it.url) }.distinct().size >= 2)
                                "Draf diterima. Buka dan periksa setiap sumber sebelum memberi persetujuan."
                            else "Draf diterima, tetapi belum memiliki dua domain sumber berbeda. Draf tidak dapat disetujui untuk siaran.")
                    },
                    onFailure = { error ->
                        current.copy(isLoading = false,
                            statusMessage = error.message ?: "Gagal menghubungi server AI.")
                    }
                )
            }
        }
    }

    private fun sourceHost(url: String): String? = runCatching {
        URI(url).host?.lowercase()?.removePrefix("www.")?.takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun hasTwoDistinctSourceDomains(draft: AiEditorialDraft): Boolean =
        draft.sources.mapNotNull { sourceHost(it.url) }.distinct().size >= 2

    fun setApproval(approved: Boolean) {
        _uiState.update { state ->
            val draft = state.draft ?: return@update state
            if (approved && !hasTwoDistinctSourceDomains(draft)) {
                return@update state.copy(statusMessage = "Persetujuan ditolak: cantumkan minimal dua sumber dari domain berbeda, lalu periksa sumber aslinya.")
            }
            state.copy(draft = draft.copy(isApprovedByUser = approved),
                statusMessage = if (approved) "Persetujuan manual tercatat. Pastikan verifikasi redaksi sudah dilakukan." else "Persetujuan dibatalkan.")
        }
    }

    fun publishApprovedToTvStudio() {
        val draft = _uiState.value.draft ?: return
        if (!draft.isApprovedByUser || !hasTwoDistinctSourceDomains(draft)) {
            _uiState.update { it.copy(statusMessage = "Draf belum memenuhi syarat: persetujuan manual dan dua domain sumber berbeda wajib tersedia.") }
            return
        }
        sharedBus.pushApprovedNewsToBroadcast(
            draft.headline.ifBlank { draft.bodyText.lineSequence().firstOrNull().orEmpty() },
            "Sumber: ${draft.sources.size} tautan — periksa catatan sumber"
        )
        _uiState.update { it.copy(statusMessage = "Draf disetujui dikirim ke antrean Studio TV.") }
    }

    fun approvedTextForTts(): String {
        val draft = _uiState.value.draft ?: return ""
        if (!draft.isApprovedByUser || !hasTwoDistinctSourceDomains(draft)) return ""
        return draft.presenterCue.ifBlank { draft.bodyText.ifBlank { draft.headline } }
    }
}
