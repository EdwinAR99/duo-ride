package com.interconn.moto.rtc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SdpMungerTest {

    // Recorte realista de un SDP de oferta de WebRTC (audio + datos en otra sección).
    private val offer = listOf(
        "v=0",
        "o=- 4611731400430051336 2 IN IP4 127.0.0.1",
        "s=-",
        "t=0 0",
        "a=group:BUNDLE 0",
        "m=audio 9 UDP/TLS/RTP/SAVPF 111 63 9 0 8 13 110 126",
        "c=IN IP4 0.0.0.0",
        "a=mid:0",
        "a=sendrecv",
        "a=rtpmap:111 opus/48000/2",
        "a=rtcp-fb:111 transport-cc",
        "a=fmtp:111 minptime=10;useinbandfec=1",
        "a=rtpmap:63 red/48000/2",
        "a=rtpmap:9 G722/8000",
        "m=application 9 UDP/DTLS/SCTP webrtc-datachannel",
        "a=mid:1",
    ).joinToString("\r\n", postfix = "\r\n")

    private fun lines(sdp: String) = sdp.split("\r\n")
    private fun fmtpParams(sdp: String): Map<String, String> =
        lines(sdp).single { it.startsWith("a=fmtp:111 ") }.removePrefix("a=fmtp:111 ")
            .split(';').associate { it.substringBefore('=') to it.substringAfter('=') }

    @Test
    fun setsVoiceParametersOnOpus() {
        val params = fmtpParams(SdpMunger.tuneOpus(offer))
        assertEquals("1", params["usedtx"])
        assertEquals("1", params["useinbandfec"])
        assertEquals("0", params["stereo"])
        assertEquals("16000", params["maxplaybackrate"])
        assertEquals(SdpMunger.MAX_AVERAGE_BITRATE.toString(), params["maxaveragebitrate"])
        assertEquals("10", params["minptime"])
    }

    @Test
    fun overridesExistingValuesWithoutDuplicates() {
        val withDtxOff = offer.replace("a=fmtp:111 minptime=10;useinbandfec=1", "a=fmtp:111 usedtx=0;stereo=1")
        val params = fmtpParams(SdpMunger.tuneOpus(withDtxOff))
        assertEquals("1", params["usedtx"])
        assertEquals("0", params["stereo"])
        val fmtp = lines(SdpMunger.tuneOpus(withDtxOff)).single { it.startsWith("a=fmtp:111 ") }
        assertEquals(1, Regex("usedtx=").findAll(fmtp).count())
    }

    @Test
    fun addsFmtpWhenMissing() {
        val noFmtp = offer.replace("a=fmtp:111 minptime=10;useinbandfec=1\r\n", "")
        assertEquals("1", fmtpParams(SdpMunger.tuneOpus(noFmtp))["usedtx"])
    }

    @Test
    fun addsPtimeOnceInsideTheAudioSection() {
        val tuned = lines(SdpMunger.tuneOpus(offer))
        val ptimes = tuned.withIndex().filter { it.value.startsWith("a=ptime:") }
        assertEquals(1, ptimes.size)
        assertEquals("a=ptime:${SdpMunger.PTIME_MS}", ptimes[0].value)
        val audioStart = tuned.indexOfFirst { it.startsWith("m=audio") }
        val dataStart = tuned.indexOfFirst { it.startsWith("m=application") }
        assertTrue(ptimes[0].index in (audioStart + 1) until dataStart)
    }

    @Test
    fun isIdempotent() {
        val once = SdpMunger.tuneOpus(offer)
        assertEquals(once, SdpMunger.tuneOpus(once))
    }

    @Test
    fun preservesLineEndingsAndOtherLines() {
        val tuned = SdpMunger.tuneOpus(offer)
        assertTrue(tuned.endsWith("\r\n"))
        assertTrue(!tuned.replace("\r\n", "").contains('\n'))
        listOf("a=rtpmap:9 G722/8000", "a=mid:1", "a=rtcp-fb:111 transport-cc").forEach {
            assertTrue(it, lines(tuned).contains(it))
        }
    }

    @Test
    fun leavesSdpWithoutOpusUntouched() {
        val noOpus = "v=0\r\nm=audio 9 RTP/AVP 0\r\na=rtpmap:0 PCMU/8000\r\n"
        assertEquals(noOpus, SdpMunger.tuneOpus(noOpus))
    }
}
