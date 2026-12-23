/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class AppSettings(
    val countdownSeconds: Int = 3,
    val showTouches: Boolean = true,
    val volumeStops: Boolean = true,
    val trimSilence: Boolean = true,
    val barVisible: Boolean = false,
    val exactHintHidden: Boolean = false,
    /** The recording that the play button of the floating bar starts. */
    val currentId: String? = null,
)

class SettingsStore(context: Context) {
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(
        with(preferences) {
            val default = AppSettings()
            AppSettings(
                countdownSeconds = getInt("countdown", default.countdownSeconds),
                showTouches = getBoolean("showTouches", default.showTouches),
                volumeStops = getBoolean("volumeStops", default.volumeStops),
                trimSilence = getBoolean("trimSilence", default.trimSilence),
                barVisible = getBoolean("barVisible", default.barVisible),
                exactHintHidden = getBoolean("exactHintHidden", default.exactHintHidden),
                currentId = getString("currentId", default.currentId),
            )
        }
    )
    val settings: StateFlow<AppSettings> = _settings

    fun change(edit: (AppSettings) -> AppSettings) {
        val changed = edit(_settings.value)
        _settings.value = changed
        preferences.edit {
            putInt("countdown", changed.countdownSeconds)
            putBoolean("showTouches", changed.showTouches)
            putBoolean("volumeStops", changed.volumeStops)
            putBoolean("trimSilence", changed.trimSilence)
            putBoolean("barVisible", changed.barVisible)
            putBoolean("exactHintHidden", changed.exactHintHidden)
            putString("currentId", changed.currentId)
        }
    }
}
