/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.input

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** A touchscreen as listed by the "getevent" tool, with the highest value of both axes. */
data class TouchDevice(val path: String, val maxX: Int, val maxY: Int)

/**
 * Finds the touchscreens in the output of "getevent -pl": devices that report multi touch positions and don't move a
 * pointer, as a touchpad does. Not every touchscreen calls itself a direct device, but when one does it is the one.
 */
fun parseTouchDevices(output: String): List<TouchDevice> {
    val candidates = output.split(Regex("(?m)^add device \\d+: ")).drop(1).mapNotNull { block ->
        fun max(axis: String) = Regex("$axis\\s*:.*?max (\\d+)").find(block)?.groupValues?.get(1)?.toIntOrNull()
        val maxX = max("ABS_MT_POSITION_X") ?: return@mapNotNull null
        val maxY = max("ABS_MT_POSITION_Y") ?: return@mapNotNull null
        if ("INPUT_PROP_POINTER" in block || maxX <= 0 || maxY <= 0) return@mapNotNull null
        TouchDevice(block.lineSequence().first().trim(), maxX, maxY) to ("INPUT_PROP_DIRECT" in block)
    }
    val direct = candidates.filter { (_, isDirect) -> isDirect }
    return direct.ifEmpty { candidates }.map { (device, _) -> device }
}

/**
 * Reads the multi touch events (protocol B) that the Linux kernel writes to /dev/input.
 *
 * The kernel only reports what changed, so a slot keeps its position after its finger was lifted: the next finger
 * that lands on the same column is reported without an X.
 */
class EvdevParser(private val onSample: (TouchSample) -> Unit) {

    private class Slot {
        var x = UNKNOWN
        var y = UNKNOWN
        var touching = false
        var reported = false
        var changed = false
    }

    private val slots = HashMap<Int, Slot>()
    private var slotIndex = 0
    private var dropping = false
    private val pending = ByteBuffer.allocate(EVENT_BYTES).order(ByteOrder.LITTLE_ENDIAN)

    fun feed(bytes: ByteArray, length: Int = bytes.size) {
        for (i in 0 until length) {
            pending.put(bytes[i])
            if (pending.hasRemaining()) continue
            pending.flip()
            val timeMs = pending.getLong() * 1_000 + pending.getLong() / 1_000
            onEvent(pending.getShort().toInt(), pending.getShort().toInt(), pending.getInt(), timeMs)
            pending.clear()
        }
    }

    private fun onEvent(type: Int, code: Int, value: Int, timeMs: Long) {
        if (type == EV_SYN) {
            when (code) {
                SYN_DROPPED -> dropping = true
                SYN_REPORT -> if (dropping) recover(timeMs) else report(timeMs)
            }
            return
        }
        if (type != EV_ABS || dropping) return
        if (code == ABS_MT_SLOT) {
            slotIndex = value
            return
        }

        val slot = slots.getOrPut(slotIndex) { Slot() }
        when (code) {
            ABS_MT_TRACKING_ID -> slot.touching = value >= 0
            ABS_MT_POSITION_X -> slot.x = value
            ABS_MT_POSITION_Y -> slot.y = value
            else -> return
        }
        slot.changed = true
    }

    private fun report(timeMs: Long) {
        for ((index, slot) in slots) {
            if (!slot.changed) continue
            slot.changed = false
            val phase = when {
                slot.touching && !slot.reported -> Phase.DOWN
                slot.touching -> Phase.MOVE
                slot.reported -> Phase.UP
                else -> continue
            }
            if (slot.x == UNKNOWN || slot.y == UNKNOWN) continue
            slot.reported = slot.touching
            onSample(TouchSample(index, phase, slot.x, slot.y, timeMs))
        }
    }

    /** The kernel buffer overflowed and events are missing: what the fingers did since then is unknown. */
    private fun recover(timeMs: Long) {
        dropping = false
        for ((index, slot) in slots) {
            if (slot.reported) onSample(TouchSample(index, Phase.UP, slot.x, slot.y, timeMs))
            slot.touching = false
            slot.reported = false
            slot.changed = false
        }
    }

    private companion object {
        /** struct input_event of a 64 bit kernel: two longs of time, type, code, value. */
        const val EVENT_BYTES = 24
        const val UNKNOWN = Int.MIN_VALUE
        const val EV_SYN = 0
        const val EV_ABS = 3
        const val SYN_REPORT = 0
        const val SYN_DROPPED = 3
        const val ABS_MT_SLOT = 0x2f
        const val ABS_MT_POSITION_X = 0x35
        const val ABS_MT_POSITION_Y = 0x36
        const val ABS_MT_TRACKING_ID = 0x39
    }
}

/**
 * Converts a touchscreen position to screen pixels. The touchscreen doesn't turn along with the display.
 *
 * @param rotation the display rotation in quarter turns, the values of android.view.Surface.ROTATION_*.
 * @param width current width of the display, so already turned.
 */
fun TouchDevice.toScreen(rawX: Int, rawY: Int, rotation: Int, width: Int, height: Int): Pair<Int, Int> {
    val sideways = rotation % 2 == 1
    val naturalWidth = if (sideways) height else width
    val naturalHeight = if (sideways) width else height
    val x = (rawX.toLong() * naturalWidth / (maxX + 1)).toInt()
    val y = (rawY.toLong() * naturalHeight / (maxY + 1)).toInt()
    val (screenX, screenY) = when (rotation) {
        1 -> y to naturalWidth - 1 - x
        2 -> naturalWidth - 1 - x to naturalHeight - 1 - y
        3 -> naturalHeight - 1 - y to x
        else -> x to y
    }
    return screenX.coerceIn(0, width - 1) to screenY.coerceIn(0, height - 1)
}
