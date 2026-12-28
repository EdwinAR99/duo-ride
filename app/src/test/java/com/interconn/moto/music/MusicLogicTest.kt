package com.interconn.moto.music

import com.interconn.moto.music.MusicCommand.HOLD
import com.interconn.moto.music.MusicCommand.NEXT
import com.interconn.moto.music.MusicCommand.PAUSE
import com.interconn.moto.music.MusicCommand.PLAY
import com.interconn.moto.music.MusicCommand.PREVIOUS
import com.interconn.moto.music.MusicCommand.REMOVE
import com.interconn.moto.music.MusicCommand.STOP
import com.interconn.moto.music.MusicCommand.UNHOLD
import com.interconn.moto.signaling.SignalingMessage
import com.interconn.moto.ui.UiText
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedPlaylistTest {
    private val lead = SharedPlaylist.LEAD_MS

    private fun list(vararg ids: String, ready: Boolean = true) = SharedPlaylist().also { p ->
        ids.forEach { p.add(Track(it, "Canción $it", 1000, ready, ready), 0) }
    }
    private fun SharedPlaylist.cmd(c: MusicCommand, id: String? = null, now: Long = 0, from: Side = Side.HOST) =
        command(c, id, from, now)

    @Test
    fun addKeepsOrderAndEnforcesLimits() {
        val p = list("a", "b", "c")
        assertEquals(listOf("a", "b", "c"), p.state.tracks.map { it.id })
        assertEquals("a", p.state.currentId)
        assertFalse(p.state.playing)
        assertEquals(SharedPlaylist.AddResult.DUPLICATE, p.add(Track("a", "", 1), 0))
        assertEquals(SharedPlaylist.AddResult.TOO_BIG, p.add(Track("x", "", SharedPlaylist.MAX_BYTES + 1), 0))
        repeat(47) { assertEquals(SharedPlaylist.AddResult.ADDED, p.add(Track("n$it", "", 1), 0)) }
        assertEquals(SharedPlaylist.AddResult.FULL, p.add(Track("z", "", 1), 0))
    }

    @Test
    fun startsOnlyWhenBothHaveIt() {
        val p = list("a", ready = false)
        p.cmd(PLAY)
        assertTrue(p.state.playing)
        assertFalse(p.state.running)
        p.setHas("a", Side.HOST, 100)
        assertFalse(p.state.running)
        p.setHas("a", Side.GUEST, 1_000)
        assertTrue(p.state.running)
        assertEquals(1_000 + lead, p.state.atMs)
        assertEquals(0, p.state.positionAt(1_000))
        assertEquals(500, p.state.positionAt(1_500 + lead))
    }

    @Test
    fun pauseKeepsThePointAndResumeContinues() {
        val p = list("a")
        p.cmd(PLAY)
        p.cmd(PAUSE, now = 10_000 + lead, from = Side.GUEST)
        assertEquals(10_000, p.state.positionAt(99_999))
        p.cmd(PLAY, now = 20_000)
        assertEquals(11_000, p.state.positionAt(21_000 + lead))
        p.cmd(STOP, now = 30_000)
        assertEquals(0, p.state.positionMs)
        assertFalse(p.state.playing)
    }

    @Test
    fun otherChangesDoNotMoveTheTimeline() {
        val p = list("a")
        p.cmd(PLAY)
        val before = p.state
        p.add(Track("b", "", 1), 5_000)
        assertEquals(before.atMs, p.state.atMs)
        assertEquals(before.positionMs, p.state.positionMs)
        val rev = p.state.rev
        p.cmd(PLAY, now = 6_000)
        assertEquals("sin cambios no hay revisión nueva", rev, p.state.rev)
    }

    @Test
    fun simultaneousNextSkipsOnlyOne() {
        val p = list("a", "b", "c")
        p.cmd(PLAY)
        p.cmd(NEXT, "a", 1_000, Side.HOST)
        p.cmd(NEXT, "a", 1_010, Side.GUEST)
        assertEquals("b", p.state.currentId)
        p.completed("a", 1_020)
        assertEquals("b", p.state.currentId)
        assertEquals(0, p.state.positionMs)
        assertTrue(p.state.running)
    }

    @Test
    fun previousRestartsOrGoesBack() {
        val p = list("a", "b")
        p.cmd(PLAY, "b")
        p.cmd(PREVIOUS, "b", 10_000)
        assertEquals("b", p.state.currentId)
        assertEquals(0, p.state.positionAt(10_000))
        assertEquals(10_000 + lead, p.state.atMs)
        p.cmd(PREVIOUS, "b", 11_000)
        assertEquals("a", p.state.currentId)
    }

    @Test
    fun endOfListStopsAtTheBeginning() {
        val p = list("a", "b")
        p.cmd(PLAY, "b")
        p.completed("b", 9_000)
        assertEquals("a", p.state.currentId)
        assertFalse(p.state.playing)
    }

    @Test
    fun unplayableTracksAreSkipped() {
        val p = list("a", "b", "c")
        p.cmd(PLAY)
        p.fail("b", MusicError.Reason.UNPLAYABLE, 10)
        p.completed("a", 1_000)
        assertEquals("c", p.state.currentId)
        p.fail("c", MusicError.Reason.UNPLAYABLE, 2_000)
        assertFalse(p.state.playing)
        assertEquals("a", p.state.currentId)
        p.cmd(PLAY, "b", 3_000)
        assertEquals("a", p.state.currentId)
    }

    @Test
    fun removeCurrentMovesOn() {
        val p = list("a", "b")
        p.cmd(PLAY)
        p.cmd(REMOVE, "a", 1_000)
        assertEquals("b", p.state.currentId)
        assertTrue(p.state.running)
        p.cmd(REMOVE, "b", 2_000)
        assertNull(p.state.currentId)
        assertFalse(p.state.playing)
    }

    @Test
    fun callsHoldUntilBothAreFree() {
        val p = list("a")
        p.cmd(PLAY)
        p.cmd(HOLD, now = 5_000 + lead, from = Side.GUEST)
        assertFalse(p.state.running)
        assertTrue(p.state.playing)
        p.cmd(HOLD, now = 6_000, from = Side.HOST)
        p.cmd(UNHOLD, now = 7_000, from = Side.GUEST)
        assertFalse(p.state.running)
        p.cmd(UNHOLD, now = 8_000, from = Side.HOST)
        assertTrue(p.state.running)
        assertEquals(5_000, p.state.positionMs)
    }

    @Test
    fun linkLossKeepsPlaying() {
        val p = list("a")
        p.add(Track("b", "", 1, hostHas = true, guestHas = false), 0)
        p.cmd(PLAY)
        val at = p.state.atMs
        p.setPeerConnected(false, 5_000)
        assertTrue(p.state.running)
        assertEquals(at, p.state.atMs)
        // Sin enlace, el anfitrión pasa a la siguiente aunque el otro no la tenga...
        p.completed("a", 9_000)
        assertEquals("b", p.state.currentId)
        assertTrue(p.state.running)
        // ...y al reconectar no se detiene.
        p.setPeerConnected(true, 12_000)
        assertTrue(p.state.running)
    }

    @Test
    fun guestAloneUsesOnlyItsFiles() {
        val host = list("a")
        host.add(Track("b", "", 1, hostHas = true, guestHas = false), 0)
        host.add(Track("c", "", 1, hostHas = true, guestHas = true), 0)
        host.cmd(PLAY)
        val guest = SharedPlaylist(host.state, solo = Side.GUEST)
        assertTrue(guest.state.running)
        guest.completed("a", 9_000)
        assertEquals("c", guest.state.currentId)
        assertTrue(guest.state.running)
    }

    @Test
    fun guestInventoryAfterRestart() {
        val p = SharedPlaylist()
        p.add(Track("propia", "", 1, hostHas = true, guestHas = true), 0)
        p.add(Track("suya", "", 1, hostHas = false, guestHas = true), 0)
        p.guestInventory(emptySet(), emptySet(), 10)
        assertFalse(p.state.tracks[0].guestHas)
        assertNull(p.state.tracks[0].error)
        assertEquals(MusicError(MusicError.Reason.UNAVAILABLE), p.state.tracks[1].error)
    }
}

class ClockSyncTest {
    @Test
    fun symmetricDelayIsExact() {
        val c = ClockSync()
        assertNull(c.offsetMs)
        c.add(sentMs = 1_000, hostMs = 51_010, receivedMs = 1_020)
        assertEquals(50_000L, c.offsetMs)
    }

    @Test
    fun usesTheFastestSample() {
        val c = ClockSync()
        c.add(1_000, 51_390, 1_400) // ida lenta: error de 190 ms
        c.add(2_000, 52_005, 2_010)
        c.add(3_000, 53_010, 3_300) // vuelta lenta
        assertEquals(50_000L, c.offsetMs)
    }

    @Test
    fun ignoresImpossibleSamplesAndForgetsOldOnes() {
        val c = ClockSync()
        c.add(5_000, 1, 4_000)
        c.add(0, 1, 10_000)
        assertNull(c.offsetMs)
        c.add(0, 1_000, 0)
        repeat(ClockSync.MAX_SAMPLES) { c.add(100, 2_105, 110) }
        assertEquals(2_000L, c.offsetMs)
    }

    @Test
    fun syncDecisions() {
        assertEquals(SyncAction.NONE, decideSync(false, false, 0, 500))
        assertEquals(SyncAction.PAUSE, decideSync(false, true, 0, 0))
        assertEquals(SyncAction.START, decideSync(true, false, 0, 0))
        assertEquals(SyncAction.NONE, decideSync(true, true, 1_000, 1_075))
        assertEquals(SyncAction.CORRECT, decideSync(true, true, 1_000, 1_076))
        assertEquals(SyncAction.CORRECT, decideSync(true, true, 1_200, 1_000))
    }
}

class MusicMessageCodecTest {
    private fun roundTrip(m: SignalingMessage) = assertEquals(m, SignalingMessage.decode(SignalingMessage.encode(m)))

    @Test
    fun roundTrips() {
        val state = MusicState(
            7, listOf(Track("a", "Título \"raro\"\nñ", 10, true, false), Track("b", "B", 20, error = MusicError(MusicError.Reason.NO_ROOM))),
            "a", playing = true, running = false, held = true, positionMs = 5, atMs = 99,
        )
        listOf(
            SignalingMessage.MusicPort(40_000), SignalingMessage.MusicSync(state), SignalingMessage.MusicSync(MusicState()),
            SignalingMessage.MusicAdd("a", "t", 5), SignalingMessage.MusicRejected("a", MusicError(MusicError.Reason.FULL), "t"),
            SignalingMessage.MusicReady("a"), SignalingMessage.MusicReady("a", MusicError(MusicError.Reason.UNPLAYABLE)),
            SignalingMessage.MusicInventory(setOf("a"), setOf("a", "b")), SignalingMessage.MusicInventory(emptySet(), emptySet()),
            SignalingMessage.MusicRequest(PLAY), SignalingMessage.MusicRequest(REMOVE, "a"),
            SignalingMessage.ClockPing(1), SignalingMessage.ClockPong(1, 2),
            SignalingMessage.PeerState(false, false, false, music = true),
        ).forEach(::roundTrip)
    }

    /** Las versiones anteriores a la 0.9.0 leen y escriben solo el texto, en español. */
    @Test
    fun errorsReachOlderPhonesAsText() {
        fun json(m: SignalingMessage) = JSONObject(SignalingMessage.encode(m))
        val full = MusicError(MusicError.Reason.FULL)
        assertEquals("La lista está llena (${SharedPlaylist.MAX_TRACKS}): t", json(SignalingMessage.MusicRejected("a", full, "t")).getString("reason"))
        assertEquals("No se puede reproducir", json(SignalingMessage.MusicReady("a", MusicError(MusicError.Reason.UNPLAYABLE))).getString("error"))
        val state = MusicState(tracks = listOf(Track("a", "t", 1, error = MusicError(MusicError.Reason.UNAVAILABLE))))
        assertEquals("Ya no está disponible", json(SignalingMessage.MusicSync(state)).getJSONArray("tracks").getJSONObject(0).getString("error"))
    }

    @Test
    fun errorsFromOlderPhonesAreShownAsTheyCome() {
        val rejected = SignalingMessage.decode("""{"t":"mrej","id":"a","reason":"La lista está llena (50): t"}""")
        assertEquals(SignalingMessage.MusicRejected("a", MusicError(null, "La lista está llena (50): t"), ""), rejected)
        val ready = SignalingMessage.decode("""{"t":"mready","id":"a","error":"Falta espacio"}""") as SignalingMessage.MusicReady
        assertEquals(UiText.Plain("Falta espacio"), ready.error!!.label)
        // Un motivo que aún no existe, de una versión más nueva.
        val newer = SignalingMessage.decode("""{"t":"mready","id":"a","error":"Otro motivo","code":"NUEVO"}""") as SignalingMessage.MusicReady
        assertEquals(UiText.Plain("Otro motivo"), newer.error!!.label)
    }

    @Test
    fun oldAndInvalidMessages() {
        val v2 = """{"t":"state","muted":false,"inCall":false,"noHeadset":false,"phoneBat":50}"""
        assertFalse((SignalingMessage.decode(v2) as SignalingMessage.PeerState).music)
        assertNull(SignalingMessage.decode("""{"t":"mport","port":0}"""))
        assertNull(SignalingMessage.decode("""{"t":"mreq","cmd":"BORRAR_TODO"}"""))
        assertNull(SignalingMessage.decode("""{"t":"mstate","rev":1}"""))
    }
}
