package com.boufnar.dnsswitch

import android.app.Application
import com.boufnar.dnsswitch.data.PreferenceStore
import com.boufnar.dnsswitch.dns.DnsMode
import com.boufnar.dnsswitch.dns.PrivateDns
import com.boufnar.dnsswitch.dns.ServerCheck
import com.boufnar.dnsswitch.dns.WriteResult
import com.boufnar.dnsswitch.dns.nextMode
import com.boufnar.dnsswitch.setup.ShizukuSetup
import com.boufnar.dnsswitch.update.UpdateJob
import com.boufnar.dnsswitch.update.Updater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class DnsApp : Application() {
    /** Outlives the tile service, which Android can stop right after a tap. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val dns by lazy { PrivateDns(this) }
    val serverCheck by lazy { ServerCheck(this) }
    val shizuku by lazy { ShizukuSetup(this) }
    val store by lazy { PreferenceStore(this) }
    val updater by lazy { Updater(this) }
    private val writing = Mutex()

    override fun onCreate() {
        super.onCreate()
        scope.launch { UpdateJob.schedule(this@DnsApp, store.current().autoUpdate) }
    }

    suspend fun setMode(mode: DnsMode): WriteResult = writing.withLock {
        forgetPause()
        apply(mode)
    }

    /** One tap on the tile. Quick taps wait for each other, so none is lost. */
    suspend fun switchToNext(): WriteResult = writing.withLock {
        forgetPause()
        val current = dns.read()?.mode ?: DnsMode.OFF
        apply(nextMode(current, store.current().cycleThroughAutomatic))
    }

    /** Uses the selected provider right away if Private DNS is on. */
    suspend fun refreshHostname(): WriteResult = writing.withLock {
        if (store.current().pausedHostname != null) store.setPausedHostname(store.current().selected.hostname)
        if (dns.read()?.mode == DnsMode.ON) apply(DnsMode.ON) else WriteResult.SUCCESS
    }

    /** Call when another app comes to the front. */
    suspend fun onAppOpened(packageName: String) = writing.withLock {
        if (packageName in store.current().offInApps) pause() else resume()
    }

    /** Switches back on if a chosen app was the reason for being off. */
    suspend fun endPause() = writing.withLock { resume() }

    private suspend fun pause() {
        val state = dns.read()
        if (state?.mode != DnsMode.ON) return
        // Saved first, so the way back is known even if Android stops the app right here
        store.setPausedHostname(state.hostname ?: store.current().selected.hostname)
        val result = withContext(Dispatchers.IO) { dns.write(DnsMode.OFF) }
        if (result != WriteResult.SUCCESS) store.setPausedHostname(null)
    }

    private suspend fun resume() {
        val hostname = store.current().pausedHostname ?: return
        // Any other mode was chosen by the user in the meantime, so it stays
        if (dns.read()?.mode == DnsMode.OFF) {
            val result = withContext(Dispatchers.IO) { dns.write(DnsMode.ON, hostname) }
            if (result != WriteResult.SUCCESS) return
        }
        store.setPausedHostname(null)
    }

    /** The user's own choice counts more than what an app was waiting to restore. */
    private suspend fun forgetPause() {
        if (store.current().pausedHostname != null) store.setPausedHostname(null)
    }

    private suspend fun apply(mode: DnsMode): WriteResult {
        val hostname = store.current().selected.hostname
        return withContext(Dispatchers.IO) { dns.write(mode, hostname) }
    }
}
