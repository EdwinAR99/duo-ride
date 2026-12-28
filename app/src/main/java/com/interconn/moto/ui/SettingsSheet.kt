package com.interconn.moto.ui

import android.content.ClipData
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.FileProvider
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import com.interconn.moto.BuildConfig
import com.interconn.moto.R
import com.interconn.moto.audio.VoiceGate.Sensitivity
import com.interconn.moto.databinding.SheetSettingsBinding
import com.interconn.moto.diag.DiagLog
import com.interconn.moto.service.IntercomStore
import com.interconn.moto.service.SettingsStore
import com.interconn.moto.update.CheckState
import com.interconn.moto.update.UpdateRules
import com.interconn.moto.update.UpdateSheet
import com.interconn.moto.update.UpdateState
import com.interconn.moto.update.Updater
import com.interconn.moto.work.WorkStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
        bindUpdates(b)
        bindDiagnostics(b)
    }

    private fun bindDiagnostics(b: SheetSettingsBinding) {
        val context = b.root.context
        val log = DiagLog.get(context)
        val copy = DiagLog.sharedCopy(context)
        fun show(text: Int) {
            b.diagStatus.isVisible = true
            b.diagStatus.setText(text)
        }
        b.diagShareButton.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                val ready = withContext(Dispatchers.IO) { runCatching { log.export(copy).get() }.getOrDefault(false) }
                if (!ready) return@launch show(R.string.diag_empty)
                val uri = FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.diagnostico", copy)
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                send.clipData = ClipData.newRawUri(null, uri)
                startActivity(Intent.createChooser(send, getString(R.string.diag_share)))
            }
        }
        b.diagClearButton.setOnClickListener {
            MaterialAlertDialogBuilder(context)
                .setTitle(R.string.diag_clear_title)
                .setMessage(R.string.diag_clear_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.diag_clear_confirm) { _, _ ->
                    log.clear(copy)
                    show(R.string.diag_cleared)
                }
                .show()
        }
    }

    private fun bindUpdates(b: SheetSettingsBinding) {
        val updater = Updater.get(b.root.context)
        b.updateInstalled.text = getString(R.string.update_installed, BuildConfig.VERSION_NAME)
        b.updateAutoSwitch.isEnabled = Updater.ENABLED
        b.updateAutoSwitch.isChecked = updater.state.value.auto
        b.updateAutoSwitch.setOnCheckedChangeListener { _, on -> updater.setAuto(on) }
        b.updateCheckButton.setOnClickListener {
            if (updater.state.value.release == null) return@setOnClickListener updater.check(manual = true)
            if (parentFragmentManager.findFragmentByTag(UpdateSheet.TAG) == null) {
                UpdateSheet().show(parentFragmentManager, UpdateSheet.TAG)
            }
            dismiss()
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(updater.state, IntercomStore.state, WorkStore.get(b.root.context).config) { s, intercom, work ->
                    s to UpdateRules.canAct(intercom.active, work.active)
                }.collect { (s, free) -> renderUpdates(b, s, free) }
            }
        }
    }

    private fun renderUpdates(b: SheetSettingsBinding, s: UpdateState, free: Boolean) {
        b.updateCheckButton.isEnabled = Updater.ENABLED && free && s.check != CheckState.CHECKING
        b.updateCheckButton.text = s.release?.let { getString(R.string.update_see, it.versionName) }
            ?: getString(R.string.update_check)
        val status = when {
            !Updater.ENABLED -> R.string.update_dev_build
            !free -> R.string.update_busy
            s.check == CheckState.CHECKING -> R.string.update_checking
            s.check == CheckState.UP_TO_DATE -> R.string.update_up_to_date
            s.check == CheckState.FAILED -> R.string.update_check_failed
            else -> null
        }?.let(::getString).orEmpty()
        b.updateCheckStatus.isVisible = status.isNotEmpty()
        if (b.updateCheckStatus.text.toString() != status) b.updateCheckStatus.text = status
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
