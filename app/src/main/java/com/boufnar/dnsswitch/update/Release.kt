package com.boufnar.dnsswitch.update

import org.json.JSONException
import org.json.JSONObject

private const val DOWNLOADS = "https://github.com/ch-b-dev/dns-switch/releases/download/"
private const val MAX_SIZE = 50L * 1024 * 1024
private val SHA_256 = Regex("sha256:[0-9a-f]{64}")

/** A published version. [sha256] is the checksum GitHub calculated for the APK. */
data class Release(val version: String, val url: String, val size: Long, val sha256: String) {
    companion object {
        /** Reads GitHub's answer. Null if there is no APK in it that can be checked. */
        fun parse(json: String): Release? = try {
            val release = JSONObject(json)
            val assets = release.getJSONArray("assets")
            (0 until assets.length()).map(assets::getJSONObject)
                .firstOrNull { it.getString("name").endsWith(".apk") }
                ?.let { apk ->
                    Release(
                        version = release.getString("tag_name").removePrefix("v"),
                        url = apk.getString("browser_download_url"),
                        size = apk.getLong("size"),
                        sha256 = apk.getString("digest")
                    )
                }
                ?.takeIf { it.url.startsWith(DOWNLOADS) && it.size in 1..MAX_SIZE && SHA_256.matches(it.sha256) }
                ?.let { it.copy(sha256 = it.sha256.removePrefix("sha256:")) }
        } catch (_: JSONException) {
            null
        }
    }
}

/** Compares versions such as 1.10.0 and 1.9.0 number by number. Anything else is never newer. */
fun isNewer(version: String, installed: String): Boolean {
    val new = numbers(version) ?: return false
    val old = numbers(installed.substringBefore('-')) ?: return false
    for (i in 0 until maxOf(new.size, old.size)) {
        val difference = new.getOrElse(i) { 0 }.compareTo(old.getOrElse(i) { 0 })
        if (difference != 0) return difference > 0
    }
    return false
}

private fun numbers(version: String): List<Int>? =
    version.split('.').map { it.toIntOrNull() ?: return null }
