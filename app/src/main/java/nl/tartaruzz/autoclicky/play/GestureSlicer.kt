/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.play

import nl.tartaruzz.autoclicky.input.positionBetween
import nl.tartaruzz.autoclicky.model.Finger
import nl.tartaruzz.autoclicky.model.TouchAction
import kotlin.math.roundToInt

/** What one finger does during a slice: a straight line at a constant speed. */
data class SliceStroke(
    val finger: Int,
    val fromX: Int,
    val fromY: Int,
    val toX: Int,
    val toY: Int,
    val startMs: Long,
    val durationMs: Long,
    val continues: Boolean,
    val willContinue: Boolean,
) {
    val isMoving: Boolean get() = fromX != toX || fromY != toY
}

/** One gesture to dispatch. [spanMs] is how long the system is busy with it. */
data class Slice(val strokes: List<SliceStroke>, val spanMs: Long)

/**
 * Cuts an action into slices during which every finger moves in a straight line at a constant speed.
 *
 * Android plays a path at one constant speed and with all its fingers from start to end, so this is the only way to
 * replay acceleration and fingers that come and go. The rules below are those of the system for continuing a gesture;
 * they were worked out by Smart AutoClicker (Klick'r) by Kevin Buzeau (GPL-3.0-or-later), whose
 * AndroidGestureBuilderCurrent this function is derived from.
 */
fun slice(action: TouchAction): List<Slice> {
    val fingers = action.fingers
    val slices = mutableListOf<Slice>()
    val held = HashMap<Int, Pair<Int, Int>>()
    var waitMs = 0L

    for ((from, to) in boundaries(fingers).zipWithNext()) {
        val length = to - from
        val touching = fingers.indices.filter { fingers[it].startMs <= from && fingers[it].endMs >= to }
        if (touching.isEmpty()) {
            waitMs += length
            continue
        }

        val continuesPrevious = touching.any { it in held }
        var strokes = touching.map { index ->
            val finger = fingers[index]
            val isNew = index !in held
            // A new finger can't be part of the first step of a gesture that continues other fingers.
            val delay = if (isNew && continuesPrevious) 1L else 0L
            val start = held[index] ?: finger.positionAt(from)
            val end = finger.positionAt(to)
            SliceStroke(
                finger = index,
                fromX = start.first, fromY = start.second,
                toX = end.first, toY = end.second,
                startMs = waitMs + delay,
                durationMs = (length - delay).coerceAtLeast(1),
                continues = !isNew,
                willContinue = finger.endMs > to,
            )
        }

        // The system plans a gesture up to its last event. Fingers that all rest produce none, so the time is added
        // to the next slice instead.
        var takesTime = strokes.any { it.isMoving || !it.willContinue }
        if (!takesTime && waitMs + length >= LONGEST_WAIT_MS) {
            // A gesture is limited to a minute: a finger that rests longer has to move a pixel now and then.
            strokes = listOf(strokes.first().nudged()) + strokes.drop(1)
            takesTime = true
        }
        if (!takesTime && strokes.all { it.continues }) {
            waitMs += length
            continue
        }

        slices += Slice(strokes, if (takesTime) strokes.maxOf { it.startMs + it.durationMs } else 0)
        held.clear()
        strokes.filter { it.willContinue }.forEach { held[it.finger] = it.toX to it.toY }
        waitMs = if (takesTime) 0 else length
    }
    return slices
}

private fun SliceStroke.nudged() = copy(toX = if (toX > 0) toX - 1 else 1)

private fun boundaries(fingers: List<Finger>): List<Long> {
    val times = sortedSetOf(0L)
    fingers.forEach { finger -> finger.points.forEach { times += it.t } }
    val end = times.last()
    times += (BOUNDARY_EVERY_MS until end step BOUNDARY_EVERY_MS)
    return times.toList()
}

private fun Finger.positionAt(t: Long): Pair<Int, Int> {
    // The last point at or before t, found by halving: a long action has thousands of points.
    val found = points.binarySearch { if (it.t <= t) -1 else 1 }
    val next = -found - 1
    if (next == 0) return points.first().let { it.x to it.y }
    if (next > points.lastIndex) return points.last().let { it.x to it.y }
    val (x, y) = positionBetween(points[next - 1], points[next], t)
    return x.roundToInt() to y.roundToInt()
}

private const val BOUNDARY_EVERY_MS = 10_000L
private const val LONGEST_WAIT_MS = 30_000L
