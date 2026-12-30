package com.boufnar.dnsswitch.apps

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.view.accessibility.AccessibilityManager
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledApp(val packageName: String, val name: String, val game: Boolean)

class InstalledApps(private val context: Context) {
    private val packages = context.packageManager

    /** Every app with an icon on the home screen, except this one. */
    suspend fun list(): List<InstalledApp> = withContext(Dispatchers.IO) {
        packages.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != context.packageName }
            .map { InstalledApp(it.packageName, it.loadLabel(packages).toString(), it.category == ApplicationInfo.CATEGORY_GAME) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    /** Null if the app was just uninstalled. */
    suspend fun icon(packageName: String, size: Int): Bitmap? = withContext(Dispatchers.IO) {
        runCatching { packages.getApplicationIcon(packageName).toBitmap(size, size) }.getOrNull()
    }

    /** Whether the user allowed [AppWatchService] in the accessibility settings. */
    fun canWatch(): Boolean = context.getSystemService(AccessibilityManager::class.java)
        .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        .any { it.resolveInfo.serviceInfo.packageName == context.packageName }
}
