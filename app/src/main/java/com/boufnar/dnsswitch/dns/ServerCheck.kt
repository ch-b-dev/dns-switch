package com.boufnar.dnsswitch.dns

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.transformLatest

/**
 * Notices when sites can't open because the Private DNS server doesn't answer. The app has no internet
 * permission to ask the server itself, so it relies on the check Android makes on every network.
 */
class ServerCheck(context: Context) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    /** True while Private DNS is on and Android can't reach the internet. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(dns: Flow<DnsState?>): Flow<Boolean> = dns.distinctUntilChanged().flatMapLatest { state ->
        if (state?.mode == DnsMode.ON) failing() else flowOf(false)
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun failing(): Flow<Boolean> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(isFailing(capabilities))
            }

            override fun onLost(network: Network) {
                trySend(false)
            }
        }
        // Without a network there is no callback at first
        trySend(false)
        connectivity.registerDefaultNetworkCallback(callback)
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }.conflate().distinctUntilChanged().transformLatest { failing ->
        // After every change Android needs a moment to check the network again
        if (failing) {
            emit(false)
            delay(CHECK_TIME)
        }
        emit(failing)
    }

    private fun isFailing(network: NetworkCapabilities): Boolean =
        network.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            !network.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
            // A Wi-Fi login page is waiting, or a VPN has its own DNS
            !network.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) &&
            !network.hasTransport(NetworkCapabilities.TRANSPORT_VPN)

    private companion object {
        const val CHECK_TIME = 4_000L
    }
}
