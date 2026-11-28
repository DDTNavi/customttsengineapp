package hu.ddt.navi.voice

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech

/** Answers `CHECK_TTS_DATA`: which languages have their model on the phone. No UI. */
class CheckVoiceDataActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val have = VoiceCatalog(this).installedLanguages()
        val available = ArrayList(Languages.supported.filter { it in have }.map { Languages.iso3(it) + "-" + Languages.country3(it) })
        val unavailable = ArrayList(Languages.supported.filter { it !in have }.map { Languages.iso3(it) + "-" + Languages.country3(it) })
        val data = Intent()
            .putStringArrayListExtra(TextToSpeech.Engine.EXTRA_AVAILABLE_VOICES, available)
            .putStringArrayListExtra(TextToSpeech.Engine.EXTRA_UNAVAILABLE_VOICES, unavailable)
        setResult(TextToSpeech.Engine.CHECK_VOICE_DATA_PASS, data)
        finish()
    }
}
