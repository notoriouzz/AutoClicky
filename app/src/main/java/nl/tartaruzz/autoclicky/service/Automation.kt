/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.hardware.display.DisplayManager
import android.util.Log
import android.view.Display
import android.view.KeyEvent
import android.view.Surface
import android.view.WindowManager
import androidx.annotation.StringRes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.tartaruzz.autoclicky.AutoClickyApplication
import nl.tartaruzz.autoclicky.R
import nl.tartaruzz.autoclicky.input.parseTouchDevices
import nl.tartaruzz.autoclicky.model.Recording
import nl.tartaruzz.autoclicky.model.RecordingStore
import nl.tartaruzz.autoclicky.overlay.BarOverlay
import nl.tartaruzz.autoclicky.overlay.TouchWatcher
import nl.tartaruzz.autoclicky.overlay.TrailOverlay
import nl.tartaruzz.autoclicky.play.GestureDispatcher
import nl.tartaruzz.autoclicky.play.PlayProblem
import nl.tartaruzz.autoclicky.play.Player
import nl.tartaruzz.autoclicky.record.Captured
import nl.tartaruzz.autoclicky.record.ExactSource
import nl.tartaruzz.autoclicky.record.Recorder
import nl.tartaruzz.autoclicky.record.RecorderState
import nl.tartaruzz.autoclicky.record.RelaySource
import nl.tartaruzz.autoclicky.record.TouchSource
import nl.tartaruzz.autoclicky.ui.shortDateTime
import java.io.IOException

/** Everything that works above other apps. It exists as long as the accessibility service is connected. */
class Automation(private val service: AccessibilityService, private val app: AutoClickyApplication) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val dispatcher = GestureDispatcher(service)
    private val windowManager = service.getSystemService(WindowManager::class.java)
    private val display = service.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
    private val watcher = TouchWatcher(service) { player.stop() }

    val player = Player(scope, dispatcher, ::screenSize, ::onPlayProblem)
    val recorder = Recorder(
        scope = scope,
        settings = { app.settings.settings.value },
        exactSource = ::exactSource,
        relaySource = { RelaySource(service, scope, dispatcher) },
        trail = TrailOverlay(service),
        screenSize = ::screenSize,
        isOwnControl = { x, y -> bar.contains(x, y) },
        onFinished = ::onRecorded,
    )
    private val _message = MutableStateFlow<Int?>(null)

    /** A text for the floating bar. Android hides the toasts of an app in the background that may not notify. */
    val message: StateFlow<Int?> = _message
    private var messageTimer: Job? = null

    private val bar = BarOverlay(service, app, this)

    init {
        scope.launch {
            combine(
                recorder.state, player.playing, app.settings.settings, app.isOpen, message,
            ) { recording, playing, settings, isAppOpen, message ->
                val isPlaying = playing != null
                val isBusy = isPlaying || recording != RecorderState.Idle
                bar.show(isBusy || message != null || settings.barVisible && !isAppOpen, isBusy = isBusy, isPlaying = isPlaying)
                if (isPlaying) watcher.start() else watcher.stop()
                interceptKeys(isBusy && settings.volumeStops)
            }.collect()
        }
    }

    fun record() {
        if (player.playing.value != null) return
        recorder.start()
    }

    fun play(recording: Recording) {
        if (recorder.state.value != RecorderState.Idle) return
        app.settings.change { it.copy(currentId = recording.id) }
        player.play(recording)
    }

    fun onKeyEvent(event: KeyEvent): Boolean {
        val isBusy = recorder.state.value != RecorderState.Idle || player.playing.value != null
        if (event.keyCode != KeyEvent.KEYCODE_VOLUME_DOWN || !isBusy || !app.settings.settings.value.volumeStops) return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            player.stop()
            recorder.stop()
        }
        return true
    }

    fun onScreenChanged() = bar.keepOnScreen()

    fun close() {
        // Saves what was recorded so far. The store outlives this object.
        if (recorder.state.value is RecorderState.Recording) recorder.stop()
        player.stop()
        watcher.stop()
        bar.close()
        scope.cancel()
    }

    private suspend fun exactSource(): TouchSource? {
        val reader = app.shizuku.connect() ?: return null
        val devices = try {
            withContext(Dispatchers.IO) { parseTouchDevices(reader.listDevices()) }
        } catch (e: Exception) {
            // Shizuku passes on every failure of the other process.
            Log.w(TAG, "Can't list the touchscreens", e)
            return null
        }
        if (devices.isEmpty()) return null
        return ExactSource(reader, devices, rotation = { display?.rotation ?: Surface.ROTATION_0 }, screenSize = ::screenSize)
    }

    private fun onRecorded(captured: Captured?) {
        if (captured == null) return showMessage(R.string.cannot_record)
        if (captured.actions.actions.isEmpty()) return showMessage(R.string.nothing_recorded)

        val now = System.currentTimeMillis()
        val recording = Recording(
            id = RecordingStore.newId(),
            name = service.getString(R.string.recording_name, shortDateTime(now, service.resources.configuration.locales[0])),
            createdAtMs = now,
            width = captured.width,
            height = captured.height,
            actions = captured.actions.actions,
            tailMs = captured.actions.tailMs,
        )
        app.scope.launch {
            try {
                app.store.save(recording)
                app.settings.change { it.copy(currentId = recording.id) }
                showMessage(if (captured.wasInterrupted) R.string.saved_interrupted else R.string.saved)
            } catch (e: IOException) {
                Log.e(TAG, "Can't save the recording", e)
                showMessage(R.string.save_failed)
            }
        }
    }

    private fun onPlayProblem(problem: PlayProblem) = showMessage(
        when (problem) {
            PlayProblem.OTHER_ORIENTATION -> R.string.other_orientation
            PlayProblem.REFUSED -> R.string.play_refused
        }
    )

    private fun screenSize(): Pair<Int, Int> = windowManager.maximumWindowMetrics.bounds.let { it.width() to it.height() }

    /** Only while needed: the volume keys are nobody's business otherwise. */
    private fun interceptKeys(enabled: Boolean) {
        val info = service.serviceInfo ?: return
        val flag = AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        val flags = if (enabled) info.flags or flag else info.flags and flag.inv()
        if (flags != info.flags) service.serviceInfo = info.apply { this.flags = flags }
    }

    private fun showMessage(@StringRes text: Int) {
        messageTimer?.cancel()
        messageTimer = scope.launch {
            _message.value = text
            delay(MESSAGE_MS)
            _message.value = null
        }
    }

    private companion object {
        const val TAG = "Automation"
        const val MESSAGE_MS = 4_000L
    }
}
