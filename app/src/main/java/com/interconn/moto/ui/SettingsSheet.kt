package com.interconn.moto.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import com.interconn.moto.R
import com.interconn.moto.audio.VoiceGate.Sensitivity
import com.interconn.moto.databinding.SheetSettingsBinding
import com.interconn.moto.service.SettingsStore
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Panel de ajustes. Cada cambio se guarda y se aplica al momento. */
class SettingsSheet : BottomSheetDialogFragment() {

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        SheetSettingsBinding.inflate(inflater, container, false).root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = SheetSettingsBinding.bind(view)
        val store = SettingsStore.get(view.context)
        bindVolume(b.volumeSlider, b.volumeLabel, viewLifecycleOwner)

        val buttons = mapOf(
            Sensitivity.LOW to b.sensitivityLow,
            Sensitivity.MEDIUM to b.sensitivityMedium,
            Sensitivity.HIGH to b.sensitivityHigh,
        )
        val saved = store.settings.value
        b.voiceSwitch.isChecked = saved.voiceActivation
        b.buttonSwitch.isChecked = saved.headsetButton
        b.sensitivityGroup.check(buttons.getValue(saved.sensitivity).id)
        fun enableSensitivity(on: Boolean) = buttons.values.forEach { it.isEnabled = on }
        enableSensitivity(saved.voiceActivation)

        b.voiceSwitch.setOnCheckedChangeListener { _, on ->
            store.update { it.copy(voiceActivation = on) }
            enableSensitivity(on)
        }
        b.sensitivityGroup.addOnButtonCheckedListener { _, id, checked ->
            val chosen = buttons.entries.firstOrNull { it.value.id == id }?.key
            if (checked && chosen != null) store.update { it.copy(sensitivity = chosen) }
        }
        b.buttonSwitch.setOnCheckedChangeListener { _, on ->
            if (on != store.settings.value.headsetButton) {
                store.update { it.copy(headsetButton = on) }
                if (on) {
                    MaterialAlertDialogBuilder(view.context)
                        .setMessage(R.string.headset_button_warning)
                        .setPositiveButton(R.string.understood, null)
                        .show()
                }
            }
        }
    }

    companion object {
        const val TAG = "settings"
    }
}

/** Lo mismo que [bindVolume] para la música; lo usan la pantalla de sesión y la lista. */
fun bindMusicVolume(slider: Slider, label: TextView, owner: LifecycleOwner) {
    val store = SettingsStore.get(slider.context)
    slider.isSaveEnabled = false
    slider.addOnChangeListener { _, value, fromUser ->
        if (fromUser) store.update { it.copy(musicVolume = value.roundToInt()) }
    }
    owner.lifecycleScope.launch {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            store.settings.collect {
                label.text = label.context.getString(R.string.music_volume, it.musicVolume)
                // El deslizador solo admite pasos de 5.
                val stepped = (it.musicVolume / 5f).roundToInt() * 5f
                if (slider.value != stepped) slider.value = stepped
            }
        }
    }
}

/** Une un deslizador con el volumen guardado; lo usan la pantalla de sesión y los ajustes. */
fun bindVolume(slider: Slider, label: TextView, owner: LifecycleOwner) {
    val store = SettingsStore.get(slider.context)
    // Se guarda en el propio ajuste, no en el estado de la vista.
    slider.isSaveEnabled = false
    slider.addOnChangeListener { _, value, fromUser ->
        if (fromUser) store.update { it.copy(peerVolume = value.roundToInt()) }
    }
    owner.lifecycleScope.launch {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            store.settings.collect {
                label.text = label.context.getString(R.string.peer_volume, it.peerVolume)
                // El deslizador solo admite pasos de 10.
                val stepped = (it.peerVolume / 10f).roundToInt() * 10f
                if (slider.value != stepped) slider.value = stepped
            }
        }
    }
}
