package io.github.edocap2710.fiveeapp.core.model.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImagesTest {
    private val base = "https://raw.githubusercontent.com/5etools-mirror-3/5etools-img/v2.42.0/"

    @Test
    fun pathSegmentsArePercentEncoded() {
        assertEquals(
            base + "backgrounds/EFA/Aberrant%20Heir.webp",
            imageUrl(base, "backgrounds/EFA/Aberrant Heir.webp"),
        )
        assertEquals(base + "items/DMG/%2B1%20Weapon.webp", imageUrl(base, "items/DMG/+1 Weapon.webp"))
    }

    @Test
    fun nonAsciiAndReservedCharactersAreEncodedAsUtf8() {
        assertEquals(base + "a/R%C3%B4th%C3%A9%27s%3F%23.webp", imageUrl(base, "a/Rôthé's?#.webp"))
    }

    @Test
    fun unreservedCharactersAreKept() {
        assertEquals(
            base + "bestiary/tokens/MM/Aboleth-1_a.b~c.webp",
            imageUrl(base, "bestiary/tokens/MM/Aboleth-1_a.b~c.webp"),
        )
    }

    @Test
    fun baseUrlWithoutTrailingSlashAndLeadingSlashInPathJoinOnce() {
        assertEquals(base + "x/y.webp", imageUrl(base.trimEnd('/'), "/x/y.webp"))
    }

    @Test
    fun neverTurnsImagesOffOnEveryConnection() {
        Connection.entries.forEach { assertEquals(ImageAccess.Off, imageAccess(ImageLoading.Never, it)) }
    }

    @Test
    fun alwaysLoadsFromTheNetworkOnEveryConnection() {
        Connection.entries.forEach { assertEquals(ImageAccess.Network, imageAccess(ImageLoading.Always, it)) }
    }

    @Test
    fun wifiOnlyDownloadsOnlyOnUnmeteredConnections() {
        assertEquals(ImageAccess.Network, imageAccess(ImageLoading.WifiOnly, Connection.Unmetered))
        assertEquals(ImageAccess.CacheOnly, imageAccess(ImageLoading.WifiOnly, Connection.Metered))
        assertEquals(ImageAccess.CacheOnly, imageAccess(ImageLoading.WifiOnly, Connection.Offline))
    }

    @Test
    fun settingIdsRoundTripAndUnknownFallsBackToWifiOnly() {
        ImageLoading.entries.forEach { assertEquals(it, ImageLoading.fromId(it.id)) }
        assertEquals(ImageLoading.WifiOnly, ImageLoading.fromId("sometimes"))
        assertEquals(ImageLoading.WifiOnly, ImageLoading.fromId(null))
    }

    @Test
    fun settingsGiveUrlsOnlyWhenEnabled() {
        assertEquals(base + "a/b%20c.webp", ImageSettings(base, ImageAccess.CacheOnly).url("a/b c.webp"))
        assertNull(ImageSettings(base, ImageAccess.Off).url("a/b.webp"))
        assertNull(ImageSettings(null, ImageAccess.Network).url("a/b.webp"))
        assertFalse(ImageSettings.Disabled.enabled)
        assertTrue(ImageSettings(base, ImageAccess.Network).enabled)
    }
}
