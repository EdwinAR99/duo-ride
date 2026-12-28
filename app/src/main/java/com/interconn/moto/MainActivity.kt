package com.interconn.moto

import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.media.AudioManager
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.zxing.BarcodeFormat
import com.interconn.moto.databinding.ActivityMainBinding
import com.interconn.moto.music.MusicCommand
import com.interconn.moto.music.MusicController
import com.interconn.moto.pairing.PairingPayload
import com.interconn.moto.service.IntercomService
import com.interconn.moto.service.IntercomStore
import com.interconn.moto.service.IntercomUiState
import com.interconn.moto.service.LastPartnerStore
import com.interconn.moto.service.Role
import com.interconn.moto.service.SettingsStore
import com.interconn.moto.ui.AppPermissions
import com.interconn.moto.ui.BatterySaver
import com.interconn.moto.ui.GuideSheet
import com.interconn.moto.ui.GuideStore
import com.interconn.moto.ui.MicBar
import com.interconn.moto.ui.MusicCard
import com.interconn.moto.ui.MusicSheet
import com.interconn.moto.ui.PersonCard
import com.interconn.moto.ui.ScreenModel
import com.interconn.moto.ui.SettingsSheet
import com.interconn.moto.ui.Stage
import com.interconn.moto.ui.StreamCard
import com.interconn.moto.ui.Tone
import com.interconn.moto.ui.TourActivity
import com.interconn.moto.ui.UiText
import com.interconn.moto.ui.bindMicLevel
import com.interconn.moto.ui.bindMusicVolume
import com.interconn.moto.ui.bindVolume
import com.interconn.moto.ui.isGranted
import com.interconn.moto.ui.padForSystemBars
import com.interconn.moto.ui.setStatusBarIconsFor
import com.interconn.moto.update.UpdateSheet
import com.interconn.moto.update.UpdateState
import com.interconn.moto.update.UpdateStep
import com.interconn.moto.update.Updater
import com.interconn.moto.work.Captures
import com.interconn.moto.work.ModeRules
import com.interconn.moto.work.WorkActivity
import com.interconn.moto.work.WorkStore
import com.journeyapps.barcodescanner.BarcodeEncoder
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var lastPartner: LastPartnerStore
    private lateinit var guide: GuideStore
    private var renderedQr: String? = null
    /** Acción a ejecutar cuando se concedan los permisos. */
    private var pendingAction: (() -> Unit)? = null
    /** Error local (QR inválido, permisos) que se muestra por encima del mensaje del servicio. */
    private var localError: String? = null

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            guide.addAsked(result.keys)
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

    private val musicPicker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty() && IntercomStore.state.value.active) IntercomService.addMusic(this, uris)
    }

    private val streamPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode == RESULT_OK && data != null && IntercomStore.state.value.active) {
            IntercomService.startStream(this, data)
        }
    }

    private val progressTicker = object : Runnable {
        override fun run() {
            renderMusicProgress(IntercomStore.state.value)
            binding.root.postDelayed(this, 1_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.padForSystemBars(binding.header)
        if (resources.configuration.fontScale >= 1.3f) stackPeopleCards()
        lastPartner = LastPartnerStore(this)
        guide = GuideStore(this)
        if (!IntercomStore.state.value.active) MusicController.cleanUp(this)

        Captures.get(this).clearIfOff(WorkStore.get(this).config.value)

        binding.workButton.setOnClickListener {
            showLocalError(null)
            startActivity(Intent(this, WorkActivity::class.java))
        }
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
        binding.musicAdd.setOnClickListener { musicPicker.launch(arrayOf("audio/*")) }
        binding.musicPlay.setOnClickListener { IntercomService.toggleMusic(this) }
        binding.musicNext.setOnClickListener { IntercomService.music(this, MusicCommand.NEXT) }
        binding.musicPrevious.setOnClickListener { IntercomService.music(this, MusicCommand.PREVIOUS) }
        binding.streamButton.setOnClickListener {
            if (IntercomStore.state.value.stream.sending) IntercomService.stopStream(this)
            else streamPermission.launch(captureIntent())
        }
        binding.musicList.setOnClickListener {
            if (supportFragmentManager.findFragmentByTag(MusicSheet.TAG) == null) {
                MusicSheet().show(supportFragmentManager, MusicSheet.TAG)
            }
        }
        binding.settingsButton.setOnClickListener {
            if (supportFragmentManager.findFragmentByTag(SettingsSheet.TAG) == null) {
                SettingsSheet().show(supportFragmentManager, SettingsSheet.TAG)
            }
        }
        binding.guideButton.setOnClickListener {
            if (supportFragmentManager.findFragmentByTag(GuideSheet.TAG) == null) {
                GuideSheet().show(supportFragmentManager, GuideSheet.TAG)
            }
        }
        binding.updateButton.setOnClickListener {
            if (supportFragmentManager.findFragmentByTag(UpdateSheet.TAG) == null) {
                UpdateSheet().show(supportFragmentManager, UpdateSheet.TAG)
            }
        }
        binding.batteryButton.setOnClickListener { BatterySaver.requestExclusion(this) }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    combine(Updater.get(this@MainActivity).state, WorkStore.get(this@MainActivity).config) { s, work ->
                        s.takeIf { !work.active }
                    }.collect { renderUpdate(it) }
                }
                IntercomStore.state.collect { render(it) }
            }
        }
        val settings = SettingsStore.get(this).settings
        bindMicLevel(binding.micLevel, this, combine(IntercomStore.state, settings) { ui, s ->
            IntercomStore.micMeter.takeIf { s.showMicLevel && MicBar.isLive(ui) }
        })
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                settings.map { it.showMicLevel }.distinctUntilChanged().collect(::showMicLevel)
            }
        }
        bindVolume(binding.volumeSlider, binding.volumeLabel, this)
        bindMusicVolume(binding.musicVolumeSlider, binding.musicVolumeLabel, this)
    }

    /** En sesión, Android aplica las teclas de volumen solo a la voz: aquí se aplican también a la música. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val direction = when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> AudioManager.ADJUST_RAISE
            KeyEvent.KEYCODE_VOLUME_DOWN -> AudioManager.ADJUST_LOWER
            else -> null
        }
        val ui = IntercomStore.state.value
        if (direction != null && ui.active && (ui.stream.live || ui.music.state.running)) {
            getSystemService(AudioManager::class.java)
                .adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, 0)
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onStart() {
        super.onStart()
        Updater.get(this).checkOnOpen()
        // Primer uso. Con una sesión activa, el recorrido espera a la siguiente apertura.
        if (!guide.tourSeen && !IntercomStore.state.value.active) startActivity(Intent(this, TourActivity::class.java))
    }

    override fun onPause() {
        binding.root.removeCallbacks(progressTicker)
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        binding.root.post(progressTicker)
        binding.batteryButton.isVisible = !BatterySaver.isExcluded(this)
        render(IntercomStore.state.value)
    }

    private fun render(ui: IntercomUiState) {
        val m = ScreenModel.from(ui)
        val home = m.stage == Stage.HOME
        val session = m.stage == Stage.SESSION

        renderStatus(m)
        val message = localError ?: (m.help ?: ui.message)?.resolve(this)
        binding.messageText.text = message
        binding.messageText.isVisible = !message.isNullOrEmpty()

        binding.homePanel.isVisible = home
        binding.rejoinButton.isVisible = home && lastPartner.load() != null
        renderQr(m.qr)

        binding.peopleCards.isVisible = session
        binding.volumePanel.isVisible = session
        binding.musicCard.isVisible = session
        binding.versionText.isVisible = m.versionNotice != null
        m.versionNotice?.let(binding.versionText::showChanged)
        renderMusic(m.music, ui)
        renderStream(m.stream, live = ui.stream.live)
        if (session) {
            renderPerson(m.me, binding.meMic, binding.meHeadset, binding.mePhoneBattery, binding.meHeadsetBattery)
            renderPerson(m.peer, binding.peerMic, binding.peerHeadset, binding.peerPhoneBattery, binding.peerHeadsetBattery)
        }

        binding.muteButton.isVisible = m.canMute
        renderMute(m.muted)
        binding.retryButton.isVisible = m.canRetry
        binding.retryButton.setText(if (m.firstAttempt) R.string.action_try_again else R.string.action_retry)
        binding.stopButton.isVisible = !home
        binding.stopButton.setText(if (m.stage == Stage.PAIRING) R.string.cancel else R.string.action_stop)
    }

    /** Está dentro del panel de inicio: durante una sesión no se ve. */
    private fun renderUpdate(s: UpdateState?) {
        val release = s?.release
        binding.updateButton.isVisible = release != null
        if (release == null) return
        val text = if (s.step == UpdateStep.READY) R.string.update_ready_home else R.string.update_available
        binding.updateButton.text = getString(text, release.versionName)
    }

    private fun renderStatus(m: ScreenModel) {
        val (icon, bg, fg) = when (m.tone) {
            Tone.IDLE -> Triple(R.drawable.ic_intercom, R.color.idle_bg, R.color.idle_text)
            Tone.OK -> Triple(R.drawable.ic_check, R.color.ok_bg, R.color.ok_text)
            Tone.BUSY -> Triple(R.drawable.ic_sync, R.color.busy_bg, R.color.busy_text)
            Tone.OFF -> Triple(R.drawable.ic_error, R.color.off_bg, R.color.off_text)
        }
        val color = getColor(fg)
        binding.header.setBackgroundColor(getColor(bg))
        setStatusBarIconsFor(getColor(bg))
        // En el inicio no hay nada que informar: la cabecera dice para qué sirve la app.
        val home = m.stage == Stage.HOME
        val status = if (home) getString(R.string.home_title) else m.status.resolve(this)
        val detail = if (home) getString(R.string.home_intro) else m.detail.joinToString(" · ") { it.resolve(this) }
        binding.statusIcon.isVisible = !home
        binding.statusIcon.setImageResource(icon)
        binding.statusIcon.imageTintList = ColorStateList.valueOf(color)
        // La región se anuncia al cambiar: no reescribir el mismo texto.
        if (binding.statusText.text.toString() != status) binding.statusText.text = status
        binding.statusText.setTextColor(color)
        binding.detailText.text = detail
        binding.detailText.isVisible = detail.isNotEmpty()
    }

    /** Con letra muy grande, dos tarjetas en una fila parten las palabras. */
    private fun showMicLevel(show: Boolean) {
        val sideBySide = binding.peopleCards.orientation == LinearLayout.HORIZONTAL
        binding.micLevel.isVisible = show
        binding.peerMicSpace.isVisible = show && sideBySide
        // El texto pasa de una línea a dos al callar: reservarlas evita que la barra salte.
        // Con minHeight y no minLines, que deja un alto algo distinto con una línea y con dos.
        for (mic in listOf(binding.meMic, binding.peerMic)) {
            mic.minHeight = if (show && sideBySide) 2 * mic.lineHeight else 0
        }
    }

    private fun stackPeopleCards() {
        binding.peopleCards.orientation = LinearLayout.VERTICAL
        for (card in binding.peopleCards.children) {
            card.updateLayoutParams<LinearLayout.LayoutParams> {
                width = LinearLayout.LayoutParams.MATCH_PARENT
                height = LinearLayout.LayoutParams.WRAP_CONTENT
                weight = 0f
                marginStart = 0
                marginEnd = 0
                bottomMargin = (12 * resources.displayMetrics.density).toInt()
            }
        }
    }

    private fun renderPerson(p: PersonCard?, mic: TextView, headset: TextView, phoneBat: TextView, headsetBat: TextView) {
        mic.text = p?.mic?.resolve(this) ?: getString(R.string.partner_unknown)
        val icon = if (p?.micOn == true) R.drawable.ic_mic else R.drawable.ic_mic_off
        mic.setCompoundDrawablesRelativeWithIntrinsicBounds(if (p == null) 0 else icon, 0, 0, 0)
        listOf(headset, phoneBat, headsetBat).forEach { it.isVisible = p != null }
        if (p == null) return
        headset.text = p.headset.resolve(this)
        renderBattery(phoneBat, R.string.battery_phone, p.phoneBattery)
        renderBattery(headsetBat, R.string.battery_headset, p.headsetBattery)
    }

    private fun renderBattery(view: TextView, label: Int, level: Int?) {
        view.text = getString(label, ScreenModel.batteryText(level).resolve(this).replace(' ', '\u00A0'))
        val low = ScreenModel.isLow(level)
        view.typeface = Typeface.create(view.typeface, if (low) 700 else 400, false)
        view.setTextColor(
            MaterialColors.getColor(
                view,
                if (low) androidx.appcompat.R.attr.colorError
                else com.google.android.material.R.attr.colorOnSurfaceVariant,
            ),
        )
    }

    private fun renderMusic(m: MusicCard, ui: IntercomUiState) {
        binding.musicTitle.text = m.title.resolve(this)
        binding.musicSubtitle.showChanged(m.subtitle)
        binding.musicAdd.isEnabled = m.canAdd
        for (b in listOf(binding.musicPlay, binding.musicNext, binding.musicPrevious)) b.isEnabled = m.canControl
        binding.musicPlay.setIconResource(if (m.playing) R.drawable.ic_pause else R.drawable.ic_play)
        binding.musicPlay.contentDescription = getString(if (m.playing) R.string.music_pause else R.string.music_play)
        renderMusicProgress(ui)
    }

    private fun renderStream(m: StreamCard, live: Boolean) {
        // En directo, el estado ya está en el subtítulo de la tarjeta.
        binding.streamStatus.isVisible = !live
        binding.streamStatus.showChanged(m.status)
        binding.streamButton.setText(if (m.sending) R.string.stream_stop else R.string.stream_start)
        // Mientras se recibe no se puede transmitir: dejar sitio al volumen.
        binding.streamButton.isVisible = !live || m.sending
        binding.streamButton.isEnabled = m.enabled
    }

    /** Android 14+ ofrece compartir una sola app; aquí interesa todo el teléfono, para cambiar de app. */
    private fun captureIntent(): Intent {
        val manager = getSystemService(MediaProjectionManager::class.java)
        return if (Build.VERSION.SDK_INT >= 34) {
            manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
        } else {
            manager.createScreenCaptureIntent()
        }
    }

    /** Copia en curso o, si no, avance de la canción. */
    private fun renderMusicProgress(ui: IntercomUiState) {
        val copy = ScreenModel.from(ui).music.copyPercent
        val music = ui.music
        val elapsed = if (music.state.running) maxOf(0, SystemClock.elapsedRealtime() - music.positionAtMs) else 0
        binding.musicProgress.progress = when {
            copy != null -> copy * 10
            music.durationMs > 0 -> ((music.positionMs + elapsed) * 1000 / music.durationMs).toInt().coerceIn(0, 1000)
            else -> 0
        }
        binding.musicProgress.isVisible = music.state.current != null && !ui.stream.live
    }

    private fun renderMute(muted: Boolean) {
        val button = binding.muteButton
        val fg = MaterialColors.getColor(
            button,
            if (muted) com.google.android.material.R.attr.colorOnErrorContainer
            else com.google.android.material.R.attr.colorOnPrimary,
        )
        val bg = MaterialColors.getColor(
            button,
            if (muted) com.google.android.material.R.attr.colorErrorContainer else androidx.appcompat.R.attr.colorPrimary,
        )
        binding.muteButton.setText(if (muted) R.string.action_unmute else R.string.action_mute)
        binding.muteButton.setIconResource(if (muted) R.drawable.ic_mic_off else R.drawable.ic_mic)
        button.backgroundTintList = ColorStateList.valueOf(bg)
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

    private fun hasRequiredPermissions() = AppPermissions.hasRequired(Build.VERSION.SDK_INT, ::isGranted)

    /** Android 10-12: Wi-Fi Direct no encuentra grupos con la ubicación apagada. */
    private fun locationReady(): Boolean {
        if (Build.VERSION.SDK_INT >= 33) return true
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return lm.isLocationEnabled
    }

    private fun withPermissions(action: () -> Unit) {
        if (!ModeRules.canStartIntercom(WorkStore.get(this).config.value)) {
            showLocalError(getString(R.string.work_active_blocks_intercom))
            return
        }
        showLocalError(null)
        val missing = AppPermissions.toStart(Build.VERSION.SDK_INT, ::isGranted, guide.asked)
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
}

/** Son regiones que se anuncian al cambiar: no reescribir el mismo texto. */
private fun TextView.showChanged(value: UiText) {
    val new = value.resolve(context)
    if (text.toString() != new) text = new
}
