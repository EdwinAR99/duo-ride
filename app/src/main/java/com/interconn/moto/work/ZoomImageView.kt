package com.interconn.moto.work

import android.content.Context
import android.graphics.Matrix
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.appcompat.widget.AppCompatImageView

/** Imagen que se amplía con dos dedos o doble toque y se mueve con uno. */
class ZoomImageView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    AppCompatImageView(context, attrs) {

    private var zoom = 1f
    private var offsetX = 0f
    private var offsetY = 0f

    private val scaler = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            zoomTo(zoom * d.scaleFactor, d.focusX, d.focusY)
            return true
        }
    })
    private val gestures = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true

        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
            offsetX -= dx
            offsetY -= dy
            place()
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            zoomTo(if (zoom > 1f) 1f else 3f, e.x, e.y)
            return true
        }

        override fun onSingleTapConfirmed(e: MotionEvent) = performClick()
    })

    init {
        scaleType = ScaleType.MATRIX
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaler.onTouchEvent(event)
        gestures.onTouchEvent(event)
        return true
    }

    // Existe para lectores de pantalla y teclado; el toque simple llega por el detector de gestos.
    override fun performClick(): Boolean = super.performClick()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        place()
    }

    private fun zoomTo(target: Float, x: Float, y: Float) {
        val new = target.coerceIn(1f, MAX_ZOOM)
        // El punto bajo los dedos se queda donde está.
        offsetX = x - (x - offsetX) * new / zoom
        offsetY = y - (y - offsetY) * new / zoom
        zoom = new
        place()
    }

    private fun place() {
        val d = drawable ?: return
        if (width == 0 || height == 0 || d.intrinsicWidth <= 0 || d.intrinsicHeight <= 0) return
        val scale = minOf(width / d.intrinsicWidth.toFloat(), height / d.intrinsicHeight.toFloat()) * zoom
        offsetX = limit(offsetX, width.toFloat(), d.intrinsicWidth * scale)
        offsetY = limit(offsetY, height.toFloat(), d.intrinsicHeight * scale)
        imageMatrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(offsetX, offsetY)
        }
    }

    /** Centrada si cabe; si no, sin dejar huecos en los bordes. */
    private fun limit(offset: Float, view: Float, content: Float) =
        if (content <= view) (view - content) / 2 else offset.coerceIn(view - content, 0f)

    private companion object {
        const val MAX_ZOOM = 6f
    }
}
