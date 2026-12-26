package com.interconn.moto.rtc

/**
 * Ajusta Opus en el SDP para voz por audífonos Bluetooth en modo llamada (HFP, máximo 16 kHz):
 * mono, bitrate bajo, DTX (casi no transmite en silencio), FEC y paquetes de 40 ms.
 * Más calidad no se oiría por el canal HFP y solo gastaría batería.
 */
object SdpMunger {
    const val MAX_AVERAGE_BITRATE = 24_000
    const val PTIME_MS = 40

    private val OPUS_PARAMS = linkedMapOf(
        "minptime" to "10",
        "useinbandfec" to "1",
        "usedtx" to "1",
        "stereo" to "0",
        "sprop-stereo" to "0",
        "maxplaybackrate" to "16000",
        "sprop-maxcapturerate" to "16000",
        "maxaveragebitrate" to MAX_AVERAGE_BITRATE.toString(),
    )

    private val OPUS_RTPMAP = Regex("""^a=rtpmap:(\d+) opus/48000(/\d+)?$""", RegexOption.IGNORE_CASE)

    fun tuneOpus(sdp: String): String {
        val eol = if (sdp.contains("\r\n")) "\r\n" else "\n"
        val trailingEol = sdp.endsWith(eol)
        val lines = sdp.split(eol).let { if (trailingEol) it.dropLast(1) else it }.toMutableList()

        val payloadType = lines.firstNotNullOfOrNull { OPUS_RTPMAP.matchEntire(it)?.groupValues?.get(1) }
            ?: return sdp

        // Rango de la sección m=audio que contiene Opus.
        val rtpmapIndex = lines.indexOfFirst { OPUS_RTPMAP.matchEntire(it)?.groupValues?.get(1) == payloadType }
        val sectionStart = (rtpmapIndex downTo 0).first { lines[it].startsWith("m=") }
        val sectionEnd = (rtpmapIndex + 1 until lines.size).firstOrNull { lines[it].startsWith("m=") } ?: lines.size

        val fmtpPrefix = "a=fmtp:$payloadType "
        val fmtpIndex = (sectionStart until sectionEnd).firstOrNull { lines[it].startsWith(fmtpPrefix) }
        if (fmtpIndex != null) {
            lines[fmtpIndex] = fmtpPrefix + mergeParams(lines[fmtpIndex].removePrefix(fmtpPrefix))
        } else {
            lines.add(rtpmapIndex + 1, fmtpPrefix + mergeParams(""))
        }

        // ptime a nivel de sección: sustituir si existe, añadir si no.
        val end = (rtpmapIndex + 1 until lines.size).firstOrNull { lines[it].startsWith("m=") } ?: lines.size
        val ptimeIndex = (sectionStart until end).firstOrNull { lines[it].startsWith("a=ptime:") }
        if (ptimeIndex != null) {
            lines[ptimeIndex] = "a=ptime:$PTIME_MS"
        } else {
            lines.add(end, "a=ptime:$PTIME_MS")
        }

        return lines.joinToString(eol) + if (trailingEol) eol else ""
    }

    private fun mergeParams(existing: String): String {
        val params = linkedMapOf<String, String>()
        existing.split(';').map { it.trim() }.filter { it.isNotEmpty() }.forEach { kv ->
            val i = kv.indexOf('=')
            if (i > 0) params[kv.substring(0, i).trim()] = kv.substring(i + 1).trim()
        }
        params.putAll(OPUS_PARAMS)
        return params.entries.joinToString(";") { "${it.key}=${it.value}" }
    }
}
