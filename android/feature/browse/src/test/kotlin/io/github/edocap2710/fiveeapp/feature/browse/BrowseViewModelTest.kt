package io.github.edocap2710.fiveeapp.feature.browse

import io.github.edocap2710.fiveeapp.core.model.HomeGroup
import io.github.edocap2710.fiveeapp.core.model.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowseViewModelTest {
    private val groups = BrowseViewModel().uiState.value.groups

    @Test
    fun hasOneEntryPerHomeGroup() {
        assertEquals(HomeGroup.entries, groups.map { it.group })
    }

    @Test
    fun itemsAppearInBothTheCharacterAndGameMasterGroups() {
        val withItems = groups.filter { Kind.Item in it.kinds }.map { it.group }

        assertEquals(listOf(HomeGroup.Character, HomeGroup.GameMaster), withItems)
    }

    @Test
    fun unlistedKindsAreHidden() {
        val shown = groups.flatMap { it.kinds }

        assertFalse(Kind.Unknown in shown)
        assertFalse(Kind.ClassFeature in shown)
        assertTrue(Kind.Spell in shown)
    }
}
