package com.boufnar.dnsswitch.tile

import androidx.annotation.DrawableRes
import com.boufnar.dnsswitch.R
import com.boufnar.dnsswitch.dns.DnsMode

/** A different icon for each state, because some phones show tiles without any text. [mode] is null if it is unknown. */
@DrawableRes
fun tileIcon(mode: DnsMode?, noAnswer: Boolean): Int = when (mode) {
    DnsMode.OFF -> R.drawable.ic_tile_off
    DnsMode.AUTOMATIC -> R.drawable.ic_tile_automatic
    DnsMode.ON -> if (noAnswer) R.drawable.ic_tile_no_answer else R.drawable.ic_tile
    null -> R.drawable.ic_tile
}
