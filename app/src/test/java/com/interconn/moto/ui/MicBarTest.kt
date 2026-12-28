package com.interconn.moto.ui

import com.interconn.moto.audio.MicReading
import com.interconn.moto.service.IntercomUiState
import com.interconn.moto.session.SessionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MicBarTest {
    private fun bar(db: Double, threshold: Double? = null, sent: Boolean = true) =
        MicBar.from(MicReading(db, threshold, sent, 0))

    @Test
    fun scaleIsClamped() {
        assertEquals(0f, bar(-96.0).level, 0f)
        assertEquals(0f, bar(-70.0).level, 0f)
        assertEquals(0.5f, bar(-40.0).level, 0.001f)
        assertEquals(1f, bar(-10.0).level, 0f)
        assertEquals(1f, bar(0.0).level, 0f)
    }

    @Test
    fun markOnlyWithThreshold() {
        assertNull(bar(-40.0).mark)
        assertEquals(0.5f, bar(-60.0, threshold = -40.0).mark!!, 0.001f)
        assertEquals(1f, bar(-60.0, threshold = 5.0).mark!!, 0f)
    }

    @Test
    fun sentAndCapturedDiffer() {
        assertTrue(bar(-30.0, -33.0, sent = true).sent)
        assertFalse(bar(-50.0, -33.0, sent = false).sent)
    }

    @Test
    fun emptyWithoutReading() {
        assertEquals(MicBar.EMPTY, MicBar.from(null))
        assertEquals(0f, MicBar.EMPTY.level, 0f)
    }

    @Test
    fun liveOnlyConnectedWithTheMicOn() {
        val ui = IntercomUiState(session = SessionState.Connected)
        assertTrue(MicBar.isLive(ui))
        assertFalse(MicBar.isLive(ui.copy(userMuted = true)))
        assertFalse(MicBar.isLive(ui.copy(autoMuted = true)))
        assertFalse(MicBar.isLive(ui.copy(inCall = true)))
        assertFalse(MicBar.isLive(ui.copy(session = SessionState.Idle)))
        assertFalse(MicBar.isLive(ui.copy(session = SessionState.Recovering(1, 0, wasConnected = true))))
    }
}
