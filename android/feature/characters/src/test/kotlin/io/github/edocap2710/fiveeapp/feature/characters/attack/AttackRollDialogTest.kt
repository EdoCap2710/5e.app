package io.github.edocap2710.fiveeapp.feature.characters.attack

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.edocap2710.fiveeapp.core.data.sheet.ResourceKind
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetAttack
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetExtra
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetResource
import io.github.edocap2710.fiveeapp.core.model.dice.DiceRoller
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.ExtraUse
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AttackRollDialogTest {
    @get:Rule
    val rule = createComposeRule()

    private var corrected = false

    private fun show(attack: SheetAttack) =
        rule.setContent {
            FiveeTheme {
                AttackRollDialog(
                    attack,
                    onCorrect = { corrected = true },
                    onDismiss = {},
                    spent = mapOf("dice" to 1),
                    roller = AttackRoller(attack, DiceRoller { 4 }),
                )
            }
        }

    @Test
    fun rollsTheAttackAndTheDamageWithWhatIsOn() {
        show(sword(listOf(SheetExtra("Sneak Attack", "3d6", use = ExtraUse.OncePerTurn))))

        rule.onNodeWithText("Roll to hit").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Total 10").assertExists()

        rule
            .onNodeWithText("Sneak Attack +3d6")
            .performScrollTo()
            .assertIsOff()
            .performClick()
        rule.onNodeWithText("Roll damage").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Total 19").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun limitedDamageSaysHowManyUsesAreLeft() {
        val dice = SheetResource("dice", ResourceKind.Feature, "Superiority Dice", 4, die = "d8")
        show(sword(listOf(SheetExtra("Superiority Die", "1d8", use = ExtraUse.Limited, resource = dice))))

        rule.onNodeWithText("Available: 3/4", substring = true).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("limited uses", substring = true).assertDoesNotExist()
    }

    @Test
    fun aSaveOnlyRollsDamage() {
        show(sword().copy(save = Ability.Dexterity, attackBonus = "14"))

        rule.onNodeWithText("Roll to hit").assertDoesNotExist()
        rule.onNodeWithText("Roll damage").assertExists()
    }

    @Test
    fun leadsToTheCorrection() {
        show(sword())

        rule.onNodeWithText("Correct").performClick()

        assertTrue(corrected)
    }
}
