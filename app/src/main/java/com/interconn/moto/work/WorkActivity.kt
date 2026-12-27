package com.interconn.moto.work

import android.Manifest
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.RadioButton
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.zxing.BarcodeFormat
import com.interconn.moto.R
import com.interconn.moto.databinding.ActivityWorkBinding
import com.interconn.moto.databinding.ItemRecentBinding
import com.interconn.moto.service.IntercomStore
import com.interconn.moto.ui.BatterySaver
import com.interconn.moto.ui.GuideSheet
import com.interconn.moto.ui.GuideStore
import com.interconn.moto.ui.isGranted
import com.interconn.moto.ui.padForSystemBars
import com.journeyapps.barcodescanner.BarcodeEncoder
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Date

/** Modo trabajo: rol, vínculo y, en el teléfono de la moto, las capturas recibidas y la navegación. */
class WorkActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWorkBinding
    private lateinit var store: WorkStore
    private lateinit var captures: Captures
    private lateinit var guide: GuideStore

    /** Captura en pantalla y si su dirección ya se puso en el campo: no pisar lo que escriba el usuario. */
    private var shownId: Long? = null
    private var filled = false
    private var renderedQr: WorkKey? = null
    private var renderedImage: Long? = null
    private var renderedChoices: Pair<Long, List<String>>? = null

    private val scanner = registerForActivityResult(ScanContract()) { result ->
        val text = result.contents ?: return@registerForActivityResult // cancelado
        val key = WorkKey.fromQr(text)
        if (key == null) {
            showMessage(R.string.work_wrong_qr)
        } else {
            showMessage(null)
            store.setKey(key)
        }
    }

    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        guide.addAsked(listOf(Manifest.permission.POST_NOTIFICATIONS))
        turnOn()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityWorkBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.padForSystemBars()
        store = WorkStore.get(this)
        captures = Captures.get(this)
        guide = GuideStore(this)
        captures.clearIfOff(store.config.value)
        if (savedInstanceState != null) {
            shownId = savedInstanceState.getLong(SHOWN).takeIf { it != 0L }
            filled = savedInstanceState.getBoolean(FILLED)
        } else {
            openFrom(intent)
        }

        binding.backButton.setOnClickListener { finish() }
        binding.guideButton.setOnClickListener {
            if (supportFragmentManager.findFragmentByTag(GuideSheet.TAG) == null) {
                GuideSheet().show(supportFragmentManager, GuideSheet.TAG)
            }
        }
        binding.workRoleButton.setOnClickListener {
            store.setRole(WorkRole.WORK)
            store.setKey(WorkKey.generate())
        }
        binding.bikeRoleButton.setOnClickListener { store.setRole(WorkRole.BIKE) }
        binding.scanButton.setOnClickListener { scan() }
        binding.relinkButton.setOnClickListener { relink() }
        binding.changeRoleButton.setOnClickListener { changeRole() }
        binding.powerButton.setOnClickListener { askAndTurnOn() }
        binding.powerOffButton.setOnClickListener { confirmTurnOff() }
        binding.editButton.setOnClickListener { editAddress() }
        binding.batteryButton.setOnClickListener { BatterySaver.requestExclusion(this) }
        binding.captureImage.setOnClickListener {
            val id = shownId ?: return@setOnClickListener
            if (supportFragmentManager.findFragmentByTag(CaptureDialog.TAG) == null) {
                CaptureDialog.of(id).show(supportFragmentManager, CaptureDialog.TAG)
            }
        }
        binding.addressInput.doAfterTextChanged {
            renderNavigation()
            checkMatchingChoice()
        }
        binding.wazeButton.setOnClickListener { navigate(NavApp.WAZE) }
        binding.mapsButton.setOnClickListener { navigate(NavApp.MAPS) }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(store.config, captures.list, WorkService.status, ::Triple).collect { (c, list, status) ->
                    render(c, list, status)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Android pudo cerrar el servicio sin que el usuario apagara el modo.
        if (WorkService.status.value == WorkStatus.OFF) WorkService.resume(this)
        render(store.config.value, captures.list.value, WorkService.status.value)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFrom(intent)
        render(store.config.value, captures.list.value, WorkService.status.value)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(SHOWN, shownId ?: 0L)
        outState.putBoolean(FILLED, filled)
    }

    private fun openFrom(intent: Intent) {
        val id = intent.getLongExtra(EXTRA_CAPTURE, 0L)
        if (id != 0L) select(id)
    }

    // ------------------------------------------------------------------ rol y vínculo

    private fun scan() = scanner.launch(
        ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            .setPrompt(getString(R.string.work_scan_prompt))
            .setBeepEnabled(false)
            .setOrientationLocked(false),
    )

    private fun relink() {
        if (store.config.value.role == WorkRole.BIKE) {
            scan()
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.work_new_qr)
            .setMessage(R.string.work_new_qr_message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.work_new_qr) { _, _ -> store.setKey(WorkKey.generate()) }
            .show()
    }

    private fun changeRole() {
        val other = if (store.config.value.role == WorkRole.BIKE) WorkRole.WORK else WorkRole.BIKE
        MaterialAlertDialogBuilder(this)
            .setTitle(if (other == WorkRole.WORK) R.string.work_role_to_work else R.string.work_role_to_bike)
            .setMessage(R.string.work_change_role_message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.work_change) { _, _ ->
                store.setRole(other)
                if (other == WorkRole.WORK) store.setKey(WorkKey.generate())
            }
            .show()
    }

    // ------------------------------------------------------------------ encender y apagar

    private fun askAndTurnOn() {
        val permission = Manifest.permission.POST_NOTIFICATIONS
        if (Build.VERSION.SDK_INT >= 33 && !isGranted(permission) && permission !in guide.asked) {
            notificationPermission.launch(permission)
        } else {
            turnOn()
        }
    }

    private fun turnOn() {
        if (!ModeRules.canReceive(store.config.value, IntercomStore.state.value.active)) {
            showMessage(R.string.work_intercom_active)
            return
        }
        showMessage(null)
        WorkService.start(this)
    }

    private fun confirmTurnOff() {
        if (captures.list.value.isEmpty()) {
            WorkService.stop(this)
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.work_turn_off_title)
            .setMessage(R.string.work_turn_off_message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.work_turn_off) { _, _ -> WorkService.stop(this) }
            .show()
    }

    private fun showMessage(text: Int?) {
        binding.messageText.isVisible = text != null
        text?.let(binding.messageText::setText)
    }

    // ------------------------------------------------------------------ pantalla

    private fun render(c: WorkConfig, list: List<Capture>, status: WorkStatus) {
        val bike = c.role == WorkRole.BIKE
        binding.rolePanel.isVisible = c.role == null
        binding.workPanel.isVisible = c.role == WorkRole.WORK
        binding.bikeSetupPanel.isVisible = bike && !c.linked
        binding.bikePanel.isVisible = bike && c.linked
        binding.linkButtons.isVisible = c.role != null && !c.active
        binding.relinkButton.isVisible = c.linked
        binding.relinkButton.setText(if (bike) R.string.work_scan_again else R.string.work_new_qr)
        binding.powerButton.isVisible = !c.active
        binding.powerOffButton.isVisible = c.active
        if (c.role == WorkRole.WORK) renderQr(c.key)

        val received = if (bike && c.active) list else emptyList()
        renderStatus(bike && c.linked, c.active, status == WorkStatus.WAITING, received.isNotEmpty())
        binding.notificationHint.isVisible =
            Build.VERSION.SDK_INT >= 33 && !isGranted(Manifest.permission.POST_NOTIFICATIONS)
        binding.batteryButton.isVisible = !BatterySaver.isExcluded(this)

        renderCapture(received)
    }

    /** Con una captura en pantalla basta la etiqueta de arriba, salvo que haya que arreglar la conexión. */
    private fun renderStatus(linked: Boolean, active: Boolean, connected: Boolean, hasCapture: Boolean) {
        val (title, detail) = when {
            !active -> R.string.work_status_off to R.string.work_status_off_detail
            connected -> R.string.work_status_waiting to R.string.work_status_waiting_detail
            else -> R.string.work_status_no_wifi to R.string.work_status_no_wifi_detail
        }
        binding.statusText.setText(title)
        binding.statusDetail.setText(detail)
        binding.statusText.isVisible = !hasCapture
        binding.statusDetail.isVisible = !hasCapture || !connected

        val pill = binding.statusPill
        pill.isVisible = linked && active
        val text = getString(if (connected) R.string.work_pill_waiting else R.string.work_pill_no_wifi)
        // La región se anuncia al cambiar: no reescribir el mismo texto.
        if (pill.text.toString() != text) pill.text = text
        val color = getColor(if (connected) R.color.ok_on_surface else R.color.error)
        pill.setTextColor(color)
        pill.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_dot, 0, 0, 0)
        pill.compoundDrawableTintList = ColorStateList.valueOf(color)
    }

    private fun renderQr(key: WorkKey?) {
        if (key == null || key == renderedQr) return
        binding.qrImage.setImageBitmap(BarcodeEncoder().encodeBitmap(key.toQr(), BarcodeFormat.QR_CODE, 720, 720))
        renderedQr = key
    }

    private fun renderCapture(list: List<Capture>) {
        // Una captura nueva se muestra sola, salvo que el usuario esté escribiendo o mire una anterior.
        val latest = list.firstOrNull()
        val following = shownId == null || shownId == list.getOrNull(1)?.id
        if (latest != null && shownId != latest.id && following && !binding.addressInput.hasFocus()) select(latest.id)
        val shown = list.firstOrNull { it.id == shownId } ?: latest?.also { select(it.id) }

        binding.capturePanel.isVisible = shown != null
        binding.navPanel.isVisible = shown != null
        if (shown == null) {
            shownId = null
            return
        }
        if (renderedImage != shown.id) {
            val options = BitmapFactory.Options().apply { inSampleSize = 2 }
            binding.captureImage.setImageBitmap(BitmapFactory.decodeFile(shown.image.path, options))
            renderedImage = shown.id
        }
        if (!filled && shown.lines != null) {
            filled = true
            binding.addressInput.setText(shown.suggested.orEmpty())
        }
        binding.captureTime.text = getString(R.string.work_received_at, timeOf(shown))
        binding.captureHint.setText(
            when {
                shown.lines == null -> R.string.work_reading
                shown.addresses.size == 1 -> R.string.work_check_address
                shown.addresses.size > 1 -> R.string.work_choose_address
                shown.choices.isNotEmpty() -> R.string.work_choose_line
                else -> R.string.work_no_text
            },
        )
        renderChoices(shown)
        renderRecents(list, shown.id)
        renderNavigation()
        getSystemService(NotificationManager::class.java).cancel(WorkService.CAPTURE_NOTIFICATION_ID)
    }

    private fun select(id: Long) {
        if (id == shownId) return
        shownId = id
        filled = false
        binding.addressInput.setText("")
    }

    private fun renderChoices(capture: Capture) {
        val content = capture.id to capture.choices
        if (content != renderedChoices) {
            renderedChoices = content
            binding.choices.removeAllViews()
            for (text in capture.choices) {
                binding.choices.addView(
                    RadioButton(this).apply {
                        id = View.generateViewId()
                        this.text = text
                        setTextAppearance(R.style.TextAppearance_Interconn_TitleLarge)
                        setTextColor(MaterialColors.getColor(binding.root, com.google.android.material.R.attr.colorOnSurface))
                        minHeight = (64 * resources.displayMetrics.density).toInt()
                        setOnClickListener {
                            binding.addressInput.setText(text)
                            closeKeyboard()
                        }
                    },
                )
            }
        }
        // Con una sola dirección ya está escrita arriba: repetirla solo ocupa sitio.
        val choosing = capture.addresses.size != 1
        binding.choices.isVisible = choosing
        // Al elegir, la imagen cede sitio a las opciones.
        binding.captureImage.updateLayoutParams {
            height = ((if (choosing) 130 else 230) * resources.displayMetrics.density).toInt()
        }
        checkMatchingChoice()
    }

    /** La opción marcada es siempre la que está en el campo. */
    private fun checkMatchingChoice() {
        val address = binding.addressInput.text.toString()
        for (i in 0 until binding.choices.childCount) {
            val option = binding.choices.getChildAt(i) as RadioButton
            option.isChecked = option.text.toString() == address
        }
    }

    private fun renderRecents(list: List<Capture>, shown: Long) {
        val others = list.filter { it.id != shown }
        binding.recentsTitle.isVisible = others.isNotEmpty()
        binding.recents.removeAllViews()
        for (capture in others) {
            val row = ItemRecentBinding.inflate(layoutInflater, binding.recents, true)
            row.address.text = capture.suggested ?: getString(R.string.work_capture_title)
            row.time.text = timeOf(capture)
            row.root.setOnClickListener {
                closeKeyboard()
                select(capture.id)
                renderCapture(captures.list.value)
                binding.scroll.smoothScrollTo(0, 0)
            }
        }
    }

    private fun timeOf(capture: Capture): String = DateFormat.getTimeFormat(this).format(Date(capture.id))

    private fun editAddress() {
        val input = binding.addressInput
        input.requestFocus()
        input.setSelection(input.text.length)
        getSystemService(InputMethodManager::class.java).showSoftInput(input, 0)
    }

    // ------------------------------------------------------------------ navegación

    private fun isInstalled(app: NavApp) = packageManager.getLaunchIntentForPackage(app.packageName) != null

    private fun renderNavigation() {
        val hasAddress = binding.addressInput.text.toString().isNotBlank()
        val waze = isInstalled(NavApp.WAZE)
        val maps = isInstalled(NavApp.MAPS)
        binding.wazeButton.isEnabled = hasAddress && waze
        binding.mapsButton.isEnabled = hasAddress && maps
        binding.navHint.isVisible = !waze || !maps
        binding.navHint.setText(
            when {
                !waze && !maps -> R.string.work_no_apps
                !waze -> R.string.work_no_waze
                else -> R.string.work_no_maps
            },
        )
    }

    private fun navigate(app: NavApp) {
        val address = binding.addressInput.text.toString().trim()
        if (address.isEmpty()) return
        closeKeyboard()
        shownId?.let { captures.setAddress(it, address) }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(app.link(address))).setPackage(app.packageName))
        } catch (e: ActivityNotFoundException) {
            showMessage(if (app == NavApp.WAZE) R.string.work_no_waze else R.string.work_no_maps)
        }
    }

    private fun closeKeyboard() {
        binding.addressInput.clearFocus()
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(binding.root.windowToken, 0)
    }

    companion object {
        const val EXTRA_CAPTURE = "capture"
        private const val SHOWN = "shown"
        private const val FILLED = "filled"
    }
}
