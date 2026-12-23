/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.model

import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Edits on the actions of a recording. The time between two actions is the gap: end of one to start of the next. */

fun List<TouchAction>.gapBefore(index: Int): Long =
    this[index].startMs - (getOrNull(index - 1)?.endMs ?: 0)

private fun List<TouchAction>.gaps(): List<Long> = indices.map(::gapBefore)

private fun List<TouchAction>.withGaps(gaps: List<Long>): List<TouchAction> {
    var time = 0L
    return mapIndexed { index, action ->
        action.copy(startMs = time + gaps[index]).also { time = it.endMs }
    }
}

/** The other actions keep their moment. */
fun List<TouchAction>.without(index: Int): List<TouchAction> = filterIndexed { i, _ -> i != index }

/** Repeats the action right after itself, with the same gap, and moves the rest back. */
fun List<TouchAction>.duplicated(index: Int): List<TouchAction> {
    val gaps = gaps().toMutableList().apply { add(index + 1, gapBefore(index).coerceAtLeast(MIN_COPY_GAP_MS)) }
    return toMutableList().apply { add(index + 1, this[index]) }.withGaps(gaps)
}

/** Exchanges the action with the next one. The rhythm of the gaps stays where it was. */
fun List<TouchAction>.swappedWithNext(index: Int): List<TouchAction> {
    if (index !in 0 until lastIndex) return this
    val gaps = gaps()
    return toMutableList().apply { add(index, removeAt(index + 1)) }.withGaps(gaps)
}

fun List<TouchAction>.withGapBefore(index: Int, gapMs: Long): List<TouchAction> =
    withGaps(gaps().toMutableList().apply { this[index] = gapMs.coerceAtLeast(0) })

fun List<TouchAction>.withDuration(index: Int, durationMs: Long): List<TouchAction> {
    val gaps = gaps()
    val factor = durationMs.coerceAtLeast(1).toDouble() / this[index].durationMs
    return toMutableList().apply { this[index] = this[index].timeScaled(factor) }.withGaps(gaps)
}

fun List<TouchAction>.withGapsUpTo(maxMs: Long): List<TouchAction> =
    withGaps(gaps().map { it.coerceAtMost(maxMs) })

/** Moves the whole action so that it starts at the given position, without leaving the screen. */
fun TouchAction.movedTo(x: Int, y: Int, width: Int, height: Int): TouchAction {
    val dx = x - first.x
    val dy = y - first.y
    return mapPoints { it.copy(x = (it.x + dx).coerceIn(0, width - 1), y = (it.y + dy).coerceIn(0, height - 1)) }
}

/** Stretches the action in time. Its start doesn't change and every finger stays down for at least 1 ms. */
fun TouchAction.timeScaled(factor: Double): TouchAction = copy(
    fingers = fingers.map { finger ->
        val points = finger.points.map { it.copy(t = (it.t * factor).roundToLong()) }
        val end = maxOf(points.last().t, points.first().t + 1)
        Finger(points.dropLast(1) + points.last().copy(t = end))
    }
)

/** The same recording for a screen with another resolution. */
fun Recording.scaledTo(newWidth: Int, newHeight: Int): Recording {
    if (newWidth == width && newHeight == height) return this
    val sx = newWidth.toFloat() / width
    val sy = newHeight.toFloat() / height
    return copy(
        width = newWidth,
        height = newHeight,
        actions = actions.map { action ->
            action.mapPoints { it.copy(x = (it.x * sx).roundToInt(), y = (it.y * sy).roundToInt()) }
        },
    )
}

private fun TouchAction.mapPoints(change: (TouchPoint) -> TouchPoint): TouchAction =
    copy(fingers = fingers.map { finger -> Finger(finger.points.map(change)) })

/** Two identical taps closer than this are read as a double tap by most apps. */
private const val MIN_COPY_GAP_MS = 300L
