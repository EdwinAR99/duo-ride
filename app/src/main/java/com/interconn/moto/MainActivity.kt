package com.interconn.moto

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.zxing.BarcodeFormat
import com.interconn.moto.audio.AudioRouter
import com.interconn.moto.databinding.ActivityMainBinding
import com.interconn.moto.pairing.PairingPayload
import com.interconn.moto.service.IntercomService
import com.interconn.moto.service.IntercomStore
import com.interconn.moto.service.IntercomUiState
import com.interconn.moto.service.LastPartnerStore
import com.interconn.moto.service.Role
import com.interconn.moto.session.SessionState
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
        binding.stopButton.setOnClickListener { IntercomService.stop(this) }
        binding.batteryButton.setOnClickListener { openBatterySettings() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                IntercomStore.state.collect { render(it) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        binding.batteryCard.visibility =
            if (pm.isIgnoringBatteryOptimizations(packageName)) View.GONE else View.VISIBLE
        render(IntercomStore.state.value)
    }

    private fun render(ui: IntercomUiState) {
        val active = ui.active
        binding.statusText.text = ui.statusText()
        binding.detailText.text = detailText(ui)

        val message = localError ?: ui.message
        binding.messageText.text = message
        binding.messageText.visibility = if (message.isNullOrEmpty()) View.GONE else View.VISIBLE

        binding.idleButtons.visibility = if (active) View.GONE else View.VISIBLE
        binding.rejoinButton.visibility = if (lastPartner.load() != null) View.VISIBLE else View.GONE
        binding.activeButtons.visibility = if (active) View.VISIBLE else View.GONE
        binding.muteButton.text = getString(if (ui.userMuted) R.string.action_unmute else R.string.action_mute)
        binding.muteButton.isEnabled = ui.session != SessionState.Failed
        binding.retryButton.visibility = if (ui.session == SessionState.Failed) View.VISIBLE else View.GONE

        // QR visible mientras el anfitrión espera al invitado.
        val qr = ui.qrPayload?.takeIf { ui.role == Role.HOST && ui.session != SessionState.Connected }
        if (qr != null) {
            if (qr != renderedQr) {
                binding.qrImage.setImageBitmap(BarcodeEncoder().encodeBitmap(qr, BarcodeFormat.QR_CODE, 720, 720))
                renderedQr = qr
            }
            binding.qrImage.visibility = View.VISIBLE
            binding.qrHint.visibility = View.VISIBLE
        } else {
            binding.qrImage.visibility = View.GONE
            binding.qrHint.visibility = View.GONE
        }
    }

    private fun detailText(ui: IntercomUiState): String {
        if (!ui.active) return ""
        val parts = mutableListOf<String>()
        parts += if (ui.role == Role.HOST) "Anfitrión" else "Invitado"
        parts += when (ui.route) {
            AudioRouter.Route.LE_AUDIO -> "audífonos LE Audio"
            AudioRouter.Route.BLUETOOTH_SCO -> "audífonos Bluetooth"
            AudioRouter.Route.WIRED -> "audífonos con cable"
            AudioRouter.Route.PHONE -> "sin audífonos: micrófono del teléfono"
            null -> "audio sin enrutar"
        }
        ui.linkFrequencyMhz?.let { parts += if (it >= 5000) "Wi-Fi 5 GHz" else "Wi-Fi 2.4 GHz" }
        if (ui.autoMuted) parts += "micrófono silenciado hasta que vuelvan los audífonos"
        return parts.joinToString(" · ")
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
