/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.input

import nl.tartaruzz.autoclicky.model.Finger
import nl.tartaruzz.autoclicky.model.TouchAction
import nl.tartaruzz.autoclicky.model.TouchPoint
import kotlin.math.hypot

/** Groups samples into actions: an action is complete once no finger is left on the screen. */
class StrokeCollector(private val onAction: (TouchAction) -> Unit) {

    private val active = LinkedHashMap<Int, MutableList<TouchSample>>()
    private val finished = mutableListOf<List<TouchSample>>()

    fun add(sample: TouchSample) {
        when (sample.phase) {
            Phase.DOWN -> active[sample.pointer] = mutableListOf(sample)
            Phase.MOVE -> active[sample.pointer]?.add(sample)
            Phase.UP -> {
                val samples = active.remove(sample.pointer) ?: return
                finished += samples + sample
                if (active.isEmpty()) complete()
            }
            Phase.CANCEL -> {
                active.clear()
                finished.clear()
            }
        }
    }

    /** Ends the action in progress, for a recording that stops while a finger is still down. */
    fun finish(timeMs: Long) {
        active.values.toList().forEach { samples -> add(samples.last().copy(phase = Phase.UP, timeMs = timeMs)) }
    }

    private fun complete() {
        val start = finished.minOf { it.first().timeMs }
        val fingers = finished.sortedBy { it.first().timeMs }.map { samples ->
            val points = samples.map { TouchPoint(it.timeMs - start, it.x, it.y) }
            val end = points.last().let { it.copy(t = maxOf(it.t, points.first().t + 1)) }
            Finger(simplify(points.dropLast(1) + end))
        }
        finished.clear()
        onAction(TouchAction(start, fingers))
    }
}

/**
 * Drops the points that a finger moving at a constant speed between its neighbours would pass anyway.
 *
 * The distance is measured to where the finger would be at that moment, not to the line it draws, so accelerating and
 * slowing down is kept: that is what decides how far a list keeps scrolling.
 */
fun simplify(points: List<TouchPoint>, tolerancePx: Float = 2f): List<TouchPoint> {
    if (points.size <= 2) return points
    val keep = BooleanArray(points.size)
    keep[0] = true
    keep[points.lastIndex] = true

    val ranges = ArrayDeque(listOf(0 to points.lastIndex))
    while (ranges.isNotEmpty()) {
        val (from, to) = ranges.removeLast()
        var worst = -1
        var worstDistance = tolerancePx
        for (i in from + 1 until to) {
            val (x, y) = positionBetween(points[from], points[to], points[i].t)
            val distance = hypot(points[i].x - x, points[i].y - y)
            if (distance > worstDistance) {
                worst = i
                worstDistance = distance
            }
        }
        if (worst < 0) continue
        keep[worst] = true
        ranges += from to worst
        ranges += worst to to
    }
    return points.filterIndexed { i, _ -> keep[i] }
}

/** Where a finger is at [t] while it moves from [a] to [b] at a constant speed. */
fun positionBetween(a: TouchPoint, b: TouchPoint, t: Long): Pair<Float, Float> {
    if (b.t <= a.t) return b.x.toFloat() to b.y.toFloat()
    val part = (t - a.t).toFloat() / (b.t - a.t)
    return a.x + (b.x - a.x) * part to a.y + (b.y - a.y) * part
}
