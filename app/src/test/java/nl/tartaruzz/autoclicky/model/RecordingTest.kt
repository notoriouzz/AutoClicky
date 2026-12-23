/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.model

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

fun tap(startMs: Long, x: Int = 100, y: Int = 200, holdMs: Long = 50) =
    TouchAction(startMs, listOf(Finger(listOf(TouchPoint(0, x, y), TouchPoint(holdMs, x, y)))))

fun recording(vararg actions: TouchAction, id: String = "a", playback: Playback = Playback(), tailMs: Long = 0) =
    Recording(id = id, name = "Test", createdAtMs = 1, width = 1080, height = 2340, actions = actions.toList(),
        playback = playback, tailMs = tailMs)

class RecordingTest {
    @get:Rule val folder = TemporaryFolder()

    private val actions = listOf(tap(100), tap(400, x = 1), tap(1_000, x = 2))

    private fun swipe(vararg points: TouchPoint) = TouchAction(0, listOf(Finger(points.toList())))

    @Test fun kinds() {
        assertEquals(ActionKind.TAP, tap(0).kind)
        assertEquals(ActionKind.LONG_PRESS, tap(0, holdMs = 700).kind)
        assertEquals(ActionKind.SWIPE, swipe(TouchPoint(0, 0, 0), TouchPoint(90, 0, 300), TouchPoint(100, 0, 0)).kind)
        assertEquals(ActionKind.MULTI_TOUCH, TouchAction(0, tap(0).fingers + tap(0).fingers).kind)
    }

    @Test fun deletingKeepsTheMomentOfTheOthers() {
        assertEquals(listOf(100L, 1_000L), actions.without(1).map { it.startMs })
    }

    @Test fun changingAGapMovesEverythingAfterIt() {
        assertEquals(listOf(100L, 1_150L, 1_750L), actions.withGapBefore(1, 1_000).map { it.startMs })
        assertEquals(listOf(100L, 150L, 750L), actions.withGapBefore(1, -5).map { it.startMs })
    }

    @Test fun changingADurationKeepsTheGaps() {
        val changed = actions.withDuration(1, 150)
        assertEquals(150L, changed[1].durationMs)
        assertEquals(1_100L, changed[2].startMs)
    }

    @Test fun swappingKeepsTheRhythm() {
        val swapped = actions.swappedWithNext(1)
        assertEquals(listOf(100, 2, 1), swapped.map { it.first.x })
        assertEquals(listOf(100L, 400L, 1_000L), swapped.map { it.startMs })
        assertEquals(actions, actions.swappedWithNext(2))
    }

    @Test fun duplicateFollowsItsOriginal() {
        val copied = actions.duplicated(1)
        assertEquals(listOf(100, 1, 1, 2), copied.map { it.first.x })
        assertEquals(listOf(100L, 400L, 750L, 1_350L), copied.map { it.startMs })
        assertTrue(recording(*copied.toTypedArray()).isValid())
    }

    @Test fun longGapsAreShortened() {
        assertEquals(listOf(100L, 350L, 600L), actions.withGapsUpTo(200).map { it.startMs })
    }

    @Test fun movingStaysOnTheScreen() {
        val moved = swipe(TouchPoint(0, 100, 100), TouchPoint(90, 300, 100)).movedTo(1_000, 100, 1080, 2340)
        assertEquals(listOf(1_000, 1_079), moved.fingers[0].points.map { it.x })
    }

    @Test fun scalingToAnotherResolution() {
        val scaled = recording(tap(0, x = 540, y = 1_170)).scaledTo(1440, 3120)
        assertEquals(720 to 1_560, scaled.actions[0].first.x to scaled.actions[0].first.y)
        assertTrue(scaled.isValid())
    }

    @Test fun exportCanBeImported() {
        val original = recording(tap(0), tap(500), playback = Playback(speed = 2f, repeat = Playback.ENDLESS))
        assertEquals(original, RecordingStore.decode(RecordingStore.encode(original)))
    }

    @Test fun brokenImportsAreRefused() {
        assertNull(RecordingStore.decode(""))
        assertNull(RecordingStore.decode("{\"id\":\"x\"}"))
        val good = recording(tap(0))
        val bad = listOf(
            recording(),
            good.copy(format = 2),
            good.copy(name = " "),
            good.copy(width = 0),
            recording(tap(0, x = -1)),
            recording(tap(0, x = 5_000)),
            recording(tap(0, holdMs = 0)),
            recording(tap(-1)),
            recording(tap(500), tap(0)),
            recording(TouchAction(0, emptyList())),
            recording(TouchAction(0, listOf(Finger(emptyList())))),
            recording(TouchAction(0, List(11) { tap(0).fingers[0] })),
            recording(tap(0), playback = Playback(speed = 0f)),
            recording(tap(0), playback = Playback(speed = Float.POSITIVE_INFINITY)),
            recording(tap(0), playback = Playback(repeat = -1)),
        )
        bad.forEach { assertFalse(it.toString(), it.isValid()) }
        assertNull(RecordingStore.decode(RecordingStore.encode(bad[4])))
    }

    @Test fun manyShortTouchesBesideAHeldFingerAreValid() {
        val joystick = Finger(listOf(TouchPoint(0, 1, 1), TouchPoint(100_000, 1, 1)))
        val taps = List(50) { Finger(listOf(TouchPoint(it * 100L, 9, 9), TouchPoint(it * 100L + 100, 9, 9))) }
        assertTrue(recording(TouchAction(0, taps + joystick)).isValid())
    }

    @Test fun storeSurvivesARestartAndSkipsBrokenFiles() = runBlocking {
        val store = RecordingStore(folder.root)
        store.save(recording(tap(0), id = "one"))
        store.save(recording(tap(0), id = "two").copy(createdAtMs = 2))
        store.update("one") { it.copy(name = "Renamed") }
        store.update("one") { it.copy(name = "") }
        File(folder.root, "broken.json").writeText("{")

        val restarted = RecordingStore(folder.root).apply { load() }
        assertEquals(listOf("two" to "Test", "one" to "Renamed"), restarted.recordings.value!!.map { it.id to it.name })

        restarted.delete("two")
        assertEquals(setOf("one.json", "broken.json"), folder.root.list()!!.toSet())
    }
}
