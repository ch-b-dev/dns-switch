package com.boufnar.dnsswitch.setup

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.Process
import android.os.RemoteException
import com.boufnar.dnsswitch.BuildConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

enum class ShizukuState { NOT_INSTALLED, NOT_RUNNING, READY }

enum class GrantResult { GRANTED, DENIED, FAILED }

/** Gets permissions through the Shizuku app instead of a computer. Needed only once. */
class ShizukuSetup(private val context: Context) {
    fun state(): ShizukuState = when {
        // Sui, the version for rooted phones, has no app of its own but answers all the same
        Shizuku.pingBinder() -> ShizukuState.READY
        launchIntent() != null -> ShizukuState.NOT_RUNNING
        else -> ShizukuState.NOT_INSTALLED
    }

    fun launchIntent(): Intent? = context.packageManager.getLaunchIntentForPackage(PACKAGE)

    suspend fun grant(): GrantResult = ask(IGrantService::grant)

    /** Lets the user turn on the accessibility service, which Android blocks for apps installed from a file. */
    suspend fun allowRestricted(): GrantResult = ask(IGrantService::allowRestricted)

    private suspend fun ask(action: IGrantService.(String, Int) -> Boolean): GrantResult = try {
        when {
            !Shizuku.pingBinder() || Shizuku.isPreV11() -> GrantResult.FAILED
            !askPermission() -> GrantResult.DENIED
            withTimeoutOrNull(TIMEOUT) { runService(action) } == true -> GrantResult.GRANTED
            else -> GrantResult.FAILED
        }
    } catch (_: RuntimeException) {
        // Shizuku throws these when it stops in the middle of a call
        GrantResult.FAILED
    }

    private suspend fun askPermission(): Boolean {
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return true
        // Shizuku doesn't ask again after "Deny and don't ask again"
        if (Shizuku.shouldShowRequestPermissionRationale()) return false
        val answer = CompletableDeferred<Boolean>()
        val listener = Shizuku.OnRequestPermissionResultListener { _, result ->
            answer.complete(result == PackageManager.PERMISSION_GRANTED)
        }
        val stopped = Shizuku.OnBinderDeadListener { answer.complete(false) }
        Shizuku.addRequestPermissionResultListener(listener)
        Shizuku.addBinderDeadListener(stopped)
        try {
            Shizuku.requestPermission(0)
            return answer.await()
        } finally {
            Shizuku.removeRequestPermissionResultListener(listener)
            Shizuku.removeBinderDeadListener(stopped)
        }
    }

    private suspend fun runService(action: IGrantService.(String, Int) -> Boolean): Boolean {
        val service = CompletableDeferred<IBinder?>()
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, binder: IBinder?) {
                service.complete(binder)
            }

            override fun onServiceDisconnected(name: ComponentName) {
                service.complete(null)
            }
        }
        val args = Shizuku.UserServiceArgs(ComponentName(context, GrantService::class.java))
            .daemon(false)
            .processNameSuffix("grant")
            .tag("grant")
            .version(BuildConfig.VERSION_CODE)
        Shizuku.bindUserService(args, connection)
        try {
            val binder = service.await()?.takeIf { it.pingBinder() } ?: return false
            return withContext(Dispatchers.IO) {
                IGrantService.Stub.asInterface(binder).action(context.packageName, Process.myUid() / UIDS_PER_USER)
            }
        } catch (_: RemoteException) {
            return false
        } finally {
            if (Shizuku.pingBinder()) Shizuku.unbindUserService(args, connection, true)
        }
    }

    companion object {
        const val WEBSITE = "https://shizuku.rikka.app/"
        private const val PACKAGE = "moe.shizuku.privileged.api"
        private const val TIMEOUT = 20_000L
        /** Android numbers the apps of each user, or of a work profile, in blocks of this size. */
        private const val UIDS_PER_USER = 100_000
    }
}
