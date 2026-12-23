/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.play

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.accessibilityservice.GestureDescription.StrokeDescription
import android.graphics.Path
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** Performs slices on the screen. Has to be used from the main thread. */
class GestureDispatcher(private val service: AccessibilityService) {

    private class Held(val stroke: StrokeDescription, val x: Int, val y: Int)

    /** Returns false when the system refused or interrupted the gesture. */
    suspend fun perform(slices: List<Slice>): Boolean {
        val held = HashMap<Int, Held>()
        var interrupted = false
        var plannedUntil = SystemClock.uptimeMillis()
        var last = CompletableDeferred(true)

        try {
            for (slice in slices) {
                // The slices have to follow each other without a gap, so they are sent ahead. Not too far: what was
                // sent can't be taken back when the user stops.
                delay(plannedUntil - SystemClock.uptimeMillis() - LEAD_MS)
                if (interrupted) return false

                val builder = GestureDescription.Builder()
                val previous = HashMap(held)
                held.clear()
                for (stroke in slice.strokes) {
                    val path = Path().apply {
                        moveTo(stroke.fromX.toFloat(), stroke.fromY.toFloat())
                        if (stroke.isMoving) lineTo(stroke.toX.toFloat(), stroke.toY.toFloat())
                    }
                    val description = if (stroke.continues) {
                        previous.getValue(stroke.finger).stroke
                            .continueStroke(path, stroke.startMs, stroke.durationMs, stroke.willContinue)
                    } else {
                        StrokeDescription(path, stroke.startMs, stroke.durationMs, stroke.willContinue)
                    }
                    builder.addStroke(description)
                    if (stroke.willContinue) held[stroke.finger] = Held(description, stroke.toX, stroke.toY)
                }

                val result = CompletableDeferred<Boolean>()
                last = result
                if (!dispatch(builder.build()) { completed -> if (!completed) interrupted = true; result.complete(completed) }) {
                    return false
                }
                plannedUntil = maxOf(plannedUntil, SystemClock.uptimeMillis()) + slice.spanMs
            }
            val timeout = plannedUntil - SystemClock.uptimeMillis() + ANSWER_TIMEOUT_MS
            return withTimeoutOrNull(timeout) { last.await() } == true && !interrupted
        } catch (e: CancellationException) {
            if (held.isNotEmpty() && !interrupted) lift(held.values)
            throw e
        }
    }

    /** Without this, a gesture that is stopped halfway would leave its fingers on the screen. */
    private fun lift(held: Collection<Held>) {
        val builder = GestureDescription.Builder()
        held.forEach { finger ->
            val path = Path().apply { moveTo(finger.x.toFloat(), finger.y.toFloat()) }
            builder.addStroke(finger.stroke.continueStroke(path, 0, 1, false))
        }
        dispatch(builder.build()) {}
    }

    private fun dispatch(gesture: GestureDescription, onResult: (Boolean) -> Unit): Boolean {
        val callback = object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) = onResult(true)
            override fun onCancelled(gestureDescription: GestureDescription?) = onResult(false)
        }
        return try {
            service.dispatchGesture(gesture, callback, null)
        } catch (e: RuntimeException) {
            Log.w("GestureDispatcher", "The system doesn't accept gestures right now", e)
            false
        }
    }

    private companion object {
        const val LEAD_MS = 300L
        const val ANSWER_TIMEOUT_MS = 2_000L
    }
}
