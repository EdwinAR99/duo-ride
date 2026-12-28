package com.interconn.moto.music

import androidx.annotation.StringRes
import com.interconn.moto.R
import com.interconn.moto.ui.UiText
import com.interconn.moto.ui.uiText

/**
 * Por qué no se puede usar una canción. Viaja entre los teléfonos con código y texto: las versiones
 * nuevas traducen el código; las anteriores a la 0.9.0 solo conocen el texto, en español.
 */
data class MusicError(val reason: Reason?, val text: String) {
    constructor(reason: Reason) : this(reason, reason.spanish)

    /** [spanish] es parte del protocolo, no de la pantalla: no se traduce. */
    enum class Reason(@StringRes val label: Int, val spanish: String) {
        UNPLAYABLE(R.string.music_error_unplayable, "No se puede reproducir"),
        NO_ROOM(R.string.music_error_no_room, "Falta espacio en un teléfono"),
        UNAVAILABLE(R.string.music_error_unavailable, "Ya no está disponible"),
        UNREADABLE(R.string.music_error_unreadable, "No se puede leer"),
        FULL(R.string.music_error_full, "La lista está llena (50)"),
        TOO_BIG(R.string.music_error_too_big, "Ocupa más de 200 MB"),
    }

    val label: UiText get() = reason?.let { uiText(it.label) } ?: UiText.Plain(text)

    companion object {
        /** Un código desconocido viene de una versión más nueva: queda su texto. */
        fun of(code: String?, text: String) = MusicError(Reason.entries.firstOrNull { it.name == code }, text)
    }
}
