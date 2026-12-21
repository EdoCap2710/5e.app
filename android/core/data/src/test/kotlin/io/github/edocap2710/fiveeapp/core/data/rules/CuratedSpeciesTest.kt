package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.rules.RaceRules
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.Armor
import io.github.edocap2710.fiveeapp.core.rules.ArmorCategory
import io.github.edocap2710.fiveeapp.core.rules.EffectContext
import io.github.edocap2710.fiveeapp.core.rules.RuleModifier
import io.github.edocap2710.fiveeapp.core.rules.RuleModifier.ArmorClassBonus
import io.github.edocap2710.fiveeapp.core.rules.RuleModifier.ArmorClassFormula
import io.github.edocap2710.fiveeapp.core.rules.RuleModifier.SpecialSpeed
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.SpeedMode
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The bodies of species against real data: `rules/species-bodies.json` holds every species of v2.42.0 with another
 * speed than walking, or a trait with the name of a natural armour ([Species.armorTraits]).
 */
class CuratedSpeciesTest {
    @Serializable
    private data class Fixture(
        val species: List<Species>,
    )

    @Serializable
    private data class Species(
        val id: String,
        val speed: Map<String, Int>,
        val armorTraits: List<String>,
    )

    private val species = FiveeJson.decodeFromString(Fixture.serializer(), rulesFixture("species-bodies.json")).species

    private fun modifiers(
        id: String,
        armor: ArmorCategory? = null,
    ): List<RuleModifier> {
        val found = species.single { it.id == "race:$id" }
        val entry =
            RulesEntry(EntryId(found.id), Kind.Race, id, id.substringAfter('|'), Edition.Classic, null, rules = null)
        val worn = armor?.let { Armor("item:armor", it, 12) }
        return CuratedSpecies
            .effectOf(entry, RaceRules(speed = found.speed))
            ?.modifiers(EffectContext(RulesEdition.Edition2014, 1, 0, 2, worn, shield = null))
            .orEmpty()
    }

    @Test
    fun everySpeedOfTheDataCounts() {
        species.forEach { found ->
            val modes = found.speed.keys.mapNotNull(SpeedMode::fromId)
            val given = modifiers(found.id.removePrefix("race:")).filterIsInstance<SpecialSpeed>().map { it.mode }
            assertEquals(
                found.id,
                modes,
                given - if ("ixalan" in found.id && "goblin" in found.id) listOf(SpeedMode.Climb) else emptyList(),
            )
        }
    }

    @Test
    fun speedsAreInFeetOrEqualToWalkingAsTheTextSays() {
        assertEquals(listOf(SpecialSpeed(SpeedMode.Fly, 50)), modifiers("aarakocra|eepc"))
        assertEquals(listOf(SpecialSpeed(SpeedMode.Fly)), modifiers("aarakocra|mpmm"))
        assertEquals(listOf(SpecialSpeed(SpeedMode.Fly)), modifiers("faerie; lorwyn|lfl"))
        assertEquals(listOf(SpecialSpeed(SpeedMode.Climb, 20)), modifiers("tabaxi|vgm"))
        assertEquals(listOf(SpecialSpeed(SpeedMode.Climb)), modifiers("tabaxi|mpmm"))
        assertEquals(listOf(SpecialSpeed(SpeedMode.Swim, 30)), modifiers("genasi (water)|eepc"))
        assertEquals(listOf(SpecialSpeed(SpeedMode.Swim)), modifiers("genasi (water)|mpmm"))
        assertEquals(listOf(SpecialSpeed(SpeedMode.Climb)), modifiers("dhampir|rhw"))
        assertEquals(listOf(SpecialSpeed(SpeedMode.Swim, 40)), modifiers("bullywug|dmg"))
    }

    @Test
    fun wingsAreUselessInHeavierArmor() {
        val wings = listOf(SpecialSpeed(SpeedMode.Fly, 50))
        assertEquals(wings, modifiers("aarakocra|eepc", ArmorCategory.Light))
        assertEquals(emptyList<RuleModifier>(), modifiers("aarakocra|eepc", ArmorCategory.Medium))
        val winged = "tiefling (variant; winged)|scag"
        assertEquals(listOf(SpecialSpeed(SpeedMode.Fly, 30)), modifiers(winged, ArmorCategory.Medium))
        assertEquals(emptyList<RuleModifier>(), modifiers(winged, ArmorCategory.Heavy))
        // Swimming is not.
        assertEquals(listOf(SpecialSpeed(SpeedMode.Swim, 30)), modifiers("triton|vgm", ArmorCategory.Heavy))
    }

    @Test
    fun naturalArmorFollowsEachText() {
        fun armorOf(
            id: String,
            armor: ArmorCategory? = null,
        ) = modifiers(id, armor).filterNot { it is SpecialSpeed }

        fun dexterity(base: Int) = listOf(ArmorClassFormula(base, listOf(Ability.Dexterity), allowsShield = true))
        assertEquals(dexterity(13), armorOf("lizardfolk|mpmm"))
        assertEquals(dexterity(13), armorOf("lizardfolk|vgm", ArmorCategory.Heavy))
        assertEquals(dexterity(12), armorOf("locathah|lr"))
        assertEquals(
            listOf(ArmorClassFormula(12, listOf(Ability.Constitution), allowsShield = true)),
            armorOf("loxodon|ggr"),
        )
        assertEquals(dexterity(13), armorOf("autognome|aag"))
        assertEquals(emptyList<RuleModifier>(), armorOf("autognome|aag", ArmorCategory.Light))
        assertEquals(dexterity(11), armorOf("goblin (zendikar; grotag tribe)|psz"))
        val shell = listOf(ArmorClassFormula(17, emptyList(), allowsShield = true), RuleModifier.NoArmorBenefit)
        assertEquals(shell, armorOf("tortle|mpmm"))
        assertEquals(shell, armorOf("tortle|ttp", ArmorCategory.Light))
        assertEquals(listOf(ArmorClassBonus(1)), armorOf("warforged|erlw", ArmorCategory.Heavy))
    }

    @Test
    fun everyNaturalArmorCounts() {
        val silent =
            species
                .filter { it.armorTraits.isNotEmpty() }
                .map { it.id.removePrefix("race:") }
                .filter { id -> modifiers(id).all { it is SpecialSpeed } }
        // Of the lineages of the tauren only the Taunka's is one, and the data offers no choice among them.
        assertEquals(
            listOf("tauren; highmountain lineage|wow", "tauren; mulgore lineage|wow", "tauren|wow"),
            silent.sorted(),
        )
    }
}
