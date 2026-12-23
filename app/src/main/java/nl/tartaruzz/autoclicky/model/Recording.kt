/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.model

import kotlinx.serialization.Serializable
import kotlin.math.hypot

/** A finger position. [t] is in milliseconds since the start of the action, positions are screen pixels. */
@Serializable
data class TouchPoint(val t: Long, val x: Int, val y: Int)

/** One finger from its press (first point) to its release (last point). */
@Serializable
data class Finger(val points: List<TouchPoint>) {
    val startMs: Long get() = points.first().t
    val endMs: Long get() = points.last().t
}

enum class ActionKind { TAP, LONG_PRESS, SWIPE, MULTI_TOUCH }

/** Everything that happens from the moment the screen is touched until no finger is left on it. */
@Serializable
data class TouchAction(val startMs: Long, val fingers: List<Finger>) {
    val durationMs: Long get() = fingers.maxOf { it.endMs }
    val endMs: Long get() = startMs + durationMs
    val first: TouchPoint get() = fingers.first().points.first()

    val kind: ActionKind
        get() {
            if (fingers.size > 1) return ActionKind.MULTI_TOUCH
            val start = first
            val moved = fingers.first().points.any { hypot((it.x - start.x).toFloat(), (it.y - start.y).toFloat()) > TAP_SLOP_PX }
            return when {
                moved -> ActionKind.SWIPE
                durationMs >= LONG_PRESS_MS -> ActionKind.LONG_PRESS
                else -> ActionKind.TAP
            }
        }

    private companion object {
        const val TAP_SLOP_PX = 32f
        const val LONG_PRESS_MS = 450L
    }
}

/** How a recording is played. [repeat] is the number of passes, [ENDLESS] never stops by itself. */
@Serializable
data class Playback(
    val speed: Float = 1f,
    val repeat: Int = 1,
    val loopPauseMs: Long = 500,
    val jitterPx: Int = 0,
    val jitterMs: Long = 0,
) {
    companion object {
        const val ENDLESS = 0
    }
}

@Serializable
data class Recording(
    val format: Int = FORMAT,
    val id: String,
    val name: String,
    val createdAtMs: Long,
    /** Screen size when the first action was recorded. The screen may turn while recording, so positions can exceed it. */
    val width: Int,
    val height: Int,
    val actions: List<TouchAction>,
    /** Silence kept after the last action. */
    val tailMs: Long = 0,
    val playback: Playback = Playback(),
) {
    val durationMs: Long get() = (actions.lastOrNull()?.endMs ?: 0) + tailMs

    /** False for anything the player can't execute. Imported files come from outside, so everything is checked. */
    fun isValid(): Boolean {
        if (format != FORMAT || name.isBlank() || name.length > MAX_NAME) return false
        if (width !in 1..MAX_SIZE || height !in 1..MAX_SIZE || tailMs !in 0..MAX_TIME_MS) return false
        if (actions.size !in 1..MAX_ACTIONS) return false
        with(playback) {
            if (!(speed in 0.1f..10f) || repeat !in 0..MAX_REPEAT || loopPauseMs !in 0..MAX_TIME_MS) return false
            if (jitterPx !in 0..500 || jitterMs !in 0..60_000) return false
        }

        var previousEnd = 0L
        for (action in actions) {
            if (action.startMs !in previousEnd..MAX_TIME_MS || action.fingers.isEmpty()) return false
            if (!action.fingers.all { it.isValid() } || action.mostFingersAtOnce() > MAX_FINGERS) return false
            previousEnd = action.endMs
        }
        return true
    }

    private fun Finger.isValid(): Boolean =
        points.size >= 2 && startMs >= 0 && endMs in startMs + 1..MAX_TIME_MS &&
            points.zipWithNext().all { (a, b) -> a.t <= b.t } &&
            points.all { it.x in 0..maxOf(width, height) && it.y in 0..maxOf(width, height) }

    private fun TouchAction.mostFingersAtOnce(): Int {
        var down = 0
        return fingers.flatMap { listOf(it.startMs to 1, it.endMs to -1) }
            .sortedWith(compareBy({ it.first }, { it.second }))
            .maxOf { (_, change) -> down += change; down }
    }

    companion object {
        const val FORMAT = 1
        const val MAX_NAME = 80
        const val MAX_REPEAT = 100_000
        const val MAX_TIME_MS = 24 * 3_600_000L
        private const val MAX_SIZE = 20_000
        private const val MAX_ACTIONS = 50_000
        private const val MAX_FINGERS = 10
    }
}
