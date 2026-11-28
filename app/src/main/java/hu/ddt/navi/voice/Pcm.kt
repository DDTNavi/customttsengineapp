package hu.ddt.navi.voice

/** Float samples in [-1, 1] to little-endian 16-bit PCM, the encoding the TTS framework takes. */
object Pcm {
    fun toBytes(samples: FloatArray): ByteArray {
        val out = ByteArray(samples.size * 2)
        for (i in samples.indices) {
            val v = (samples[i].coerceIn(-1f, 1f) * 32767f).toInt()
            out[2 * i] = (v and 0xff).toByte()
            out[2 * i + 1] = ((v shr 8) and 0xff).toByte()
        }
        return out
    }

    /** Android's rate setting is a percentage (100 = normal) of the voice's own speed. */
    fun speedFromRate(rate: Int): Float = (rate / 100f).coerceIn(0.5f, 2.0f)
}
