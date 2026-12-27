package com.interconn.moto.update

import java.io.File
import java.security.MessageDigest

/** Cuándo se puede buscar e instalar, y qué versión conviene actualizar (spec app-updates). */
object UpdateRules {
    const val CHECK_EVERY_MS = 24 * 60 * 60 * 1000L

    /** Un viaje o una jornada no se interrumpen. */
    fun canAct(intercomActive: Boolean, workActive: Boolean) = !intercomActive && !workActive

    fun autoCheckDue(auto: Boolean, lastCheckMs: Long, nowMs: Long): Boolean =
        // Si el reloj retrocedió, la última comprobación queda en el futuro: no esperar a alcanzarla.
        auto && (nowMs - lastCheckMs >= CHECK_EVERY_MS || lastCheckMs > nowMs)

    fun isNewer(release: ReleaseInfo, installedCode: Int) = release.versionCode > installedCode

    /** Aviso en la sesión, o null si coinciden. Antes de la 0.8.0 el compañero no informa de su versión. */
    fun versionNotice(own: Int, peer: Int?): String? = when {
        peer == null || peer < own -> "El otro teléfono tiene una versión anterior. Conviene actualizarlo al terminar la sesión."
        peer > own -> "El otro teléfono tiene una versión más nueva. Conviene actualizar este teléfono al terminar la sesión."
        else -> null
    }

    /** El archivo es el publicado: ni incompleto ni alterado. */
    fun matches(file: File, release: ReleaseInfo): Boolean {
        if (file.length() != release.size) return false
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) } == release.sha256
    }
}
