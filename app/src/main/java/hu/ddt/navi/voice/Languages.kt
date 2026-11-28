package hu.ddt.navi.voice

import java.util.Locale

/** The languages this engine can speak, and how Android spells them when it asks. */
object Languages {
    val supported = listOf("en", "zh", "ja")

    /**
     * Android passes ISO 639-2 ("eng", "zho", "jpn") from the TTS framework and 639-1 ("en") from
     * apps; both reach us. Returns "en", "zh" or "ja", or null for anything else.
     */
    fun normalize(code: String?): String? {
        val c = code?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val two = when (c.take(3)) {
            "eng" -> "en"
            "zho", "chi" -> "zh"
            "jpn" -> "ja"
            else -> c.take(2)
        }
        return two.takeIf { it in supported }
    }

    /** The three-letter code Android's TTS settings expect back from [android.speech.tts.TextToSpeechService.onGetLanguage]. */
    fun iso3(language: String): String = when (language) {
        "en" -> "eng"
        "zh" -> "zho"
        "ja" -> "jpn"
        else -> language
    }

    /** A country in the three-letter form, for the languages that have one regional default here. */
    fun country3(language: String): String = when (language) {
        "en" -> "USA"
        "zh" -> "CHN"
        "ja" -> "JPN"
        else -> ""
    }
}
