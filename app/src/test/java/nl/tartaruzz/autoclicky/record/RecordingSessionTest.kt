/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.record

import nl.tartaruzz.autoclicky.input.Phase
import nl.tartaruzz.autoclicky.input.TouchSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingSessionTest {
    private val session = RecordingSession(startMs = 10_000, isOwnControl = { _, y -> y < 100 })

    private fun tap(at: Long, y: Int = 500) {
        session.add(TouchSample(0, Phase.DOWN, 1, y, at))
        session.add(TouchSample(0, Phase.UP, 1, y, at + 50))
    }

    @Test fun silenceIsTrimmed() {
        tap(12_000)
        tap(13_000)
        val result = session.finish(20_000, trim = true)
        assertEquals(listOf(0L, 1_000L), result.actions.map { it.startMs })
        assertEquals(0L, result.tailMs)
    }

    @Test fun silenceIsKeptOnRequest() {
        tap(12_000)
        val result = session.finish(20_000, trim = false)
        assertEquals(2_000L, result.actions[0].startMs)
        assertEquals(7_950L, result.tailMs)
    }

    @Test fun pausedTimeIsCutOut() {
        tap(11_000)
        session.pause(12_000)
        tap(15_000)
        session.resume(22_000)
        tap(23_000)
        assertEquals(3_000L, session.elapsedMs(23_000))
        assertEquals(listOf(0L, 2_000L - 0L), session.finish(24_000, trim = true).actions.map { it.startMs })
    }

    @Test fun touchesOnTheBarAreNotRecorded() {
        tap(11_000, y = 50)
        tap(12_000)
        assertEquals(1, session.finish(13_000, trim = true).actions.size)
    }

    @Test fun aFingerStillDownIsSavedWhenTheRecordingEnds() {
        session.add(TouchSample(0, Phase.DOWN, 1, 500, 11_000))
        assertEquals(1_000L, session.finish(12_000, trim = true).actions.single().durationMs)
    }

    @Test fun nothingRecorded() {
        assertTrue(session.finish(12_000, trim = false).actions.isEmpty())
    }
}
