package com.interconn.moto.ui

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.LocaleList
import android.os.Looper
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import com.interconn.moto.service.IntercomService
import com.interconn.moto.service.IntercomStore
import com.interconn.moto.work.WorkService
import com.interconn.moto.work.WorkStore

/** Idioma de la app (design.md de idioma-y-descarga, D6). Lo guarda AppCompat; aquí no hay otra copia. */
enum class AppLanguage(val tag: String) {
    SYSTEM(""), SPANISH("es"), ENGLISH("en");

    companion object {
        val current: AppLanguage get() = of(AppCompatDelegate.getApplicationLocales().toLanguageTags())

        /** En los ajustes de Android se puede elegir también una variante, como es-CO. */
        fun of(tags: String): AppLanguage {
            val language = tags.substringBefore(',').substringBefore('-')
            return entries.firstOrNull { it.tag == language } ?: SYSTEM
        }

        /** Las pantallas abiertas se recrean solas. */
        fun choose(app: Context, language: AppLanguage) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.tag))
            // Desde Android 13 el sistema avisa a los servicios.
            if (Build.VERSION.SDK_INT >= 33) return
            // AppCompat guarda la elección en segundo plano y los servicios pueden necesitar leerla.
            Handler(Looper.getMainLooper()).postDelayed({
                if (IntercomStore.state.value.active) IntercomService.languageChanged(app)
                if (WorkStore.get(app).config.value.active) WorkService.languageChanged(app)
            }, SAVE_MS)
        }

        private const val SAVE_MS = 500L
    }
}

/**
 * Contexto con el idioma elegido, para los servicios: hasta Android 12, AppCompat solo se lo aplica
 * a las pantallas. Desde Android 13 lo hace el sistema.
 */
fun Context.inAppLanguage(): Context {
    if (Build.VERSION.SDK_INT >= 33) return this
    val chosen = AppCompatDelegate.getApplicationLocales()
    // Vacío también si Android reinició el servicio sin abrir ninguna pantalla: leer lo guardado.
    if (chosen.isEmpty) return ContextCompat.getContextForLanguage(this)
    val config = Configuration().apply { setLocales(LocaleList.forLanguageTags(chosen.toLanguageTags())) }
    return createConfigurationContext(config)
}
