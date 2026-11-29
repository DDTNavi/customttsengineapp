package hu.ddt.navi.voice

import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsSupertonicModelConfig
import java.io.File

/** One loaded Sherpa-ONNX model. Not thread safe: the service calls it from one synthesis thread. */
class SherpaVoice(val model: VoiceModel, folder: File) : AutoCloseable {
    private val tts: OfflineTts

    init {
        fun p(name: String) = File(folder, name).path
        fun opt(name: String) = File(folder, name).takeIf { it.exists() }?.path ?: ""
        val config = when (model.kind) {
            "kokoro" -> OfflineTtsModelConfig(
                kokoro = OfflineTtsKokoroModelConfig(
                    model = p("model.onnx"),
                    voices = p("voices.bin"),
                    tokens = p("tokens.txt"),
                    dataDir = opt("espeak-ng-data"),
                    lexicon = listOf("lexicon-us-en.txt", "lexicon-zh.txt").map { opt(it) }.filter { it.isNotEmpty() }
                        .joinToString(","),
                    lang = model.lang,
                    dictDir = opt("dict"),
                ),
                numThreads = 2,
            )
            "supertonic" -> OfflineTtsModelConfig(
                supertonic = OfflineTtsSupertonicModelConfig(
                    durationPredictor = p("duration_predictor.onnx"),
                    textEncoder = p("text_encoder.onnx"),
                    vectorEstimator = p("vector_estimator.onnx"),
                    vocoder = p("vocoder.onnx"),
                    ttsJson = p("tts.json"),
                    unicodeIndexer = p("unicode_indexer.bin"),
                    voiceStyle = p("voice.bin"),
                ),
                numThreads = 2,
            )
            else -> error("unknown model kind ${model.kind}")
        }
        val ruleFsts = listOf("date-zh.fst", "phone-zh.fst", "number-zh.fst").map { opt(it) }.filter { it.isNotEmpty() }.joinToString(",")
        tts = OfflineTts(null, OfflineTtsConfig(model = config, ruleFsts = ruleFsts))
    }

    val sampleRate: Int get() = tts.sampleRate()

    /**
     * Speaks [text] in [language] at [speed] (1.0 normal), handing 16-bit PCM chunks to [sink] as they
     * are made. [sink] returns false to stop (the framework asked to cancel).
     */
    fun speak(text: String, language: String, speed: Float, sink: (ByteArray) -> Boolean) {
        val sid = model.sids[language] ?: model.sids.values.first()
        val keepGoing = { samples: FloatArray -> if (sink(Pcm.toBytes(samples))) 1 else 0 }
        if (model.kind == "supertonic") {
            // Supertonic is multilingual: the language is an option of each request.
            val request = GenerationConfig(speed = speed, sid = sid, extra = mapOf("lang" to language))
            tts.generateWithConfigAndCallback(text, request, keepGoing)
        } else {
            tts.generateWithCallback(text, sid, speed, keepGoing)
        }
    }

    override fun close() = tts.release()
}
