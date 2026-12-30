package com.boufnar.dnsswitch.setup

import android.Manifest
import android.util.Log
import androidx.annotation.Keep
import java.io.IOException
import kotlin.system.exitProcess

/** Runs in a process of Shizuku, which has the same rights as adb. It only runs the commands below. */
@Keep
class GrantService : IGrantService.Stub() {
    override fun destroy() = exitProcess(0)

    /** The command of the setup screen. */
    override fun grant(packageName: String, userId: Int): Boolean =
        run("pm", "grant", "--user", userId.toString(), packageName, Manifest.permission.WRITE_SECURE_SETTINGS) != null

    /** Does the same as "Allow restricted settings" in the app info, which some phones don't have. */
    override fun allowRestricted(packageName: String, userId: Int): Boolean {
        val user = userId.toString()
        run("cmd", "appops", "set", "--user", user, packageName, RESTRICTED, "allow") ?: return false
        // The command can fail without saying so
        return run("cmd", "appops", "get", "--user", user, packageName, RESTRICTED)?.contains("$RESTRICTED: allow") == true
    }

    /** What the command printed, or null if it failed. */
    private fun run(vararg command: String): String? = try {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        if (process.waitFor() == 0) {
            output
        } else {
            Log.w("GrantService", output)
            null
        }
    } catch (e: IOException) {
        Log.w("GrantService", e)
        null
    }

    private companion object {
        const val RESTRICTED = "ACCESS_RESTRICTED_SETTINGS"
    }
}
