package com.boufnar.dnsswitch.update

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat
import com.boufnar.dnsswitch.DnsApp

/** Hears from Android how the installation goes. After a success, the old version is already gone. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val updater = (context.applicationContext as DnsApp).updater
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val question = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                if (question == null || intent.getBooleanExtra(SILENT, false)) {
                    abandon(context, intent)
                    updater.onNotInstalled(failed = false)
                } else {
                    try {
                        context.startActivity(question.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (_: ActivityNotFoundException) {
                        abandon(context, intent)
                        updater.onNotInstalled(failed = true)
                    }
                }
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> updater.onNotInstalled(failed = false)
            else -> updater.onNotInstalled(failed = true)
        }
    }

    private fun abandon(context: Context, intent: Intent) {
        val id = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        try {
            context.packageManager.packageInstaller.abandonSession(id)
        } catch (_: SecurityException) {
            // Already gone
        }
    }

    companion object {
        const val SILENT = "silent"
    }
}
