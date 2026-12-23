/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.overlay

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams

/** A window above all apps. The accessibility service allows it without the "display over other apps" permission. */
class OverlayWindow(service: AccessibilityService, private val view: View, val params: LayoutParams) {
    private val windowManager = service.getSystemService(WindowManager::class.java)

    var isShown = false
        private set

    /** Returns false when the system refused the window. */
    fun show(): Boolean {
        if (isShown) return true
        isShown = try {
            windowManager.addView(view, params)
            true
        } catch (_: IllegalStateException) {
            false
        } catch (_: WindowManager.BadTokenException) {
            false
        }
        return isShown
    }

    fun update(change: LayoutParams.() -> Unit) {
        params.change()
        if (isShown) windowManager.updateViewLayout(view, params)
    }

    fun setTouchable(touchable: Boolean) = update {
        flags = if (touchable) flags and LayoutParams.FLAG_NOT_TOUCHABLE.inv() else flags or LayoutParams.FLAG_NOT_TOUCHABLE
    }

    fun hide() {
        if (!isShown) return
        isShown = false
        windowManager.removeViewImmediate(view)
    }

    companion object {
        fun params(width: Int, height: Int, extraFlags: Int = 0) = LayoutParams(
            width, height, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                LayoutParams.FLAG_LAYOUT_NO_LIMITS or extraFlags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
    }
}
