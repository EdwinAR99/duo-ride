package com.interconn.moto.rtc

import com.interconn.moto.audio.VoiceGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class CaptureTapTest {
    private fun block(amplitude: Float): ByteBuffer =
        ByteBuffer.allocateDirect(480 * 4).order(ByteOrder.nativeOrder()).also { b ->
            repeat(480) { b.putFloat(it * 4, if (it % 2 == 0) amplitude else -amplitude) }
        }

    private fun ByteBuffer.silent() = (0 until 480).all { getFloat(it * 4) == 0f }

    @Test
    fun closedGateSilencesTheBlockAndOpenLeavesItIntact() {
        val closed = block(3276.8f)
        var level = 0.0
        CaptureTap.filter(closed.asFloatBuffer()) { db, ms -> level = db; assertEquals(10, ms); false }
        assertEquals(-20.0, level, 0.01)
        assertTrue(closed.silent())

        val open = block(3276.8f)
        CaptureTap.filter(open.asFloatBuffer()) { _, _ -> true }
        assertEquals(3276.8f, open.getFloat(0), 0f)
    }

    /** El fallo de la 0.8.0: tras cerrarse la puerta, no volvía a abrirse. */
    @Test
    fun voiceIsHeardAgainAfterALongSilence() {
        val gate = VoiceGate()
        fun say(amplitude: Float, ms: Int): Boolean {
            var sent = false
            repeat(ms / 10) {
                val b = block(amplitude)
                CaptureTap.filter(b.asFloatBuffer(), gate::process)
                sent = !b.silent()
            }
            return sent
        }
        repeat(3) {
            assertFalse(say(3f, 60_000))
            assertTrue(say(2000f, 100))
        }
    }

    @Test
    fun withoutListenerNothingChanges() {
        CaptureTap.listener = null
        val b = block(500f)
        CaptureTap.process(3, 480, b)
        assertEquals(500f, b.getFloat(0), 0f)
    }
}
