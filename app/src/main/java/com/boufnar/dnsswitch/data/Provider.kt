package com.boufnar.dnsswitch.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class Provider(val id: String, val name: String, val hostname: String, val custom: Boolean = false)

val BUILT_IN_PROVIDERS = listOf(
    Provider("cloudflare", "Cloudflare", "one.one.one.one"),
    Provider("google", "Google", "dns.google"),
    Provider("quad9", "Quad9", "dns.quad9.net"),
    Provider("adguard", "AdGuard", "dns.adguard-dns.com")
)

data class Preferences(
    val customProviders: List<Provider> = emptyList(),
    val selectedId: String = BUILT_IN_PROVIDERS.first().id,
    val cycleThroughAutomatic: Boolean = false,
    /** Package names of the apps that Private DNS is switched off for. */
    val offInApps: Set<String> = emptySet(),
    /** The hostname to go back to, while Private DNS is off because of an app. */
    val pausedHostname: String? = null,
    val autoUpdate: Boolean = true
) {
    val providers: List<Provider> get() = BUILT_IN_PROVIDERS + customProviders

    val selected: Provider
        get() = providers.firstOrNull { it.id == selectedId } ?: BUILT_IN_PROVIDERS.first()

    /** The name to show for a hostname, which may have been set outside this app. */
    fun nameFor(hostname: String?): String? =
        providers.firstOrNull { it.hostname.equals(hostname, ignoreCase = true) }?.name ?: hostname
}

object ProviderJson {
    fun encode(providers: List<Provider>): String = JSONArray().apply {
        for (p in providers) put(JSONObject().put("id", p.id).put("name", p.name).put("hostname", p.hostname))
    }.toString()

    /** Skips entries that can't be read. */
    fun decode(text: String?): List<Provider> {
        if (text.isNullOrEmpty()) return emptyList()
        val array = try {
            JSONArray(text)
        } catch (_: JSONException) {
            return emptyList()
        }
        return (0 until array.length()).mapNotNull { i ->
            val item = array.optJSONObject(i) ?: return@mapNotNull null
            val id = item.optString("id")
            val hostname = item.optString("hostname")
            if (id.isEmpty() || hostname.isEmpty()) return@mapNotNull null
            Provider(id, item.optString("name").ifEmpty { hostname }, hostname, custom = true)
        }
    }
}
