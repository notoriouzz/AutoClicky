/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import nl.tartaruzz.autoclicky.model.RecordingStore
import nl.tartaruzz.autoclicky.service.Automation
import nl.tartaruzz.autoclicky.shell.ShizukuGate
import java.io.File

/** Holds what the screens and the accessibility service share. */
class AutoClickyApplication : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val store by lazy { RecordingStore(File(filesDir, "recordings")) }
    val settings by lazy { SettingsStore(this) }
    val shizuku by lazy { ShizukuGate(this) }

    /** Recording and playing, null while the accessibility service is off. */
    val automation = MutableStateFlow<Automation?>(null)

    /** The floating bar would only be in the way above the app's own screens. */
    val isOpen = MutableStateFlow(false)

    override fun onCreate() {
        super.onCreate()
        scope.launch { store.load() }
    }
}
