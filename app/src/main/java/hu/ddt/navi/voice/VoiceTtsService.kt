package hu.ddt.navi.voice

import android.media.AudioFormat
import android.speech.tts.SynthesisCallback
import android.speech.tts.SynthesisRequest
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeechService
import android.util.Log

/**
 * The system speech engine. DDT Navi picks it by this package name; other apps can use it too.
 * Text is spoken only in languages whose model is already on the phone: a language with no model
 * answers "not supported", so the caller falls back to another engine and the Settings app of this
 * engine offers the download.
 */
class VoiceTtsService : TextToSpeechService() {
    private lateinit var catalog: VoiceCatalog
    private var voice: SherpaVoice? = null
    @Volatile private var stopped = false
    private var language: String? = null

    override fun onCreate() {
        super.onCreate()
        catalog = VoiceCatalog(this)
    }

    override fun onDestroy() {
        voice?.close()
        voice = null
        super.onDestroy()
    }

    override fun onIsLanguageAvailable(lang: String?, country: String?, variant: String?): Int {
        val l = Languages.normalize(lang) ?: return TextToSpeech.LANG_NOT_SUPPORTED
        if (catalog.installedFor(l) == null) return TextToSpeech.LANG_NOT_SUPPORTED
        return TextToSpeech.LANG_COUNTRY_AVAILABLE
    }

    override fun onLoadLanguage(lang: String?, country: String?, variant: String?): Int {
        val status = onIsLanguageAvailable(lang, country, variant)
        if (status == TextToSpeech.LANG_NOT_SUPPORTED) return status
        language = Languages.normalize(lang)
        return status
    }

    override fun onGetLanguage(): Array<String> {
        val l = language ?: "en"
        return arrayOf(Languages.iso3(l), Languages.country3(l), "")
    }

    override fun onStop() {
        stopped = true
    }

    override fun onSynthesizeText(request: SynthesisRequest, callback: SynthesisCallback) {
        stopped = false
        val l = Languages.normalize(request.language) ?: language
        val model = l?.let { catalog.installedFor(it) }
        if (l == null || model == null) {
            callback.error(TextToSpeech.ERROR_NOT_INSTALLED_YET)
            return
        }
        val text = request.charSequenceText?.toString().orEmpty()
        if (text.isBlank()) {
            callback.start(16000, AudioFormat.ENCODING_PCM_16BIT, 1)
            callback.done()
            return
        }
        try {
            val v = loaded(model)
            callback.start(v.sampleRate, AudioFormat.ENCODING_PCM_16BIT, 1)
            val max = callback.maxBufferSize
            v.speak(text, l, Pcm.speedFromRate(request.speechRate)) { bytes ->
                var off = 0
                while (off < bytes.size && !stopped) {
                    val n = minOf(max, bytes.size - off)
                    if (callback.audioAvailable(bytes, off, n) != TextToSpeech.SUCCESS) return@speak false
                    off += n
                }
                !stopped
            }
            if (stopped) return
            callback.done()
        } catch (t: Throwable) {
            Log.e(TAG, "synthesis failed", t)
            callback.error(TextToSpeech.ERROR_SYNTHESIS)
        }
    }

    /** One model stays loaded; asking for another language that needs a different model swaps it. */
    private fun loaded(model: VoiceModel): SherpaVoice {
        voice?.let { if (it.model.id == model.id) return it }
        voice?.close()
        return SherpaVoice(model, catalog.store.dir(model)).also { voice = it }
    }

    private companion object { const val TAG = "DdtVoice" }
}
