package io.github.edocap2710.fiveeapp.core.rules

import io.github.edocap2710.fiveeapp.core.rules.Decision.ChooseSubclass
import io.github.edocap2710.fiveeapp.core.rules.Fixtures.engine
import io.github.edocap2710.fiveeapp.core.rules.Fixtures.levels
import io.github.edocap2710.fiveeapp.core.rules.Fixtures.log
import io.github.edocap2710.fiveeapp.core.rules.Fixtures.scores
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition.Edition2014
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition.Edition2024
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Worked multiclass examples, checked against the Player's Handbook tables. */
class SpellcastingTest {
    private fun sheet(
        edition: RulesEdition,
        vararg decisions: Decision,
    ): CharacterSheet {
        val evaluation = engine(edition).evaluate(log(edition, decisions.toList()))
        assertEquals("problems", emptyList<RulesProblem>(), evaluation.problems)
        return evaluation.sheet
    }

    private fun slots(sheet: CharacterSheet): List<Int> = sheet.spellSlots.map { it.value }.dropLastWhile { it == 0 }

    private fun List<Decision>.array() = toTypedArray()

    @Test
    fun saveDcAndAttackBonusUseTheCastingAbility() {
        val sheet = sheet(Edition2014, scores(10, 10, 10, 16, 10, 10), *levels("wizard", 3).array())

        val wizard = sheet.spellcasting.single()
        assertEquals(Ability.Intelligence, wizard.ability)
        assertEquals(13, wizard.saveDc.value)
        assertEquals(5, wizard.attackBonus.value)
        assertEquals(listOf(4, 2), slots(sheet))
    }

    @Test
    fun eldritchKnight5Wizard3HasTheSlotsOfCasterLevel4() {
        val sheet =
            sheet(
                Edition2014,
                scores(15, 10, 10, 14, 10, 10),
                *levels("fighter", 3).array(),
                ChooseSubclass("fighter", "fighter:eldritch-knight"),
                *levels("fighter", 2).array(),
                *levels("wizard", 3).array(),
            )

        assertEquals(listOf(4, 3), slots(sheet))
        assertEquals(listOf("fighter", "wizard"), sheet.spellcasting.map { it.classId })
        // Level 8: proficiency +3, Intelligence +2.
        assertEquals(listOf(13, 13), sheet.spellcasting.map { it.saveDc.value })
    }

    @Test
    fun aFighterWithoutASpellcastingSubclassLeavesTheWizardTable() {
        val sheet =
            sheet(
                Edition2014,
                scores(15, 10, 10, 14, 10, 10),
                *levels("fighter", 3).array(),
                ChooseSubclass("fighter", "fighter:champion"),
                *levels("fighter", 2).array(),
                *levels("wizard", 3).array(),
            )

        assertEquals(listOf(4, 2), slots(sheet))
        assertEquals(listOf("wizard"), sheet.spellcasting.map { it.classId })
    }

    @Test
    fun paladin2Sorcerer3Reaches2ndLevelSlots() {
        listOf(Edition2014, Edition2024).forEach { edition ->
            val sheet =
                sheet(edition, scores(13, 10, 10, 10, 10, 15), *(levels("paladin", 2) + levels("sorcerer", 3)).array())

            assertEquals("$edition", listOf(4, 3), slots(sheet))
        }
    }

    @Test
    fun paladin3Sorcerer3Reaches3rdLevelSlotsOnlyIn2024() {
        val decisions =
            arrayOf<Decision>(scores(13, 10, 10, 10, 10, 15)) + (levels("paladin", 3) + levels("sorcerer", 3)).array()

        assertEquals(listOf(4, 3), slots(sheet(Edition2014, *decisions)))
        assertEquals(listOf(4, 3, 2), slots(sheet(Edition2024, *decisions)))
    }

    @Test
    fun aFirstLevelPaladinCastsOnlyIn2024() {
        val decisions =
            arrayOf<Decision>(scores(13, 10, 10, 10, 10, 15)) + (levels("paladin", 1) + levels("sorcerer", 3)).array()

        val classic = sheet(Edition2014, *decisions)
        val modern = sheet(Edition2024, *decisions)

        assertEquals(listOf("sorcerer"), classic.spellcasting.map { it.classId })
        assertEquals(listOf(4, 2), slots(classic))
        assertEquals(listOf("paladin", "sorcerer"), modern.spellcasting.map { it.classId })
        assertEquals(listOf(4, 3), slots(modern))
    }

    @Test
    fun warlock3Sorcerer2KeepsPactMagicApart() {
        val sheet =
            sheet(Edition2014, scores(10, 10, 10, 10, 10, 16), *(levels("warlock", 3) + levels("sorcerer", 2)).array())

        assertEquals(StatValue(2), sheet.pactMagic?.slots)
        assertEquals(2, sheet.pactMagic?.slotLevel)
        assertEquals(listOf(3), slots(sheet))
        assertEquals(listOf("warlock", "sorcerer"), sheet.spellcasting.map { it.classId })
    }

    @Test
    fun nonCastersHaveNoSlotsAndNoPactMagic() {
        val sheet = sheet(Edition2014, scores(15, 10, 10, 10, 10, 10), *levels("fighter", 2).array())

        assertEquals(emptyList<Int>(), slots(sheet))
        assertNull(sheet.pactMagic)
        assertEquals(emptyList<SpellcastingLine>(), sheet.spellcasting)
    }

    @Test
    fun slotsCanBeOverridden() {
        val sheet =
            sheet(
                Edition2014,
                scores(10, 10, 10, 16, 10, 10),
                Decision.GainClassLevel("wizard"),
                Decision.Override(StatKey.SpellSlots(1), 3),
            )

        assertEquals(StatValue(2, 3), sheet.spellSlots.first())
    }
}
