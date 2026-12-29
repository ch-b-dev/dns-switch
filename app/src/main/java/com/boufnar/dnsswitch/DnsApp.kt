package com.boufnar.dnsswitch

import android.app.Application
import com.boufnar.dnsswitch.data.PreferenceStore
import com.boufnar.dnsswitch.dns.DnsMode
import com.boufnar.dnsswitch.dns.PrivateDns
import com.boufnar.dnsswitch.dns.ServerCheck
import com.boufnar.dnsswitch.dns.WriteResult
import com.boufnar.dnsswitch.dns.nextMode
import com.boufnar.dnsswitch.setup.ShizukuSetup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
    private val writing = Mutex()

    suspend fun setMode(mode: DnsMode): WriteResult = writing.withLock { apply(mode) }

    /** One tap on the tile. Quick taps wait for each other, so none is lost. */
    suspend fun switchToNext(): WriteResult = writing.withLock {
        val current = dns.read()?.mode ?: DnsMode.OFF
        apply(nextMode(current, store.current().cycleThroughAutomatic))
    }

    /** Uses the selected provider right away if Private DNS is on. */
    suspend fun refreshHostname(): WriteResult = writing.withLock {
        if (dns.read()?.mode == DnsMode.ON) apply(DnsMode.ON) else WriteResult.SUCCESS
    }

    private suspend fun apply(mode: DnsMode): WriteResult {
        val hostname = store.current().selected.hostname
        return withContext(Dispatchers.IO) { dns.write(mode, hostname) }
    }
}
