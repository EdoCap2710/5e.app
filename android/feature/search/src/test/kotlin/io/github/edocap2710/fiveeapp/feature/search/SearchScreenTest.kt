package io.github.edocap2710.fiveeapp.feature.search

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SearchScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private fun spell(name: String) = EntrySummary(EntryId("spell:$name|xphb"), Kind.Spell, name, "XPHB", null)

    /** Both parts have spells: their keys in the list must not be the same. */
    @Test
    fun hitsInTheTextComeUnderAHeadingOfTheirOwn() {
        val state =
            SearchUiState(
                query = "fireb",
                results =
                    SearchResults.Found(
                        groups = listOf(SearchResultGroup(Kind.Spell, listOf(spell("Fireball")))),
                        inText = listOf(SearchResultGroup(Kind.Spell, listOf(spell("Sanctuary")))),
                    ),
            )
        rule.setContent { FiveeTheme { SearchScreen(state, onQueryChange = {}, onOpenEntry = {}) } }

        fun top(text: String) = rule.onNodeWithText(text).getUnclippedBoundsInRoot().top
        assertTrue(top("Fireball") < top("Only in the text"))
        assertTrue(top("Only in the text") < top("Sanctuary"))
    }

    @Test
    fun anEmptySearchOffersTheLastPagesAndForgetsThem() {
        val opened = mutableListOf<EntryId>()
        var cleared = false
        rule.setContent {
            FiveeTheme {
                SearchScreen(
                    state = SearchUiState(recent = listOf(spell("Wish"))),
                    onQueryChange = {},
                    onOpenEntry = { opened += it },
                    onClearRecent = { cleared = true },
                )
            }
        }

        rule.onNodeWithText("Opened recently").assertIsDisplayed()
        rule.onNodeWithText("Wish").performClick()
        rule.onNodeWithText("Clear").performClick()

        assertEquals(listOf(EntryId("spell:Wish|xphb")), opened)
        assertTrue(cleared)
    }
}
