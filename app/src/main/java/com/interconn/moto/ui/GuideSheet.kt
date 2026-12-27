package com.interconn.moto.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.interconn.moto.databinding.SheetGuideBinding
import com.interconn.moto.service.IntercomStore
import kotlinx.coroutines.launch

/** Cómo funciona la app. Solo muestra textos: no toca la sesión. */
class GuideSheet : BottomSheetDialogFragment() {

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        SheetGuideBinding.inflate(inflater, container, false).root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = SheetGuideBinding.bind(view)
        b.replayButton.setOnClickListener {
            startActivity(Intent(requireContext(), TourActivity::class.java))
            dismiss()
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                IntercomStore.state.collect { b.replayButton.isVisible = !it.active }
            }
        }
    }

    companion object {
        const val TAG = "guide"
    }
}
