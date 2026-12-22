package io.github.edocap2710.fiveeapp.core.render

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BodyContentTest {
    @get:Rule
    val rule = createComposeRule()

    private fun setContent(content: @Composable () -> Unit) {
        rule.setContent { FiveeTheme(dynamicColor = false) { content() } }
    }

    /** Taps the first occurrence of [target] inside the text node [this], like a finger would. */
    private fun SemanticsNodeInteraction.tapOn(target: String) {
        val results = mutableListOf<TextLayoutResult>()
        rule.runOnIdle {
            fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(results)
        }
        val layout = results.single()
        val offset =
            layout.layoutInput.text.text
                .indexOf(target)
        assertTrue("'$target' not in the text", offset >= 0)
        val box = layout.getBoundingBox(offset)
        performTouchInput { click(box.center) }
    }

    @Test
    fun rendersParagraphsAndRunInTitle() {
        setContent { BodyContent(Samples.fireballBody.blocks) }
        rule.onNode(hasText("Each creature in a 20-foot-radius Sphere", substring = true)).assertIsDisplayed()
        rule
            .onNode(hasText("Using a Higher-Level Spell Slot. The damage increases by 1d6", substring = true))
            .assertIsDisplayed()
    }

    @Test
    fun tappingALinkReportsTheEntryId() {
        var clicked: EntryId? = null
        setContent {
            BodyContent(
                Samples.fireballBody.blocks,
                callbacks = RenderCallbacks(onLinkClick = { clicked = it }),
            )
        }
        rule.onNode(hasText("Each creature", substring = true)).tapOn("Sphere")
        rule.runOnIdle { assertEquals(EntryId("variantrule:sphere [area of effect]|xphb"), clicked) }
    }

    @Test
    fun tappingDiceReportsTheExpression() {
        var rolled: String? = null
        setContent {
            BodyContent(
                Samples.fireballBody.blocks,
                callbacks = RenderCallbacks(onDiceClick = { rolled = it }),
            )
        }
        rule.onNode(hasText("Each creature", substring = true)).tapOn("8d6")
        rule.runOnIdle { assertEquals("8d6", rolled) }
    }

    @Test
    fun diceHaveARollAccessibilityAction() {
        var rolled: String? = null
        setContent {
            BodyContent(
                Samples.fireballBody.blocks,
                callbacks = RenderCallbacks(onDiceClick = { rolled = it }),
            )
        }
        val node = rule.onNode(hasText("Each creature", substring = true))
        rule.runOnIdle {
            val actions = node.fetchSemanticsNode().config[SemanticsActions.CustomActions]
            assertEquals(listOf("Roll 8d6"), actions.map { it.label })
            assertTrue(actions.single().action())
            assertEquals("8d6", rolled)
        }
    }

    @Test
    fun headingsAreExposedAsHeadings() {
        setContent { BodyContent(Samples.kitchenSink.blocks) }
        val headings = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        rule.onNode(headings and hasText("Chapter Heading")).assertIsDisplayed()
        rule.onNode(headings and hasText("Wild Magic Surge")).assertExists()
        rule.onNode(headings and hasText("Designer note")).assertExists()
        assertTrue(rule.onAllNodes(headings).fetchSemanticsNodes().size >= 4)
    }

    @Test
    fun rendersEveryBlockType() {
        setContent { BodyContent(Samples.kitchenSink.blocks) }
        rule.onNode(hasText("Plain text with bold", substring = true)).assertExists()
        rule.onNode(hasText("Second bullet with a nested list")).assertExists()
        rule.onNode(hasText("Deeper bullet")).assertExists()
        rule.onNode(hasText("A plain list item without a marker.")).assertExists()
        rule.onNode(hasText("At will: light, mage hand", substring = true)).assertExists()
        rule.onNode(hasText("You glow with a pale light", substring = true)).assertExists()
        rule.onNode(hasText("Inside")).assertExists()
        rule.onNode(hasText("Rows may be shorter than the columns.")).assertExists()
        rule.onNode(hasText("A boxed sidebar.")).assertExists()
        rule.onNode(hasText("Read aloud")).assertExists()
        rule.onNode(hasText("Fire is a good servant but a bad master.")).assertExists()
        rule.onNode(hasText("— A Wizard, Tome of Flames")).assertExists()
        // Images are off unless the screen turns them on: their block leaves no trace.
        rule.onNode(hasContentDescription("Illustration: Fireball")).assertDoesNotExist()
    }

    @Test
    fun narrowTableStillRendersItsCellsInsideAScrollableContainer() {
        setContent { BodyContent(Samples.kitchenSink.blocks, Modifier.width(220.dp)) }
        rule.onNode(hasText("Effect")).assertExists()
        rule.onNode(hasText("Damage")).assertExists()
    }

    @Test
    fun staysReadableAtTheLargestFontScale() {
        setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                BodyContent(Samples.kitchenSink.blocks, Modifier.fillMaxWidth())
            }
        }
        rule.onNode(hasText("A level-one heading above this paragraph.")).assertExists()
    }

    @Test
    fun headerCardShowsLocalisedLabelsAndLinks() {
        var clicked: EntryId? = null
        setContent {
            HeaderCard(
                Samples.fireballHeader,
                callbacks = RenderCallbacks(onLinkClick = { clicked = it }),
                kind = Kind.Spell,
            )
        }
        rule.onNodeWithText("Level 3 Evocation").assertIsDisplayed()
        rule.onNodeWithText("Casting time").assertIsDisplayed()
        rule.onNodeWithText("150 feet").assertIsDisplayed()
        rule.onNodeWithText("Components").assertIsDisplayed()
        rule.onNode(hasText("Sorcerer, Wizard", substring = true)).tapOn("Wizard")
        rule.runOnIdle { assertEquals(EntryId("class:wizard|xphb"), clicked) }
    }

    @Test
    fun monsterHeaderShowsAbilityScoresAndUnknownKeys() {
        setContent { HeaderCard(Samples.monsterHeader, kind = Kind.Monster) }
        rule.onNodeWithText("Armor Class").assertExists()
        rule.onNodeWithText("homebrewKey").assertExists()
        rule.onNode(hasContentDescription("Strength 21, modifier +5, saving throw +9")).assertExists()
        rule.onNode(hasContentDescription("Dexterity 9, modifier −1")).assertExists()
        rule.onNode(hasContentDescription("Charisma varies")).assertExists()
    }
}
