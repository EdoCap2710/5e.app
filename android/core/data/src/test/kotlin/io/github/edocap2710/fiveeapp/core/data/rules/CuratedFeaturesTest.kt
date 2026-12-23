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
        // The College of Dance's (10 + Dex + Cha) is part of its first feature.
        listOf("unarmored defense", "college of dance").forEach { name ->
            val dance = effect("subclassfeature:$name|bard|xphb|dance|xphb|3|xphb")
            assertEquals(FeatureIds.BARD_DANCE_UNARMORED_DEFENSE, dance)
        }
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
    fun attackAbilitiesMapInEveryClassTheSubclassIsFor() {
        listOf(
            "subclassfeature:the hexblade|warlock|phb|hexblade|xge|1|xge",
            "subclassfeature:the hexblade|warlock|xphb|hexblade|xge|3|xge",
        ).forEach { assertEquals(FeatureIds.WARLOCK_HEX_WARRIOR, effect(it)) }
        listOf(
            "subclassfeature:battle smith|artificer|tce|battle smith|tce|3|tce",
            "subclassfeature:battle smith|artificer|efa|battle smith|efa|3|efa",
        ).forEach { assertEquals(FeatureIds.ARTIFICER_BATTLE_READY, effect(it)) }
        assertEquals(FeatureIds.WARLOCK_PACT_OF_THE_BLADE, effect("optfeature:pact of the blade|phb"))
        assertEquals(FeatureIds.WARLOCK_PACT_OF_THE_BLADE, effect("optfeature:pact of the blade|xphb"))
    }

    @Test
    fun extraDamageMapsWhereTheEditionHasIt() {
        assertEquals(FeatureIds.ROGUE_SNEAK_ATTACK, effect("classfeature:sneak attack|rogue|xphb|1|xphb"))
        assertEquals(FeatureIds.EXTRA_ATTACK, effect("subclassfeature:extra attack|bard|phb|valor|phb|6|phb"))
        assertEquals(FeatureIds.FIGHTER_EXTRA_ATTACK, effect("classfeature:extra attack|fighter|phb|5|phb"))
        // It counts the levels by itself.
        assertNull(effect("classfeature:extra attack (2)|fighter|phb|11|phb"))
        assertEquals(
            FeatureIds.divineStrike("tempest"),
            effect("subclassfeature:divine strike|cleric|phb|tempest|phb|8|phb"),
        )
        assertEquals(
            FeatureIds.divineStrike("war"),
            effect("subclassfeature:divine strike|cleric|phb|zeal (psa)|psa|8|psa"),
        )
        // The 2014 berserker attacks once more instead, and the 2014 assassin has critical hits.
        assertNull(effect("subclassfeature:frenzy|barbarian|phb|berserker|phb|3|phb"))
        assertNull(effect("subclassfeature:assassinate|rogue|phb|assassin|phb|3|phb"))
        assertEquals(
            listOf(FeatureIds.RANGER_DREAD_AMBUSHER, FeatureIds.RANGER_DREADFUL_STRIKE),
            listOf("phb|gloom stalker|xge|3|xge", "xphb|gloom stalker|xphb|3|xphb").map {
                effect("subclassfeature:gloom stalker|ranger|$it")
            },
        )
    }

    @Test
    fun levelTwentyScoreIncreasesMap() {
        listOf("phb", "xphb").forEach { book ->
            val champion = effect("classfeature:primal champion|barbarian|$book|20|$book")
            assertEquals(FeatureIds.BARBARIAN_PRIMAL_CHAMPION, champion)
        }
        assertEquals(FeatureIds.MONK_BODY_AND_MIND, effect("classfeature:body and mind|monk|xphb|20|xphb"))
        // The 2014 monk regains ki instead.
        assertNull(effect("classfeature:perfect self|monk|phb|20|phb"))
    }

    @Test
    fun speedsMapOnlyWhereTheTextGivesThem() {
        listOf(
            "subclassfeature:aura of alacrity|paladin|phb|glory|tce|7|tce",
            "subclassfeature:aura of alacrity|paladin|xphb|glory|xphb|7|xphb",
        ).forEach { assertEquals(FeatureIds.PALADIN_AURA_OF_ALACRITY, effect(it)) }
        assertEquals(FeatureIds.FEAT_BOON_OF_SPEED, effect("feat:boon of speed|xphb"))
        assertEquals(FeatureIds.FEAT_SQUAT_NIMBLENESS, effect("feat:squat nimbleness|xge"))
        assertEquals(FeatureIds.FEAT_MARK_OF_PASSAGE, effect("feat:mark of passage|efa"))
        assertEquals(FeatureIds.FEAT_TRANSMUTED_ANATOMY, effect("feat:transmuted anatomy|au"))
        assertEquals(FeatureIds.RANGER_ROVING, effect("classfeature:roving|ranger|xphb|6|xphb"))
        assertEquals(
            FeatureIds.RANGER_DEFT_EXPLORER_ROVING,
            effect("classfeature:deft explorer improvement|ranger|phb|6|tce"),
        )
        // The one of level 10 is Tireless.
        assertNull(effect("classfeature:deft explorer improvement|ranger|phb|10|tce"))
        assertEquals(
            FeatureIds.ROGUE_SECOND_STORY_WORK,
            effect("subclassfeature:thief|rogue|xphb|thief|xphb|3|xphb"),
        )
        // The 2014 thief climbs at no extra cost, without a speed for it.
        assertNull(effect("subclassfeature:thief|rogue|phb|thief|phb|3|phb"))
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

    @Test
    fun initiativeBonusesOfSubclassesAreKnownByEitherName() {
        listOf("rakish audacity", "swashbuckler").forEach { name ->
            val id = effect("subclassfeature:$name|rogue|phb|swashbuckler|xge|3|xge")
            assertEquals(FeatureIds.INITIATIVE_CHARISMA, id)
        }
        listOf(
            "subclassfeature:war magic|wizard|xphb|war|xge|3|xge",
            "subclassfeature:temporal awareness|wizard|phb|chronurgy|egw|2|egw",
        ).forEach { assertEquals(FeatureIds.INITIATIVE_INTELLIGENCE, effect(it)) }
    }
}
