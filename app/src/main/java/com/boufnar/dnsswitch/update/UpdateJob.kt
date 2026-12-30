package com.boufnar.dnsswitch.update

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.boufnar.dnsswitch.DnsApp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val JOB_ID = 1
private const val DAY = 24L * 60 * 60 * 1000

/** Updates the app about once a day, while the phone is on Wi-Fi and nobody uses it. */
class UpdateJob : JobService() {
    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val app = application as DnsApp
        work = app.scope.launch {
            val preferences = app.store.current()
            // An update restarts the app, which would switch Private DNS on inside a chosen app
            if (preferences.autoUpdate && preferences.pausedHostname == null && app.updater.canInstallSilently()) {
                app.updater.check()
                app.updater.install(silent = true)
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        return true
    }

    companion object {
        fun schedule(context: Context, enabled: Boolean) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            if (!enabled) {
                scheduler.cancel(JOB_ID)
            } else if (scheduler.getPendingJob(JOB_ID) == null) {
                scheduler.schedule(
                    JobInfo.Builder(JOB_ID, ComponentName(context, UpdateJob::class.java))
                        .setPeriodic(DAY)
                        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED)
                        .setRequiresDeviceIdle(true)
                        .build()
                )
            }
        }
    }
}
