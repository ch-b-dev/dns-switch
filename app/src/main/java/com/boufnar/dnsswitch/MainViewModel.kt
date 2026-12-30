package com.boufnar.dnsswitch

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.boufnar.dnsswitch.apps.InstalledApp
import com.boufnar.dnsswitch.apps.InstalledApps
import com.boufnar.dnsswitch.data.Preferences
import com.boufnar.dnsswitch.data.Provider
import com.boufnar.dnsswitch.dns.DnsMode
import com.boufnar.dnsswitch.dns.DnsState
import com.boufnar.dnsswitch.dns.WriteResult
import com.boufnar.dnsswitch.setup.GrantResult
import com.boufnar.dnsswitch.setup.ShizukuState
import com.boufnar.dnsswitch.update.UpdateJob
import com.boufnar.dnsswitch.update.UpdateState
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

/** [noAnswer] is true while Private DNS is on but nothing can be opened through it. */
data class HomeState(val dns: DnsState?, val preferences: Preferences, val noAnswer: Boolean)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as DnsApp

    private val _hasPermission = MutableStateFlow(app.dns.hasPermission())
    val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    /** Null until the saved preferences are loaded. */
    val home: StateFlow<HomeState?> =
        combine(app.dns.observe(), app.store.preferences, app.serverCheck.observe(app.dns.observe()), ::HomeState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _shizuku = MutableStateFlow(ShizukuState.NOT_INSTALLED)
    val shizuku: StateFlow<ShizukuState> = _shizuku.asStateFlow()

    private val _granting = MutableStateFlow(false)
    val granting: StateFlow<Boolean> = _granting.asStateFlow()

    private val installedApps = InstalledApps(application)

    private val _apps = MutableStateFlow<List<InstalledApp>?>(null)
    val apps: StateFlow<List<InstalledApp>?> = _apps.asStateFlow()

    private val _canWatch = MutableStateFlow(installedApps.canWatch())
    val canWatch: StateFlow<Boolean> = _canWatch.asStateFlow()

    val update: StateFlow<UpdateState> = app.updater.state

    private val _messages = Channel<Int>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    init {
        // Whoever sees this app has left the chosen one, even if the accessibility service was stopped
        app.scope.launch { app.endPause() }
        viewModelScope.launch { if (app.store.current().autoUpdate) app.updater.check() }
    }

    fun loadApps() {
        viewModelScope.launch { _apps.value = installedApps.list() }
    }

    suspend fun loadIcon(packageName: String, size: Int): Bitmap? = installedApps.icon(packageName, size)

    fun setOffInApp(packageName: String, off: Boolean) {
        viewModelScope.launch { app.store.setOffInApp(packageName, off) }
    }

    fun checkPermission() {
        _canWatch.value = installedApps.canWatch()
        _hasPermission.value = app.dns.hasPermission()
        if (!_hasPermission.value || !_canWatch.value) _shizuku.value = app.shizuku.state()
    }

    fun shizukuIntent(): Intent? = app.shizuku.launchIntent()

    fun grantWithShizuku() {
        if (_granting.value) return
        _granting.value = true
        viewModelScope.launch {
            val result = app.shizuku.grant()
            _granting.value = false
            checkPermission()
            if (!hasPermission.value) {
                showMessage(if (result == GrantResult.DENIED) R.string.shizuku_denied else R.string.shizuku_failed)
            }
        }
    }

    fun allowRestrictedWithShizuku() {
        if (_granting.value) return
        _granting.value = true
        viewModelScope.launch {
            val result = app.shizuku.allowRestricted()
            _granting.value = false
            showMessage(
                when (result) {
                    GrantResult.GRANTED -> R.string.watch_restricted_done
                    GrantResult.DENIED -> R.string.shizuku_denied
                    GrantResult.FAILED -> R.string.watch_restricted_failed
                }
            )
        }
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

    fun setAutoUpdate(enabled: Boolean) {
        viewModelScope.launch {
            app.store.setAutoUpdate(enabled)
            UpdateJob.schedule(app, enabled)
        }
    }

    /** Installs the update if there is one, otherwise looks for one. Goes on when the screen is closed. */
    fun update() {
        app.scope.launch {
            if (update.value is UpdateState.Available) app.updater.install(silent = false) else app.updater.check()
        }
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
