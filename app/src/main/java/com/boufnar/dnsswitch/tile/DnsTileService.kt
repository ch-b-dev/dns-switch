package com.boufnar.dnsswitch.tile

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.boufnar.dnsswitch.DnsApp
import com.boufnar.dnsswitch.MainActivity
import com.boufnar.dnsswitch.R
import com.boufnar.dnsswitch.data.Preferences
import com.boufnar.dnsswitch.dns.DnsMode
import com.boufnar.dnsswitch.dns.DnsState
import com.boufnar.dnsswitch.dns.WriteResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class DnsTileService : TileService() {
    private val app get() = application as DnsApp
    private var updates: Job? = null

    /** Called whenever the tile becomes visible, so it always catches up with system settings. */
    override fun onStartListening() {
        updates?.cancel()
        updates = app.scope.launch {
            val failing = app.serverCheck.observe(app.dns.observe())
            combine(app.dns.observe(), app.store.preferences, failing, ::Triple)
                .collect { (state, preferences, noAnswer) -> show(state, preferences, noAnswer) }
        }
    }

    override fun onStopListening() {
        updates?.cancel()
        updates = null
    }

    override fun onDestroy() {
        updates?.cancel()
        super.onDestroy()
    }

    override fun onClick() {
        if (isLocked) unlockAndRun(::switch) else switch()
    }

    private fun switch() {
        if (!app.dns.hasPermission()) {
            openApp()
            return
        }
        app.scope.launch {
            when (app.switchToNext()) {
                WriteResult.SUCCESS -> Unit
                WriteResult.NO_PERMISSION -> openApp()
                WriteResult.REFUSED ->
                    Toast.makeText(app, R.string.error_refused, Toast.LENGTH_LONG).show()
            }
        }
    }

    /** The app shows the setup screen by itself while the permission is missing. */
    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun show(state: DnsState?, preferences: Preferences, noAnswer: Boolean) {
        val tile = qsTile ?: return
        val status = when {
            !app.dns.hasPermission() -> getString(R.string.tile_setup_needed)
            state == null -> getString(R.string.status_unknown)
            state.mode == DnsMode.OFF -> getString(R.string.status_off)
            state.mode == DnsMode.AUTOMATIC -> getString(R.string.status_automatic)
            noAnswer -> getString(R.string.tile_no_answer)
            else -> preferences.nameFor(state.hostname) ?: getString(R.string.status_on)
        }
        val on = state?.mode == DnsMode.ON
        val icon = if (app.dns.hasPermission()) tileIcon(state?.mode, noAnswer) else R.drawable.ic_tile_no_answer
        tile.icon = Icon.createWithResource(this, icon)
        tile.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.label = getString(R.string.tile_label)
            tile.subtitle = status
        } else {
            // Android 9 has no subtitle, so the label carries the status
            tile.label = getString(R.string.tile_label_with_status, status)
        }
        tile.contentDescription = getString(R.string.tile_label_with_status, status)
        tile.updateTile()
    }
}
