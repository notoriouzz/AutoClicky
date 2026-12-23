/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.record

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.graphics.Region
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager.LayoutParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nl.tartaruzz.autoclicky.input.Phase
import nl.tartaruzz.autoclicky.input.StrokeCollector
import nl.tartaruzz.autoclicky.input.TouchSample
import nl.tartaruzz.autoclicky.model.ActionKind
import nl.tartaruzz.autoclicky.model.TouchAction
import nl.tartaruzz.autoclicky.model.timeScaled
import nl.tartaruzz.autoclicky.overlay.OverlayWindow
import nl.tartaruzz.autoclicky.play.GestureDispatcher
import nl.tartaruzz.autoclicky.play.slice

/**
 * Recording without Shizuku: an invisible window receives the touches and repeats each gesture for the app underneath.
 *
 * Android cancels a repeated gesture as soon as a finger touches the screen, so the app can only follow after the
 * fingers were lifted. That delay is the reason that [ExactSource] exists.
 */
class RelaySource(
    private val service: AccessibilityService,
    private val scope: CoroutineScope,
    private val dispatcher: GestureDispatcher,
) : TouchSource {
    private var window: OverlayWindow? = null
    private var view: View? = null
    private var forwarding: Job? = null

    private val pending = ArrayDeque<TouchAction>()
    private var isTouched = false
    private var cameBack = false

    override val isExact = false

    override fun now(): Long = SystemClock.uptimeMillis()

    override fun start(onSample: (TouchSample) -> Unit, onLost: () -> Unit): Boolean {
        val collector = StrokeCollector(::forward)
        @SuppressLint("ViewConstructor")
        val view = object : View(service) {
            @SuppressLint("ClickableViewAccessibility")
            override fun onTouchEvent(event: MotionEvent): Boolean {
                // Only a repeated gesture has no tool type. The window was still in its way, so it has to go again.
                if (event.getToolType(0) == MotionEvent.TOOL_TYPE_UNKNOWN) {
                    cameBack = true
                    return true
                }
                isTouched = event.actionMasked != MotionEvent.ACTION_UP && event.actionMasked != MotionEvent.ACTION_CANCEL
                event.toSamples().forEach { sample ->
                    onSample(sample)
                    collector.add(sample)
                }
                return true
            }
        }
        val created = OverlayWindow(
            service, view, OverlayWindow.params(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
        window = created
        this.view = view
        return created.show()
    }

    override fun setPaused(paused: Boolean) {
        window?.setTouchable(!paused)
    }

    override fun stop() {
        window?.hide()
        window = null
        view = null
    }

    private fun forward(action: TouchAction) {
        // The shorter this takes, the sooner the next touch can be recorded.
        val longest = when (action.kind) {
            ActionKind.TAP -> TAP_MS
            ActionKind.LONG_PRESS -> HOLD_MS
            else -> Long.MAX_VALUE
        }
        pending += if (action.durationMs > longest) action.timeScaled(longest.toDouble() / action.durationMs) else action
        if (forwarding?.isActive != true) forwarding = scope.launch { forwardPending() }
    }

    private suspend fun forwardPending() {
        var attempts = 0
        while (pending.isNotEmpty()) {
            // A finger on the screen would cancel the gesture.
            while (isTouched) delay(FINGER_CHECK_MS)
            val action = pending.first()
            letThrough(action)
            // The window manager passes the change on to the input system in its own time, usually within this delay.
            delay(WINDOW_CHANGE_MS)
            if (isTouched) continue
            cameBack = false
            val hasArrived = dispatcher.perform(slice(action)) && !cameBack
            // When a finger interrupted it, the gesture has to go again however often that happens.
            if (hasArrived || !isTouched && ++attempts == MAX_ATTEMPTS) {
                pending.removeFirst()
                attempts = 0
            }
        }
        view?.rootSurfaceControl?.setTouchableRegion(null)
    }

    /**
     * Opens the window only where the fingers of this gesture land, because that decides which window receives it.
     * Everywhere else the next touch can already be recorded.
     */
    private fun letThrough(action: TouchAction) {
        val view = view ?: return
        val region = Region(0, 0, view.width, view.height)
        action.fingers.map { it.points.first() }.forEach { (_, x, y) ->
            region.op(x - HOLE_PX, y - HOLE_PX, x + HOLE_PX + 1, y + HOLE_PX + 1, Region.Op.DIFFERENCE)
        }
        view.rootSurfaceControl?.setTouchableRegion(region)
    }

    private companion object {
        const val TAP_MS = 30L
        const val HOLD_MS = 700L
        const val WINDOW_CHANGE_MS = 25L
        const val HOLE_PX = 1
        const val FINGER_CHECK_MS = 10L
        const val MAX_ATTEMPTS = 6
    }
}

private fun MotionEvent.toSamples(): List<TouchSample> {
    // Positions between two frames are bundled in one event.
    fun sample(index: Int, phase: Phase) =
        TouchSample(getPointerId(index), phase, getRawX(index).toInt(), getRawY(index).toInt(), eventTime)

    return when (actionMasked) {
        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> listOf(sample(actionIndex, Phase.DOWN))
        MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> listOf(sample(actionIndex, Phase.UP))
        MotionEvent.ACTION_CANCEL -> listOf(sample(0, Phase.CANCEL))
        MotionEvent.ACTION_MOVE -> {
            val dx = rawX - x
            val dy = rawY - y
            (0 until historySize).flatMap { h ->
                (0 until pointerCount).map { p ->
                    TouchSample(
                        getPointerId(p), Phase.MOVE,
                        (getHistoricalX(p, h) + dx).toInt(), (getHistoricalY(p, h) + dy).toInt(), getHistoricalEventTime(h),
                    )
                }
            } + (0 until pointerCount).map { sample(it, Phase.MOVE) }
        }
        else -> emptyList()
    }
}
