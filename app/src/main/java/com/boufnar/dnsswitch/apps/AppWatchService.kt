package com.boufnar.dnsswitch.apps

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.pm.PackageManager
import android.view.accessibility.AccessibilityEvent
import com.boufnar.dnsswitch.DnsApp
import kotlinx.coroutines.launch

/** Notices which app is open, to switch Private DNS off for the chosen ones. */
class AppWatchService : AccessibilityService() {
    private val app get() = application as DnsApp
    private var current: String? = null

    /** The app in front is unknown here. If it is a chosen one, its next window pauses again. */
    override fun onServiceConnected() {
        current = null
        app.scope.launch { app.endPause() }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString() ?: return
        // Only a change of app counts. Otherwise a tap on the tile inside a chosen app would be undone.
        if (packageName == current) return
        val className = event.className?.toString() ?: return
        if (!isActivity(packageName, className)) return
        current = packageName
        app.scope.launch { app.onAppOpened(packageName) }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        app.scope.launch { app.endPause() }
        super.onDestroy()
    }

    /** Keyboards, the notification shade and floating windows open on top of an app without leaving it. */
    private fun isActivity(packageName: String, className: String): Boolean = try {
        packageManager.getActivityInfo(ComponentName(packageName, className), 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}
