package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScoreMethod
import io.github.edocap2710.fiveeapp.core.rules.AbilityScores
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.FeatureId
import io.github.edocap2710.fiveeapp.core.rules.HitDie
import io.github.edocap2710.fiveeapp.core.rules.PendingDecision
import io.github.edocap2710.fiveeapp.core.rules.ProficiencyLevel
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.Size
import io.github.edocap2710.fiveeapp.core.rules.Skill
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Builds level-1 characters from real rules data and checks the catalog, the choices and the computed sheet. */
class CharacterRulesLoaderTest {
    private val source = FixtureRulesSource()
    private val loader = CharacterRulesLoader(source)
    private val modern = ContentVisibility(Edition.Modern)
    private val classic = ContentVisibility(Edition.Classic)

    private fun choice(
        id: String,
        vararg options: String,
    ) = Decision.MakeChoice(ChoiceId(id), options.toList())

    private fun CharacterRules.spec(id: String): ChoiceSpec = choices.single { it.id.value == id }

    // 2024 Fighter: Human, Soldier

    private val fighter = "class:fighter|xphb"
    private val human = "race:human|xphb"
    private val soldier = "background:soldier|xphb"

    private val fighterBasics =
        listOf(
            Decision.SetAbilityScores(AbilityScoreMethod.StandardArray, AbilityScores.of(15, 14, 13, 8, 12, 10)),
            Decision.ChooseSpecies(human, Size.Medium),
            Decision.ChooseBackground(soldier),
            Decision.SetBackgroundAbilityIncreases(mapOf(Ability.Strength to 2, Ability.Constitution to 1)),
            Decision.GainClassLevel(fighter),
        )

    @Test
    fun a2024FighterOffersItsLevelOneChoicesWithRealOptions() =
        runTest {
            val rules = loader.load(CharacterLog(RulesEdition.Edition2024, fighterBasics), modern)

            val skills = rules.spec("$fighter#proficiencies:skills:0")
            assertEquals(ChoiceTopic.Skills, skills.topic)
            assertEquals(2, skills.count)
            assertTrue(skills.options.any { it.value == Skill.AnimalHandling.id })
            val style = rules.spec("$fighter#slot:Fighting Style:1")
            assertEquals(ChoiceTopic.OptionalFeatures, style.topic)
            assertTrue(style.options.any { it.value == "feat:archery|xphb" && it.name == "Archery" })
            assertEquals(3, rules.spec("$fighter#masteries:1").count)
            assertEquals(listOf("A", "B", "C"), rules.spec("$fighter#equipment:0").options.map { it.value })
            assertTrue(rules.spec("$human#feats:0").options.any { it.value == "feat:alert|xphb" })
            assertEquals(ChoiceTopic.Tools, rules.spec("$soldier#tools:0").topic)
            assertEquals(
                setOf(Ability.Strength, Ability.Dexterity, Ability.Constitution),
                rules.catalog.backgrounds
                    .getValue(soldier)
                    .abilityOptions,
            )
        }

    @Test
    fun aComplete2024FighterHasNothingPendingAndItsNumbers() =
        runTest {
            val log =
                CharacterLog(
                    RulesEdition.Edition2024,
                    fighterBasics +
                        listOf(
                            choice("$fighter#proficiencies:skills:0", "athletics", "perception"),
                            choice("$fighter#slot:Fighting Style:1", "feat:defense|xphb"),
                            choice(
                                "$fighter#masteries:1",
                                "item:longsword|xphb",
                                "item:greatsword|xphb",
                                "item:flail|xphb",
                            ),
                            choice("$fighter#equipment:0", "A"),
                            choice("$human#skills:0", "insight"),
                            choice("$human#languages:starting", "language:dwarvish|xphb", "language:orc|xphb"),
                            choice("$human#feats:0", "feat:alert|xphb"),
                            choice("$soldier#tools:0", "item:dice set|xphb"),
                            choice("$soldier#equipment:0", "A"),
                            choice("$soldier#equipment:0:A:3", "item:dice set|xphb"),
                        ),
                )
            val rules = loader.load(log, modern)
            val first = rules.evaluate(log)
            val equipped = log + rules.suggestedEquipment(first)
            val evaluation = loader.load(equipped, modern).evaluate(equipped)

            assertEquals(emptyList<Any>(), evaluation.problems)
            assertEquals(emptyList<PendingDecision>(), evaluation.pending)
            val sheet = evaluation.sheet
            assertEquals(
                17,
                sheet.abilities
                    .getValue(Ability.Strength)
                    .score.value,
            )
            // d10 + Con 14 (+2).
            assertEquals(12, sheet.maxHitPoints.value)
            // Chain mail 16, Defense +1.
            assertEquals(17, sheet.armorClass.value)
            // Dex 14 (+2), Alert adds the proficiency bonus.
            assertEquals(4, sheet.initiative.value)
            assertEquals(ProficiencyLevel.Proficient, sheet.skills.getValue(Skill.Insight).proficiency)
            assertTrue("item:dice set|xphb" in sheet.proficiencies.tools)
            assertTrue(FeatureId("feat:savage attacker|xphb") in sheet.features)
            assertTrue(rules.inventory.any { it.name == "Chain Mail" })
            assertEquals(1, rules.inventory.count { it.entryId == EntryId("item:dice set|xphb") })
            // 4 GP (fighter A) + 14 GP (soldier A).
            assertEquals(1800, rules.coinsCp)
        }

    // 2024 Wizard: Human, Sage

    @Test
    fun a2024WizardPreparesSpellsFromItsSpellbookAndGetsMagicInitiateChoices() =
        runTest {
            val wizard = "class:wizard|xphb"
            val book = listOf("spell:magic missile|xphb", "spell:shield|xphb", "spell:sleep|xphb")
            val log =
                CharacterLog(
                    RulesEdition.Edition2024,
                    listOf(
                        Decision.ChooseSpecies(human),
                        Decision.ChooseBackground("background:sage|xphb"),
                        Decision.GainClassLevel(wizard),
                        choice("$wizard#spellbook:1", *book.toTypedArray()),
                    ),
                )

            val rules = loader.load(log, modern)

            assertEquals(3, rules.spec("$wizard#cantrips:1").count)
            assertTrue(rules.spec("$wizard#cantrips:1").options.any { it.value == "spell:fire bolt|xphb" })
            assertEquals(6, rules.spec("$wizard#spellbook:1").count)
            val prepared = rules.spec("$wizard#spells:1")
            assertEquals(4, prepared.count)
            assertEquals(book.toSet(), prepared.options.map { it.value }.toSet())
            val initiate = "feat:magic initiate; wizard|xphb"
            assertEquals(ChoiceTopic.SpellAbility, rules.spec("$initiate#spells:ability").topic)
            assertEquals(ChoiceTopic.Cantrips, rules.spec("$initiate#spells:1").topic)
            assertEquals(2, rules.spec("$initiate#spells:1").count)
            assertEquals(ChoiceTopic.Spells, rules.spec("$initiate#spells:0").topic)
            assertEquals(
                HitDie.D6,
                rules.catalog.classes
                    .getValue(wizard)
                    .hitDie,
            )
        }

    // 2014 Rogue: Hill Dwarf, Criminal

    @Test
    fun a2014HillDwarfRogueGetsExpertiseStartingGoldAndDwarvenToughness() =
        runTest {
            val rogue = "class:rogue|phb"
            val log =
                CharacterLog(
                    RulesEdition.Edition2014,
                    listOf(
                        Decision.SetAbilityScores(AbilityScoreMethod.PointBuy, AbilityScores.of(8, 15, 14, 12, 13, 10)),
                        Decision.ChooseSpecies("race:dwarf (hill)|phb"),
                        Decision.ChooseBackground("background:criminal|phb"),
                        Decision.GainClassLevel(rogue),
                        choice("$rogue#proficiencies:skills:0", "stealth", "perception", "acrobatics", "investigation"),
                        choice(
                            "classfeature:expertise|rogue|phb|1|phb#expertise",
                            "stealth",
                            "item:thieves' tools|phb",
                        ),
                        choice("$rogue#equipment", ChoiceTopic.EQUIPMENT_GOLD),
                        choice("$rogue#gold", "100"),
                        choice("race:dwarf (hill)|phb#tools:0", "item:smith's tools|phb"),
                    ),
                )

            val rules = loader.load(log, classic)
            val evaluation = rules.evaluate(log)
            val sheet = evaluation.sheet

            assertEquals(ChoiceTopic.Gold, rules.spec("$rogue#gold").topic)
            assertFalse(rules.choices.any { it.topic == ChoiceTopic.EquipmentOption && it.sourceId.value == rogue })
            assertEquals(ProficiencyLevel.Expertise, sheet.skills.getValue(Skill.Stealth).proficiency)
            assertTrue("item:thieves' tools|phb" in sheet.proficiencies.toolExpertise)
            // d8 + Con 16 (+3) + Dwarven Toughness.
            assertEquals(12, sheet.maxHitPoints.value)
            assertEquals(
                16,
                sheet.abilities
                    .getValue(Ability.Constitution)
                    .score.value,
            )
            assertEquals(
                13 + 1,
                sheet.abilities
                    .getValue(Ability.Wisdom)
                    .score.value,
            )
            assertEquals(25, sheet.speed.value)
            assertEquals(60, rules.senses["darkvision"])
            assertTrue(rules.featureLabels.values.any { it.name == "Dwarven Toughness" })
            assertEquals(emptyList<Any>(), evaluation.problems)
            // The gold replaces the equipment of the background too, and its 15 GP pouch.
            assertEquals(10_000, rules.coinsCp)
            assertEquals(emptyList<ItemLine>(), rules.inventory)
        }

    @Test
    fun aClassicHalfElfPicksTwoDifferentAbilitiesForItsIncreases() =
        runTest {
            val log = CharacterLog(RulesEdition.Edition2014, listOf(Decision.ChooseSpecies("race:half-elf|phb")))

            val rules = loader.load(log, classic)
            val increase = rules.choices.single { it.topic == ChoiceTopic.AbilityIncrease }

            assertEquals(2, increase.count)
            assertEquals(1, increase.amount)
            assertEquals(listOf("str", "dex", "con", "int", "wis"), increase.options.map { it.value })
            assertEquals(
                mapOf(Ability.Charisma to 2),
                rules.catalog.species
                    .getValue("race:half-elf|phb")
                    .grants.abilityIncreases,
            )
        }

    @Test
    fun only2014SpeciesGiveAbilityIncreases() =
        runTest {
            val log = CharacterLog(RulesEdition.Edition2024, listOf(Decision.ChooseSpecies("race:half-elf|phb")))

            val rules = loader.load(log, modern)

            assertTrue(rules.choices.none { it.topic == ChoiceTopic.AbilityIncrease })
            assertEquals(
                emptyMap<Ability, Int>(),
                rules.catalog.species
                    .getValue("race:half-elf|phb")
                    .grants.abilityIncreases,
            )
        }

    @Test
    fun onlyTheEntriesALogNeedsAreRead() =
        runTest {
            loader.load(CharacterLog(RulesEdition.Edition2024, fighterBasics), modern)

            assertFalse(source.requested.any { it.value.startsWith("spell:") })
            assertFalse(source.requested.contains(EntryId("class:wizard|xphb")))
        }

    // Rules that no entry carries, or only in prose

    @Test
    fun a2024CharacterKnowsCommonAndPicksTwoStandardLanguages() =
        runTest {
            val rules = loader.load(CharacterLog(RulesEdition.Edition2024, fighterBasics), modern)

            val languages = rules.spec("$human#languages:starting")
            assertEquals(2, languages.count)
            assertFalse(languages.options.any { it.value == "language:common|xphb" })
            val known =
                rules.catalog.species
                    .getValue(human)
                    .grants.languages
            assertEquals(setOf("language:common|xphb"), known)
        }

    @Test
    fun anOlderBackgroundIn2024RaisesAnyAbilityAndGivesAnOriginFeat() =
        runTest {
            val criminal = "background:criminal|phb"
            val decisions = listOf(Decision.ChooseBackground(criminal))

            val rules = loader.load(CharacterLog(RulesEdition.Edition2024, decisions), modern)
            val in2014 = loader.load(CharacterLog(RulesEdition.Edition2014, decisions), classic)

            assertEquals(
                Ability.entries.toSet(),
                rules.catalog.backgrounds
                    .getValue(criminal)
                    .abilityOptions,
            )
            assertTrue(rules.spec("$criminal#feats:origin").options.any { it.value == "feat:alert|xphb" })
            assertEquals(
                emptySet<Ability>(),
                in2014.catalog.backgrounds
                    .getValue(criminal)
                    .abilityOptions,
            )
            assertTrue(in2014.choices.none { it.topic == ChoiceTopic.Feats })
        }

    @Test
    fun theDivineOrderGivesWhatItsOptionSays() =
        runTest {
            val cleric = "class:cleric|xphb"
            val order = "classfeature:divine order|cleric|xphb|1|xphb#option"
            val log = CharacterLog(RulesEdition.Edition2024, listOf(Decision.GainClassLevel(cleric)))
            val protector = log + choice(order, "Protector")
            val thaumaturge = log + choice(order, "Thaumaturge")

            val armored = loader.load(protector, modern)
            val learned = loader.load(thaumaturge, modern)

            val armor = { rules: CharacterRules, log: CharacterLog ->
                rules
                    .evaluate(log)
                    .sheet.proficiencies.armor
            }
            assertTrue(ArmorTraining.Heavy in armor(armored, protector))
            assertFalse(ArmorTraining.Heavy in armor(learned, thaumaturge))
            assertEquals(3, armored.spec("$cleric#cantrips:1").count)
            assertEquals(4, learned.spec("$cleric#cantrips:1").count)
        }

    @Test
    fun aLifeClericWearsHeavyArmorAndHasItsDomainSpells() =
        runTest {
            val cleric = "class:cleric|phb"
            val log =
                CharacterLog(
                    RulesEdition.Edition2014,
                    listOf(
                        Decision.GainClassLevel(cleric),
                        Decision.ChooseSubclass(cleric, "subclass:life|cleric|phb|phb"),
                    ),
                )

            val rules = loader.load(log, classic)

            assertTrue(
                ArmorTraining.Heavy in
                    rules
                        .evaluate(log)
                        .sheet.proficiencies.armor,
            )
            val granted = rules.grantedSpells.map { it.spellId.value }
            assertEquals(listOf("spell:bless|phb", "spell:cure wounds|phb"), granted)
            assertEquals("Bless", rules.entries[EntryId("spell:bless|phb")]?.name)
        }

    @Test
    fun aPatronsExpandedSpellsJoinTheWarlockListAtTheirLevel() =
        runTest {
            val warlock = "class:warlock|phb"
            val log = CharacterLog(RulesEdition.Edition2014, listOf(Decision.GainClassLevel(warlock)))
            val fiend = log + Decision.ChooseSubclass(warlock, "subclass:fiend|warlock|phb|phb")

            val plain =
                loader
                    .load(log, classic)
                    .spec("$warlock#spells:1")
                    .options
                    .map { it.value }
            val expanded =
                loader
                    .load(fiend, classic)
                    .spec("$warlock#spells:1")
                    .options
                    .map { it.value }

            assertEquals(setOf("spell:burning hands|phb", "spell:command|phb"), expanded.toSet() - plain.toSet())
        }

    @Test
    fun a2024RoguePicksALanguageBesidesThievesCant() =
        runTest {
            val rogue = "class:rogue|xphb"
            val log = CharacterLog(RulesEdition.Edition2024, listOf(Decision.GainClassLevel(rogue)))

            val rules = loader.load(log, modern)

            val choice = rules.spec("classfeature:thieves' cant|rogue|xphb|1|xphb#languages")
            assertEquals(1, choice.count)
            assertFalse(choice.options.any { it.value == "language:thieves' cant|xphb" })
            assertTrue(
                "language:thieves' cant|xphb" in
                    rules
                        .evaluate(log)
                        .sheet.proficiencies.languages,
            )
        }

    @Test
    fun skillOptionsLinkToTheirEntryOfTheEdition() =
        runTest {
            val rules = loader.load(CharacterLog(RulesEdition.Edition2024, fighterBasics), modern)

            val arcana = rules.spec("$human#skills:0").options.single { it.value == Skill.Arcana.id }
            assertEquals(EntryId("skill:arcana|xphb"), arcana.entryId)
        }
}
