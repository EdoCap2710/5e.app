package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.ClassLevel
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.FeatureId
import io.github.edocap2710.fiveeapp.core.rules.Improvement
import io.github.edocap2710.fiveeapp.core.rules.ProficiencyLevel
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.Skill
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What comes from two sources: another proficiency in its place, and feats that can be taken twice. */
class HeldTwiceTest {
    private val classic = RulesEdition.Edition2014
    private val modern = RulesEdition.Edition2024
    private val rogue = "class:rogue|phb"
    private val fighter = "class:fighter|phb"
    private val criminal = "background:criminal|phb"
    private val artificer = "class:artificer|efa"

    private suspend fun CharacterPlayer.insteads(): List<ChoiceSpec> = rules().choices.filter { it.insteadOf != null }

    private suspend fun CharacterPlayer.ids() = insteads().map { it.id.value }

    private suspend fun CharacterPlayer.proficiency(skill: Skill) =
        evaluation()
            .sheet.skills
            .getValue(skill)
            .proficiency

    @Test
    fun theThievesToolsOfARogueAndACriminalBecomeOtherTools() =
        runTest {
            // 2014: "he or she can choose a different proficiency of the same kind (skill or tool) instead".
            val player = CharacterPlayer(classic).gain(rogue)
            val clash = player.insteads().single()

            assertEquals("$criminal#instead:thieves' tools", clash.id.value)
            assertEquals("Thieves' Tools", clash.insteadOf?.name)
            assertEquals(1, clash.level)
            assertFalse(clash.options.any { it.value == "item:thieves' tools|phb" })
            player.choose(clash.id.value, "item:lute|phb")
            assertTrue(
                "item:lute|phb" in
                    player
                        .evaluation()
                        .sheet.proficiencies.tools,
            )

            // Another class, and there is no clash.
            assertEquals(emptyList<String>(), CharacterPlayer(classic).gain(fighter).ids())
        }

    @Test
    fun aPickedSkillClashesTooAndOnlyWhilePicked() =
        runTest {
            val skills = "$rogue#proficiencies:skills:0"
            val player = CharacterPlayer(classic).gain(rogue).choose(skills, "stealth", "acrobatics")
            val stealth = "$criminal#instead:stealth"

            assertTrue(stealth in player.ids())
            player.choose(stealth, "performance")
            assertEquals(ProficiencyLevel.Proficient, player.proficiency(Skill.Performance))
            assertEquals(emptyList<Any>(), player.evaluation().problems)

            player.choose(skills, "insight", "acrobatics")
            assertFalse(stealth in player.ids())
        }

    @Test
    fun aFeatureOffersWhatItsTextSays() =
        runTest {
            val alchemist = "subclass:alchemist|artificer|efa|efa"
            val feature = "subclassfeature:alchemist|artificer|efa|alchemist|efa|3|efa"
            val player = CharacterPlayer(modern, mapOf(artificer to alchemist)).gain(artificer)
            player.choose("$artificer#proficiencies:tools:0", "item:alchemist's supplies|xphb").complete()
            repeat(2) { player.gain(artificer).complete() }

            val clash = player.insteads().single()

            assertEquals("$feature#instead:alchemist's supplies", clash.id.value)
            assertEquals(3, clash.level)
            assertTrue(clash.options.any { it.value == "item:smith's tools|xphb" })
            assertFalse("only artisan's tools", clash.options.any { it.value == "item:lute|xphb" })
        }

    @Test
    fun the2024RulesReplaceNothingByThemselves() =
        runTest {
            // Thieves' Tools from both are simply had once.
            val player = CharacterPlayer(modern).decide(Decision.ChooseBackground(criminal)).gain("class:rogue|xphb")
            assertEquals(emptyList<String>(), player.ids())
        }

    @Test
    fun aSavingThrowTheSamuraiAlreadyHas() =
        runTest {
            val samurai = "subclass:samurai|fighter|phb|xge"
            val courtier = "subclassfeature:elegant courtier|fighter|phb|samurai|xge|7|xge"
            val player = CharacterPlayer(classic, mapOf(fighter to samurai))
            repeat(7) { player.gain(fighter) }
            player.decide(Decision.ChooseSubclass(fighter, samurai))
            assertFalse("$courtier#instead:wis" in player.ids())

            val resilient =
                Improvement.Feat(
                    FeatureId("feat:resilient|phb"),
                    mapOf(
                        ChoiceId("$fighter#feat:4:abilities:0:+1") to listOf("wis"),
                    ),
                )
            player.decide(Decision.ImproveAbilities(fighter, 4, resilient))
            val clash = player.insteads().single { it.topic == ChoiceTopic.SavingThrows }
            assertEquals(listOf("int", "cha"), clash.options.map { it.value })
            player.choose(clash.id.value, "cha")
            val saves = player.evaluation().sheet.savingThrows
            assertEquals(ProficiencyLevel.Proficient, saves.getValue(Ability.Charisma).proficiency)
        }

    @Test
    fun aProficiencyGivenOnlyIfMissingIsReplacedByNothing() =
        runTest {
            val monk = "class:monk|phb"
            val master = "subclass:drunken master|monk|phb|xge"
            val player = CharacterPlayer(classic, mapOf(monk to master))
            player.decide(Decision.ChooseBackground("background:entertainer|phb"))
            repeat(3) { player.gain(monk) }
            player.decide(Decision.ChooseSubclass(monk, master))
            assertEquals(emptyList<String>(), player.ids())
        }

    @Test
    fun anIllusionistWhoKnowsMinorIllusionLearnsAnotherCantrip() =
        runTest {
            val wizard = "class:wizard|xphb"
            val illusionist = "subclass:illusionist|wizard|xphb|xphb"
            val player = CharacterPlayer(modern, mapOf(wizard to illusionist))
            repeat(3) { player.gain(wizard) }
            player.decide(Decision.ChooseSubclass(wizard, illusionist))
            assertEquals(emptyList<String>(), player.ids())
            assertTrue(player.rules().grantedSpells.any { it.spellId.value == "spell:minor illusion|xphb" })

            player.choose("$wizard#cantrips:1", "spell:minor illusion|xphb", "spell:light|xphb", "spell:fire bolt|xphb")

            val clash = player.insteads().single()
            assertEquals(ChoiceTopic.Cantrips, clash.topic)
            assertFalse(player.rules().grantedSpells.any { it.spellId.value == "spell:minor illusion|xphb" })
            assertFalse(clash.options.any { it.value == "spell:minor illusion|xphb" })
        }

    @Test
    fun keenMindTurnsAKnownSkillIntoExpertise() =
        runTest {
            val wizard = "class:wizard|xphb"
            val player = CharacterPlayer(modern)
            repeat(4) { player.gain(wizard) }
            player.choose("$wizard#proficiencies:skills:0", "arcana", "history")
            val slot = ClassLevel(wizard, 4)
            val mind = { skill: String ->
                Improvement.Feat(
                    FeatureId("feat:keen mind|xphb"),
                    mapOf(
                        ChoiceId("$wizard#feat:4:skills:0") to listOf(skill),
                    ),
                )
            }
            player.decide(Decision.ImproveAbilities(slot.classId, slot.level, mind("arcana")))
            assertEquals(ProficiencyLevel.Expertise, player.proficiency(Skill.Arcana))
            player.decide(Decision.ImproveAbilities(slot.classId, slot.level, mind("nature")))
            assertEquals(ProficiencyLevel.Proficient, player.proficiency(Skill.Nature))
            assertTrue(
                player
                    .rules()
                    .choices
                    .single { it.id.value.endsWith("#feat:4:skills:0") }
                    .raisesKnown,
            )
        }

    @Test
    fun skilledFromSpeciesAndBackgroundHasItsPicksTwice() =
        runTest {
            val charlatan = "background:charlatan|xphb"
            val player = CharacterPlayer(modern).decide(Decision.ChooseBackground(charlatan)).gain("class:fighter|xphb")
            player.decide(Decision.SetBackgroundAbilityIncreases(mapOf(Ability.Dexterity to 2, Ability.Charisma to 1)))
            val skilled = "feat:skilled|xphb"
            val sets = { rules: CharacterRules -> rules.choices.filter { it.sourceId.value == skilled } }
            // The background alone: the ids are those of a character saved before a feat could be taken twice.
            assertEquals(listOf("$skilled#skillsToolsLanguages:0"), sets(player.rules()).map { it.id.value })

            val human =
                player.rules().choices.single {
                    it.sourceId.value == CharacterPlayer.HUMAN &&
                        it.topic == ChoiceTopic.Feats
                }
            player.choose(human.id.value, skilled)
            val both = sets(player.rules())
            assertEquals(
                listOf("$skilled#skillsToolsLanguages:0", "$skilled#2:skillsToolsLanguages:0"),
                both.map { it.id.value },
            )
            assertEquals("Skilled (2)", both.last().sourceName)
            player.choose(both[0].id.value, "arcana", "history", "nature")
            player.choose(both[1].id.value, "religion", "medicine", "item:lute|xphb")

            assertEquals(emptyList<Any>(), player.evaluation().problems)
            val known = listOf(Skill.Arcana, Skill.History, Skill.Nature, Skill.Religion, Skill.Medicine)
            assertTrue(known.all { player.proficiency(it) == ProficiencyLevel.Proficient })
            assertTrue(
                "item:lute|xphb" in
                    player
                        .evaluation()
                        .sheet.proficiencies.tools,
            )
        }
}
