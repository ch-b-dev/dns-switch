package com.boufnar.dnsswitch.dns

import java.net.IDN

sealed interface HostnameResult {
    data class Valid(val hostname: String) : HostnameResult
    data class Invalid(val reason: HostnameError) : HostnameResult
}

enum class HostnameError { EMPTY, IS_URL, IS_IP_ADDRESS, TOO_LONG, MALFORMED }

object Hostname {
    private const val MAX_LENGTH = 253
    private val LABEL = Regex("[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?")
    private val IPV4 = Regex("\\d{1,3}(\\.\\d{1,3}){3}")

    /** Cleans up and checks what the user typed. Names like bücher.example become ASCII. */
    fun parse(input: String): HostnameResult {
        val text = input.trim().removeSuffix(".")
        if (text.isEmpty()) return HostnameResult.Invalid(HostnameError.EMPTY)
        if ('/' in text) return HostnameResult.Invalid(HostnameError.IS_URL)
        if (IPV4.matches(text) || text.count { it == ':' } > 1) {
            return HostnameResult.Invalid(HostnameError.IS_IP_ADDRESS)
        }
        if (text.length > MAX_LENGTH) return HostnameResult.Invalid(HostnameError.TOO_LONG)

        val ascii = try {
            IDN.toASCII(text).lowercase()
        } catch (_: IllegalArgumentException) {
            return HostnameResult.Invalid(HostnameError.MALFORMED)
        }
        if (ascii.length > MAX_LENGTH) return HostnameResult.Invalid(HostnameError.TOO_LONG)

        val labels = ascii.split('.')
        val valid = labels.size >= 2 &&
            labels.all(LABEL::matches) &&
            labels.last().any { !it.isDigit() }
        return if (valid) HostnameResult.Valid(ascii) else HostnameResult.Invalid(HostnameError.MALFORMED)
    }
}
