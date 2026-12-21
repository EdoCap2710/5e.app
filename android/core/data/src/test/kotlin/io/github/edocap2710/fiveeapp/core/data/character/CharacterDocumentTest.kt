package io.github.edocap2710.fiveeapp.core.data.character

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScoreMethod
import io.github.edocap2710.fiveeapp.core.rules.AbilityScores
import io.github.edocap2710.fiveeapp.core.rules.AttackText
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.Coins
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.FeatureId
import io.github.edocap2710.fiveeapp.core.rules.HitDie
import io.github.edocap2710.fiveeapp.core.rules.HitPointGain
import io.github.edocap2710.fiveeapp.core.rules.Improvement
import io.github.edocap2710.fiveeapp.core.rules.Inventory
import io.github.edocap2710.fiveeapp.core.rules.InventoryLine
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.Size
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.rules.SpeedMode
import io.github.edocap2710.fiveeapp.core.rules.StatKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterDocumentTest {
    private val everyDecision =
        CharacterLog(
            RulesEdition.Edition2014,
            listOf(
                Decision.SetAbilityScores(AbilityScoreMethod.PointBuy, AbilityScores.of(8, 15, 14, 12, 13, 10)),
                Decision.ChooseSpecies("race:dwarf (hill)|phb", Size.Medium),
                Decision.ChooseBackground("background:criminal|phb"),
                Decision.SetBackgroundAbilityIncreases(mapOf(Ability.Dexterity to 2, Ability.Wisdom to 1)),
                Decision.GainClassLevel("class:rogue|phb"),
                Decision.GainClassLevel("class:rogue|phb", HitPointGain.Rolled(5)),
                Decision.ChooseSubclass("class:rogue|phb", "subclass:thief|rogue|phb|phb"),
                Decision.ImproveAbilities("class:rogue|phb", 4, Improvement.Increase(mapOf(Ability.Dexterity to 2))),
                Decision.ImproveAbilities(
                    "class:rogue|phb",
                    8,
                    Improvement.Feat(
                        FeatureId("feat:skilled|phb"),
                        mapOf(ChoiceId("class:rogue|phb#feat:8:x") to listOf("arcana")),
                    ),
                ),
                Decision.MakeChoice(
                    ChoiceId("class:rogue|phb#proficiencies:skills:0"),
                    listOf("stealth", "sleight-of-hand"),
                ),
                Decision.Equip("item:leather armor|phb", null, listOf("item:rapier|phb")),
                Decision.SetInventory(
                    Inventory(
                        listOf(
                            InventoryLine(1, "item:leather armor|phb", inUse = true),
                            InventoryLine(3, "item:shortsword|phb", "Fang", 2, inUse = true, offHand = true),
                            InventoryLine(4, name = "Idol", attuned = true, notes = "Hums at night", weight = 2.5),
                        ),
                        Coins(copper = 1, silver = 2, electrum = 3, gold = 4, platinum = 5),
                    ),
                ),
                Decision.SetAttacks(
                    mapOf("item:shortsword|phb" to AttackText(toHit = "+9")),
                    listOf(AttackText("Claws", "+4", "1d6+2", "slashing", "Only in beast form")),
                ),
                Decision.Override(StatKey.SkillBonus(Skill.Stealth), 9),
                Decision.Override(StatKey.SpellSaveDc("class:wizard|xphb"), null),
            ),
        )

    @Test
    fun everyDecisionSurvivesARoundTrip() {
        val names = mapOf(EntryId("class:rogue|phb") to "Rogue")

        val decoded = CharacterDocument.decode(CharacterDocument.of(everyDecision, names).encode())

        assertEquals(everyDecision, decoded?.toLog())
        assertEquals(mapOf("class:rogue|phb" to "Rogue"), decoded?.names)
    }

    @Test
    fun choicesOfAnImprovementNamedAfterTheirFeatAreStillRead() {
        val stored =
            """{"edition":"2024","decisions":[{"type":"improvement","classId":"class:wizard|xphb","classLevel":4,
            "featId":"feat:war caster|xphb","choices":{"feat:war caster|xphb#abilities:0:+1":["int"]}}]}"""

        val improvement =
            CharacterDocument
                .decode(stored)
                ?.toLog()
                ?.decisions
                ?.single() as Decision.ImproveAbilities

        val choices = (improvement.improvement as Improvement.Feat).choices
        assertEquals(mapOf(ChoiceId("class:wizard|xphb#feat:4:abilities:0:+1") to listOf("int")), choices)
    }

    @Test
    fun everyStatKeyHasAStableId() {
        val keys =
            listOf(
                StatKey.AbilityScore(Ability.Charisma),
                StatKey.ProficiencyBonus,
                StatKey.SavingThrow(Ability.Dexterity),
                StatKey.SkillBonus(Skill.AnimalHandling),
                StatKey.Passive(Skill.Perception),
                StatKey.Initiative,
                StatKey.MaxHitPoints,
                StatKey.ArmorClass,
                StatKey.Speed,
                StatKey.SpecialSpeed(SpeedMode.Fly),
                StatKey.HitDice(HitDie.D10),
                StatKey.SpellSaveDc("class:wizard|xphb"),
                StatKey.SpellAttackBonus("class:wizard|xphb"),
                StatKey.SpellSlots(3),
                StatKey.PactSlots,
                StatKey.CarryingCapacity,
                StatKey.DragLiftPush,
            )

        keys.forEach { assertEquals(it, StoredDecision.statKeyOf(StoredDecision.statKeyId(it))) }
        assertEquals("skill:animal-handling", StoredDecision.statKeyId(StatKey.SkillBonus(Skill.AnimalHandling)))
        // Version 1.2 reads any "speed:…" as the walking speed.
        assertEquals("specialSpeed:fly", StoredDecision.statKeyId(StatKey.SpecialSpeed(SpeedMode.Fly)))
    }

    @Test
    fun version1DocumentsKeepTheirMeaning() {
        val json =
            """
            {"version":1,"edition":"2024","decisions":[
             {"type":"abilityScores","method":"standardArray","scores":[15,14,13,8,12,10]},
             {"type":"species","id":"race:human|xphb","size":"small"},
             {"type":"classLevel","classId":"class:fighter|xphb"},
             {"type":"choice","id":"class:fighter|xphb#masteries:1","options":["item:longsword|xphb"]}
            ],"names":{"race:human|xphb":"Human"}}
            """.trimIndent()

        val log = CharacterDocument.decode(json)?.toLog()

        assertEquals(
            CharacterLog(
                RulesEdition.Edition2024,
                listOf(
                    Decision.SetAbilityScores(
                        AbilityScoreMethod.StandardArray,
                        AbilityScores.of(15, 14, 13, 8, 12, 10),
                    ),
                    Decision.ChooseSpecies("race:human|xphb", Size.Small),
                    Decision.GainClassLevel("class:fighter|xphb"),
                    Decision.MakeChoice(ChoiceId("class:fighter|xphb#masteries:1"), listOf("item:longsword|xphb")),
                ),
            ),
            log,
        )
    }

    @Test
    fun theVersionIsWrittenAndAbsentOnlyInVersion1() {
        val document = CharacterDocument.of(everyDecision, emptyMap())

        assertTrue(document.encode().startsWith("""{"version":2,"""))
        assertEquals(1, CharacterDocument.decode("""{"edition":"2024"}""")?.version)
    }

    @Test
    fun aDocumentOfANewerVersionOrUnreadableIsNotDecoded() {
        assertNull(CharacterDocument.decode("""{"version":3,"edition":"2024"}"""))
        assertNull(CharacterDocument.decode("""{"version":1,"edition":"2024","decisions":[{"type":"teleport"}]}"""))
        assertNull(CharacterDocument.decode("not json"))
    }

    @Test
    fun unknownStoredValuesAreDroppedNotGuessed() {
        val json =
            """{"edition":"2014","decisions":[{"type":"abilityScores","method":"divine","scores":[1,2,3,4,5,6]},""" +
                """{"type":"override","key":"luck","value":3}]}"""

        assertEquals(CharacterLog(RulesEdition.Edition2014), CharacterDocument.decode(json)?.toLog())
    }
}
