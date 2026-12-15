package id.infokini.news.feature.tts

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import id.infokini.news.data.model.TtsStyle
import java.io.File
import java.util.Locale
import java.util.UUID

class TtsManager(context: Context) : TextToSpeech.OnInitListener {
    private var engine: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    @Volatile private var ready = false
    private var readyCallback: ((List<Voice>) -> Unit)? = null

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = engine?.setLanguage(Locale("id", "ID")) ?: TextToSpeech.LANG_NOT_SUPPORTED
            ready = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
            if (ready) readyCallback?.invoke(getAvailableIndonesianVoices())
        }
    }
    fun setOnReadyListener(callback: (List<Voice>) -> Unit) {
        readyCallback = callback
        if (ready) callback(getAvailableIndonesianVoices())
    }
    fun getAvailableIndonesianVoices(): List<Voice> {
        val voices = engine?.voices ?: return emptyList()
        return voices.filter { it.locale.language.equals("id", true) }
    }
    private fun configure(style: TtsStyle, voice: Voice?) {
        voice?.let { engine?.voice = it }
        engine?.setSpeechRate(style.rate)
        engine?.setPitch(style.pitch)
    }
    fun speakPreview(text: String, style: TtsStyle, voice: Voice?) {
        if (!ready || text.isBlank()) return
        configure(style, voice)
        engine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }
    fun stop() { engine?.stop() }
    fun synthesizeToWavFile(text: String, style: TtsStyle, voice: Voice?, outputFile: File, onComplete: (Result<File>) -> Unit) {
        val tts = engine
        if (!ready || tts == null || text.isBlank()) {
            onComplete(Result.failure(IllegalStateException("Mesin TTS belum siap atau teks kosong.")))
            return
        }
        val utteranceId = UUID.randomUUID().toString()
        configure(style, voice)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { if (id == utteranceId) onComplete(Result.success(outputFile)) }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) { if (id == utteranceId) onComplete(Result.failure(RuntimeException("Gagal membuat audio TTS."))) }
            override fun onError(id: String?, errorCode: Int) { if (id == utteranceId) onComplete(Result.failure(RuntimeException("TTS error: $errorCode"))) }
        })
        val result = tts.synthesizeToFile(text, Bundle(), outputFile, utteranceId)
        if (result != TextToSpeech.SUCCESS) onComplete(Result.failure(RuntimeException("Perangkat tidak dapat membuat audio WAV.")))
    }
    fun shutdown() { engine?.stop(); engine?.shutdown(); engine = null; ready = false }
}
