package com.boufnar.dnsswitch.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.boufnar.dnsswitch.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

private const val LATEST = "https://api.github.com/repos/ch-b-dev/dns-switch/releases/latest"
private const val TIMEOUT = 15_000

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data object CheckFailed : UpdateState
    data class Available(val release: Release, val failed: Boolean = false) : UpdateState
    data class Downloading(val release: Release, val percent: Int) : UpdateState
    data class Installing(val release: Release) : UpdateState
}

/** Finds new versions on GitHub and installs them. Android refuses an APK that has another signing key. */
class Updater(private val context: Context) {
    private val working = Mutex()
    private val file = File(context.cacheDir, "update.apk")

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    /** Whether an update can be installed while nobody is looking at the phone. */
    fun canInstallSilently(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && context.packageManager.canRequestPackageInstalls()

    suspend fun check() {
        if (!working.tryLock()) return
        try {
            if (_state.value is UpdateState.Installing) return
            _state.value = UpdateState.Checking
            _state.value = withContext(Dispatchers.IO) { find() }
        } finally {
            if (_state.value == UpdateState.Checking) _state.value = UpdateState.Idle
            working.unlock()
        }
    }

    /** Set [silent] if nobody is there to answer a question from Android. */
    suspend fun install(silent: Boolean) {
        if (!working.tryLock()) return
        val release = (_state.value as? UpdateState.Available)?.release
        try {
            if (release == null) return
            _state.value = UpdateState.Downloading(release, 0)
            withContext(Dispatchers.IO) {
                download(release)
                checkPackage()
                _state.value = UpdateState.Installing(release)
                commit(silent)
            }
        } catch (_: IOException) {
            _state.value = UpdateState.Available(release!!, failed = true)
        } finally {
            file.delete()
            // Only if the work was cancelled
            if (_state.value is UpdateState.Downloading) _state.value = UpdateState.Available(release!!)
            working.unlock()
        }
    }

    /** Call when Android didn't install the update. */
    fun onNotInstalled(failed: Boolean) {
        val release = (_state.value as? UpdateState.Installing)?.release ?: return
        _state.value = UpdateState.Available(release, failed)
    }

    private fun find(): UpdateState {
        val release = try {
            val connection = open(LATEST)
            try {
                Release.parse(connection.inputStream.bufferedReader().use { it.readText() })
            } finally {
                connection.disconnect()
            }
        } catch (_: IOException) {
            null
        }
        return when {
            release == null -> UpdateState.CheckFailed
            isNewer(release.version, BuildConfig.VERSION_NAME) -> UpdateState.Available(release)
            else -> UpdateState.UpToDate
        }
    }

    private suspend fun download(release: Release) {
        val digest = MessageDigest.getInstance("SHA-256")
        var received = 0L
        val connection = open(release.url)
        try {
            connection.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        received += count
                        if (received > release.size) throw IOException("Larger than announced")
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                        _state.value = UpdateState.Downloading(release, (received * 100 / release.size).toInt())
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
        val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
        if (sha256 != release.sha256) throw IOException("Wrong checksum")
    }

    /** The APK has to be this app in a newer version, or a wrong upload could install something else. */
    private fun checkPackage() {
        val installed = context.packageManager.getPackageInfo(context.packageName, 0)
        val update = context.packageManager.getPackageArchiveInfo(file.path, 0) ?: throw IOException("Not an APK")
        if (update.packageName != installed.packageName ||
            PackageInfoCompat.getLongVersionCode(update) <= PackageInfoCompat.getLongVersionCode(installed)
        ) throw IOException("Not an update of this app")
    }

    private fun commit(silent: Boolean) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(file.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                session.openWrite("update", 0, file.length()).use { output ->
                    file.inputStream().use { it.copyTo(output) }
                    session.fsync(output)
                }
                val intent = Intent(context, InstallReceiver::class.java).putExtra(InstallReceiver.SILENT, silent)
                // Android adds the result to the intent, so it has to be mutable
                val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val result = PendingIntent.getBroadcast(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or mutable)
                session.commit(result.intentSender)
            }
        } catch (e: IOException) {
            installer.abandonSession(id)
            throw e
        } catch (e: SecurityException) {
            throw IOException(e)
        }
    }

    private fun open(url: String): HttpURLConnection {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT
        connection.readTimeout = TIMEOUT
        // The default one tells the phone model
        connection.setRequestProperty("User-Agent", "DNS-Switch")
        if (connection.responseCode != HttpURLConnection.HTTP_OK) {
            connection.disconnect()
            throw IOException("HTTP ${connection.responseCode}")
        }
        return connection
    }
}
