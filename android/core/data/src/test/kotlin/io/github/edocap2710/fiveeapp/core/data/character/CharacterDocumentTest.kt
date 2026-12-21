package io.github.edocap2710.fiveeapp.core.data.character

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScoreMethod
import io.github.edocap2710.fiveeapp.core.rules.AbilityScores
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.FeatureId
import io.github.edocap2710.fiveeapp.core.rules.HitDie
import io.github.edocap2710.fiveeapp.core.rules.HitPointGain
import io.github.edocap2710.fiveeapp.core.rules.Improvement
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.Size
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.rules.StatKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
