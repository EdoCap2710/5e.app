package io.github.edocap2710.fiveeapp.core.data.sheet

import io.github.edocap2710.fiveeapp.core.rules.AttackText
import io.github.edocap2710.fiveeapp.core.rules.BonusSource
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.ExtraUse
import io.github.edocap2710.fiveeapp.core.rules.Inventory
import io.github.edocap2710.fiveeapp.core.rules.InventoryLine
import io.github.edocap2710.fiveeapp.core.rules.withInventory
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the attacks of whole characters have on top of the weapon: dice, second attacks, ammunition. */
class AttackExtrasTest {
    private val fixture = SheetFixture()
    private val flameTongue = "item:flame tongue longsword|xdmg"

    /** A paladin 2 / warlock 5 of 2024 who knows Hex, with [lines] as the whole inventory. */
    private suspend fun attacks(
        vararg lines: InventoryLine,
        character: String = "paladin-warlock",
        edit: (CharacterLog) -> CharacterLog = { it },
    ): List<SheetAttack> {
        val inventory = lines.fold(Inventory()) { inventory, line -> inventory.add(line) }
        return fixture.load(edit(fixture.log(character)).withInventory(inventory)).model.attacks
    }

    private fun used(
        id: String,
        attuned: Boolean = false,
    ) = InventoryLine(0, id, inUse = true, attuned = attuned)

    private fun List<SheetAttack>.of(id: String) = first { it.entryId?.value == id }

    @Test
    fun aFlameTongueHasItsFireWhileAttuned() =
        runTest {
            val sword = attacks(used(flameTongue, attuned = true)).of(flameTongue)
            val fire = sword.extras.first { it.name == null }
            assertEquals("2d6" to listOf("fire"), fire.damage to fire.damageTypes)
            assertEquals(ExtraUse.WhileActive, fire.use)
            assertEquals("While the weapon is ablaze, it deals an extra 2d6 Fire damage on a hit.", fire.text)
            assertFalse(sword.unattuned)

            val plain = attacks(used(flameTongue)).of(flameTongue)
            assertTrue(plain.unattuned)
            assertTrue(plain.extras.none { it.name == null })
        }

    @Test
    fun spellsAddTheirDamageToTheAttacksTheyAreFor() =
        runTest {
            val attacks = attacks(used("item:longsword|xphb"), used("item:longbow|xphb"))
            val sword = attacks.of("item:longsword|xphb").extras.associateBy { it.name }
            val bow = attacks.of("item:longbow|xphb").extras.map { it.name }
            assertEquals("1d6", sword.getValue("Hex").damage)
            // Paladin slots of level 1 and Pact Magic ones of level 3.
            assertEquals(mapOf(1 to "2d8", 3 to "4d8"), sword.getValue("Divine Smite").slotDamage)
            assertEquals(listOf("Hex"), bow)
            assertEquals(
                listOf("Hex"),
                attacks.of("spell:eldritch blast|xphb").extras.map { it.name },
            )
        }

    @Test
    fun aDamageByHandKeepsWhatDoesNotComeFromTheWeapon() =
        runTest {
            val byHand = Decision.SetAttacks(corrections = mapOf(flameTongue to AttackText(damage = "3d8")))
            val sword =
                attacks(
                    used(flameTongue, attuned = true),
                ) { it.copy(decisions = it.decisions + byHand) }.of(flameTongue)
            assertEquals("3d8", sword.damage)
            assertEquals(setOf("Divine Smite", "Hex"), sword.extras.map { it.name }.toSet())
            assertTrue(sword.damageParts.isEmpty())
            assertEquals(setOf(BonusSource.Ability, BonusSource.Proficiency), sword.attackParts.keys)
        }

    @Test
    fun magicArrowsAreShotWithTheBow() =
        runTest {
            val arrows = InventoryLine(0, "item:+1 arrow|xdmg", quantity = 3)
            val bow = attacks(used("item:longbow|xphb"), arrows).of("item:longbow|xphb")
            assertEquals("+3" to "1d8", bow.attackBonus to bow.damage)
            assertEquals(listOf(SheetShot("+1 Arrow", "+4", "1d8+1")), bow.shots)
        }

    @Test
    fun twoLightWeaponsHaveABonusActionAttack() =
        runTest {
            val attacks = attacks(used("item:shortsword|xphb"), used("item:scimitar|xphb"))
            val second = attacks.single { it.offHand }
            assertTrue(second.bonusAction)
            assertTrue(second.key.endsWith(AttackRows.OFF_HAND))
            assertTrue(attacks.none { !it.offHand && it.bonusAction })
        }

    @Test
    fun aSpellbookAloneGivesNoDamage() =
        runTest {
            val attacks = attacks(used("item:longsword|xphb"), character = "wizard-cleric")
            assertNull(attacks.of("item:longsword|xphb").extras.firstOrNull())
        }
}
