package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScores
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.Inventory
import io.github.edocap2710.fiveeapp.core.rules.InventoryLine
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.rules.SpeedMode
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Numbers that only features and species give, for whole characters over real rules data. */
class ComputedValuesTest {
    private fun wearing(vararg ids: String) =
        Decision.SetInventory(
            Inventory(ids.mapIndexed { index, id -> InventoryLine(index + 1, id, inUse = true) }),
        )

    private fun player(
        edition: RulesEdition,
        subclass: Pair<String, String>? = null,
        scores: AbilityScores = AbilityScores.of(8, 14, 12, 10, 16, 18),
    ) = CharacterPlayer(edition, listOfNotNull(subclass).toMap(), scores)

    @Test
    fun theChosenOrderRaisesItsSkills() =
        runTest {
            suspend fun intelligenceSkills(
                classId: String,
                feature: String,
                role: String,
            ): Map<Skill, Int> {
                val player = player(RulesEdition.Edition2024).gain(classId).choose("$feature#option", role)
                val sheet = player.evaluation().sheet
                return sheet.skills
                    .filterKeys { it.ability == Ability.Intelligence }
                    .mapValues { it.value.bonus.value }
                    .filterValues { it != 0 }
            }
            val cleric = "class:cleric|xphb" to "classfeature:divine order|cleric|xphb|1|xphb"
            val druid = "class:druid|xphb" to "classfeature:primal order|druid|xphb|1|xphb"
            assertEquals(
                mapOf(Skill.Arcana to 3, Skill.Religion to 3),
                intelligenceSkills(cleric.first, cleric.second, "Thaumaturge"),
            )
            assertEquals(emptyMap<Skill, Int>(), intelligenceSkills(cleric.first, cleric.second, "Protector"))
            assertEquals(
                mapOf(Skill.Arcana to 3, Skill.Nature to 3),
                intelligenceSkills(druid.first, druid.second, "Magician"),
            )
        }

    @Test
    fun aRangerClimbsAndSwimsFromLevelSix() =
        runTest {
            val player = player(RulesEdition.Edition2024).gain(*Array(5) { "class:ranger|xphb" })
            assertEquals(emptyMap<SpeedMode, Any>(), player.evaluation().sheet.specialSpeeds)
            val sheet = player.gain("class:ranger|xphb").evaluation().sheet
            assertEquals(40, sheet.speed.value)
            assertEquals(
                mapOf(SpeedMode.Climb to 40, SpeedMode.Swim to 40),
                sheet.specialSpeeds.mapValues { it.value.value },
            )
        }

    @Test
    fun wingsFollowTheWalkingSpeedAndTheArmor() =
        runTest {
            suspend fun flying(vararg worn: String): Int? {
                val monk =
                    player(RulesEdition.Edition2014)
                        .decide(Decision.ChooseSpecies("race:aarakocra|mpmm"))
                        .gain("class:monk|phb", "class:monk|phb")
                        .decide(wearing(*worn))
                return monk
                    .evaluation()
                    .sheet.specialSpeeds[SpeedMode.Fly]
                    ?.value
            }
            // 30 ft. and the monk's 10.
            assertEquals(40, flying())
            assertEquals(30, flying("item:leather armor|phb"))
            assertEquals(null, flying("item:scale mail|phb"))
        }

    @Test
    fun aShellIsWorthMoreThanArmor() =
        runTest {
            suspend fun armorClass(vararg worn: String): Int =
                player(RulesEdition.Edition2014)
                    .decide(Decision.ChooseSpecies("race:tortle|mpmm"))
                    .gain("class:fighter|phb")
                    .decide(wearing(*worn))
                    .evaluation()
                    .sheet.armorClass.value
            assertEquals(17, armorClass())
            assertEquals(19, armorClass("item:shield|phb"))
            assertEquals(17, armorClass("item:chain mail|phb"))
        }

    @Test
    fun aHexbladeFightsWithCharisma() =
        runTest {
            val player =
                player(RulesEdition.Edition2014, "class:warlock|phb" to "subclass:hexblade|warlock|phb|xge")
                    .gain("class:warlock|phb")
                    .complete()
                    .decide(wearing("item:longsword|phb", "item:light crossbow|phb", "item:dagger|phb"))
            val abilities =
                player
                    .evaluation()
                    .sheet.weaponAttacks
                    .associate { it.weaponId to it.ability }
            assertEquals(
                mapOf(
                    "item:longsword|phb" to Ability.Charisma,
                    "item:light crossbow|phb" to Ability.Dexterity,
                    "item:dagger|phb" to Ability.Dexterity,
                ),
                abilities,
            )
        }

    @Test
    fun theSecondUnarmoredDefenseIsNotGainedIn2014() =
        runTest {
            suspend fun armorClass(vararg classes: String): Int =
                player(RulesEdition.Edition2014, scores = AbilityScores.of(14, 14, 10, 10, 18, 10))
                    .gain(*classes)
                    .decide(wearing())
                    .evaluation()
                    .sheet.armorClass.value
            // The hill dwarf has Constitution 12 and Wisdom 19.
            assertEquals(13, armorClass("class:barbarian|phb", "class:monk|phb"))
            assertEquals(16, armorClass("class:monk|phb", "class:barbarian|phb"))
        }
}
