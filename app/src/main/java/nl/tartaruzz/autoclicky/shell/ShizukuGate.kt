/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.shell

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withTimeoutOrNull
import nl.tartaruzz.autoclicky.BuildConfig
import rikka.shizuku.Shizuku

enum class ShizukuStatus { NOT_INSTALLED, NOT_RUNNING, NO_PERMISSION, READY }

/** The connection with Shizuku, the app that starts [TouchReaderService] with the rights of "adb shell". */
class ShizukuGate(private val context: Context) {

    private val _status = MutableStateFlow(ShizukuStatus.NOT_INSTALLED)
    val status: StateFlow<ShizukuStatus> = _status

    private var connection = CompletableDeferred<ITouchReader>()

    private val serviceArgs = Shizuku.UserServiceArgs(ComponentName(context, TouchReaderService::class.java))
        .daemon(false)
        .processNameSuffix("touch")
        .tag("touch")
        .version(BuildConfig.VERSION_CODE)
        .debuggable(BuildConfig.DEBUG)

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (binder != null && binder.pingBinder()) connection.complete(ITouchReader.Stub.asInterface(binder))
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            connection = CompletableDeferred()
        }
    }

    init {
        Shizuku.addBinderReceivedListenerSticky { refresh() }
        Shizuku.addBinderDeadListener { refresh() }
        Shizuku.addRequestPermissionResultListener { _, _ -> refresh() }
        refresh()
    }

    /** Installing Shizuku isn't announced, so the screens call this when they come to the front. */
    fun refresh() {
        _status.value = when {
            Shizuku.pingBinder() ->
                if (hasPermission()) ShizukuStatus.READY else ShizukuStatus.NO_PERMISSION
            isInstalled() -> ShizukuStatus.NOT_RUNNING
            else -> ShizukuStatus.NOT_INSTALLED
        }
    }

    /** Returns false when Shizuku won't ask anymore: the user then has to allow it in the Shizuku app. */
    fun requestPermission(): Boolean {
        if (!Shizuku.pingBinder() || Shizuku.shouldShowRequestPermissionRationale()) return false
        Shizuku.requestPermission(0)
        return true
    }

    /** The reader, or null when exact recording isn't possible right now. */
    suspend fun connect(): ITouchReader? {
        refresh()
        if (status.value != ShizukuStatus.READY) return null
        if (connection.isCompleted && !connection.await().asBinder().pingBinder()) connection = CompletableDeferred()
        return try {
            if (!connection.isCompleted) Shizuku.bindUserService(serviceArgs, serviceConnection)
            withTimeoutOrNull(CONNECT_TIMEOUT_MS) { connection.await() }
        } catch (e: RuntimeException) {
            // Shizuku stopped, or its version is too old for this service.
            Log.w("ShizukuGate", "Can't start the touch reader", e)
            null
        }
    }

    private fun hasPermission(): Boolean = try {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: RuntimeException) {
        false
    }

    private fun isInstalled(): Boolean = try {
        context.packageManager.getPackageInfo(PACKAGE, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    companion object {
        const val PACKAGE = "moe.shizuku.privileged.api"
        private const val CONNECT_TIMEOUT_MS = 6_000L
    }
}
