package hu.ddt.navi.voice

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class PcmTest {
    @Test fun samplesBecomeLittleEndian16Bit() {
        val b = Pcm.toBytes(floatArrayOf(0f, 1f, -1f, 2f))
        assertArrayEquals(byteArrayOf(0, 0, 0xff.toByte(), 0x7f, 0x01, 0x80.toByte(), 0xff.toByte(), 0x7f), b)
    }

    @Test fun rateIsAPercentageWithLimits() {
        assertEquals(1f, Pcm.speedFromRate(100), 0f)
        assertEquals(2f, Pcm.speedFromRate(900), 0f)
        assertEquals(0.5f, Pcm.speedFromRate(1), 0f)
    }
}
