package com.interconn.moto.ui

import android.content.Context
import androidx.annotation.StringRes

/**
 * Texto para el usuario sin decidir todavía el idioma: lo usan las clases que no conocen Android
 * y lo convierte quien lo muestra.
 */
sealed interface UiText {
    fun resolve(context: Context): String

    /** Un recurso. Los argumentos pueden ser también [UiText]. */
    data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText {
        override fun resolve(context: Context): String =
            context.getString(id, *args.map { if (it is UiText) it.resolve(context) else it }.toTypedArray())
    }

    /** Lo que no se traduce: títulos de canciones y motivos de versiones anteriores. */
    data class Plain(val text: String) : UiText {
        override fun resolve(context: Context) = text
    }
}

fun uiText(@StringRes id: Int, vararg args: Any): UiText = UiText.Res(id, args.toList())
