package com.interconn.moto.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.interconn.moto.R
import com.interconn.moto.databinding.ItemTrackBinding
import com.interconn.moto.databinding.SheetMusicBinding
import com.interconn.moto.music.MusicCommand
import com.interconn.moto.music.MusicUi
import com.interconn.moto.service.IntercomService
import com.interconn.moto.service.IntercomStore
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Lista compartida y volumen de la música en este teléfono. */
class MusicSheet : BottomSheetDialogFragment() {

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        SheetMusicBinding.inflate(inflater, container, false).root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = SheetMusicBinding.bind(view)
        bindMusicVolume(b.musicVolumeSlider, b.musicVolumeLabel, viewLifecycleOwner)
        b.musicStop.setOnClickListener { IntercomService.music(view.context, MusicCommand.STOP) }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    IntercomStore.state.map { it.active }.distinctUntilChanged().collect { if (!it) dismiss() }
                }
                IntercomStore.state.map { rows(it.music) }.distinctUntilChanged().collect { render(b, it) }
            }
        }
    }

    private data class Row(val id: String, val title: String, val status: UiText, val playable: Boolean)

    private fun rows(music: MusicUi) = music.state.tracks.map {
        Row(it.id, it.title, MusicCard.trackStatus(it, music), it.error == null)
    }

    private fun render(b: SheetMusicBinding, rows: List<Row>) {
        b.musicEmpty.isVisible = rows.isEmpty()
        b.musicStop.isVisible = rows.isNotEmpty()
        val list = b.musicTracks
        // Reutilizar las filas: el progreso de copia cambia muchas veces por segundo.
        while (list.childCount > rows.size) list.removeViewAt(list.childCount - 1)
        while (list.childCount < rows.size) ItemTrackBinding.inflate(layoutInflater, list, true)
        rows.forEachIndexed { i, row ->
            val item = ItemTrackBinding.bind(list.getChildAt(i))
            item.trackTitle.text = row.title
            item.trackStatus.text = row.status.resolve(item.root.context)
            item.trackPlay.isEnabled = row.playable
            item.trackPlay.setOnClickListener { IntercomService.music(it.context, MusicCommand.PLAY, row.id) }
            item.trackRemove.contentDescription = getString(R.string.music_remove, row.title)
            item.trackRemove.setOnClickListener { IntercomService.music(it.context, MusicCommand.REMOVE, row.id) }
        }
    }

    companion object {
        const val TAG = "music"
    }
}
