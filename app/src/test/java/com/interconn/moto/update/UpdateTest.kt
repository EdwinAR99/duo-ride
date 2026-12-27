package com.interconn.moto.update

import com.interconn.moto.service.IntercomUiState
import com.interconn.moto.service.PeerStatus
import com.interconn.moto.service.Role
import com.interconn.moto.session.SessionState
import com.interconn.moto.signaling.SignalingMessage
import com.interconn.moto.ui.ScreenModel
import com.interconn.moto.work.FakePrefs
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UpdateTest {
    @get:Rule val folder = TemporaryFolder()

    // SHA-256 de "abc".
    private val abc = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    private val release = ReleaseInfo(10, "0.8.0", 3, abc, "Novedades")

    private fun with(key: String, value: Any?) =
        ReleaseInfo.decode(JSONObject(release.encode()).put(key, value).toString())

    // -------------------------------------------------------------- version.json

    @Test
    fun readsAValidRelease() {
        assertEquals(release, ReleaseInfo.decode(release.encode()))
        assertEquals(
            "https://github.com/EdwinAR99/intercom-moto/releases/download/v0.8.0/intercom-moto.apk", release.apkUrl,
        )
        assertEquals(release, with("sha256", abc.uppercase()))
        assertEquals("campos futuros", release, with("otro", 1))
    }

    @Test
    fun rejectsMissingOrInvalidFields() {
        for (key in listOf("versionCode", "versionName", "size", "sha256", "notes")) {
            assertNull(key, ReleaseInfo.decode(JSONObject(release.encode()).apply { remove(key) }.toString()))
        }
        for (name in listOf("0.8", "v0.8.0", "0.8.0/../../x", "0.8.0-beta", "")) assertNull(name, with("versionName", name))
        assertNull(with("versionCode", 0))
        assertNull(with("size", 0))
        assertNull(with("size", 501L * 1024 * 1024))
        assertNull(with("sha256", "abc"))
        assertNull(ReleaseInfo.decode("<html>404</html>"))
    }

    @Test
    fun rejectsAHugeFile() {
        assertNull(with("notes", "x".repeat(ReleaseInfo.MAX_JSON_BYTES)))
        assertNull(ByteArray(101).inputStream().readAtMost(100))
        assertEquals("abc", "abc".byteInputStream().readAtMost(3))
    }

    // -------------------------------------------------------------- reglas

    @Test
    fun checksOnceADay() {
        val day = UpdateRules.CHECK_EVERY_MS
        val now = 100 * day
        assertTrue("nunca comprobado", UpdateRules.autoCheckDue(true, 0, now))
        assertFalse(UpdateRules.autoCheckDue(true, now - day + 1, now))
        assertTrue(UpdateRules.autoCheckDue(true, now - day, now))
        assertTrue("reloj atrasado", UpdateRules.autoCheckDue(true, now + 1, now))
        assertFalse("apagada", UpdateRules.autoCheckDue(false, 0, now))
    }

    @Test
    fun onlyNewerVersionsAreOffered() {
        assertTrue(UpdateRules.isNewer(release, 9))
        assertFalse(UpdateRules.isNewer(release, 10))
        assertFalse(UpdateRules.isNewer(release, 11))
    }

    @Test
    fun neverInterruptsAnActiveMode() {
        assertTrue(UpdateRules.canAct(intercomActive = false, workActive = false))
        assertFalse(UpdateRules.canAct(intercomActive = true, workActive = false))
        assertFalse(UpdateRules.canAct(intercomActive = false, workActive = true))
    }

    @Test
    fun detectsDamagedDownloads() {
        fun file(text: String) = folder.newFile().apply { writeText(text) }
        assertTrue(UpdateRules.matches(file("abc"), release))
        assertFalse("alterado", UpdateRules.matches(file("abd"), release))
        assertFalse("incompleto", UpdateRules.matches(file("ab"), release))
        assertFalse("no existe", UpdateRules.matches(folder.root.resolve("nada"), release))
    }

    @Test
    fun storeSurvivesRestart() {
        val prefs = FakePrefs()
        UpdateStore(prefs).run {
            assertTrue("encendida por defecto", auto)
            assertNull(downloadId)
            assertNull(release)
            auto = false
            lastCheckMs = 5
            downloadId = 0
            release = this@UpdateTest.release
        }
        UpdateStore(prefs).run {
            assertFalse(auto)
            assertEquals(5L, lastCheckMs)
            assertEquals(0L, downloadId)
            assertEquals(this@UpdateTest.release, release)
            downloadId = null
            release = null
            assertNull(downloadId)
            assertNull(release)
        }
    }

    // -------------------------------------------------------------- versión del compañero

    private fun notice(peer: Int?, session: SessionState = SessionState.Connected) = ScreenModel.from(
        IntercomUiState(role = Role.HOST, session = session, peer = PeerStatus(false, false, false, version = peer)),
        ownVersion = 10,
    ).versionNotice

    @Test
    fun saysWhichPhoneToUpdate() {
        assertNull(notice(10))
        assertTrue(notice(11)!!.contains("actualizar este teléfono"))
        assertTrue(notice(9)!!.contains("actualizarlo"))
        assertTrue("anterior a la 0.8.0", notice(null)!!.contains("actualizarlo"))
        assertNull("sin conexión", notice(9, SessionState.Failed))
    }

    @Test
    fun oldPeersDoNotReportTheirVersion() {
        val old = """{"t":"state","muted":true,"inCall":false,"noHeadset":false}"""
        assertEquals(SignalingMessage.PeerState(true, false, false), SignalingMessage.decode(old))
        assertFalse(SignalingMessage.encode(SignalingMessage.PeerState(true, false, false)).contains("ver"))
    }
}
