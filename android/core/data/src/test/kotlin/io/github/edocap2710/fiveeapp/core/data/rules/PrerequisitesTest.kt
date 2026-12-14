package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.rules.Prerequisite
import io.github.edocap2710.fiveeapp.core.model.rules.RacePrerequisite
import io.github.edocap2710.fiveeapp.core.rules.AbilityScores
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrerequisitesTest {
    private val firstLevelFighter =
        Prerequisites.Context(
            level = 1,
            classLevels = mapOf("fighter" to 1),
            scores = AbilityScores.of(15, 14, 13, 8, 12, 10),
            speciesName = "elf (high)",
            armor = setOf(ArmorTraining.Light, ArmorTraining.Medium, ArmorTraining.Heavy, ArmorTraining.Shield),
            martialWeapons = true,
            caster = false,
            featureNames = setOf("fighting style", "second wind"),
        )

    private fun met(vararg alternatives: Prerequisite) = Prerequisites.met(alternatives.toList(), firstLevelFighter)

    @Test
    fun noPrerequisiteAlwaysHolds() {
        assertTrue(met())
    }

    @Test
    fun levelsCountTheCharacterOrTheNamedClass() {
        assertTrue(met(Prerequisite(level = 1)))
        assertFalse(met(Prerequisite(level = 4)))
        assertFalse(met(Prerequisite(level = 1, className = "warlock")))
    }

    @Test
    fun anyAlternativeOfAbilityMinimumsSuffices() {
        assertTrue(met(Prerequisite(abilities = listOf(mapOf("int" to 13), mapOf("str" to 13)))))
        assertFalse(met(Prerequisite(abilities = listOf(mapOf("int" to 13)))))
    }

    @Test
    fun featuresSpeciesProficienciesAndCastingAreChecked() {
        assertTrue(met(Prerequisite(features = listOf("fighting style"))))
        assertTrue(met(Prerequisite(races = listOf(RacePrerequisite("elf")))))
        assertFalse(met(Prerequisite(races = listOf(RacePrerequisite("dwarf")))))
        assertTrue(met(Prerequisite(proficiencies = listOf(buildJsonObject { put("armor", JsonPrimitive("heavy")) }))))
        assertFalse(met(Prerequisite(spellcasting = listOf("spell"))))
    }

    @Test
    fun whatTheBuilderDoesNotTrackIsNotOffered() {
        assertFalse(met(Prerequisite(pact = "tome")))
        assertFalse(met(Prerequisite(feats = listOf("feat:grappler|xphb"))))
    }

    @Test
    fun anyAlternativeMayHold() {
        assertTrue(met(Prerequisite(pact = "tome"), Prerequisite(level = 1)))
    }
}
