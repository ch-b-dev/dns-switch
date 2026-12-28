package com.boufnar.dnsswitch.dns

/** The values Android stores in private_dns_mode. */
enum class DnsMode(val value: String) {
    OFF("off"),
    AUTOMATIC("opportunistic"),
    ON("hostname");

    companion object {
        /** Android treats a missing or unknown value as automatic. */
        fun fromValue(value: String?): DnsMode = entries.firstOrNull { it.value == value } ?: AUTOMATIC
    }
}

data class DnsState(val mode: DnsMode, val hostname: String?)

/** What one tap on the tile switches to. */
fun nextMode(current: DnsMode, cycleThroughAutomatic: Boolean): DnsMode = when (current) {
    DnsMode.OFF -> if (cycleThroughAutomatic) DnsMode.AUTOMATIC else DnsMode.ON
    DnsMode.AUTOMATIC -> DnsMode.ON
    DnsMode.ON -> DnsMode.OFF
}
