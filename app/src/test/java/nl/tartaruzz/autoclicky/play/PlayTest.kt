/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.play

import nl.tartaruzz.autoclicky.model.Finger
import nl.tartaruzz.autoclicky.model.Playback
import nl.tartaruzz.autoclicky.model.TouchAction
import nl.tartaruzz.autoclicky.model.TouchPoint
import nl.tartaruzz.autoclicky.model.recording
import nl.tartaruzz.autoclicky.model.tap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PlayTest {
    private fun finger(vararg points: Triple<Long, Int, Int>) = Finger(points.map { (t, x, y) -> TouchPoint(t, x, y) })

    private fun action(vararg fingers: Finger) = TouchAction(0, fingers.toList())

    /** Every continued stroke starts exactly where the same finger was left, and no finger is forgotten. */
    private fun assertChained(slices: List<Slice>) {
        var held = emptyMap<Int, Pair<Int, Int>>()
        for (slice in slices) {
            val continued = slice.strokes.filter { it.continues }
            assertEquals(held, continued.associate { it.finger to (it.fromX to it.fromY) })
            val firstStep = slice.strokes.minOf { it.startMs }
            if (continued.isNotEmpty()) {
                assertTrue(slice.strokes.filter { it.startMs == firstStep }.all { it.continues })
            }
            assertTrue(slice.strokes.all { it.durationMs >= 1 && it.startMs + it.durationMs <= 60_000 })
            held = slice.strokes.filter { it.willContinue }.associate { it.finger to (it.toX to it.toY) }
        }
        assertTrue("fingers left on the screen", held.isEmpty())
    }

    @Test fun aTapIsOneSlice() {
        val slice = slice(tap(0, x = 5, y = 6, holdMs = 80)).single()
        assertEquals(SliceStroke(0, 5, 6, 5, 6, 0, 80, continues = false, willContinue = false), slice.strokes.single())
        assertEquals(80L, slice.spanMs)
    }

    @Test fun accelerationIsKept() {
        val slices = slice(action(finger(Triple(0, 0, 0), Triple(100, 0, 10), Triple(120, 0, 500))))
        assertChained(slices)
        assertEquals(listOf(100L, 20L), slices.map { it.spanMs })
    }

    @Test fun aRestInsideASwipeTakesItsTime() {
        val slices = slice(action(finger(Triple(0, 0, 0), Triple(500, 0, 0), Triple(600, 0, 300))))
        assertChained(slices)
        assertEquals(600L, slices.sumOf { it.spanMs })
        assertEquals(500L, slices.last().strokes.single().startMs)
    }

    @Test fun fingersThatComeAndGo() {
        val slices = slice(
            action(
                finger(Triple(0, 10, 10), Triple(1_000, 10, 10)),
                finger(Triple(200, 90, 90), Triple(250, 90, 90)),
                finger(Triple(400, 80, 80), Triple(600, 80, 10)),
            )
        )
        assertChained(slices)
        assertEquals(1_000L, slices.sumOf { it.spanMs })
    }

    @Test fun aFingerThatRestsForMinutes() {
        val slices = slice(action(finger(Triple(0, 0, 10), Triple(300_000, 0, 10))))
        assertChained(slices)
        assertEquals(300_000L, slices.sumOf { it.spanMs })
    }

    @Test fun randomActionsAlwaysFormAValidChain() {
        val random = Random(7)
        repeat(300) {
            val fingers = List(random.nextInt(1, 6)) {
                var t = random.nextLong(0, 400)
                Finger(List(random.nextInt(2, 9)) {
                    TouchPoint(t, random.nextInt(1_080), random.nextInt(2_340)).also { t += random.nextLong(1, 90) }
                })
            }
            assertChained(slice(TouchAction(0, fingers)))
        }
    }

    @Test fun speedScalesEverythingButThePause() {
        val pass = recording(tap(0), tap(1_000), tailMs = 950, playback = Playback(speed = 2f, loopPauseMs = 300)).toPass()
        assertEquals(listOf(0L, 500L), pass.actions.map { it.startMs })
        assertEquals(25L, pass.actions[0].durationMs)
        assertEquals(1_300L, pass.lengthMs)
    }

    @Test fun variationStaysWithinItsLimits() {
        val original = recording(tap(0, x = 2), tap(500), playback = Playback(jitterPx = 10, jitterMs = 40))
        val passes = List(100) { original.toPass(Random(it)) }
        assertTrue(passes.all { it.actions[0].first.x in 0..12 && it.actions[1].startMs in 500L..540L })
        assertFalse(passes.map { it.actions[1].first.x }.distinct().size == 1)
        assertTrue(passes.all { pass -> original.copy(actions = pass.actions).isValid() })
    }

    @Test fun passesDoNotDrift() {
        val pass = recording(tap(0), playback = Playback(loopPauseMs = 950)).toPass()
        var start = 0L
        repeat(1_000) { start = nextPassStart(start, pass, nowMs = start + 60) }
        assertEquals(1_000_000L, start)
        assertEquals(5_000L, nextPassStart(0, pass, nowMs = 5_000))
    }
}
