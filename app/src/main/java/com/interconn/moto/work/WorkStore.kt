package com.interconn.moto.work

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class WorkRole {
    /** Comparte las capturas y su punto de acceso. */
    WORK,
    /** Va en el soporte: recibe las capturas y navega. */
    BIKE,
}

/** @param active el teléfono de la moto está recibiendo. En el de trabajo es siempre falso. */
data class WorkConfig(val role: WorkRole? = null, val key: WorkKey? = null, val active: Boolean = false) {
    val linked: Boolean get() = role != null && key != null
}

/** Datos del modo trabajo, en un archivo propio: el intercom no los lee ni los comparte. */
class WorkStore internal constructor(private val prefs: SharedPreferences) {

    private val _config = MutableStateFlow(load())
    val config: StateFlow<WorkConfig> = _config.asStateFlow()

    /** Cambiar de rol deshace el vínculo: la clave la crea un teléfono y la escanea el otro. */
    fun setRole(role: WorkRole) {
        if (role != _config.value.role) save(WorkConfig(role))
    }

    /** Sustituye la clave anterior, que deja de servir. */
    fun setKey(key: WorkKey) = save(_config.value.copy(key = key))

    fun setActive(active: Boolean) {
        val c = _config.value
        save(c.copy(active = active && c.linked && c.role == WorkRole.BIKE))
    }

    @Synchronized
    private fun save(new: WorkConfig) {
        if (new == _config.value) return
        prefs.edit()
            .putString(ROLE, new.role?.name)
            .putString(KEY, new.key?.encode())
            .putBoolean(ACTIVE, new.active)
            .apply()
        _config.value = new
    }

    private fun load() = WorkConfig(
        role = prefs.getString(ROLE, null)?.let { name -> WorkRole.entries.firstOrNull { it.name == name } },
        key = prefs.getString(KEY, null)?.let(WorkKey::decode),
        active = prefs.getBoolean(ACTIVE, false),
    )

    companion object {
        private const val ROLE = "role"
        private const val KEY = "key"
        private const val ACTIVE = "active"

        @Volatile private var instance: WorkStore? = null

        fun get(context: Context): WorkStore = instance ?: synchronized(this) {
            instance ?: WorkStore(
                context.applicationContext.getSharedPreferences("work", Context.MODE_PRIVATE),
            ).also { instance = it }
        }
    }
}
