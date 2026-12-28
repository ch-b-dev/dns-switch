package com.boufnar.dnsswitch

import com.boufnar.dnsswitch.data.Preferences
import com.boufnar.dnsswitch.data.Provider
import com.boufnar.dnsswitch.data.ProviderJson
import com.boufnar.dnsswitch.dns.DnsMode
import com.boufnar.dnsswitch.dns.nextMode
import org.junit.Assert.assertEquals
import org.junit.Test

class ProviderTest {
    private val home = Provider("1", "Home", "dns.home.example", custom = true)

    @Test
    fun savedProvidersSurviveARoundTrip() {
        assertEquals(listOf(home), ProviderJson.decode(ProviderJson.encode(listOf(home))))
    }

    @Test
    fun damagedDataIsSkipped() {
        assertEquals(emptyList<Provider>(), ProviderJson.decode(null))
        assertEquals(emptyList<Provider>(), ProviderJson.decode("not json"))
        assertEquals(
            listOf(home),
            ProviderJson.decode("""[5,{"id":"2"},{"id":"1","name":"Home","hostname":"dns.home.example"}]""")
        )
    }

    @Test
    fun missingSelectionFallsBackToCloudflare() {
        assertEquals("one.one.one.one", Preferences(selectedId = "gone").selected.hostname)
    }

    @Test
    fun unknownHostnamesKeepTheirOwnName() {
        val preferences = Preferences(customProviders = listOf(home))
        assertEquals("Home", preferences.nameFor("dns.home.example"))
        assertEquals("Google", preferences.nameFor("DNS.Google"))
        assertEquals("other.example", preferences.nameFor("other.example"))
        assertEquals(null, preferences.nameFor(null))
    }

    @Test
    fun tapOrder() {
        assertEquals(DnsMode.ON, nextMode(DnsMode.OFF, false))
        assertEquals(DnsMode.OFF, nextMode(DnsMode.ON, false))
        assertEquals(DnsMode.ON, nextMode(DnsMode.AUTOMATIC, false))
        assertEquals(DnsMode.AUTOMATIC, nextMode(DnsMode.OFF, true))
        assertEquals(DnsMode.ON, nextMode(DnsMode.AUTOMATIC, true))
        assertEquals(DnsMode.OFF, nextMode(DnsMode.ON, true))
    }

    @Test
    fun missingModeIsAutomatic() {
        assertEquals(DnsMode.AUTOMATIC, DnsMode.fromValue(null))
        assertEquals(DnsMode.ON, DnsMode.fromValue("hostname"))
    }
}
