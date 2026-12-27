package com.interconn.moto.ui

import com.interconn.moto.battery.BatteryLevels
import com.interconn.moto.music.MusicState
import com.interconn.moto.music.MusicUi
import com.interconn.moto.music.Track
import com.interconn.moto.service.IntercomUiState
import com.interconn.moto.service.PeerStatus
import com.interconn.moto.service.Role
import com.interconn.moto.session.SessionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenModelTest {
    private val connected = IntercomUiState(
        role = Role.HOST, session = SessionState.Connected, qrPayload = "qr", peer = PeerStatus(false, false, false),
    )

    private fun check(state: SessionState, stage: Stage, status: String, tone: Tone) {
        val m = ScreenModel.from(IntercomUiState(role = Role.GUEST, session = state, everConnected = true))
        assertEquals(stage, m.stage)
        assertEquals(status, m.status)
        assertEquals(tone, m.tone)
    }

    @Test
    fun everySessionState() {
        check(SessionState.Idle, Stage.HOME, "Listo para conectar", Tone.IDLE)
        check(SessionState.Linking, Stage.PAIRING, "Uniéndose…", Tone.BUSY)
        check(SessionState.Signaling, Stage.PAIRING, "Conectando…", Tone.BUSY)
        check(SessionState.Connected, Stage.SESSION, "Conectado", Tone.OK)
        check(SessionState.Recovering(1, 0, wasConnected = true), Stage.SESSION, "Reconectando", Tone.BUSY)
        // Reconexión pedida a mano tras un fallo.
        check(SessionState.Recovering(1, 0, wasConnected = false), Stage.PAIRING, "Reconectando", Tone.BUSY)
        check(SessionState.Failed, Stage.SESSION, "Desconectado", Tone.OFF)
    }

    @Test
    fun neverConnectedIsNotReconnecting() {
        val retrying = SessionState.Recovering(1, 0, wasConnected = false)
        fun ui(role: Role, state: SessionState, link: Boolean, ever: Boolean = false) =
            IntercomUiState(role = role, session = state, linkEstablished = link, everConnected = ever)
        fun status(ui: IntercomUiState): String {
            // La notificación dice lo mismo que la pantalla.
            assertEquals(ScreenModel.from(ui).status, ui.statusText())
            return ui.statusText()
        }

        assertEquals("Creando red…", status(ui(Role.HOST, retrying, link = false)))
        assertEquals("Uniéndose…", status(ui(Role.GUEST, retrying, link = false)))
        for (role in Role.entries) {
            assertEquals("Conectando…", status(ui(role, retrying, link = true)))
            assertEquals("Reconectando", status(ui(role, retrying, link = true, ever = true)))
            assertEquals("Reconectando", status(ui(role, retrying, link = false, ever = true)))
            assertEquals("No se pudo conectar", status(ui(role, SessionState.Failed, link = false)))
            assertEquals("Desconectado", status(ui(role, SessionState.Failed, link = true, ever = true)))
            assertTrue(ScreenModel.from(ui(role, SessionState.Failed, link = false)).firstAttempt)
            assertFalse(ScreenModel.from(ui(role, SessionState.Failed, link = true, ever = true)).firstAttempt)
        }
    }

    @Test
    fun helpOnlyWhileTheLinkCannotBeEstablished() {
        val retrying = SessionState.Recovering(1, 0, wasConnected = false)
        fun help(role: Role, state: SessionState, link: Boolean = false, ever: Boolean = false) = ScreenModel.from(
            IntercomUiState(role = role, session = state, linkEstablished = link, everConnected = ever),
        ).help

        for (state in listOf(retrying, SessionState.Failed)) {
            assertTrue(help(Role.HOST, state)!!.contains("Apaga el punto de acceso"))
            assertTrue(help(Role.GUEST, state)!!.contains("sigue mostrando ese QR"))
            for (role in Role.entries) {
                assertNull(help(role, state, link = true))
                assertNull(help(role, state, link = true, ever = true))
            }
        }
        for (state in listOf(SessionState.Idle, SessionState.Linking, SessionState.Signaling, SessionState.Connected)) {
            assertNull(help(Role.HOST, state))
        }
    }

    @Test
    fun qrOnlyForHostWhilePairing() {
        assertEquals("qr", ScreenModel.from(connected.copy(session = SessionState.Signaling)).qr)
        assertNull(ScreenModel.from(connected).qr)
        assertNull(ScreenModel.from(connected.copy(session = SessionState.Signaling, role = Role.GUEST)).qr)
    }

    @Test
    fun peerMuteDoesNotChangeMyCard() {
        val before = ScreenModel.from(connected)
        val after = ScreenModel.from(connected.copy(peer = PeerStatus(true, false, false)))
        assertEquals(before.me, after.me)
        assertEquals("Silenciado", after.peer!!.mic)
        assertFalse(after.peer!!.micOn)
    }

    @Test
    fun voiceActivationShowsWhenTransmitting() {
        val ui = connected.copy(voiceActivation = true)
        assertEquals("Esperando tu voz", ScreenModel.from(ui).me.mic)
        assertEquals("Transmitiendo", ScreenModel.from(ui.copy(voiceDetected = true)).me.mic)
        assertEquals("Silenciado", ScreenModel.from(ui.copy(voiceDetected = true, userMuted = true)).me.mic)
    }

    @Test
    fun batteries() {
        val m = ScreenModel.from(connected.copy(battery = BatteryLevels(80, null)))
        assertEquals("80 %", ScreenModel.batteryText(m.me.phoneBattery))
        assertEquals("no disponible", ScreenModel.batteryText(m.me.headsetBattery))
        assertTrue(ScreenModel.isLow(15))
        assertFalse(ScreenModel.isLow(16))
        assertFalse(ScreenModel.isLow(null))
    }

    @Test
    fun musicCardStates() {
        fun card(ui: MusicUi, on: Boolean = true) = MusicCard.from(ui, on)
        val ready = MusicState(tracks = listOf(Track("a", "Canción", 1, true, true)), currentId = "a")
        val base = MusicUi(state = ready, peerSupports = true)

        val empty = card(MusicUi(peerSupports = true))
        assertTrue(empty.canAdd)
        assertFalse(empty.canControl)

        val old = card(MusicUi(peerSupports = false))
        assertFalse(old.canAdd)
        assertTrue(old.subtitle.contains("actualizar"))

        assertEquals("En pausa", card(base).subtitle)
        assertEquals("Sonando", card(base.copy(state = ready.copy(playing = true, running = true))).subtitle)
        assertEquals("En pausa por una llamada", card(base.copy(state = ready.copy(playing = true, held = true))).subtitle)

        val copying = card(base.copy(state = ready.copy(playing = true), copyingId = "a", copyPercent = 45))
        assertEquals("Copiando al otro teléfono: 45 %", copying.subtitle)
        assertEquals(45, copying.copyPercent)
        assertNull(card(base.copy(copyingId = "otra", copyPercent = 45)).copyPercent)

        val broken = ready.copy(tracks = listOf(Track("a", "Canción", 1, error = "No se puede reproducir")))
        assertEquals("No se puede reproducir", card(base.copy(state = broken)).subtitle)

        // Con el enlace caído se puede controlar, pero no añadir.
        val offline = card(base, on = false)
        assertTrue(offline.canControl)
        assertFalse(offline.canAdd)
    }

    @Test
    fun stopNeedsConfirmationOnlyInALiveSession() {
        assertTrue(ScreenModel.from(connected).confirmStop)
        assertFalse(ScreenModel.from(connected.copy(session = SessionState.Signaling)).confirmStop)
        assertFalse(ScreenModel.from(connected.copy(session = SessionState.Failed)).confirmStop)
    }
}
