package io.github.edocap2710.fiveeapp.core.data.prefs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeTest {
    @Test
    fun everyModeSurvivesItsStoredId() {
        ThemeMode.entries.forEach { assertEquals(it, ThemeMode.fromId(it.id)) }
    }

    @Test
    fun unknownIdDecodesToNothing() {
        assertNull(ThemeMode.fromId("sepia"))
    }

    @Test
    fun systemModeFollowsTheSystem() {
        assertTrue(ThemeMode.System.isDark(systemDark = true))
        assertFalse(ThemeMode.System.isDark(systemDark = false))
    }

    @Test
    fun forcedModesIgnoreTheSystem() {
        assertTrue(ThemeMode.Dark.isDark(systemDark = false))
        assertFalse(ThemeMode.Light.isDark(systemDark = true))
    }
}
