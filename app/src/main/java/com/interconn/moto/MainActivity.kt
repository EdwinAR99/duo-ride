package com.interconn.moto

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.zxing.BarcodeFormat
import com.interconn.moto.databinding.ActivityMainBinding
import com.interconn.moto.pairing.PairingPayload
import com.interconn.moto.service.IntercomService
import com.interconn.moto.service.IntercomStore
import com.interconn.moto.service.IntercomUiState
import com.interconn.moto.service.LastPartnerStore
import com.interconn.moto.service.Role
import com.interconn.moto.ui.PersonCard
import com.interconn.moto.ui.ScreenModel
import com.interconn.moto.ui.SettingsSheet
import com.interconn.moto.ui.Stage
import com.interconn.moto.ui.Tone
import com.interconn.moto.ui.bindVolume
import com.journeyapps.barcodescanner.BarcodeEncoder
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var lastPartner: LastPartnerStore
    private var renderedQr: String? = null
    /** Acción a ejecutar cuando se concedan los permisos. */
    private var pendingAction: (() -> Unit)? = null
    /** Error local (QR inválido, permisos) que se muestra por encima del mensaje del servicio. */
    private var localError: String? = null

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
            val action = pendingAction
            pendingAction = null
            if (!hasRequiredPermissions()) {
                showLocalError(getString(R.string.error_permissions))
            } else if (!locationReady()) {
                showLocalError(getString(R.string.error_location_off))
            } else {
                action?.invoke()
            }
        }

    private val scanLauncher = registerForActivityResult(ScanContract()) { result ->
        val text = result.contents ?: return@registerForActivityResult // cancelado
        val payload = PairingPayload.decode(text)
        if (payload == null) {
            showLocalError(getString(R.string.error_invalid_qr))
        } else {
            showLocalError(null)
            IntercomService.join(this, payload)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        lastPartner = LastPartnerStore(this)

        binding.hostButton.setOnClickListener {
            withPermissions { IntercomService.startHost(this) }
        }
        binding.joinButton.setOnClickListener {
            withPermissions { scanLauncher.launch(scanOptions()) }
        }
        binding.rejoinButton.setOnClickListener {
            val payload = lastPartner.load() ?: return@setOnClickListener
            withPermissions { IntercomService.join(this, payload) }
        }
        binding.muteButton.setOnClickListener { IntercomService.toggleMute(this) }
        binding.retryButton.setOnClickListener { IntercomService.retry(this) }
        binding.stopButton.setOnClickListener { onStopClicked() }
        binding.settingsButton.setOnClickListener {
            if (supportFragmentManager.findFragmentByTag(SettingsSheet.TAG) == null) {
                SettingsSheet().show(supportFragmentManager, SettingsSheet.TAG)
            }
        }
        binding.batteryButton.setOnClickListener { openBatterySettings() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                IntercomStore.state.collect { render(it) }
            }
        }
        bindVolume(binding.volumeSlider, binding.volumeLabel, this)
    }

    override fun onResume() {
        super.onResume()
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        binding.batteryCard.visibility =
            if (pm.isIgnoringBatteryOptimizations(packageName)) View.GONE else View.VISIBLE
        render(IntercomStore.state.value)
    }

    private fun render(ui: IntercomUiState) {
        val m = ScreenModel.from(ui)
        val home = m.stage == Stage.HOME
        val session = m.stage == Stage.SESSION

        renderStatus(m)
        val message = localError ?: ui.message
        binding.messageText.text = message
        binding.messageText.isVisible = !message.isNullOrEmpty()

        binding.homeIntro.isVisible = home
        binding.homeButtons.isVisible = home
        binding.rejoinButton.isVisible = home && lastPartner.load() != null
        renderQr(m.qr)

        binding.peopleCards.isVisible = session
        binding.volumePanel.isVisible = session
        if (session) {
            renderPerson(m.me, binding.meMic, binding.meHeadset, binding.mePhoneBattery, binding.meHeadsetBattery)
            renderPerson(m.peer, binding.peerMic, binding.peerHeadset, binding.peerPhoneBattery, binding.peerHeadsetBattery)
        }

        binding.muteButton.isVisible = m.canMute
        renderMute(m.muted)
        binding.retryButton.isVisible = m.canRetry
        binding.stopButton.isVisible = !home
        binding.stopButton.setText(if (m.stage == Stage.PAIRING) R.string.cancel else R.string.action_stop)
    }

    private fun renderStatus(m: ScreenModel) {
        val (icon, bg, fg) = when (m.tone) {
            Tone.IDLE -> Triple(R.drawable.ic_intercom, R.color.idle_bg, R.color.idle_text)
            Tone.OK -> Triple(R.drawable.ic_check, R.color.ok_bg, R.color.ok_text)
            Tone.BUSY -> Triple(R.drawable.ic_sync, R.color.busy_bg, R.color.busy_text)
            Tone.OFF -> Triple(R.drawable.ic_error, R.color.off_bg, R.color.off_text)
        }
        val color = getColor(fg)
        binding.statusCard.setCardBackgroundColor(getColor(bg))
        binding.statusIcon.setImageResource(icon)
        binding.statusIcon.imageTintList = ColorStateList.valueOf(color)
        // La región se anuncia al cambiar: no reescribir el mismo texto.
        if (binding.statusText.text.toString() != m.status) binding.statusText.text = m.status
        binding.statusText.setTextColor(color)
        binding.detailText.text = m.detail
        binding.detailText.setTextColor(color)
        binding.detailText.isVisible = m.detail.isNotEmpty()
    }

    private fun renderPerson(p: PersonCard?, mic: TextView, headset: TextView, phoneBat: TextView, headsetBat: TextView) {
        mic.text = p?.mic ?: getString(R.string.partner_unknown)
        val icon = if (p?.micOn == true) R.drawable.ic_mic else R.drawable.ic_mic_off
        mic.setCompoundDrawablesRelativeWithIntrinsicBounds(if (p == null) 0 else icon, 0, 0, 0)
        listOf(headset, phoneBat, headsetBat).forEach { it.isVisible = p != null }
        if (p == null) return
        headset.text = p.headset
        renderBattery(phoneBat, R.string.battery_phone, p.phoneBattery)
        renderBattery(headsetBat, R.string.battery_headset, p.headsetBattery)
    }

    private fun renderBattery(view: TextView, label: Int, level: Int?) {
        view.text = getString(label, ScreenModel.batteryText(level))
        val low = ScreenModel.isLow(level)
        view.setTypeface(null, if (low) Typeface.BOLD else Typeface.NORMAL)
        view.setTextColor(
            MaterialColors.getColor(
                view,
                if (low) androidx.appcompat.R.attr.colorError
                else com.google.android.material.R.attr.colorOnSurfaceVariant,
            ),
        )
    }

    private fun renderMute(muted: Boolean) {
        val fg = getColor(if (muted) R.color.off_text else R.color.on_brand)
        binding.muteButton.setText(if (muted) R.string.action_unmute else R.string.action_mute)
        binding.muteButton.setIconResource(if (muted) R.drawable.ic_mic_off else R.drawable.ic_mic)
        binding.muteButton.backgroundTintList =
            ColorStateList.valueOf(getColor(if (muted) R.color.off_bg else R.color.brand))
        binding.muteButton.setTextColor(fg)
        binding.muteButton.iconTint = ColorStateList.valueOf(fg)
    }

    private fun renderQr(qr: String?) {
        if (qr != null && qr != renderedQr) {
            binding.qrImage.setImageBitmap(BarcodeEncoder().encodeBitmap(qr, BarcodeFormat.QR_CODE, 720, 720))
            renderedQr = qr
        }
        binding.qrImage.isVisible = qr != null
        binding.qrHint.isVisible = qr != null
    }

    private fun onStopClicked() {
        if (!ScreenModel.from(IntercomStore.state.value).confirmStop) {
            IntercomService.stop(this)
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.stop_title)
            .setMessage(R.string.stop_message)
            .setNegativeButton(R.string.keep_talking, null)
            .setPositiveButton(R.string.action_stop) { _, _ -> IntercomService.stop(this) }
            .show()
    }

    private fun showLocalError(text: String?) {
        localError = text
        render(IntercomStore.state.value)
    }

    // ------------------------------------------------------------------ permisos

    private fun requiredPermissions(): List<String> = buildList {
        add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.NEARBY_WIFI_DEVICES)
        else add(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    /** Android pide la aproximada junto con la precisa (Android 10-12). */
    private fun companionPermissions(): List<String> =
        if (Build.VERSION.SDK_INT < 33) listOf(Manifest.permission.ACCESS_COARSE_LOCATION) else emptyList()

    /** Mejoran la experiencia, pero el intercom funciona sin ellos. */
    private fun optionalPermissions(): List<String> = buildList {
        if (Build.VERSION.SDK_INT >= 31) add(Manifest.permission.BLUETOOTH_CONNECT)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        add(Manifest.permission.READ_PHONE_STATE)
    }

    private fun granted(p: String) = ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

    private fun hasRequiredPermissions() = requiredPermissions().all(::granted)

    /** Android 10-12: Wi-Fi Direct no encuentra grupos con la ubicación apagada. */
    private fun locationReady(): Boolean {
        if (Build.VERSION.SDK_INT >= 33) return true
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return lm.isLocationEnabled
    }

    private fun withPermissions(action: () -> Unit) {
        showLocalError(null)
        val missing = (requiredPermissions() + companionPermissions() + optionalPermissions()).filterNot(::granted)
        if (missing.isEmpty()) {
            if (locationReady()) action() else showLocalError(getString(R.string.error_location_off))
        } else {
            pendingAction = action
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun scanOptions() = ScanOptions()
        .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
        .setPrompt(getString(R.string.scan_prompt))
        .setBeepEnabled(false)
        .setOrientationLocked(false)

    // ------------------------------------------------------------------ batería

    private fun openBatterySettings() {
        val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
        try {
            startActivity(direct)
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }
}
