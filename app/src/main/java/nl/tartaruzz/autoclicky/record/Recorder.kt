/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.record

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import nl.tartaruzz.autoclicky.AppSettings
import nl.tartaruzz.autoclicky.input.Phase
import nl.tartaruzz.autoclicky.overlay.TrailOverlay

sealed interface RecorderState {
    data object Idle : RecorderState

    /** [seconds] is 0 while the touch source is being prepared. */
    data class Starting(val seconds: Int) : RecorderState
    data class Recording(val isExact: Boolean, val actions: Int, val isPaused: Boolean) : RecorderState
}

/** What a recording produced, with the screen size at its first action. */
data class Captured(val actions: RecordedActions, val width: Int, val height: Int, val wasInterrupted: Boolean)

class Recorder(
    private val scope: CoroutineScope,
    private val settings: () -> AppSettings,
    private val exactSource: suspend () -> TouchSource?,
    private val relaySource: () -> TouchSource,
    private val trail: TrailOverlay,
    private val screenSize: () -> Pair<Int, Int>,
    private val isOwnControl: (x: Int, y: Int) -> Boolean,
    private val onFinished: (Captured?) -> Unit,
) {
    private val _state = MutableStateFlow<RecorderState>(RecorderState.Idle)
    val state: StateFlow<RecorderState> = _state

    private var starting: Job? = null
    private var source: TouchSource? = null
    private var session: RecordingSession? = null
    private var firstSize: Pair<Int, Int>? = null

    val elapsedMs: Long get() = session?.elapsedMs(source?.now() ?: 0) ?: 0

    fun start() {
        if (_state.value != RecorderState.Idle) return
        val seconds = settings().countdownSeconds
        _state.value = RecorderState.Starting(seconds)
        starting = scope.launch {
            val exact = async { exactSource() }
            for (left in seconds downTo 1) {
                _state.value = RecorderState.Starting(left)
                delay(1_000)
            }
            _state.value = RecorderState.Starting(0)
            exact.await()?.let { if (begin(it)) return@launch }
            if (!begin(relaySource())) {
                _state.value = RecorderState.Idle
                onFinished(null)
            }
        }
    }

    private fun begin(candidate: TouchSource): Boolean {
        val showTouches = settings().showTouches
        val current = RecordingSession(
            startMs = candidate.now(),
            isOwnControl = isOwnControl,
            onAction = { count ->
                _state.value = (_state.value as? RecorderState.Recording)?.copy(actions = count) ?: _state.value
            },
        )
        firstSize = null
        val isStarted = candidate.start(
            onSample = { sample ->
                if (current.add(sample) && sample.phase != Phase.CANCEL) {
                    if (firstSize == null) firstSize = screenSize()
                    if (showTouches) trail.add(sample.x, sample.y)
                }
            },
            onLost = { finish(wasInterrupted = true) },
        )
        if (!isStarted) {
            candidate.stop()
            return false
        }
        source = candidate
        session = current
        if (showTouches) trail.show()
        _state.value = RecorderState.Recording(candidate.isExact, actions = 0, isPaused = false)
        return true
    }

    fun togglePause() {
        val state = _state.value as? RecorderState.Recording ?: return
        val session = session ?: return
        val source = source ?: return
        if (state.isPaused) session.resume(source.now()) else session.pause(source.now())
        source.setPaused(!state.isPaused)
        // Read again: pausing can complete an action.
        _state.value = (_state.value as RecorderState.Recording).copy(isPaused = !state.isPaused)
    }

    /** Ends the recording and delivers it. During the countdown it only cancels. */
    fun stop() {
        if (_state.value is RecorderState.Starting) {
            starting?.cancel()
            _state.value = RecorderState.Idle
        } else {
            finish(wasInterrupted = false)
        }
    }

    private fun finish(wasInterrupted: Boolean) {
        val session = session ?: return
        val source = source ?: return
        val recorded = session.finish(source.now(), settings().trimSilence)
        source.stop()
        trail.hide()
        this.session = null
        this.source = null
        _state.value = RecorderState.Idle
        val (width, height) = firstSize ?: screenSize()
        onFinished(Captured(recorded, width, height, wasInterrupted))
    }
}
