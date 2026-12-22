package io.github.edocap2710.fiveeapp.feature.browse

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.edocap2710.fiveeapp.core.model.HomeGroup
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BrowseScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val state =
        BrowseUiState.Groups(
            listOf(
                BrowseGroup(HomeGroup.Character, listOf(BrowseKind(Kind.Spell, 391), BrowseKind(Kind.Class, 13))),
                BrowseGroup(HomeGroup.GameMaster, listOf(BrowseKind(Kind.Monster, 4021))),
            ),
        )

    @Test
    fun tappingATileOpensItsKind() {
        val opened = mutableListOf<Kind>()
        rule.setContent { FiveeTheme { BrowseScreen(state = state, onOpenKind = { opened += it }) } }

        rule.onNodeWithText("Monsters").performClick()

        assertEquals(listOf(Kind.Monster), opened)
    }

    @Test
    fun tilesShowTheirEntryCount() {
        rule.setContent { FiveeTheme { BrowseScreen(state = state, onOpenKind = {}) } }

        rule.onNodeWithText("391 entries").assertExists()
        rule.onNodeWithText("4,021 entries").assertExists()
    }

    @Test
    fun largeTextGetsOneTileToARow() {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                FiveeTheme { BrowseScreen(state = state, onOpenKind = {}) }
            }
        }

        fun bounds(text: String) = rule.onNodeWithText(text).getUnclippedBoundsInRoot()
        assertEquals(bounds("Spells").left, bounds("Classes").left)
        assertTrue(bounds("Classes").top > bounds("Spells").bottom)
    }

    @Test
    fun theSearchFieldOpensTheSearch() {
        var searched = false
        rule.setContent { FiveeTheme { BrowseScreen(state = state, onOpenKind = {}, onSearch = { searched = true }) } }

        rule.onNodeWithText("Search spells, monsters, rules…").performClick()

        assertTrue(searched)
    }
}
