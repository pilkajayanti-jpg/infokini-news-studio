package id.infokini.news.data.model

import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ApprovedBroadcastNews(val headline: String, val subtitle: String)

class SharedStudioBus private constructor() {
    private val _approvedNews = MutableStateFlow<ApprovedBroadcastNews?>(null)
    val approvedNews = _approvedNews.asStateFlow()

    private val _narrationAudio = MutableStateFlow<Uri?>(null)
    val narrationAudio = _narrationAudio.asStateFlow()

    fun pushApprovedNewsToBroadcast(headline: String, subtitle: String) {
        _approvedNews.value = ApprovedBroadcastNews(headline, subtitle)
    }

    fun setNarrationAudio(uri: Uri) {
        _narrationAudio.value = uri
    }

    companion object {
        val instance: SharedStudioBus by lazy { SharedStudioBus() }
    }
}
