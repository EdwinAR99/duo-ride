package com.interconn.moto.work

import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import com.interconn.moto.databinding.DialogCaptureBinding

/** La captura a pantalla completa, para ver el recorrido. */
class CaptureDialog : DialogFragment() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NO_FRAME, android.R.style.Theme_Black_NoTitleBar)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        DialogCaptureBinding.inflate(inflater, container, false).root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = DialogCaptureBinding.bind(view)
        val id = requireArguments().getLong(ID)
        val bitmap = Captures.get(requireContext()).list.value.firstOrNull { it.id == id }
            ?.let { BitmapFactory.decodeFile(it.image.path) }
        if (bitmap == null) {
            dismiss()
            return
        }
        b.image.setImageBitmap(bitmap)
        b.closeButton.setOnClickListener { dismiss() }
    }

    companion object {
        const val TAG = "capture"
        private const val ID = "id"
        fun of(id: Long) = CaptureDialog().apply { arguments = bundleOf(ID to id) }
    }
}
