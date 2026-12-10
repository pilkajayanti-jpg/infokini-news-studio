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
        _uiState.update { it.copy(backendUrl = value) }
    }
    fun selectTask(task: AiTaskType) = _uiState.update { it.copy(selectedTask = task) }
    fun updateInput(prompt: String, region: String = _uiState.value.regionScope) =
        _uiState.update { it.copy(promptInput = prompt, regionScope = region) }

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
            _uiState.update { it.copy(isLoading = true, statusMessage = "Menghubungi server AI...") }
            val result = repository.runEditorialTask(snapshot.selectedTask, snapshot.promptInput, snapshot.regionScope)
            _uiState.update { current ->
                result.fold(
                    onSuccess = { draft ->
                        current.copy(isLoading = false, draft = draft,
                            statusMessage = "Draf diterima. Periksa isi dan sumber, lalu setujui secara manual.")
                    },
                    onFailure = { error ->
                        current.copy(isLoading = false,
                            statusMessage = error.message ?: "Gagal menghubungi server AI.")
                    }
                )
            }
        }
    }
    fun setApproval(approved: Boolean) {
        _uiState.update { state ->
            val draft = state.draft ?: return@update state
            state.copy(draft = draft.copy(isApprovedByUser = approved))
        }
    }
    fun publishApprovedToTvStudio() {
        val draft = _uiState.value.draft ?: return
        if (!draft.isApprovedByUser) {
            _uiState.update { it.copy(statusMessage = "Setujui draf setelah memeriksa sumber.") }
            return
        }
        sharedBus.pushApprovedNewsToBroadcast(
            draft.headline.ifBlank { draft.bodyText.lineSequence().firstOrNull().orEmpty() },
            draft.sources.firstOrNull()?.title?.let { "Sumber: $it" } ?: "Redaksi InfoKini"
        )
        _uiState.update { it.copy(statusMessage = "Draf disetujui dikirim ke antrean Studio TV.") }
    }
    fun approvedTextForTts(): String {
        val draft = _uiState.value.draft ?: return ""
        if (!draft.isApprovedByUser) return ""
        return draft.presenterCue.ifBlank { draft.bodyText.ifBlank { draft.headline } }
    }
}
