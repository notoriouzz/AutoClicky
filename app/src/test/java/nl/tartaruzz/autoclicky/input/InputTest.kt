/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.input

import nl.tartaruzz.autoclicky.model.TouchAction
import nl.tartaruzz.autoclicky.model.TouchPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.hypot

class InputTest {
    private val samples = mutableListOf<TouchSample>()
    private val parser = EvdevParser { samples += it }

    private fun event(timeMs: Long, type: Int, code: Int, value: Int): ByteArray =
        ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .putLong(timeMs / 1_000).putLong(timeMs % 1_000 * 1_000)
            .putShort(type.toShort()).putShort(code.toShort()).putInt(value).array()

    private fun frame(timeMs: Long, vararg changes: Pair<Int, Int>) =
        changes.map { (code, value) -> event(timeMs, 3, code, value) }.plus(event(timeMs, 0, 0, 0)).reduce(ByteArray::plus)

    private val slot = 0x2f
    private val x = 0x35
    private val y = 0x36
    private val id = 0x39

    @Test fun twoFingersInTheirOwnSlots() {
        parser.feed(frame(10, slot to 0, id to 5, x to 100, y to 200, slot to 1, id to 6, x to 300, y to 400))
        parser.feed(frame(20, slot to 0, x to 110))
        parser.feed(frame(30, slot to 1, id to -1))
        assertEquals(
            listOf(
                TouchSample(0, Phase.DOWN, 100, 200, 10), TouchSample(1, Phase.DOWN, 300, 400, 10),
                TouchSample(0, Phase.MOVE, 110, 200, 20), TouchSample(1, Phase.UP, 300, 400, 30),
            ),
            samples,
        )
    }

    @Test fun packetsMayBeCutAnywhere() {
        val bytes = frame(1_700_000_000_123, id to 5, x to 100, y to 200) + frame(1_700_000_000_150, id to -1)
        bytes.toList().chunked(7).forEach { parser.feed(it.toByteArray()) }
        assertEquals(listOf(Phase.DOWN, Phase.UP), samples.map { it.phase })
        assertEquals(1_700_000_000_123, samples[0].timeMs)
    }

    @Test fun aSecondTapOnTheSameColumnHasNoX() {
        parser.feed(frame(10, id to 5, x to 100, y to 200) + frame(20, id to -1) + frame(90, id to 6, y to 250))
        assertEquals(TouchSample(0, Phase.DOWN, 100, 250, 90), samples.last())
    }

    @Test fun missedEventsLiftTheFinger() {
        parser.feed(frame(10, id to 5, x to 100, y to 200) + event(20, 0, 3, 0) + frame(20, x to 900))
        assertEquals(TouchSample(0, Phase.UP, 100, 200, 20), samples.last())
    }

    @Test fun fastTapsAreAllRecorded() {
        val actions = mutableListOf<TouchAction>()
        val collector = StrokeCollector { actions += it }
        val tapping = EvdevParser(collector::add)
        repeat(5) { i ->
            tapping.feed(frame(i * 60L, id to i + 1, x to 100 + i, y to 200) + frame(i * 60L + 25, id to -1))
        }
        assertEquals(listOf(0L, 60L, 120L, 180L, 240L), actions.map { it.startMs })
        assertTrue(actions.all { it.durationMs == 25L })
    }

    @Test fun overlappingFingersAreOneAction() {
        val actions = mutableListOf<TouchAction>()
        val collector = StrokeCollector { actions += it }
        collector.add(TouchSample(0, Phase.DOWN, 1, 1, 100))
        collector.add(TouchSample(1, Phase.DOWN, 9, 9, 150))
        collector.add(TouchSample(0, Phase.UP, 1, 1, 200))
        collector.add(TouchSample(7, Phase.UP, 1, 1, 210))
        collector.finish(300)
        assertEquals(1, actions.size)
        assertEquals(listOf(0L to 100L, 50L to 200L), actions[0].fingers.map { it.startMs to it.endMs })
    }

    @Test fun simplifyKeepsTheTiming() {
        // Accelerates: the line is straight but the speed isn't constant.
        val points = (0..50).map { TouchPoint(it * 8L, 500, 2_000 - it * it / 2) }
        val simple = simplify(points)
        assertTrue("${simple.size} points", simple.size in 3..25)
        points.forEach { point ->
            val next = simple.indexOfFirst { it.t >= point.t }.coerceAtLeast(1)
            val (px, py) = positionBetween(simple[next - 1], simple[next], point.t)
            assertTrue(hypot(px - point.x, py - point.y) <= 2f)
        }
    }

    @Test fun touchscreenIsFoundInTheDeviceList() {
        val output = """
            |add device 1: /dev/input/event1
            |  name:     "keys"
            |  input props:
            |    <none>
            |add device 10: /dev/input/event7
            |  name:     "sec_touchscreen"
            |    ABS (0003): ABS_X                 : value 0, min 0, max 9, fuzz 0
            |                ABS_MT_POSITION_X     : value 0, min 0, max 4095, fuzz 0, flat 0, resolution 0
            |                ABS_MT_POSITION_Y     : value 0, min 0, max 8191, fuzz 0, flat 0, resolution 0
            |  input props:
            |    INPUT_PROP_DIRECT
            |add device 11: /dev/input/event8
            |  name:     "sec_touchproximity"
            |    INPUT_PROP_DIRECT
        """.trimMargin()
        val expected = listOf(TouchDevice("/dev/input/event7", 4095, 8191))
        assertEquals(expected, parseTouchDevices(output))
        assertEquals(expected, parseTouchDevices(output.replaceFirst("INPUT_PROP_DIRECT", "<none>")))
        assertEquals(emptyList<TouchDevice>(), parseTouchDevices(output.replaceFirst("INPUT_PROP_DIRECT", "INPUT_PROP_POINTER")))
    }

    @Test fun positionsFollowTheRotation() {
        val device = TouchDevice("", 999, 1_999)
        assertEquals(100 to 200, device.toScreen(100, 200, 0, 1_000, 2_000))
        assertEquals(200 to 899, device.toScreen(100, 200, 1, 2_000, 1_000))
        assertEquals(899 to 1_799, device.toScreen(100, 200, 2, 1_000, 2_000))
        assertEquals(1_799 to 100, device.toScreen(100, 200, 3, 2_000, 1_000))
    }
}
