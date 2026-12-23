/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.record

import nl.tartaruzz.autoclicky.input.Phase
import nl.tartaruzz.autoclicky.input.StrokeCollector
import nl.tartaruzz.autoclicky.input.TouchSample
import nl.tartaruzz.autoclicky.model.TouchAction

/** The outcome of a session: actions counted from the start of the recording, and the silence after the last one. */
data class RecordedActions(val actions: List<TouchAction>, val tailMs: Long)

/**
 * Turns samples into the actions of a recording. Every time is in the clock of the touch source.
 *
 * @param isOwnControl true for a position on the floating bar: operating AutoClicky isn't part of the recording.
 */
class RecordingSession(
    private val startMs: Long,
    private val isOwnControl: (x: Int, y: Int) -> Boolean = { _, _ -> false },
    private val onAction: (count: Int) -> Unit = {},
) {
    private val actions = mutableListOf<TouchAction>()
    private val ignored = mutableSetOf<Int>()
    private var pausedMs = 0L
    private var pausedAtMs: Long? = null

    private val collector = StrokeCollector { action ->
        // Counted without the pauses. An action can't begin before the previous one ended.
        val begin = (action.startMs - startMs - pausedMs).coerceAtLeast(actions.lastOrNull()?.endMs ?: 0)
        actions += action.copy(startMs = begin)
        onAction(actions.size)
    }

    val isPaused: Boolean get() = pausedAtMs != null

    /** Returns false when the sample isn't part of the recording. */
    fun add(sample: TouchSample): Boolean {
        if (sample.phase == Phase.DOWN) {
            if (isPaused || isOwnControl(sample.x, sample.y)) ignored += sample.pointer else ignored -= sample.pointer
        }
        if (sample.pointer in ignored) return false
        collector.add(sample)
        return true
    }

    fun pause(nowMs: Long) {
        if (isPaused) return
        collector.finish(nowMs)
        pausedAtMs = nowMs
    }

    fun resume(nowMs: Long) {
        pausedMs += nowMs - (pausedAtMs ?: return)
        pausedAtMs = null
    }

    fun elapsedMs(nowMs: Long): Long = (pausedAtMs ?: nowMs) - startMs - pausedMs

    /** Ends the session. [trim] removes the silence before the first and after the last action. */
    fun finish(nowMs: Long, trim: Boolean): RecordedActions {
        if (!isPaused) collector.finish(nowMs)
        val lead = if (trim) actions.firstOrNull()?.startMs ?: 0 else 0
        val tail = if (trim || actions.isEmpty()) 0 else (elapsedMs(nowMs) - actions.last().endMs).coerceAtLeast(0)
        return RecordedActions(actions.map { it.copy(startMs = it.startMs - lead) }, tail)
    }
}
