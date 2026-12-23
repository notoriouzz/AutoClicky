/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.shell

import android.os.IBinder
import android.os.RemoteException
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import android.util.Log
import androidx.annotation.Keep
import java.io.FileDescriptor
import kotlin.system.exitProcess

/**
 * Reads the touchscreen for the app. Shizuku starts this class in its own process with the rights of "adb shell",
 * because an ordinary app isn't allowed to open /dev/input.
 */
@Keep
class TouchReaderService @Keep constructor() : ITouchReader.Stub() {

    /** Identifies the active run: a thread of an earlier run sees another value and ends. */
    @Volatile private var run: Any? = null

    override fun listDevices(): String =
        ProcessBuilder("getevent", "-pl").redirectErrorStream(true).start().run {
            inputStream.bufferedReader().use { it.readText() }.also { waitFor() }
        }

    override fun start(paths: Array<String>, sink: ITouchSink) {
        require(paths.all { it.matches(Regex("/dev/input/event\\d+")) }) { "Not an input device" }
        val current = Any()
        run = current
        sink.asBinder().linkToDeath(IBinder.DeathRecipient { if (run === current) run = null }, 0)
        paths.forEachIndexed { index, path ->
            Thread({ read(index, path, sink, current) }, "touch-$index").start()
        }
    }

    override fun stop() {
        run = null
    }

    override fun destroy() {
        exitProcess(0)
    }

    private fun read(index: Int, path: String, sink: ITouchSink, current: Any) {
        var device: FileDescriptor? = null
        try {
            device = Os.open(path, OsConstants.O_RDONLY or OsConstants.O_CLOEXEC, 0)
            val ready = StructPollfd().apply { fd = device; events = OsConstants.POLLIN.toShort() }
            val buffer = ByteArray(64 * EVENT_BYTES)
            while (run === current) {
                // The timeout is what lets this thread notice that it has to stop.
                if (Os.poll(arrayOf(ready), POLL_MS) == 0) continue
                val length = Os.read(device, buffer, 0, buffer.size)
                if (length <= 0) break
                sink.onEvents(index, buffer.copyOf(length))
            }
        } catch (e: ErrnoException) {
            Log.w(TAG, "Can't read $path", e)
        } catch (e: RemoteException) {
            Log.w(TAG, "The app is gone", e)
        } finally {
            device?.let { runCatching { Os.close(it) } }
        }
    }

    private companion object {
        const val EVENT_BYTES = 24
        const val POLL_MS = 200
        const val TAG = "TouchReader"
    }
}
