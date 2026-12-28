package com.boufnar.dnsswitch

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.boufnar.dnsswitch.data.Preferences
import com.boufnar.dnsswitch.data.Provider
import com.boufnar.dnsswitch.dns.DnsMode
import com.boufnar.dnsswitch.dns.DnsState
import com.boufnar.dnsswitch.dns.WriteResult
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class HomeState(val dns: DnsState?, val preferences: Preferences)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as DnsApp

    private val _hasPermission = MutableStateFlow(app.dns.hasPermission())
    val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    /** Null until the saved preferences are loaded. */
    val home: StateFlow<HomeState?> = combine(app.dns.observe(), app.store.preferences, ::HomeState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = Channel<Int>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun checkPermission() {
        _hasPermission.value = app.dns.hasPermission()
    }

    fun showMessage(@StringRes message: Int) {
        _messages.trySend(message)
    }

    fun setOn(on: Boolean) = change { app.setMode(if (on) DnsMode.ON else DnsMode.OFF) }

    fun select(provider: Provider) = change {
        app.store.select(provider.id)
        app.refreshHostname()
    }

    /** [id] is null for a new provider. */
    fun saveCustom(id: String?, name: String, hostname: String) = change {
        val provider = Provider(
            id = id ?: UUID.randomUUID().toString(),
            name = name.trim().ifEmpty { hostname },
            hostname = hostname,
            custom = true
        )
        app.store.saveCustom(provider)
        if (app.store.current().selected.id == provider.id) app.refreshHostname() else WriteResult.SUCCESS
    }

    fun deleteCustom(provider: Provider) = change {
        val wasSelected = app.store.current().selected.id == provider.id
        app.store.deleteCustom(provider.id)
        if (wasSelected) app.refreshHostname() else WriteResult.SUCCESS
    }

    fun setCycleThroughAutomatic(enabled: Boolean) {
        viewModelScope.launch { app.store.setCycleThroughAutomatic(enabled) }
    }

    private fun change(action: suspend () -> WriteResult) {
        viewModelScope.launch {
            when (action()) {
                WriteResult.SUCCESS -> Unit
                WriteResult.NO_PERMISSION -> checkPermission()
                WriteResult.REFUSED -> showMessage(R.string.error_refused)
            }
        }
    }
}
