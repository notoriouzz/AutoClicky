/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.overlay

import android.accessibilityservice.AccessibilityService
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.view.View
import android.view.WindowManager.LayoutParams

/** Shows where the screen was touched while recording: a dot that fades away. */
class TrailOverlay(service: AccessibilityService) {
    private class Dot(val x: Float, val y: Float, val timeMs: Long)

    private val dots = ArrayDeque<Dot>()

    private val view = object : View(service) {
        private val radius = 14 * resources.displayMetrics.density
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = RECORD_RED }
        private val origin = IntArray(2)

        override fun onDraw(canvas: Canvas) {
            val now = SystemClock.uptimeMillis()
            while (dots.isNotEmpty() && now - dots.first().timeMs > FADE_MS) dots.removeFirst()
            getLocationOnScreen(origin)
            for (dot in dots) {
                val left = 1f - (now - dot.timeMs).toFloat() / FADE_MS
                paint.alpha = (left * MAX_ALPHA).toInt()
                canvas.drawCircle(dot.x - origin[0], dot.y - origin[1], radius * (0.4f + 0.6f * left), paint)
            }
            if (dots.isNotEmpty()) postInvalidateOnAnimation()
        }
    }

    private val window = OverlayWindow(
        service, view,
        OverlayWindow.params(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, LayoutParams.FLAG_NOT_TOUCHABLE),
    )

    fun show() {
        window.show()
    }

    fun add(x: Int, y: Int) {
        dots += Dot(x.toFloat(), y.toFloat(), SystemClock.uptimeMillis())
        view.postInvalidateOnAnimation()
    }

    fun hide() {
        window.hide()
        dots.clear()
    }

    private companion object {
        const val RECORD_RED = 0xFFFF5A4F.toInt()
        const val FADE_MS = 450L
        const val MAX_ALPHA = 170
    }
}
