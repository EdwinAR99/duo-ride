package com.interconn.moto.ui

import android.Manifest
import android.content.ClipData
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.ComponentDialog
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import com.interconn.moto.BuildConfig
import com.interconn.moto.R
import com.interconn.moto.audio.VoiceGate.Sensitivity
import com.interconn.moto.databinding.SheetSettingsBinding
import com.interconn.moto.diag.DiagLog
import com.interconn.moto.rtc.MicTest
import com.interconn.moto.service.IntercomStore
import com.interconn.moto.service.SettingsStore
import com.interconn.moto.session.SessionState
import com.interconn.moto.update.CheckState
import com.interconn.moto.update.ReleaseInfo
import com.interconn.moto.update.UpdateRules
import com.interconn.moto.update.UpdateSheet
import com.interconn.moto.update.UpdateState
import com.interconn.moto.update.Updater
import com.interconn.moto.work.WorkStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Panel de ajustes: una lista de apartados y, dentro de cada uno, sus opciones. Cada cambio se
 * guarda y se aplica al momento.
 */
class SettingsSheet : BottomSheetDialogFragment() {

    private enum class Page(@StringRes val title: Int) {
        LIST(R.string.settings),
        MIC(R.string.settings_mic),
        HEADSET(R.string.settings_headset),
        LANGUAGE(R.string.language_section),
        UPDATES(R.string.update_section),
        HELP(R.string.settings_help),
    }

    private var page = Page.LIST
    private val back = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            view?.let { open(SheetSettingsBinding.bind(it), Page.LIST) }
        }
    }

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
        bindMic(b)
        bindLanguage(b)
        bindUpdates(b)
        bindDiagnostics(b)
        bindPages(b)
        // Cambiar el idioma o girar el teléfono recrea el panel: seguir en el mismo apartado.
        page = savedInstanceState?.getString(PAGE)?.let(Page::valueOf) ?: Page.LIST
        showPage(b)
        (requireDialog() as ComponentDialog).onBackPressedDispatcher.addCallback(viewLifecycleOwner, back)
        // Tras mostrarse el panel: el suyo se registra entonces, y manda el último.
        back.isEnabled = false
        view.post { back.isEnabled = page != Page.LIST }
    }

    override fun onStart() {
        super.onStart()
        // Un apartado puede ser más alto que la lista: que no quede a medio abrir.
        (dialog as? BottomSheetDialog)?.behavior?.run {
            skipCollapsed = true
            state = BottomSheetBehavior.STATE_EXPANDED
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(PAGE, page.name)
    }

    private fun rows(b: SheetSettingsBinding) = mapOf(
        Page.MIC to b.micRow,
        Page.HEADSET to b.headsetRow,
        Page.LANGUAGE to b.languageRow,
        Page.UPDATES to b.updateRow,
        Page.HELP to b.helpRow,
    )

    private fun bindPages(b: SheetSettingsBinding) {
        val context = b.root.context
        rows(b).forEach { (target, row) ->
            row.name.setText(target.title)
            row.root.setOnClickListener { open(b, target) }
        }
        b.backButton.setOnClickListener { open(b, Page.LIST) }
        b.languageRow.value.text = SettingsSummary.language(AppLanguage.current).resolve(context)
        b.helpRow.value.setText(R.string.settings_help_hint)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    SettingsStore.get(context).settings.collect {
                        b.micRow.value.text = SettingsSummary.mic(it).resolve(context)
                        b.headsetRow.value.text = SettingsSummary.headset(it).resolve(context)
                    }
                }
                launch {
                    Updater.get(context).state.map { it.release?.versionName }.distinctUntilChanged().collect { newer ->
                        val value = b.updateRow.value
                        value.text = SettingsSummary.updates(BuildConfig.VERSION_NAME, newer).resolve(context)
                        value.setTextColor(
                            MaterialColors.getColor(
                                value,
                                if (newer != null) androidx.appcompat.R.attr.colorPrimary
                                else com.google.android.material.R.attr.colorOnSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        }
    }

    private fun open(b: SheetSettingsBinding, target: Page) {
        // El micrófono no se queda abierto sin que se vea la barra.
        if (page == Page.MIC) endMicTest(b)
        page = target
        back.isEnabled = target != Page.LIST
        showPage(b)
        b.root.scrollTo(0, 0)
    }

    private fun showPage(b: SheetSettingsBinding) {
        b.title.setText(page.title)
        // TalkBack anuncia el apartado al cambiar este título.
        ViewCompat.setAccessibilityPaneTitle(b.root, getString(page.title))
        b.backButton.isVisible = page != Page.LIST
        b.listPage.isVisible = page == Page.LIST
        b.micPage.isVisible = page == Page.MIC
        b.headsetPage.isVisible = page == Page.HEADSET
        b.languagePage.isVisible = page == Page.LANGUAGE
        b.updatePage.isVisible = page == Page.UPDATES
        b.helpPage.isVisible = page == Page.HELP
    }

    /** Prueba en marcha: la propia, o la sesión conectada si la hay. */
    private val testing = MutableStateFlow(false)
    private var micTest: MicTest? = null

    private val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val b = view?.let(SheetSettingsBinding::bind) ?: return@registerForActivityResult
        if (granted) startMicTest(b) else showMicText(b, getString(R.string.mic_test_permission))
    }

    private fun bindMic(b: SheetSettingsBinding) {
        val store = SettingsStore.get(b.root.context)
        b.micLevelSwitch.isChecked = store.settings.value.showMicLevel
        b.micLevelSwitch.setOnCheckedChangeListener { _, on -> store.update { it.copy(showMicLevel = on) } }
        b.micTestButton.setOnClickListener { if (testing.value) endMicTest(b) else startMicTest(b) }

        val ui = IntercomStore.state
        bindMicLevel(b.micLevel, viewLifecycleOwner, combine(testing, ui) { on, s ->
            when {
                !on -> null
                s.active -> IntercomStore.micMeter.takeIf { MicBar.isLive(s) }
                else -> micTest?.meter
            }
        })
        b.micLevel.onChanged = { if (testing.value) showMicText(b, micText(it)) }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { store.settings.collect { micTest?.apply(it) } }
                // Una sesión que empieza necesita el micrófono.
                launch { ui.map { it.session }.distinctUntilChanged().drop(1).collect { endMicTest(b) } }
                launch {
                    testing.collect { on ->
                        b.micTestButton.setText(if (on) R.string.mic_test_stop else R.string.mic_test)
                        b.micLevel.isVisible = on
                        if (on) showMicText(b, micText(b.micLevel.bar))
                    }
                }
            }
        }
    }

    private fun startMicTest(b: SheetSettingsBinding) {
        val context = b.root.context
        val ui = IntercomStore.state.value
        if (ui.active) {
            if (ui.session == SessionState.Connected) testing.value = true
            else showMicText(b, getString(R.string.mic_test_connecting))
            return
        }
        if (!context.isGranted(Manifest.permission.RECORD_AUDIO)) return askMic.launch(Manifest.permission.RECORD_AUDIO)
        micTest = MicTest(context) {
            stopMicTest()
            showMicText(b, getString(R.string.mic_test_failed))
        }.also {
            it.apply(SettingsStore.get(context).settings.value)
            it.start()
        }
        testing.value = true
    }

    private fun endMicTest(b: SheetSettingsBinding) {
        stopMicTest()
        b.micLevelText.isVisible = false
    }

    private fun stopMicTest() {
        testing.value = false
        micTest?.release()
        micTest = null
    }

    private fun micText(bar: MicBar): String {
        val ui = IntercomStore.state.value
        return when {
            ui.active && !ui.micOpen -> getString(R.string.mic_test_muted, ScreenModel.from(ui).me.mic.resolve(requireContext()).lowercase())
            bar == MicBar.EMPTY -> getString(R.string.mic_test_wait)
            bar.mark == null -> getString(R.string.mic_test_open)
            bar.sent -> getString(R.string.mic_test_heard)
            else -> getString(R.string.mic_test_speak)
        }
    }

    private fun showMicText(b: SheetSettingsBinding, text: String) {
        b.micLevelText.isVisible = true
        if (b.micLevelText.text.toString() != text) b.micLevelText.text = text
    }

    /** Al cerrar los ajustes, cambiar de app o apagar la pantalla, el micrófono se apaga. */
    override fun onStop() {
        stopMicTest()
        super.onStop()
    }

    private fun bindLanguage(b: SheetSettingsBinding) {
        val buttons = mapOf(
            AppLanguage.SYSTEM to b.languageSystem,
            AppLanguage.SPANISH to b.languageSpanish,
            AppLanguage.ENGLISH to b.languageEnglish,
        )
        b.languageGroup.check(buttons.getValue(AppLanguage.current).id)
        b.languageGroup.addOnButtonCheckedListener { group, id, checked ->
            val chosen = buttons.entries.firstOrNull { it.value.id == id }?.key ?: return@addOnButtonCheckedListener
            if (checked && chosen != AppLanguage.current) AppLanguage.choose(group.context.applicationContext, chosen)
        }
    }

    private fun bindDiagnostics(b: SheetSettingsBinding) {
        val context = b.root.context
        val log = DiagLog.get(context)
        val copy = DiagLog.sharedCopy(context)
        b.projectButton.setOnClickListener { context.openLink(ReleaseInfo.PROJECT_URL) }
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
        private const val PAGE = "page"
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
