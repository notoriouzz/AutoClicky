/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.overlay

import android.accessibilityservice.AccessibilityService
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import nl.tartaruzz.autoclicky.AutoClickyApplication
import nl.tartaruzz.autoclicky.service.Automation

/** The window of the floating bar. What it shows is in [Bar]. */
class BarOverlay(private val service: AccessibilityService, app: AutoClickyApplication, automation: Automation) {

    /** Compose expects an activity around it. This is the part of one that it really needs. */
    private class Owner : SavedStateRegistryOwner {
        override val lifecycle = LifecycleRegistry(this)
        private val controller = SavedStateRegistryController.create(this).apply { performRestore(null) }
        override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry
    }

    private val owner = Owner().apply { lifecycle.currentState = Lifecycle.State.RESUMED }
    private val location = IntArray(2)

    private val view: View = ComposeView(service).apply {
        setViewTreeLifecycleOwner(owner)
        setViewTreeSavedStateRegistryOwner(owner)
        setContent { Bar(app, automation, onDrag = ::moveBy) }
        // The bar changes size with its state and may not end up outside the screen.
        addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) post(::keepOnScreen)
        }
    }

    private val window = OverlayWindow(
        service, view, OverlayWindow.params(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT),
    ).apply {
        val bounds = screen()
        params.x = bounds.width() / 12
        params.y = bounds.height() / 8
    }

    /** While playing, the bar lets touches through: the recording may have to tap right where the bar is. */
    fun show(visible: Boolean, isBusy: Boolean, isPlaying: Boolean) {
        if (!visible) return window.hide()
        window.update {
            flags = flags and (LayoutParams.FLAG_NOT_TOUCHABLE or LayoutParams.FLAG_KEEP_SCREEN_ON).inv()
            if (isPlaying) flags = flags or LayoutParams.FLAG_NOT_TOUCHABLE
            if (isBusy) flags = flags or LayoutParams.FLAG_KEEP_SCREEN_ON
        }
        window.show()
    }

    fun contains(x: Int, y: Int): Boolean {
        if (!window.isShown) return false
        view.getLocationOnScreen(location)
        return x in location[0]..location[0] + view.width && y in location[1]..location[1] + view.height
    }

    fun keepOnScreen() = moveBy(0f, 0f)

    fun close() {
        window.hide()
        owner.lifecycle.currentState = Lifecycle.State.DESTROYED
    }

    private fun moveBy(dx: Float, dy: Float) {
        val bounds = screen()
        val x = (window.params.x + dx.toInt()).coerceIn(0, (bounds.width() - view.width).coerceAtLeast(0))
        val y = (window.params.y + dy.toInt()).coerceIn(0, (bounds.height() - view.height).coerceAtLeast(0))
        if (x != window.params.x || y != window.params.y) window.update { this.x = x; this.y = y }
    }

    private fun screen() = service.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
}
