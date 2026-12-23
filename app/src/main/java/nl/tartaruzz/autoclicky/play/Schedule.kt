/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.play

import nl.tartaruzz.autoclicky.model.Recording
import nl.tartaruzz.autoclicky.model.TouchAction
import nl.tartaruzz.autoclicky.model.movedTo
import nl.tartaruzz.autoclicky.model.timeScaled
import kotlin.math.roundToLong
import kotlin.random.Random

/** The actions of one pass, with [TouchAction.startMs] counted from the start of the pass. */
data class Pass(val actions: List<TouchAction>, val lengthMs: Long)

/** Applies speed and variation. Every pass gets its own variation. */
fun Recording.toPass(random: Random = Random.Default): Pass {
    val factor = 1.0 / playback.speed
    val scaled = actions.map { action ->
        val variation = if (playback.jitterMs > 0) random.nextLong(playback.jitterMs + 1) else 0
        action.timeScaled(factor)
            .copy(startMs = (action.startMs * factor).roundToLong() + variation)
            .let { if (playback.jitterPx > 0) shifted(it, random) else it }
    }
    val end = (actions.last().endMs + tailMs) * factor
    return Pass(scaled, end.roundToLong() + playback.loopPauseMs)
}

/** Moves the whole action by the same few pixels: varying each point would turn a swipe into a scribble. */
private fun Recording.shifted(action: TouchAction, random: Random): TouchAction {
    fun offset() = random.nextInt(-playback.jitterPx, playback.jitterPx + 1)
    return action.movedTo(action.first.x + offset(), action.first.y + offset(), width, height)
}

/** The moment a next pass starts. A pass that took longer than planned isn't caught up by rushing the next one. */
fun nextPassStart(passStartMs: Long, pass: Pass, nowMs: Long): Long = maxOf(passStartMs + pass.lengthMs, nowMs)
