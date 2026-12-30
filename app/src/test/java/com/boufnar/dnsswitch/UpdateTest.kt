package com.boufnar.dnsswitch

import com.boufnar.dnsswitch.update.Release
import com.boufnar.dnsswitch.update.isNewer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateTest {
    private val hash = "ab".repeat(32)
    private val url = "https://github.com/ch-b-dev/dns-switch/releases/download/v1.4.0/dns-switch-1.4.0.apk"

    private fun json(url: String = this.url, digest: String = "\"sha256:$hash\"", size: Long = 5) =
        """{"tag_name":"v1.4.0","assets":[{"name":"notes.txt"},
            {"name":"dns-switch-1.4.0.apk","size":$size,"digest":$digest,"browser_download_url":"$url"}]}"""

    @Test
    fun readsTheApkOfARelease() {
        assertEquals(Release("1.4.0", url, 5, hash), Release.parse(json()))
    }

    @Test
    fun refusesWhatCantBeChecked() {
        assertNull(Release.parse("not json"))
        assertNull(Release.parse("""{"tag_name":"v1.4.0","assets":[]}"""))
        assertNull(Release.parse(json(digest = "null")))
        assertNull(Release.parse(json(url = "https://example.com/dns-switch-1.4.0.apk")))
        assertNull(Release.parse(json(size = 1L shl 40)))
    }

    @Test
    fun comparesVersionsByNumber() {
        assertTrue(isNewer("1.10.0", "1.9.0"))
        assertTrue(isNewer("2.0", "1.9.9"))
        assertTrue(isNewer("1.4.1", "1.4.0-debug"))
        assertFalse(isNewer("1.4.0", "1.4.0"))
        assertFalse(isNewer("1.4", "1.4.0"))
        assertFalse(isNewer("1.3.9", "1.4.0"))
        assertFalse(isNewer("latest", "1.4.0"))
    }
}
