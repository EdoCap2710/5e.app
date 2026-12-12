package io.github.edocap2710.fiveeapp.core.data.prefs

import org.junit.Assert.assertEquals
import org.junit.Test

class AppThemeTest {
    @Test
    fun everyThemeSurvivesItsStoredId() {
        AppTheme.entries.forEach { assertEquals(it, AppTheme.fromStoredId(it.id)) }
    }

    @Test
    fun nothingStoredMeansClassic() {
        assertEquals(AppTheme.Classic, AppTheme.fromStoredId(null))
    }

    @Test
    fun removedThemesFallBackToClassic() {
        listOf("dungeon", "grove", "rulebook").forEach { id ->
            assertEquals(id, AppTheme.Classic, AppTheme.fromStoredId(id))
        }
    }
}
