package com.interconn.moto.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.interconn.moto.R

/** Abre [url] en el navegador. Si no hay ninguno, muestra la dirección para copiarla o abrirla en otro sitio. */
fun Context.openLink(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (e: ActivityNotFoundException) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.link_no_browser)
            .setMessage(url)
            .setPositiveButton(R.string.understood, null)
            .show()
    }
}
