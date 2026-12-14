package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.rules.CuratedEffects
import io.github.edocap2710.fiveeapp.core.rules.FeatureIds
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The curated effect ids against real entry ids and species texts (`rules/curated-candidates.json`: every
 * feature, feat and optional feature of v2.42.0 whose name the registry knows, look-alikes included, and
 * the species with the traits it knows).
 */
class CuratedFeaturesTest {
    @Serializable
    private data class Candidates(
        val features: List<String>,
        val species: List<Species>,
    )

    @Serializable
    private data class Species(
        val id: String,
        val name: String,
        val edition: String,
        val sectionTitles: List<String>,
    )

    private val candidates =
        FiveeJson.decodeFromString(
            Candidates.serializer(),
            rulesFixture("curated-candidates.json"),
        )

    private fun effect(id: String) = CuratedFeatures.effectIdOf(EntryId(id))

    @Test
    fun everyCuratedEffectIsReachableFromRealData() {
        val fromFeatures = candidates.features.mapNotNull(::effect)
        val fromSpecies =
            candidates.species.flatMap {
                CuratedFeatures.speciesEffects(it.name, Edition.fromId(it.edition), it.sectionTitles).keys
            }

        assertEquals(CuratedEffects.registry.keys, (fromFeatures + fromSpecies).toSet())
    }

    @Test
    fun featsOfBothEditionsMapOntoOneEffect() {
        assertEquals(FeatureIds.FEAT_TOUGH, effect("feat:tough|xphb"))
        assertEquals(FeatureIds.FEAT_TOUGH, effect("feat:tough|phb"))
        assertEquals(FeatureIds.FEAT_ALERT, effect("feat:alert|xphb"))
    }

    @Test
    fun fightingStylesAreFeatsIn2024AndOptionalFeaturesIn2014() {
        assertEquals(FeatureIds.FIGHTING_STYLE_ARCHERY, effect("feat:archery|xphb"))
        assertEquals(FeatureIds.FIGHTING_STYLE_ARCHERY, effect("optfeature:archery|phb"))
        assertEquals(FeatureIds.FIGHTING_STYLE_DEFENSE, effect("optfeature:defense|phb"))
    }

    @Test
    fun classFeaturesMapOnlyForTheirClass() {
        assertEquals(
            FeatureIds.BARBARIAN_UNARMORED_DEFENSE,
            effect("classfeature:unarmored defense|barbarian|xphb|1|xphb"),
        )
        assertEquals(FeatureIds.MONK_UNARMORED_DEFENSE, effect("classfeature:unarmored defense|monk|phb|1|phb"))
        // The College of Dance's Unarmored Defense (10 + Dex + Cha) is another formula.
        assertNull(effect("subclassfeature:unarmored defense|bard|xphb|dance|xphb|3|xphb"))
        assertNull(effect("classfeature:unarmored movement improvement|monk|phb|9|phb"))
    }

    @Test
    fun nestedSubclassEffectsMapThroughTheirWrapperFeature() {
        assertEquals(
            FeatureIds.SORCERER_DRACONIC_RESILIENCE,
            effect("subclassfeature:draconic bloodline|sorcerer|phb|draconic|phb|1|phb"),
        )
        assertEquals(
            FeatureIds.FIGHTER_REMARKABLE_ATHLETE,
            effect("subclassfeature:champion|fighter|xphb|champion|xphb|3|xphb"),
        )
        // The 2014 Champion gets Remarkable Athlete at level 7, not with its level 3 feature.
        assertNull(effect("subclassfeature:champion|fighter|phb|champion|phb|3|phb"))
    }

    @Test
    fun speciesTraitsComeFromTheirSectionsAndThe2014DwarfFromItsName() {
        val hill = candidates.species.single { it.id == "race:dwarf (hill)|phb" }
        val effects = CuratedFeatures.speciesEffects(hill.name, Edition.Classic, hill.sectionTitles)

        assertEquals(
            setOf(FeatureIds.SPECIES_DWARVEN_TOUGHNESS, FeatureIds.SPECIES_DWARF_HEAVY_ARMOR_SPEED),
            effects.keys,
        )
        assertEquals("Dwarven Toughness", effects[FeatureIds.SPECIES_DWARVEN_TOUGHNESS])
        val goliath = candidates.species.single { it.id == "race:goliath|xphb" }
        assertTrue(
            FeatureIds.SPECIES_POWERFUL_BUILD in
                CuratedFeatures.speciesEffects(goliath.name, Edition.Modern, goliath.sectionTitles),
        )
    }
}
