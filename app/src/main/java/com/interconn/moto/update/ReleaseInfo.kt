package com.interconn.moto.update

import org.json.JSONException
import org.json.JSONObject

/** Una versión publicada, tal como la describe su version.json (design.md de actualizaciones-github, D1). */
data class ReleaseInfo(
    val versionCode: Int,
    val versionName: String,
    /** Tamaño del APK en bytes. */
    val size: Long,
    val sha256: String,
    val notes: String,
) {
    /** Se construye aquí: el archivo no puede enviar la descarga a otro sitio. */
    val apkUrl: String get() = "$RELEASES/download/v$versionName/intercom-moto.apk"

    fun encode(): String = JSONObject()
        .put("versionCode", versionCode)
        .put("versionName", versionName)
        .put("size", size)
        .put("sha256", sha256)
        .put("notes", notes)
        .toString()

    companion object {
        private const val RELEASES = "https://github.com/EdwinAR99/intercom-moto/releases"
        const val LATEST_URL = "$RELEASES/latest/download/version.json"
        const val MAX_JSON_BYTES = 64 * 1024
        private const val MAX_APK_BYTES = 500L * 1024 * 1024
        private val NAME = Regex("""\d{1,4}\.\d{1,4}\.\d{1,4}""")
        private val SHA256 = Regex("[0-9a-f]{64}")

        /** Devuelve null si falta algo o un valor no es válido. */
        fun decode(text: String): ReleaseInfo? {
            if (text.toByteArray().size > MAX_JSON_BYTES) return null
            return try {
                val o = JSONObject(text)
                ReleaseInfo(
                    versionCode = o.getInt("versionCode"),
                    versionName = o.getString("versionName"),
                    size = o.getLong("size"),
                    sha256 = o.getString("sha256").lowercase(),
                    notes = o.getString("notes").trim(),
                ).takeIf {
                    it.versionCode > 0 && NAME.matches(it.versionName) &&
                        it.size in 1..MAX_APK_BYTES && SHA256.matches(it.sha256)
                }
            } catch (e: JSONException) {
                null
            }
        }
    }
}
