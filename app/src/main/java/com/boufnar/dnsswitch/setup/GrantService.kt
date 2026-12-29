package com.boufnar.dnsswitch.setup

import android.Manifest
import android.util.Log
import androidx.annotation.Keep
import java.io.IOException
import kotlin.system.exitProcess

/** Runs in a process of Shizuku, which has the same rights as adb. It only runs the command of the setup screen. */
@Keep
class GrantService : IGrantService.Stub() {
    override fun destroy() = exitProcess(0)

    override fun grant(packageName: String, userId: Int): Boolean = try {
        val process = ProcessBuilder(
            "pm", "grant", "--user", userId.toString(), packageName, Manifest.permission.WRITE_SECURE_SETTINGS
        ).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        val granted = process.waitFor() == 0
        if (!granted) Log.w("GrantService", output)
        granted
    } catch (e: IOException) {
        Log.w("GrantService", e)
        false
    }
}
