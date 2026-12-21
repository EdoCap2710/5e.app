package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.data.character.CharacterDocument
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScores
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.ClassLevel
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.FeatureId
import io.github.edocap2710.fiveeapp.core.rules.HitPointGain
import io.github.edocap2710.fiveeapp.core.rules.Improvement
import io.github.edocap2710.fiveeapp.core.rules.PendingDecision
import io.github.edocap2710.fiveeapp.core.rules.ProficiencyLevel
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem
import io.github.edocap2710.fiveeapp.core.rules.Size
import io.github.edocap2710.fiveeapp.core.rules.Skill
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Characters above level 1, single and multiclass, from real rules data of both editions. */
class LevelUpRulesTest {
    private val modern = RulesEdition.Edition2024
    private val classic = RulesEdition.Edition2014

    private fun CharacterRules.spec(id: String): ChoiceSpec = choices.single { it.id.value == id }

    private fun CharacterRules.has(id: String) = choices.any { it.id.value == id }

    private fun ChoiceSpec.offers(id: String) = options.any { it.value == id }

    /** The spell levels offered, read from the fixture's index through pools of one level. */
    private suspend fun levelsOf(spec: ChoiceSpec): Set<Int> =
        (0..9).filter { level -> spec.options.any { it.value in spellsOfLevel(level) } }.toSet()

    private val spellLevels = mutableMapOf<Int, Set<String>>()

    private suspend fun spellsOfLevel(level: Int): Set<String> =
        spellLevels.getOrPut(level) {
            val filter =
                EntryFilter(values = mapOf("level" to setOf("$level"), "school" to schools))
            listOf(Edition.Modern, Edition.Classic)
                .flatMap {
                    source.members(Kind.Spell, filter, ContentVisibility(it))
                }.map { it.id.value }
                .toSet()
        }

    private val source = FixtureRulesSource()
    private val schools =
        setOf(
            "abjuration",
            "conjuration",
            "divination",
            "enchantment",
            "evocation",
            "illusion",
            "necromancy",
            "transmutation",
        )

    // 2024 Wizard

    private val wizard = "class:wizard|xphb"
    private val evoker = "subclass:evoker|wizard|xphb|xphb"

    @Test
    fun a2024WizardGrowsToLevelFive() =
        runTest {
            val player = CharacterPlayer(modern, mapOf(wizard to evoker)).gain(wizard, wizard).complete()
            val second = player.rules()
            assertEquals(2, second.spec("$wizard#spellbook:2").count)
            assertEquals(setOf(1), levelsOf(second.spec("$wizard#spellbook:2")))
            // Scholar: expertise in one of six skills.
            assertEquals(6, second.spec("classfeature:scholar|wizard|xphb|2|xphb#expertise").options.size)

            player.gain(wizard)
            assertTrue(player.evaluation().pending.contains(PendingDecision.Subclass(wizard)))
            player.complete()
            val third = player.rules()
            assertEquals(setOf(1, 2), levelsOf(third.spec("$wizard#spellbook:3")))
            // Evocation Savant: two evocation spells no higher than level 2, into the spellbook.
            val savant = third.choices.filter { it.sourceId.value == evoker }
            assertEquals(listOf(ChoiceTopic.Spellbook, ChoiceTopic.Spellbook), savant.map { it.topic })
            assertEquals(setOf(1, 2), levelsOf(savant.first()))
            assertTrue(savant.first().offers("spell:scorching ray|xphb"))
            assertFalse(savant.first().offers("spell:shield|xphb"))
            assertTrue(
                third.spec("$wizard#spells:3").offers(
                    player.log.picks
                        .getValue(savant.first().id)
                        .first(),
                ),
            )

            player.gain(wizard)
            val fourth = player.rules()
            assertEquals(1, fourth.spec("$wizard#cantrips:4").count)
            val improvement = fourth.improvements.single()
            assertEquals(ClassLevel(wizard, 4), improvement.slot)
            assertTrue(improvement.feats.any { it.value == "feat:war caster|xphb" })
            assertFalse(improvement.feats.any { it.value.startsWith("feat:ability score improvement") })
            assertFalse("needs level 19", improvement.feats.any { it.value == "feat:boon of fate|xphb" })
            assertFalse("needs a Fighting Style", improvement.feats.any { it.value == "feat:archery|xphb" })

            player.complete().gain(wizard).complete()
            val evaluation = player.evaluation()
            assertEquals(emptyList<Any>(), evaluation.problems)
            assertEquals(emptyList<Any>(), evaluation.pending)
            assertEquals(
                listOf(4, 3, 2),
                evaluation.sheet.spellSlots
                    .map { it.value }
                    .takeWhile { it > 0 },
            )
            val book = player.rules().knownSpells(player.log).filter { it.inSpellbook }
            // 6 + 4 × 2, and the savant's 2 + 1 at level 5.
            assertEquals(14 + 3, book.size)
            val prepared = player.rules().choices.filter { it.topic == ChoiceTopic.ClassSpells }
            assertEquals(9, prepared.sumOf { it.count })
            // Prepared anew at every long rest: even the first picks may now be 3rd-level spells.
            val fireball = book.map { it.id.value }.first { it in spellsOfLevel(3) }
            assertTrue(prepared.single { it.id.value == "$wizard#spells:1" }.offers(fireball))
        }

    @Test
    fun aFeatTakenAtLevelFourHasItsOwnChoices() =
        runTest {
            val player = CharacterPlayer(modern, mapOf(wizard to evoker)).gain(wizard, wizard, wizard, wizard)
            val slot = ClassLevel(wizard, 4)
            val feat = { choices: Map<ChoiceId, List<String>> ->
                Decision.ImproveAbilities(wizard, 4, Improvement.Feat(FeatureId("feat:resilient|xphb"), choices))
            }
            player.decide(feat(emptyMap()))

            val spec = player.rules().choices.single { it.improvement == slot }
            assertEquals("$wizard#feat:4:abilities:0:+1", spec.id.value)
            assertEquals(4, spec.level)
            assertTrue(player.evaluation().pending.contains(PendingDecision.Choice(spec.id, spec.topic.kind, 1)))

            player.decide(feat(mapOf(spec.id to listOf("con"))))
            val sheet = player.evaluation().sheet
            assertEquals(
                16,
                sheet.abilities
                    .getValue(Ability.Constitution)
                    .score.value,
            )
            assertEquals(ProficiencyLevel.Proficient, sheet.savingThrows.getValue(Ability.Constitution).proficiency)
        }

    // Multiclassing

    private val fighter = "class:fighter|xphb"

    @Test
    fun a2024FighterWizardCastsAsAThirdLevelWizard() =
        runTest {
            val player =
                CharacterPlayer(modern, mapOf(fighter to "subclass:champion|fighter|xphb|xphb", wizard to evoker))
                    .gain(fighter, fighter, fighter, fighter, fighter, wizard, wizard, wizard)
                    // Scholar needs one of its skills.
                    .choose("$fighter#proficiencies:skills:0", "history", "athletics")
                    .complete()
            val rules = player.rules()
            val evaluation = rules.evaluate(player.log)

            assertEquals(emptyList<Any>(), evaluation.problems)
            assertEquals(emptyList<Any>(), evaluation.pending)
            assertEquals(
                listOf(4, 2),
                evaluation.sheet.spellSlots
                    .map { it.value }
                    .takeWhile { it > 0 },
            )
            assertEquals(setOf(1, 2), levelsOf(rules.spec("$wizard#spellbook:3")))
            assertEquals("the first wizard level is the sixth", 6, rules.spec("$wizard#spellbook:1").level)
            assertFalse("no second starting equipment", rules.has("$wizard#equipment:0"))
            assertFalse("no second saving throws", rules.has("$wizard#proficiencies:skills:0"))
            assertEquals(
                setOf(Ability.Strength, Ability.Constitution),
                evaluation.sheet.savingThrows
                    .filterValues { it.proficiency == ProficiencyLevel.Proficient }
                    .keys,
            )
        }

    @Test
    fun multiclassSlotsDoNotUnlockHigherSpells() =
        runTest {
            // PHB: "If you are a ranger 4/wizard 3 …": slots up to 3rd level, wizard spells up to 2nd.
            val ranger = "class:ranger|phb"
            val wizard2014 = "class:wizard|phb"
            val player = CharacterPlayer(classic).gain(ranger, ranger, ranger, ranger)
            player.gain(wizard2014, wizard2014, wizard2014).complete()
            val rules = player.rules()

            assertEquals(
                listOf(4, 3, 2),
                rules
                    .evaluate(player.log)
                    .sheet.spellSlots
                    .map { it.value }
                    .takeWhile { it > 0 },
            )
            assertEquals(setOf(1, 2), levelsOf(rules.spec("$wizard2014#spellbook:3")))
            assertEquals(setOf(1), levelsOf(rules.spec("$ranger#spells:3")))
            assertEquals(3, rules.choices.filter { it.topic == ChoiceTopic.ClassSpells }.sumOf { it.count })
            // Those a level gives, without the ones copied into the book.
            val free = rules.choices.filter { it.topic == ChoiceTopic.Spellbook && !it.optional }
            assertEquals(10, free.sumOf { it.count })
        }

    @Test
    fun aPaladinSorcererWarlockKeepsPactSlotsApart() =
        runTest {
            val paladin = "class:paladin|xphb"
            val sorcerer = "class:sorcerer|xphb"
            val warlock = "class:warlock|xphb"
            val player =
                CharacterPlayer(modern)
                    .gain(paladin, paladin, sorcerer, sorcerer, sorcerer, warlock, warlock, warlock)
                    .complete()
            val sheet = player.evaluation().sheet

            // Paladin 2 counts as 1 (rounded up), sorcerer 3: a 4th-level caster, beside the warlock's slots.
            assertEquals(listOf(4, 3), sheet.spellSlots.map { it.value }.takeWhile { it > 0 })
            assertEquals(2, sheet.pactMagic?.slots?.value)
            assertEquals(2, sheet.pactMagic?.slotLevel)
            assertEquals(listOf(paladin, sorcerer, warlock), sheet.spellcasting.map { it.classId })
            val rules = player.rules()
            assertEquals(setOf(1, 2), levelsOf(rules.spec("$warlock#spells:3")))
            assertEquals(setOf(1), levelsOf(rules.spec("$paladin#spells:2")))
            assertTrue(
                "Divine Smite is always prepared",
                rules.grantedSpells.any {
                    it.spellId.value ==
                        "spell:divine smite|xphb"
                },
            )
        }

    @Test
    fun aClassTakenLaterGivesOnlyItsMulticlassProficiencies() =
        runTest {
            val rogue = "class:rogue|phb"
            val wizard2014 = "class:wizard|phb"
            val player = CharacterPlayer(classic).gain(wizard2014, rogue)
            val rules = player.rules()

            assertEquals(1, rules.spec("$rogue#multiclass:skills:0").count)
            val sheet = rules.evaluate(player.log).sheet
            assertEquals(setOf(ArmorTraining.Light), sheet.proficiencies.armor)
            assertTrue("item:thieves' tools|phb" in sheet.proficiencies.tools)
            assertEquals(ProficiencyLevel.None, sheet.savingThrows.getValue(Ability.Dexterity).proficiency)
        }

    @Test
    fun unmetMulticlassRequirementsAreExplained() =
        runTest {
            val player = CharacterPlayer(modern, scores = AbilityScores.of(8, 14, 10, 12, 10, 8)).gain(fighter)
            val rogue = "class:rogue|xphb"
            val paladin = "class:paladin|xphb"

            val next = player.nextClasses(listOf(fighter, wizard, rogue, paladin, "class:fighter|phb"))

            assertEquals(listOf(fighter, wizard, rogue, paladin), next.map { it.id.value })
            assertTrue("going on in the same class needs nothing", next[0].available)
            assertEquals(
                listOf(mapOf(Ability.Intelligence to 13)),
                next[1]
                    .unmet
                    .single()
                    .requirement.anyOf,
            )
            assertTrue(next[2].available)
            assertEquals("Paladin", next[3].unmet.single().className)
        }

    // Third casters

    @Test
    fun a2014EldritchKnightLearnsMostlyAbjurationAndEvocation() =
        runTest {
            val fighter2014 = "class:fighter|phb"
            val knight = "subclass:eldritch knight|fighter|phb|phb"
            val player =
                CharacterPlayer(
                    classic,
                    mapOf(fighter2014 to knight),
                ).gain(fighter2014, fighter2014, fighter2014)
            player.complete()
            val third = player.rules()
            assertEquals(2, third.spec("$knight#cantrips:3").count)
            assertEquals(2, third.spec("$knight#spells:3").count)
            assertFalse(third.spec("$knight#spells:3").offers("spell:sleep|phb"))
            assertEquals(1, third.spec("$knight#spells:3:any").count)
            assertTrue(third.spec("$knight#spells:3:any").offers("spell:sleep|phb"))
            assertEquals(
                listOf(2),
                player
                    .evaluation()
                    .sheet.spellSlots
                    .map { it.value }
                    .takeWhile { it > 0 },
            )

            repeat(5) { player.gain(fighter2014).complete() }
            val eighth = player.rules()
            assertEquals(setOf(1, 2), levelsOf(eighth.spec("$knight#spells:8:any")))
            // What replaces one of the two-school spells stays in those schools.
            val (limited, free) =
                listOf(
                    "$knight#spells:3",
                    "$knight#spells:3:any",
                ).map {
                    player.log.picks
                        .getValue(ChoiceId(it))
                        .first()
                }
            player.choose("$knight#swap:spells:8:out", limited)
            assertFalse(player.rules().spec("$knight#swap:spells:8:in").offers("spell:sleep|phb"))
            player.choose("$knight#swap:spells:8:out", free)
            assertTrue(player.rules().spec("$knight#swap:spells:8:in").offers("spell:invisibility|phb"))
        }

    // Replacing

    @Test
    fun a2014SorcererReplacesASpell() =
        runTest {
            val sorcerer = "class:sorcerer|phb"
            val draconic = "subclass:draconic|sorcerer|phb|phb"
            val player = CharacterPlayer(classic, mapOf(sorcerer to draconic)).gain(sorcerer)
            player.decide(Decision.ChooseSubclass(sorcerer, draconic))
            player
                .choose(
                    "$sorcerer#spells:1",
                    "spell:sleep|phb",
                    "spell:shield|phb",
                ).gain(sorcerer, sorcerer)
                .complete()
            assertFalse("only from the second level on", player.rules().has("$sorcerer#swap:spells:1:out"))
            assertFalse("2014 cantrips are final", player.rules().has("$sorcerer#swap:cantrips:3:out"))
            assertTrue(player.rules().spec("$sorcerer#swap:spells:3:out").optional)

            player.choose("$sorcerer#swap:spells:3:out", "spell:sleep|phb")
            val pending = player.evaluation().pending
            assertEquals(
                listOf(ChoiceId("$sorcerer#swap:spells:3:in")),
                pending.filterIsInstance<PendingDecision.Choice>().map { it.choiceId },
            )
            assertFalse(player.rules().spec("$sorcerer#swap:spells:3:in").offers("spell:sleep|phb"))
            player.choose("$sorcerer#swap:spells:3:in", "spell:web|phb")

            val rules = player.rules()
            val known = rules.knownSpells(player.log).map { it.id.value }
            assertTrue("spell:web|phb" in known)
            assertFalse("spell:sleep|phb" in known)
            assertEquals(setOf("spell:sleep|phb"), rules.spec("$sorcerer#spells:1").replaced)
            assertEquals(emptyList<Any>(), rules.evaluate(player.log).problems)
            // At the next level the new spell can be replaced, the old one is gone.
            player.gain(sorcerer)
            val next = player.rules().spec("$sorcerer#swap:spells:4:out")
            assertTrue(next.offers("spell:web|phb"))
            assertFalse(next.offers("spell:sleep|phb"))
        }

    @Test
    fun aReplacedInvocationIsGoneAndOneOthersNeedCannotBeReplaced() =
        runTest {
            val warlock = "class:warlock|xphb"
            val player = CharacterPlayer(modern).gain(warlock, warlock, warlock, warlock, warlock)
            player.choose("$warlock#slot:Eldritch Invocations:1", "optfeature:pact of the blade|xphb")
            player.choose(
                "$warlock#slot:Eldritch Invocations:2",
                "optfeature:devil's sight|xphb",
                "optfeature:eldritch mind|xphb",
            )
            val second = player.rules().spec("$warlock#slot:Eldritch Invocations:2")
            assertFalse("needs warlock level 5", second.offers("optfeature:thirsting blade|xphb"))
            val fifth = player.rules().spec("$warlock#slot:Eldritch Invocations:5")
            assertTrue("needs Pact of the Blade", fifth.offers("optfeature:thirsting blade|xphb"))
            assertFalse("needs Pact of the Tome", fifth.offers("optfeature:gift of the protectors|xphb"))

            player.choose("$warlock#slot:Eldritch Invocations:5", "optfeature:thirsting blade|xphb")
            player.gain(warlock)
            val out = player.rules().spec("$warlock#swap:Eldritch Invocations:6:out")
            assertFalse(out.offers("optfeature:pact of the blade|xphb"))
            assertTrue(out.offers("optfeature:eldritch mind|xphb"))

            player.choose(out.id.value, "optfeature:eldritch mind|xphb")
            player.choose("$warlock#swap:Eldritch Invocations:6:in", "optfeature:witch sight|xphb")
            val evaluation = player.evaluation()
            assertFalse(FeatureId("optfeature:eldritch mind|xphb") in evaluation.sheet.features)
            assertEquals(
                "needs warlock level 15",
                listOf(
                    RulesProblem.OptionNotAllowed(
                        ChoiceId("$warlock#swap:Eldritch Invocations:6:in"),
                        "optfeature:witch sight|xphb",
                    ),
                ),
                evaluation.problems,
            )
        }

    @Test
    fun a2014InvocationNeedsItsPactOrItsCantrip() =
        runTest {
            val warlock = "class:warlock|phb"
            val player = CharacterPlayer(classic).gain(warlock, warlock, warlock, warlock, warlock)
            val slot = "$warlock#slot:Eldritch Invocations:5"
            assertFalse(player.rules().spec(slot).offers("optfeature:agonizing blast|phb"))
            assertFalse(player.rules().spec(slot).offers("optfeature:thirsting blade|phb"))

            player.choose("$warlock#cantrips:1", "spell:eldritch blast|phb", "spell:mage hand|phb")
            player.choose("$warlock#slot:Pact Boon:3", "optfeature:pact of the blade|phb")

            assertTrue(player.rules().spec(slot).offers("optfeature:agonizing blast|phb"))
            assertTrue(player.rules().spec(slot).offers("optfeature:thirsting blade|phb"))
            assertFalse(player.rules().spec(slot).offers("optfeature:chains of carceri|phb"))
            val first = player.rules().spec("$warlock#slot:Eldritch Invocations:2")
            assertFalse("the pact comes at level 3", first.offers("optfeature:book of ancient secrets|phb"))
        }

    @Test
    fun anInvocationThatRepeatsAsksForAnotherCantripEachTime() =
        runTest {
            val warlock = "class:warlock|xphb"
            val blast = "optfeature:agonizing blast|xphb"
            val player = CharacterPlayer(modern).gain(warlock, warlock, warlock, warlock, warlock)
            player.choose("$warlock#cantrips:1", "spell:eldritch blast|xphb", "spell:poison spray|xphb")
            player.choose("$warlock#slot:Eldritch Invocations:2", blast, "optfeature:eldritch mind|xphb")
            player.choose("$warlock#slot:Eldritch Invocations:5", blast, "optfeature:ascendant step|xphb")

            val cantrip = player.rules().spec("$blast#cantrip")
            assertEquals(2, cantrip.count)
            assertEquals(
                setOf("spell:eldritch blast|xphb", "spell:poison spray|xphb"),
                cantrip.options.map { it.value }.toSet(),
            )
            assertEquals(emptyList<Any>(), player.evaluation().problems)
        }

    @Test
    fun aBattleMasterReplacesAManeuverOnlyWhenItLearnsNewOnes() =
        runTest {
            for (
            (edition, fighter, subclass) in
            listOf(
                Triple(modern, "class:fighter|xphb", "subclass:battle master|fighter|xphb|xphb"),
                Triple(classic, "class:fighter|phb", "subclass:battle master|fighter|phb|phb"),
            )
            ) {
                val player = CharacterPlayer(edition, mapOf(fighter to subclass))
                repeat(7) { player.gain(fighter).complete() }
                val rules = player.rules()

                assertEquals(3, rules.spec("$subclass#slot:Maneuvers:3").count)
                assertEquals(2, rules.spec("$subclass#slot:Maneuvers:7").count)
                assertEquals(
                    listOf(7),
                    rules.choices.filter { it.id.value.startsWith("$subclass#swap:") }.map { it.level },
                )
                assertEquals(
                    5,
                    rules.evaluate(player.log).sheet.features.count {
                        it.value.startsWith("optfeature:") &&
                            "archery" !in it.value
                    },
                )
                assertEquals(
                    ChoiceTopic.Tools,
                    rules.choices
                        .single {
                            it.id.value.endsWith("#tools") &&
                                "battle master" in it.id.value
                        }.topic,
                )
            }
        }

    @Test
    fun a2024BardPicksMagicalSecretsFromOtherLists() =
        runTest {
            val bard = "class:bard|xphb"
            val player = CharacterPlayer(modern)
            repeat(11) { player.gain(bard) }
            val rules = player.rules()

            assertFalse(rules.spec("$bard#spells:9").offers("spell:fireball|xphb"))
            assertTrue(rules.spec("$bard#spells:10").offers("spell:fireball|xphb"))
            assertEquals((1..6).toSet(), levelsOf(rules.spec("$bard#spells:11")))
        }

    // Feats and epic boons

    @Test
    fun level19GivesAnEpicBoonOrAnyOtherFeatIn2024() =
        runTest {
            val player = CharacterPlayer(modern, scores = AbilityScores.of(20, 14, 14, 10, 10, 10))
            repeat(19) { player.gain(fighter) }
            val boon = player.rules().spec("$fighter#slot:Epic Boon:19")
            assertTrue(boon.offers("feat:boon of combat prowess|xphb"))
            assertTrue(boon.offers("feat:ability score improvement|xphb"))
            assertTrue(boon.offers("feat:tough|xphb"))

            val before =
                player
                    .evaluation()
                    .sheet.abilities
                    .getValue(Ability.Strength)
                    .score.value
            player.choose(boon.id.value, "feat:boon of combat prowess|xphb")
            val increase = player.rules().choices.single { it.sourceId.value == "feat:boon of combat prowess|xphb" }
            assertEquals(30, increase.maximum)
            assertEquals(19, increase.level)
            player.choose(increase.id.value, "str")
            val after =
                player
                    .evaluation()
                    .sheet.abilities
                    .getValue(Ability.Strength)
                    .score.value
            assertEquals(20, before)
            assertEquals("above the usual 20", 21, after)
        }

    @Test
    fun a2014CharacterImprovesAtLevel19Too() =
        runTest {
            val fighter2014 = "class:fighter|phb"
            val player = CharacterPlayer(classic)
            repeat(20) { player.gain(fighter2014) }

            assertEquals(listOf(4, 6, 8, 12, 14, 16, 19), player.rules().improvements.map { it.slot.level })
            assertFalse(player.rules().has("$fighter2014#slot:Epic Boon:19"))
        }

    // 2014 Ranger

    @Test
    fun a2014RangerNamesItsEnemiesAndTerrains() =
        runTest {
            val ranger = "class:ranger|phb"
            val enemy = "classfeature:favored enemy|ranger|phb|1|phb"
            val terrain = "classfeature:natural explorer|ranger|phb|1|phb#terrain"
            val player = CharacterPlayer(classic).gain(ranger)
            val rules = player.rules()
            assertTrue(rules.spec("$enemy#enemy").offers("undead"))
            assertTrue(rules.spec("$enemy#languages").optional)
            assertEquals(FAVORED_TERRAINS, rules.spec(terrain).options.map { it.value })

            player.choose("$enemy#enemy", FAVORED_HUMANOIDS)
            assertEquals(2, player.rules().spec("$enemy#humanoids").count)

            player.gain(ranger, ranger, ranger, ranger, ranger)
            val improved = "classfeature:favored enemy and natural explorer improvements|ranger|phb|6|phb"
            assertEquals(6, player.rules().spec("$improved#enemy").level)
            assertEquals(6, player.rules().spec("$improved#terrain").level)
        }

    // Spells from several sources

    @Test
    fun theSameCantripFromTwoSourcesIsReported() =
        runTest {
            val initiate = "feat:magic initiate; wizard|xphb"
            val player = CharacterPlayer(modern).gain(wizard).decide(Decision.ChooseBackground("background:sage|xphb"))
            player.choose("$wizard#cantrips:1", "spell:light|xphb", "spell:fire bolt|xphb")
            player.choose("$initiate#spells:1", "spell:light|xphb", "spell:mage hand|xphb")
            player.choose("$wizard#spellbook:1", "spell:shield|xphb")
            player.choose("$wizard#spells:1", "spell:shield|xphb")

            val repeated = player.rules().repeatedSpells(player.log)

            assertEquals(setOf(EntryId("spell:light|xphb")), repeated.keys)
            assertEquals(setOf("Wizard", "Magic Initiate; Wizard"), repeated.values.single().toSet())
        }

    @Test
    fun anOathsSpellsAreAlwaysPreparedAndDoNotCount() =
        runTest {
            val paladin = "class:paladin|xphb"
            val oath = "subclass:devotion|paladin|xphb|xphb"
            val player =
                CharacterPlayer(
                    modern,
                    mapOf(paladin to oath),
                ).gain(paladin, paladin, paladin, paladin, paladin)
            player.complete()
            val rules = player.rules()

            val granted = rules.grantedSpells.filter { it.sourceId.value == oath }
            assertEquals(setOf("prepared"), granted.map { it.type }.toSet())
            assertEquals(setOf(3, 5), granted.map { it.level }.toSet())
            assertEquals(6, rules.choices.filter { it.topic == ChoiceTopic.ClassSpells }.sumOf { it.count })
        }

    @Test
    fun spellsOfTheSpeciesAndFeatsStayAtHigherLevels() =
        runTest {
            val elf = "race:elf|xphb"
            val initiate = "feat:magic initiate; wizard|xphb"
            val player =
                CharacterPlayer(modern, mapOf(wizard to evoker))
                    .decide(Decision.ChooseSpecies(elf, Size.Medium))
                    .decide(Decision.ChooseBackground("background:sage|xphb"))
                    .decide(
                        Decision.SetBackgroundAbilityIncreases(mapOf(Ability.Intelligence to 2, Ability.Wisdom to 1)),
                    ).gain(wizard)
                    .choose("$elf#spells:alt", "1")
                    .choose("$initiate#spells:1", "spell:light|xphb", "spell:mage hand|xphb")
            val lineage: suspend () -> List<Int> = {
                player
                    .rules()
                    .grantedSpells
                    .filter { it.sourceId.value == elf }
                    .map { it.level }
                    .sorted()
            }
            assertEquals(listOf(1), lineage())

            repeat(19) { player.gain(wizard) }

            assertEquals("a Drow's spells come at levels 1, 3 and 5", listOf(1, 3, 5), lineage())
            assertEquals(2, player.rules().spec("$initiate#spells:1").count)
            assertEquals(emptyList<Any>(), player.evaluation().problems)
        }

    // Characters and levels

    @Test
    fun takingALevelBackTakesBackWhatItBrought() =
        runTest {
            val player = CharacterPlayer(modern, mapOf(wizard to evoker))
            repeat(4) { player.gain(wizard).complete() }
            val before = player.rules()
            val earlier = CharacterPlayer(modern).also { it.log = player.log.upToLevel(3) }

            val after = earlier.rules()

            // Spells copied into the book are always added at the last level.
            val copied = ChoiceId("$wizard#spellbook:copied")
            assertEquals(4, before.choices.single { it.id == copied }.level)
            assertEquals(
                before.choices.filter { it.level <= 3 }.map { it.id },
                after.choices.map { it.id } - copied,
            )
            assertEquals(emptyList<Any>(), after.improvements)
        }

    @Test
    fun aLevelOneCharacterOfTheFirstBuilderStillLoads() =
        runTest {
            // As stored by version 1 of the builder, before level-up existed.
            val stored =
                """{"edition":"2014","decisions":[
                {"type":"species","id":"race:human|xphb","size":"medium"},
                {"type":"background","id":"background:criminal|phb"},
                {"type":"abilityScores","method":"standardArray","scores":[8,13,14,10,15,12]},
                {"type":"classLevel","classId":"class:cleric|phb"},
                {"type":"subclass","classId":"class:cleric|phb","subclassId":"subclass:life|cleric|phb|phb"},
                {"type":"choice","id":"class:cleric|phb#proficiencies:skills:0","options":["insight","medicine"]},
                {"type":"choice","id":"class:cleric|phb#cantrips:1","options":["spell:light|phb","spell:guidance|phb"]},
                {"type":"choice","id":"class:cleric|phb#equipment","options":["items"]},
                {"type":"choice","id":"class:cleric|phb#equipment:0","options":["a"]},
                {"type":"equip","weapons":["item:mace|phb"]}],
                "names":{"class:cleric|phb":"Cleric"}}"""
            val log = checkNotNull(CharacterDocument.decode(stored)).toLog()
            val rules = CharacterRulesLoader(FixtureRulesSource()).load(log, ContentVisibility(Edition.Classic))
            val problems = rules.evaluate(log).problems

            assertEquals(emptyList<RulesProblem>(), problems.filterIsInstance<RulesProblem.ChoiceNotAvailable>())
            assertEquals(emptyList<RulesProblem>(), problems.filterIsInstance<RulesProblem.OptionNotAllowed>())
            val next = log + Decision.GainClassLevel("class:cleric|phb", HitPointGain.Rolled(5))
            assertEquals(
                // d8 + 2, then 5 + 2.
                17,
                rules
                    .evaluate(next)
                    .sheet.maxHitPoints.value,
            )
        }

    @Test
    fun savingThrowsAndExpertiseOfLaterFeaturesCount() =
        runTest {
            val monk = "class:monk|phb"
            val player = CharacterPlayer(classic)
            repeat(14) { player.gain(monk) }
            assertTrue(
                player
                    .evaluation()
                    .sheet.savingThrows.values
                    .all { it.proficiency == ProficiencyLevel.Proficient },
            )

            val rogue = "class:rogue|phb"
            val scout =
                CharacterPlayer(
                    classic,
                    mapOf(rogue to "subclass:scout|rogue|phb|xge"),
                ).gain(rogue, rogue, rogue)
            scout.decide(Decision.ChooseSubclass(rogue, "subclass:scout|rogue|phb|xge"))
            assertEquals(
                ProficiencyLevel.Expertise,
                scout
                    .evaluation()
                    .sheet.skills
                    .getValue(Skill.Survival)
                    .proficiency,
            )
        }
}
