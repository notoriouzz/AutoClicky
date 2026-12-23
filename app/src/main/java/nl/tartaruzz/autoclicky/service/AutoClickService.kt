/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.res.Configuration
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import nl.tartaruzz.autoclicky.AutoClickyApplication

/** Performs gestures and shows windows above other apps. It doesn't ask for events or for the content of the screen. */
class AutoClickService : AccessibilityService() {
    private val app get() = application as AutoClickyApplication
    private var automation: Automation? = null

    override fun onServiceConnected() {
        automation?.close()
        automation = Automation(this, app)
        app.automation.value = automation
    }

    override fun onKeyEvent(event: KeyEvent): Boolean = automation?.onKeyEvent(event) ?: false

    override fun onConfigurationChanged(newConfig: Configuration) {
        automation?.onScreenChanged()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        app.automation.value = null
        automation?.close()
        automation = null
        return super.onUnbind(intent)
    }
}
