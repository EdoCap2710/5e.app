package io.github.edocap2710.fiveeapp.feature.characters

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CharactersScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val events = mutableListOf<String>()

    private fun show(state: CharactersUiState) =
        rule.setContent {
            FiveeTheme {
                CharactersScreen(
                    state = state,
                    onNewCharacter = { events += "new" },
                    onOpenCharacter = { events += "open $it" },
                    onRename = {},
                    onDelete = {},
                    onConfirmRename = {},
                    onDismissDialog = {},
                    onOpenDraft = { events += "go on with $it" },
                    onDeleteDraft = { events += "delete $it" },
                    onUndoDelete = { events += "undo" },
                )
            }
        }

    private val draft = DraftRow("a", "", "Elf", listOf("Bard" to 1), RulesEdition.Edition2024)

    @Test
    fun aDraftIsOpenedOrDeletedFromItsRow() {
        show(CharactersUiState(loading = false, drafts = listOf(draft)))

        rule.onNodeWithText("Draft · Elf · Bard 1").assertIsDisplayed()
        rule.onNodeWithText("Unnamed character").performClick()
        rule.onNodeWithContentDescription("Delete the draft").performClick()

        assertEquals(listOf("go on with a", "delete a"), events)
    }

    @Test
    fun aDeletedDraftCanBeUndone() {
        show(CharactersUiState(loading = false, draftDeleted = true))

        rule.onNodeWithText("Undo").performClick()
        rule.waitForIdle()

        assertEquals(listOf("undo"), events)
    }

    @Test
    fun withoutCharactersTheScreenOffersToMakeOne() {
        show(CharactersUiState(loading = false))

        rule.onNodeWithText("No characters yet").assertIsDisplayed()
        rule.onNodeWithText("New character").performClick()

        assertEquals(listOf("new"), events)
    }
}
