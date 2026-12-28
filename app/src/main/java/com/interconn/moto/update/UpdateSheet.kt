package com.interconn.moto.update

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.storage.StorageManager
import android.provider.Settings
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.interconn.moto.R
import com.interconn.moto.databinding.SheetUpdateBinding
import com.interconn.moto.service.IntercomStore
import com.interconn.moto.ui.openLink
import com.interconn.moto.work.WorkStore
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Novedades de la versión nueva, descarga e instalación. */
class UpdateSheet : BottomSheetDialogFragment() {
    private val updater by lazy { Updater.get(requireContext()) }

    /** Al volver de los ajustes de Android se sigue donde se estaba, con la descarga hecha. */
    private val allowInstalls = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (requireContext().packageManager.canRequestPackageInstalls()) updater.install()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        SheetUpdateBinding.inflate(inflater, container, false).root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = SheetUpdateBinding.bind(view)
        b.downloadButton.setOnClickListener { updater.download() }
        b.cancelButton.setOnClickListener { updater.cancelDownload() }
        b.installButton.setOnClickListener { askInstall() }
        b.spaceButton.setOnClickListener { updater.state.value.space?.let(::freeSpace) }
        b.githubButton.setOnClickListener { requireContext().openLink(ReleaseInfo.LATEST_PAGE) }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                combine(updater.state, IntercomStore.state, WorkStore.get(view.context).config) { s, intercom, work ->
                    s to UpdateRules.canAct(intercom.active, work.active)
                }.collect { (s, free) ->
                    if (s.release == null) return@collect dismiss()
                    render(b, s, s.release, free)
                    if (s.confirm != null) updater.takeConfirm()?.let(::startActivity)
                }
            }
        }
    }

    private fun render(b: SheetUpdateBinding, s: UpdateState, release: ReleaseInfo, free: Boolean) {
        val size = Formatter.formatShortFileSize(requireContext(), release.size)
        b.updateTitle.text = getString(R.string.update_title, release.versionName)
        b.updateSize.text = getString(R.string.update_size, size)
        val notes = release.notes(getString(R.string.language_code))
        b.updateNotes.text = notes
        b.updateNotes.isVisible = notes.isNotEmpty()

        val downloading = s.step == UpdateStep.DOWNLOADING
        b.updateProgress.isVisible = downloading
        b.updateProgress.setProgressCompat(s.percent, false)
        val status = when {
            // Al terminar la sesión, ese aviso ya no aplica.
            s.error != null && !(s.error == UpdateError.BUSY && free) -> errorText(s.error, s.space)
            downloading && s.waiting -> getString(R.string.update_waiting, s.percent)
            downloading -> getString(R.string.update_downloading, s.percent)
            s.step == UpdateStep.PREPARING -> getString(R.string.update_preparing)
            !free -> getString(R.string.update_busy)
            s.step == UpdateStep.READY -> getString(R.string.update_ready)
            else -> getString(R.string.update_data_hint)
        }
        // La región se anuncia al cambiar: no reescribir el mismo texto.
        if (b.updateStatus.text.toString() != status) b.updateStatus.text = status

        b.downloadButton.isVisible = s.step == UpdateStep.OFFER
        b.downloadButton.isEnabled = free
        b.cancelButton.isVisible = downloading
        b.installButton.isVisible = s.step == UpdateStep.READY || s.step == UpdateStep.PREPARING
        b.installButton.isEnabled = free && s.step == UpdateStep.READY
        b.spaceButton.isVisible = s.error == UpdateError.NO_SPACE && s.space != null
        b.githubButton.isVisible = s.error != null && s.error != UpdateError.BUSY && s.error != UpdateError.CANCELLED
    }

    private fun errorText(error: UpdateError, space: SpaceCheck?): String {
        val available = space?.available
        if (error != UpdateError.NO_SPACE || available == null) return getString(errorText(error))
        fun size(bytes: Long) = Formatter.formatShortFileSize(requireContext(), bytes)
        return getString(R.string.update_error_space_detail, size(space.needed), size(available))
    }

    /** Pantalla de Android para borrar archivos y apps, con lo que hace falta ya indicado. */
    private fun freeSpace(space: SpaceCheck) {
        val manage = Intent(StorageManager.ACTION_MANAGE_STORAGE)
            .putExtra(StorageManager.EXTRA_UUID, StorageManager.UUID_DEFAULT)
            .putExtra(StorageManager.EXTRA_REQUESTED_BYTES, space.needed)
        try {
            startActivity(manage)
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
        }
    }

    private fun errorText(error: UpdateError) = when (error) {
        UpdateError.DOWNLOAD -> R.string.update_error_download
        UpdateError.NO_SPACE -> R.string.update_error_space
        UpdateError.DAMAGED -> R.string.update_error_damaged
        UpdateError.CANCELLED -> R.string.update_error_cancelled
        UpdateError.BUSY -> R.string.update_busy
        UpdateError.BLOCKED -> R.string.update_error_blocked
        UpdateError.INSTALL -> R.string.update_error_install
    }

    private fun askInstall() {
        val context = requireContext()
        if (context.packageManager.canRequestPackageInstalls()) return updater.install()
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.update_allow_title)
            .setMessage(R.string.update_allow_message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.update_allow_open) { _, _ ->
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"),
                )
                try {
                    allowInstalls.launch(intent)
                } catch (e: ActivityNotFoundException) {
                    allowInstalls.launch(Intent(Settings.ACTION_SECURITY_SETTINGS))
                }
            }
            .show()
    }

    companion object {
        const val TAG = "update"
    }
}
