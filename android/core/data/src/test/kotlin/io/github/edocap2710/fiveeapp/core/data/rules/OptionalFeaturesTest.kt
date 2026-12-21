package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tasha's optional class features: opt-in, in place of a standard one when their text says so. */
class OptionalFeaturesTest {
    private val ranger = "class:ranger|phb"
    private val favoredFoe = "classfeature:favored foe|ranger|phb|1|tce"
    private val deftExplorer = "classfeature:deft explorer|ranger|phb|1|tce"
    private val bothImprovements = "classfeature:favored enemy and natural explorer improvements|ranger|phb|6|phb"
    private val classic = RulesEdition.Edition2014

    private suspend fun CharacterPlayer.levels(
        classId: String,
        count: Int,
    ) = apply { repeat(count) { gain(classId).complete() } }

    private suspend fun CharacterPlayer.features(): List<String> =
        evaluation().sheet.features.map { it.value.substringAfter(':').substringBefore('|') }

    private fun CharacterRules.ids() = choices.map { it.id.value }

    @Test
    fun aRangerWhoIgnoresThemIsTheStandardOne() =
        runTest {
            val player = CharacterPlayer(classic, mapOf(ranger to "subclass:hunter|ranger|phb|phb")).levels(ranger, 14)
            val evaluation = player.evaluation()

            assertEquals(emptyList<Any>(), evaluation.pending)
            assertEquals(emptyList<Any>(), evaluation.problems)
            val features = player.features()
            assertTrue(features.containsAll(listOf("favored enemy", "natural explorer", "primeval awareness")))
            val optional = player.rules().choices.filter { it.topic == ChoiceTopic.OptionalClassFeatures }
            assertEquals(listOf(1, 2, 3, 4, 10), optional.map { it.level })
            assertTrue(optional.all { it.optional })
            assertFalse(
                optional.flatMap { it.options }.any {
                    it.value.substringAfter(':').substringBefore('|') in
                        features
                },
            )
        }

    @Test
    fun aFeatureThatReplacesAnotherTakesItsPlaceAndItsImprovements() =
        runTest {
            val player = CharacterPlayer(classic, mapOf(ranger to "subclass:hunter|ranger|phb|phb"))
            player.gain(ranger).choose("$ranger#optional:1", favoredFoe, deftExplorer)
            player.choose("$ranger#optional:3", "classfeature:primal awareness|ranger|phb|3|tce")
            player.choose("$ranger#optional:10", "classfeature:nature's veil|ranger|phb|10|tce")
            player.levels(ranger, 1)
            repeat(16) { player.gain(ranger).complete() }

            assertEquals(emptyList<Any>(), player.evaluation().pending)
            assertEquals(emptyList<Any>(), player.evaluation().problems)
            val features = player.features()
            assertTrue(
                features.containsAll(
                    listOf("favored foe", "deft explorer", "deft explorer improvement", "nature's veil"),
                ),
            )
            val gone = setOf("favored enemy", "natural explorer", "primeval awareness", "hide in plain sight")
            assertEquals(emptyList<String>(), features.filter { it in gone || "improvements" in it })
            assertFalse("favored enemy improvement" in features)
            assertFalse(player.rules().ids().any { it.endsWith("#terrain") || it.endsWith("#enemy") })
            // Roving: 5 feet more than the 25 of a dwarf.
            assertEquals(
                30,
                player
                    .evaluation()
                    .sheet.speed.value,
            )
            // Canny: expertise and two languages; Primal Awareness: a spell at levels 3, 5, 9, 13 and 17.
            assertEquals(
                2,
                player
                    .rules()
                    .choices
                    .single { it.id.value == "$deftExplorer#languages" }
                    .count,
            )
            val spells = player.rules().grantedSpells
            assertEquals(listOf(3, 5, 9, 13, 17), spells.map { it.level })
            assertEquals("spell:speak with animals|phb", spells.first().spellId.value)
        }

    @Test
    fun onlyTheReplacedPartOfASharedImprovementGoes() =
        runTest {
            val player = CharacterPlayer(classic).gain(ranger).choose("$ranger#optional:1", favoredFoe)
            repeat(5) { player.gain(ranger) }

            val rules = player.rules()

            assertTrue("$bothImprovements#terrain" in rules.ids())
            assertFalse("$bothImprovements#enemy" in rules.ids())
            assertFalse("$bothImprovements#languages" in rules.ids())
            val label =
                rules.featureLabels.entries
                    .single { it.key.value == bothImprovements }
                    .value
            assertEquals("Natural Explorer improvement", label.name)
        }

    @Test
    fun oneCanBeTurnedOffAgain() =
        runTest {
            val player = CharacterPlayer(classic).gain(ranger).complete()
            val before = player.features()
            player.choose("$ranger#optional:1", favoredFoe)
            assertFalse("favored enemy" in player.features())
            player.choose("$ranger#optional:1")
            assertEquals(before, player.features())
        }

    @Test
    fun eachSaysWhatItReplaces() =
        runTest {
            val player = CharacterPlayer(classic, mapOf(CLERIC to LIFE)).levels(CLERIC, 8)
            val rules = player.rules()
            val options = { id: String -> rules.choices.single { it.id.value == id }.options }

            val strikes = options("$LIFE#optional:8").single()
            assertEquals("Blessed Strikes" to "Divine Strike", strikes.name to strikes.replaces)
            assertNull(options("$CLERIC#optional:2").single().replaces)

            player.choose("$LIFE#optional:8", strikes.value)
            assertTrue("blessed strikes" in player.features())
            assertFalse("divine strike" in player.features())
        }

    @Test
    fun aDisabledBookOffersNoneButKeepsTheOnesTaken() =
        runTest {
            val loader = CharacterRulesLoader(FixtureRulesSource())
            val without = ContentVisibility(Edition.Classic, disabledSources = setOf("TCE"))
            val player = CharacterPlayer(classic).gain(ranger)
            assertFalse(loader.load(player.log, without).ids().any { "#optional:" in it })

            player.choose("$ranger#optional:1", favoredFoe)
            val options =
                loader
                    .load(player.log, without)
                    .choices
                    .single { it.id.value == "$ranger#optional:1" }
                    .options
            assertEquals(listOf(favoredFoe), options.map { it.value })
        }

    // What a versatility feature lets an Ability Score Improvement level change

    @Test
    fun martialVersatilityReplacesOneFightingStyle() =
        runTest {
            val player = CharacterPlayer(classic).gain(FIGHTER).complete()
            val style = "$FIGHTER#slot:Fighting Style:1"
            repeat(3) { player.gain(FIGHTER).complete() }
            assertFalse("$FIGHTER#swap:Fighting Style:4:out" in player.rules().ids())

            player.choose("$FIGHTER#optional:4", "classfeature:martial versatility|fighter|phb|4|tce")
            val old =
                player.log.picks.entries
                    .single { it.key.value == style }
                    .value
                    .single()
            player.choose("$FIGHTER#swap:Fighting Style:4:out", old).choose(
                "$FIGHTER#swap:Fighting Style:4:in",
                "optfeature:dueling|phb",
            )

            assertEquals(emptyList<Any>(), player.evaluation().problems)
            val features =
                player
                    .evaluation()
                    .sheet.features
                    .map { it.value }
            assertTrue("optfeature:dueling|phb" in features)
            assertFalse(old in features)
        }

    @Test
    fun aVersatilityChangesOneThingAtATime() =
        runTest {
            val player = CharacterPlayer(classic).levels(BARD, 4)
            player.choose("$BARD#optional:4", "classfeature:bardic versatility|bard|phb|4|tce")

            suspend fun offered() = player.rules().ids().filter { it.endsWith(":4:out") && ":spells:" !in it }
            assertEquals(setOf("$BARD#swap:expertise:4:out", "$BARD#swap:cantrips:4:out"), offered().toSet())

            val expert =
                player
                    .rules()
                    .choices
                    .single { it.id.value == "$BARD#swap:expertise:4:out" }
                    .options
                    .first()
                    .value
            player.choose("$BARD#swap:expertise:4:out", expert)
            assertEquals(listOf("$BARD#swap:expertise:4:out"), offered())
            val into = player.rules().choices.single { it.id.value == "$BARD#swap:expertise:4:in" }
            assertTrue(into.anyOption)
        }

    @Test
    fun anotherPactBoonShowsTheInvocationsItBreaks() =
        runTest {
            val player = CharacterPlayer(classic)
            repeat(3) { player.gain(WARLOCK) }
            player
                .choose("$WARLOCK#slot:Pact Boon:3", "optfeature:pact of the tome|phb")
                .choose("$WARLOCK#slot:Eldritch Invocations:2", "optfeature:armor of shadows|phb")
            repeat(2) { player.gain(WARLOCK) }
            player
                .choose("$WARLOCK#slot:Eldritch Invocations:5", "optfeature:book of ancient secrets|phb")
                .choose("$WARLOCK#optional:4", "classfeature:eldritch versatility|warlock|phb|4|tce")
            repeat(3) { player.gain(WARLOCK) }
            assertFalse(
                player
                    .evaluation()
                    .problems
                    .toString()
                    .contains("ancient secrets"),
            )

            player
                .choose("$WARLOCK#swap:Pact Boon:8:out", "optfeature:pact of the tome|phb")
                .choose("$WARLOCK#swap:Pact Boon:8:in", "optfeature:pact of the blade|phb")
            assertTrue(
                player
                    .evaluation()
                    .problems
                    .toString()
                    .contains("ancient secrets"),
            )
            assertTrue(
                "optfeature:pact of the blade|phb" in
                    player
                        .evaluation()
                        .sheet.features
                        .map { it.value },
            )
        }

    @Test
    fun tashasBarbarianLearnsASkillAgainAtTenth() =
        runTest {
            val knowledge = "classfeature:primal knowledge|barbarian|phb|3|tce"
            val player = CharacterPlayer(classic)
            repeat(10) { player.gain(BARBARIAN) }
            player.choose("$BARBARIAN#optional:3", knowledge)

            val skills = player.rules().choices.filter { it.id.value.startsWith("$knowledge#") }

            assertEquals(
                listOf("skills" to 3, "skills:10" to 10),
                skills.map {
                    it.id.value.substringAfter('#') to
                        it.level
                },
            )
        }

    private companion object {
        const val BARBARIAN = "class:barbarian|phb"
        const val CLERIC = "class:cleric|phb"
        const val LIFE = "subclass:life|cleric|phb|phb"
        const val FIGHTER = "class:fighter|phb"
        const val BARD = "class:bard|phb"
        const val WARLOCK = "class:warlock|phb"
    }
}
