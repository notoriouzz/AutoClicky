/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.record

import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.RemoteException
import nl.tartaruzz.autoclicky.input.EvdevParser
import nl.tartaruzz.autoclicky.input.TouchDevice
import nl.tartaruzz.autoclicky.input.TouchSample
import nl.tartaruzz.autoclicky.input.toScreen
import nl.tartaruzz.autoclicky.shell.ITouchReader
import nl.tartaruzz.autoclicky.shell.ITouchSink

/** Where the touches of a recording come from. Everything happens on the main thread. */
interface TouchSource {
    /** True when the app underneath receives the touches directly, without a delay. */
    val isExact: Boolean

    /** The current time in the clock of the samples. */
    fun now(): Long

    /** @param onLost called when no more touches will come. Returns false when it can't start. */
    fun start(onSample: (TouchSample) -> Unit, onLost: () -> Unit): Boolean
    fun setPaused(paused: Boolean)
    fun stop()
}

/** Reads the touchscreen itself through [ITouchReader]. */
class ExactSource(
    private val reader: ITouchReader,
    private val devices: List<TouchDevice>,
    private val rotation: () -> Int,
    private val screenSize: () -> Pair<Int, Int>,
) : TouchSource {
    private val main = Handler(Looper.getMainLooper())
    private var death: IBinder.DeathRecipient? = null
    private var isActive = false

    override val isExact = true

    /** The kernel stamps its events with the wall clock. */
    override fun now(): Long = System.currentTimeMillis()

    override fun start(onSample: (TouchSample) -> Unit, onLost: () -> Unit): Boolean {
        val parsers = devices.mapIndexed { index, device ->
            EvdevParser { raw ->
                val (width, height) = screenSize()
                val (x, y) = device.toScreen(raw.x, raw.y, rotation(), width, height)
                onSample(raw.copy(pointer = index * SLOTS + raw.pointer, x = x, y = y))
            }
        }
        val sink = object : ITouchSink.Stub() {
            override fun onEvents(device: Int, events: ByteArray) {
                main.post { if (isActive) parsers.getOrNull(device)?.feed(events) }
            }
        }
        return try {
            val recipient = IBinder.DeathRecipient { main.post { if (isActive) onLost() } }
            reader.asBinder().linkToDeath(recipient, 0)
            death = recipient
            isActive = true
            reader.start(devices.map { it.path }.toTypedArray(), sink)
            true
        } catch (_: RemoteException) {
            isActive = false
            false
        }
    }

    override fun setPaused(paused: Boolean) = Unit

    override fun stop() {
        isActive = false
        try {
            death?.let { reader.asBinder().unlinkToDeath(it, 0) }
            reader.stop()
        } catch (_: RemoteException) {
            // Already gone.
        } catch (_: NoSuchElementException) {
            // The death was already reported.
        }
    }

    private companion object {
        const val SLOTS = 100
    }
}
