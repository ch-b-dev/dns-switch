package com.boufnar.dnsswitch

import com.boufnar.dnsswitch.dns.DnsMode
import com.boufnar.dnsswitch.dns.nextMode
import com.boufnar.dnsswitch.tile.tileIcon
import org.junit.Assert.assertEquals
import org.junit.Test

class TileTest {
    @Test
    fun everyStateHasItsOwnIcon() {
        val icons = DnsMode.entries.map { tileIcon(it, noAnswer = false) } + tileIcon(DnsMode.ON, noAnswer = true)
        assertEquals(icons.size, icons.toSet().size)
    }

    @Test
    fun aTapSwitchesBetweenOffAndOn() {
        assertEquals(DnsMode.ON, nextMode(DnsMode.OFF, cycleThroughAutomatic = false))
        assertEquals(DnsMode.OFF, nextMode(DnsMode.ON, cycleThroughAutomatic = false))
        assertEquals(DnsMode.ON, nextMode(DnsMode.AUTOMATIC, cycleThroughAutomatic = false))
    }

    @Test
    fun aTapCanGoThroughAutomatic() {
        assertEquals(DnsMode.AUTOMATIC, nextMode(DnsMode.OFF, cycleThroughAutomatic = true))
        assertEquals(DnsMode.ON, nextMode(DnsMode.AUTOMATIC, cycleThroughAutomatic = true))
        assertEquals(DnsMode.OFF, nextMode(DnsMode.ON, cycleThroughAutomatic = true))
    }
}
