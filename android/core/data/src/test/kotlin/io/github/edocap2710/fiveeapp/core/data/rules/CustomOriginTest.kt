package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.Evaluation
import io.github.edocap2710.fiveeapp.core.rules.ProficiencyLevel
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.rules.WeaponProficiency
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tasha's "Customizing Your Origin": it starts from the species as written and changes only what is swapped. */
class CustomOriginTest {
    private val elf = "race:elf (high)|phb"
    private val halfElf = "race:half-elf|phb"

    private fun player(
        species: String,
        edition: RulesEdition = RulesEdition.Edition2014,
    ) = CharacterPlayer(edition).decide(Decision.ChooseSpecies(species)).gain("class:fighter|phb")

    private fun CharacterRules.spec(id: String): ChoiceSpec = choices.single { it.id.value == id }

    private fun CharacterRules.has(id: String) = choices.any { it.id.value == id }

    private suspend fun CharacterPlayer.score(ability: Ability) =
        evaluation()
            .sheet.abilities
            .getValue(ability)
            .score.value

    @Test
    fun turningItOnChangesNothingYet() =
        runTest {
            val player = player(elf)
            val before = player.evaluation()
            assertTrue(player.rules().spec("$elf#origin").optional)
            assertFalse(player.rules().choices.any { "#origin:" in it.id.value })

            player.choose("$elf#origin", "custom")

            val sheet = { evaluation: Evaluation -> evaluation.sheet.copy(otherChoices = emptyMap()) }
            assertEquals(sheet(before), sheet(player.evaluation()))
            assertEquals(before.pending, player.evaluation().pending)
            val swaps = player.rules().choices.filter { "#origin:" in it.id.value }
            assertTrue(swaps.all { it.optional && it.insteadOf != null })
            assertEquals(
                listOf(
                    "ability:dex",
                    "ability:int",
                    "language:common",
                    "language:elvish",
                    "skill:perception",
                    "proficiency:longsword",
                    "proficiency:shortsword",
                    "proficiency:shortbow",
                    "proficiency:longbow",
                ),
                swaps.map { it.id.value.substringAfter("#origin:") },
            )
        }

    @Test
    fun increasesMoveToOtherAbilitiesNeverTwiceToTheSame() =
        runTest {
            val player = player(elf).choose("$elf#origin", "custom").choose("$elf#origin:ability:dex", "str")

            // 14 in every ability.
            assertEquals(16, player.score(Ability.Strength))
            assertEquals(14, player.score(Ability.Dexterity))
            assertEquals(15, player.score(Ability.Intelligence))
            val other =
                player
                    .rules()
                    .spec("$elf#origin:ability:int")
                    .options
                    .map { it.value }
            assertEquals(listOf("dex", "con", "wis", "cha"), other)

            player.choose("$elf#origin")
            assertEquals(16, player.score(Ability.Dexterity))
            assertEquals(14, player.score(Ability.Strength))
        }

    @Test
    fun theIncreasesOfTheHalfElfsChoiceGoAnywhere() =
        runTest {
            val player = player(halfElf)
            assertFalse(
                player
                    .rules()
                    .spec("$halfElf#abilities:0:+1")
                    .options
                    .any { it.value == "cha" },
            )
            player.choose("$halfElf#origin", "custom").choose("$halfElf#origin:ability:cha", "con")
            val offered =
                player
                    .rules()
                    .spec("$halfElf#abilities:0:+1")
                    .options
                    .map { it.value }
            assertEquals(listOf("str", "dex", "int", "wis", "cha"), offered)
        }

    @Test
    fun languagesSkillsAndWeaponsAreSwappedForTheirKind() =
        runTest {
            val player =
                player(elf)
                    .choose("$elf#origin", "custom")
                    .choose("$elf#origin:language:elvish", "language:orc|phb")
                    .choose("$elf#origin:skill:perception", "performance")
                    .choose("$elf#origin:proficiency:longsword", "item:lute|phb")
                    .choose("$elf#origin:proficiency:longbow", "item:whip|phb")
            val evaluation = player.evaluation()
            val known = evaluation.sheet.proficiencies

            assertEquals(emptyList<Any>(), evaluation.problems)
            assertEquals(setOf("language:common|phb", "language:orc|phb"), known.languages)
            assertEquals(
                ProficiencyLevel.None,
                evaluation.sheet.skills
                    .getValue(Skill.Perception)
                    .proficiency,
            )
            assertEquals(
                ProficiencyLevel.Proficient,
                evaluation.sheet.skills
                    .getValue(Skill.Performance)
                    .proficiency,
            )
            assertTrue("item:lute|phb" in known.tools)
            val weapons = known.weapons.filterIsInstance<WeaponProficiency.Specific>().map { it.weaponId }
            assertEquals(listOf("item:shortsword|phb", "item:shortbow|phb", "item:whip|phb"), weapons)
        }

    @Test
    fun aSimpleWeaponIsNoMartialOneAndArmorIsAnyWeapon() =
        runTest {
            val dwarf = "race:dwarf (mountain)|phb"
            val rules = player(dwarf).choose("$dwarf#origin", "custom").rules()
            val offers = { path: String, item: String ->
                rules.spec("$dwarf#origin:proficiency:$path").options.any { it.value == item }
            }
            assertFalse(offers("handaxe", "item:longsword|phb"))
            assertTrue(offers("handaxe", "item:mace|phb"))
            assertTrue(offers("battleaxe", "item:longsword|phb"))
            assertTrue(offers("medium", "item:longsword|phb"))
            assertTrue(offers("medium", "item:lute|phb"))
            // Any tool instead of the three of a dwarf.
            assertTrue(rules.spec("$dwarf#tools:0").options.any { it.value == "item:lute|phb" })
        }

    @Test
    fun aHumanHasNothingToMoveAndThe2024RulesNoOriginToCustomize() =
        runTest {
            val human = "race:human|phb"
            val rules = player(human).choose("$human#origin", "custom").rules()
            assertFalse(rules.choices.any { "#origin:ability" in it.id.value })
            assertFalse(player(elf, RulesEdition.Edition2024).rules().has("$elf#origin"))
        }
}
