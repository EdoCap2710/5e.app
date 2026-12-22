package io.github.edocap2710.fiveeapp.feature.browse

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.down
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.up
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.facets.EntrySort
import io.github.edocap2710.fiveeapp.core.model.facets.SortKey
import io.github.edocap2710.fiveeapp.core.ui.component.FAST_SCROLL_HANDLE
import io.github.edocap2710.fiveeapp.core.ui.filter.FacetCatalog
import io.github.edocap2710.fiveeapp.core.ui.filter.FacetState
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KindListScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val facets = FacetCatalog.forKind(Kind.Monster).map { FacetState(it) }

    private fun monster(
        name: String,
        challenge: String? = null,
    ) = EntrySummary(
        id = EntryId("monster:$name|xmm"),
        kind = Kind.Monster,
        name = name,
        source = "XMM",
        subtitle = "Small Fey",
        facts = challenge?.let { mapOf("crValue" to listOf(it)) }.orEmpty(),
    )

    private fun show(
        entries: List<EntrySummary>,
        onSort: (EntrySort) -> Unit = {},
    ) = rule.setContent {
        FiveeTheme {
            KindListScreen(
                state = KindListUiState(Kind.Monster, entries, isLoading = false, facets = facets),
                onOpenEntry = {},
                onBack = {},
                onSort = onSort,
            )
        }
    }

    @Test
    fun aMonsterShowsItsChallengeRatingWhenItHasOne() {
        show(listOf(monster("Goblin", "0.25"), monster("Spirit")))

        rule.onNodeWithText("CR 1/4 · Small Fey").assertIsDisplayed()
        rule.onNodeWithText("Small Fey").assertIsDisplayed()
    }

    @Test
    fun theOrderIsPickedFromAMenu() {
        val picked = mutableListOf<EntrySort>()
        show(listOf(monster("Goblin", "0.25")), onSort = { picked += it })

        rule.onNodeWithContentDescription("Sort: Name").performClick()
        rule.onNodeWithText("Challenge rating, highest first").performClick()

        assertEquals(listOf(EntrySort(SortKey.ChallengeRating, descending = true)), picked)
    }

    @Test
    fun theHandleOfALongListDragsItToItsEnd() {
        show((100..999).map { monster("Goblin $it") })
        rule.onNodeWithTag(FAST_SCROLL_HANDLE).assertDoesNotExist()

        rule.onRoot().performTouchInput { swipeUp() }
        rule.onNodeWithTag(FAST_SCROLL_HANDLE).performTouchInput {
            down(center)
            repeat(DRAG_STEPS) { moveBy(Offset(0f, DRAG_STEP)) }
            up()
        }

        rule.onNodeWithText("Goblin 999").assertIsDisplayed()
    }

    private companion object {
        const val DRAG_STEPS = 20
        const val DRAG_STEP = 200f
    }
}
