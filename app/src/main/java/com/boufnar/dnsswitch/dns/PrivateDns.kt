package com.boufnar.dnsswitch.dns

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

enum class WriteResult { SUCCESS, NO_PERMISSION, REFUSED }

/** Reads and writes Android's own Private DNS setting. */
class PrivateDns(private val context: Context) {
    private val resolver = context.contentResolver

    fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    /** Null if this phone doesn't let the app read the setting. */
    fun read(): DnsState? = try {
        DnsState(
            mode = DnsMode.fromValue(Settings.Global.getString(resolver, KEY_MODE)),
            hostname = Settings.Global.getString(resolver, KEY_HOSTNAME)?.takeIf { it.isNotBlank() }
        )
    } catch (e: SecurityException) {
        Log.w(TAG, "Could not read Private DNS", e)
        null
    }

    /** Emits the current state, then every change, including ones made in system settings. */
    fun observe(): Flow<DnsState?> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(read())
            }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(KEY_MODE), false, observer)
        resolver.registerContentObserver(Settings.Global.getUriFor(KEY_HOSTNAME), false, observer)
        trySend(read())
        awaitClose { resolver.unregisterContentObserver(observer) }
    }.conflate().distinctUntilChanged()

    /** [hostname] is only used, and required, for [DnsMode.ON]. */
    fun write(mode: DnsMode, hostname: String? = null): WriteResult {
        if (!hasPermission()) return WriteResult.NO_PERMISSION
        return try {
            // The hostname goes first, so Android never switches on with the previous one
            if (mode == DnsMode.ON) {
                Settings.Global.putString(resolver, KEY_HOSTNAME, requireNotNull(hostname))
            }
            Settings.Global.putString(resolver, KEY_MODE, mode.value)
            // Android can ignore a change without reporting it, so check what was really stored
            val stored = read()
            val changed = stored != null && stored.mode == mode && (mode != DnsMode.ON || stored.hostname == hostname)
            if (changed) WriteResult.SUCCESS else WriteResult.REFUSED
        } catch (e: SecurityException) {
            Log.w(TAG, "Could not change Private DNS", e)
            WriteResult.REFUSED
        }
    }

    private companion object {
        const val TAG = "PrivateDns"
        const val KEY_MODE = "private_dns_mode"
        const val KEY_HOSTNAME = "private_dns_specifier"
    }
}
