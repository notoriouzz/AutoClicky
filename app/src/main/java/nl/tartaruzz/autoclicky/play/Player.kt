/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.play

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import nl.tartaruzz.autoclicky.model.Playback
import nl.tartaruzz.autoclicky.model.Recording
import nl.tartaruzz.autoclicky.model.scaledTo

/** [pass] counts from 1. [total] is [Playback.ENDLESS] when there is no end. */
data class Playing(val name: String, val pass: Int, val total: Int)

enum class PlayProblem { OTHER_ORIENTATION, REFUSED }

class Player(
    private val scope: CoroutineScope,
    private val dispatcher: GestureDispatcher,
    private val screenSize: () -> Pair<Int, Int>,
    private val onProblem: (PlayProblem) -> Unit,
) {
    private val _playing = MutableStateFlow<Playing?>(null)
    val playing: StateFlow<Playing?> = _playing

    private var job: Job? = null

    fun play(recording: Recording) {
        if (_playing.value != null) return
        val (width, height) = screenSize()
        if ((width > height) != (recording.width > recording.height)) return onProblem(PlayProblem.OTHER_ORIENTATION)

        val scaled = recording.scaledTo(width, height)
        _playing.value = Playing(scaled.name, 1, scaled.playback.repeat)
        val started = scope.launch(start = CoroutineStart.LAZY) { run(scaled) }
        job = started
        started.invokeOnCompletion { if (job === started) _playing.value = null }
        started.start()
    }

    fun stop() {
        job?.cancel()
    }

    private suspend fun run(recording: Recording) {
        val total = recording.playback.repeat
        // The finger that pressed play is still leaving the screen, and Android refuses gestures until it has.
        var passStart = SystemClock.uptimeMillis() + START_MS
        var refused = 0
        var number = 1

        while (true) {
            _playing.value = Playing(recording.name, number, total)
            val pass = recording.toPass()
            for (action in pass.actions) {
                // Every action has its own moment on the clock, so small delays never add up.
                delay(passStart + action.startMs - SystemClock.uptimeMillis())
                refused = if (dispatcher.perform(slice(action))) 0 else refused + 1
                if (refused == REFUSED_LIMIT) return onProblem(PlayProblem.REFUSED)
            }
            if (total != Playback.ENDLESS && number >= total) return
            number++
            passStart = nextPassStart(passStart, pass, SystemClock.uptimeMillis())
            delay(passStart - SystemClock.uptimeMillis())
        }
    }

    private companion object {
        const val START_MS = 250L
        const val REFUSED_LIMIT = 5
    }
}
