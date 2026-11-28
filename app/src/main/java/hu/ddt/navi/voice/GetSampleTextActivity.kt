package hu.ddt.navi.voice

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech

/** Answers `GET_SAMPLE_TEXT` for the system's "listen to an example" button. */
class GetSampleTextActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val l = Languages.normalize(intent.getStringExtra("language")) ?: "en"
        val text = when (l) {
            "zh" -> "前方五百米，请靠右行驶。"
            "ja" -> "五百メートル先、右方向です。"
            else -> "In five hundred meters, keep right."
        }
        setResult(TextToSpeech.LANG_AVAILABLE, Intent().putExtra("sampleText", text))
        finish()
    }
}
