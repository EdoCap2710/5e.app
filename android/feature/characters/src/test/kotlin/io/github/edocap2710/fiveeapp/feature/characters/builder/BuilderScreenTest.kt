package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher.Companion.expectValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class BuilderScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val steps = mutableListOf<BuilderStep>()
    private val actions = BuilderActions(onStep = { steps += it })
    private val empty = BuilderUiState(loading = false, log = CharacterLog(RulesEdition.Edition2024))

    /** The next step, the name, is still to write. */
    private val unnamed = empty.copy(step = BuilderStep.Roleplay)

    private fun show(state: BuilderUiState) =
        rule.setContent { FiveeTheme { BuilderScreen(state, actions, {}, {}, {}, {}) } }

    @Test
    fun theTopBarTellsTheStep() {
        show(BuilderSamples.fighter.copy(step = BuilderStep.Species))

        val index = BuilderSamples.fighter.steps.indexOf(BuilderStep.Species) + 1
        rule.onNodeWithText("Step $index of ${BuilderSamples.fighter.steps.size} · Species").assertIsDisplayed()
    }

    @Test
    fun aStepThatWaitsForOtherPicksLeadsToThem() {
        show(empty.copy(step = BuilderStep.Equipment))

        rule.onNodeWithText("There is more to choose here once you pick these:").assertIsDisplayed()
        rule.onNodeWithText("Nothing to choose here.").assertDoesNotExist()
        // The header has a chip with the same name.
        rule.onNode(hasText("Background") and expectValue(SemanticsProperties.Role, Role.Button)).performClick()

        assertEquals(listOf(BuilderStep.Background), steps)
    }

    @Test
    fun aStepLeftToDecideSaysSo() {
        show(unnamed)

        rule.onNodeWithContentDescription(PENDING).assertIsDisplayed()
    }

    private companion object {
        const val PENDING = "Name and details, something left to decide"
    }

    private data object Builder : NavKey

    private data object Entry : NavKey

    /** The builder has the whole window until an entry is opened: moving to a pane must not end the app. */
    @OptIn(ExperimentalMaterial3AdaptiveApi::class)
    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun anEntryOpensBesideTheBuilderAndCloses() {
        val stack = mutableStateListOf<NavKey>(Builder)
        rule.setContent {
            FiveeTheme {
                val pane = if (stack.last() == Entry) ListDetailSceneStrategy.listPane() else emptyMap()
                NavDisplay(
                    backStack = stack,
                    onBack = { stack.removeAt(stack.lastIndex) },
                    sceneStrategies = listOf(rememberListDetailSceneStrategy<NavKey>()),
                    entryProvider =
                        entryProvider<NavKey> {
                            entry<Builder>(metadata = pane) { BuilderScreen(unnamed, actions, {}, {}, {}, {}) }
                            entry<Entry>(metadata = ListDetailSceneStrategy.detailPane()) { Text("The entry") }
                        },
                )
            }
        }

        rule.runOnIdle { stack += Entry }
        rule.onNodeWithText("The entry").assertIsDisplayed()
        rule.onNodeWithContentDescription(PENDING).assertIsDisplayed()

        rule.runOnIdle { stack.removeAt(stack.lastIndex) }
        rule.onNodeWithText("The entry").assertDoesNotExist()
        rule.onNodeWithContentDescription(PENDING).assertIsDisplayed()
    }
}
