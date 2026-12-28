package com.boufnar.dnsswitch

import com.boufnar.dnsswitch.data.BUILT_IN_PROVIDERS
import com.boufnar.dnsswitch.dns.Hostname
import com.boufnar.dnsswitch.dns.HostnameError
import com.boufnar.dnsswitch.dns.HostnameResult
import org.junit.Assert.assertEquals
import org.junit.Test

class HostnameTest {
    private fun valid(input: String, expected: String = input) =
        assertEquals(input, HostnameResult.Valid(expected), Hostname.parse(input))

    private fun invalid(input: String, reason: HostnameError) =
        assertEquals(input, HostnameResult.Invalid(reason), Hostname.parse(input))

    @Test
    fun acceptsBuiltInProviders() = BUILT_IN_PROVIDERS.forEach { valid(it.hostname) }

    @Test
    fun cleansUpInput() {
        valid("  DNS.Google. ", "dns.google")
        valid("bücher.example", "xn--bcher-kva.example")
        valid("abc123.dns.nextdns.io")
    }

    @Test
    fun rejectsUrlsAndAddresses() {
        invalid("https://dns.google/dns-query", HostnameError.IS_URL)
        invalid("1.1.1.1", HostnameError.IS_IP_ADDRESS)
        invalid("2606:4700:4700::1111", HostnameError.IS_IP_ADDRESS)
    }

    @Test
    fun rejectsMalformedNames() {
        invalid("   ", HostnameError.EMPTY)
        invalid(".", HostnameError.EMPTY)
        for (text in listOf("localhost", "-a.com", "a-.com", "a..com", ".a.com", "a b.com", "a_b.com", "dns.google:853", "a.123")) {
            invalid(text, HostnameError.MALFORMED)
        }
        invalid("a".repeat(64) + ".com", HostnameError.MALFORMED)
        invalid("a.".repeat(130) + "com", HostnameError.TOO_LONG)
    }
}
