/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.overlay

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager.LayoutParams

/**
 * Reports that the user touches the screen or turns it off, which stops a playing recording.
 *
 * A window of one pixel is told about every touch outside of it, while the touch itself goes to the app as usual.
 * The gestures of this app are reported as well, but those have no tool type and a finger has.
 */
@SuppressLint("ClickableViewAccessibility")
class TouchWatcher(private val service: AccessibilityService, private val onInterrupted: () -> Unit) {
    private val view = View(service).apply {
        setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_OUTSIDE && event.getToolType(0) != MotionEvent.TOOL_TYPE_UNKNOWN) {
                onInterrupted()
            }
            false
        }
    }
    private val window = OverlayWindow(
        service, view,
        OverlayWindow.params(1, 1, LayoutParams.FLAG_NOT_TOUCHABLE or LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH),
    )
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) = onInterrupted()
    }

    fun start() {
        if (window.isShown || !window.show()) return
        service.registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), Context.RECEIVER_NOT_EXPORTED)
    }

    fun stop() {
        if (!window.isShown) return
        window.hide()
        service.unregisterReceiver(screenOff)
    }
}
