package com.interconn.moto.ui

import android.app.Activity
import android.view.View
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

/**
 * Deja sitio a las barras del sistema, al recorte de la cámara y al teclado. Con [header], el hueco
 * de arriba se lo queda la cabecera, para que su color llegue hasta el borde de la pantalla.
 */
fun View.padForSystemBars(header: View? = null) {
    val base = Insets.of(paddingLeft, paddingTop, paddingRight, paddingBottom)
    val headerTop = header?.paddingTop ?: 0
    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        val bars = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or
                WindowInsetsCompat.Type.ime(),
        )
        view.updatePadding(
            left = base.left + bars.left,
            top = base.top + if (header == null) bars.top else 0,
            right = base.right + bars.right,
            bottom = base.bottom + bars.bottom,
        )
        header?.updatePadding(top = headerTop + bars.top)
        WindowInsetsCompat.CONSUMED
    }
}

/** Iconos de la barra de estado oscuros o claros, según el color que tienen detrás. */
fun Activity.setStatusBarIconsFor(@ColorInt background: Int) {
    WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars =
        ColorUtils.calculateLuminance(background) > 0.4
}
