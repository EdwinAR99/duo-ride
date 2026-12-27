package com.interconn.moto.update

import android.content.SharedPreferences

/** Lo que debe sobrevivir a cerrar la app: la versión ofrecida y su descarga. */
class UpdateStore(private val prefs: SharedPreferences) {
    /** Comprobación automática al abrir la app. */
    var auto: Boolean
        get() = prefs.getBoolean(AUTO, true)
        set(value) = prefs.edit().putBoolean(AUTO, value).apply()

    /** Última comprobación que funcionó. */
    var lastCheckMs: Long
        get() = prefs.getLong(LAST_CHECK, 0)
        set(value) = prefs.edit().putLong(LAST_CHECK, value).apply()

    var release: ReleaseInfo?
        get() = prefs.getString(RELEASE, null)?.let(ReleaseInfo::decode)
        set(value) = prefs.edit().putString(RELEASE, value?.encode()).apply()

    /** Identificador en DownloadManager, o null si no hay descarga. */
    var downloadId: Long?
        get() = prefs.getLong(DOWNLOAD, -1).takeIf { it >= 0 }
        set(value) = prefs.edit().putLong(DOWNLOAD, value ?: -1).apply()

    private companion object {
        const val AUTO = "auto"
        const val LAST_CHECK = "last_check"
        const val RELEASE = "release"
        const val DOWNLOAD = "download"
    }
}
