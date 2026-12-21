package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The magic item plans of the 2024 artificer and the known forms of the 2024 druid, picked and replaced. */
class PlansAndFormsTest {
    private val artificer = "class:artificer|efa"
    private val plans = "classfeature:replicate magic item|artificer|efa|2|efa"
    private val improvedArmorer = "subclassfeature:improved armorer|artificer|efa|armorer|efa|9|efa"
    private val druid = "class:druid|xphb"
    private val wildShape = "classfeature:wild shape|druid|xphb|2|xphb"
    private val modern = RulesEdition.Edition2024

    private suspend fun CharacterPlayer.spec(id: String): ChoiceSpec = rules().choices.single { it.id.value == id }

    private fun ChoiceSpec.offers(id: String) = options.any { it.value == id }

    private suspend fun CharacterPlayer.held(topic: ChoiceTopic): List<String> {
        val rules = rules()
        return rules.choices.filter { it.topic == topic }.flatMap { rules.heldPicks(it, log) }
    }

    @Test
    fun anArtificerFromTwoToFourteenLearnsAndReplacesPlans() =
        runTest {
            val subclass = "subclass:alchemist|artificer|efa|efa"
            val player = CharacterPlayer(modern, mapOf(artificer to subclass)).gain(artificer).complete()
            assertFalse(player.rules().choices.any { it.topic == ChoiceTopic.Plans })

            player.gain(artificer)
            val first = player.spec("$plans#plans:2")
            assertEquals(4, first.count)
            assertTrue(first.offers("item:bag of holding|xdmg"))
            // "Common magic item that isn't a Potion, a Scroll, or cursed".
            assertTrue(first.offers("item:clockwork amulet|xdmg"))
            assertFalse(first.offers("item:potion of climbing|xdmg"))
            assertFalse(first.offers("item:+1 armor|xdmg"))
            player.complete()

            for (level in 3..14) {
                player.gain(artificer).complete()
                val old = player.held(ChoiceTopic.Plans).first()
                val path = "$plans#swap:plans:$level"
                assertTrue(player.spec("$path:out").offers(old))
                player.choose("$path:out", old)
                val into = player.spec("$path:in")
                assertFalse("not the same plan again", into.offers(old))
                val opens = { from: Int, id: String -> assertEquals(id, level >= from && id != old, into.offers(id)) }
                opens(6, "item:+1 armor|xdmg")
                opens(10, "item:elven chain|xdmg")
                opens(14, "item:flame tongue|xdmg")
                player.complete()
                assertFalse(old in player.held(ChoiceTopic.Plans))
                assertEquals(emptyList<Any>(), player.evaluation().problems)
                assertEquals(emptyList<Any>(), player.evaluation().pending)
            }

            val held = player.held(ChoiceTopic.Plans)
            assertEquals("Plans Known of the table", 7, held.size)
            assertEquals(held.size, held.toSet().size)
        }

    @Test
    fun theArmorersExtraPlanIsAnArmorAndSoIsWhatReplacesIt() =
        runTest {
            val player = CharacterPlayer(modern, mapOf(artificer to "subclass:armorer|artificer|efa|efa"))
            repeat(9) { player.gain(artificer) }
            player.complete()
            val extra = player.spec("$improvedArmorer#plan")
            assertEquals(1, extra.count)
            assertTrue(extra.offers("item:+1 shield|xdmg") && extra.offers("item:+1 armor|xdmg"))
            assertFalse(extra.offers("item:bag of holding|xdmg"))
            player.choose("$improvedArmorer#plan", "item:repulsion shield|efa").gain(artificer)

            player.choose("$plans#swap:plans:10:out", "item:repulsion shield|efa")

            val into = player.spec("$plans#swap:plans:10:in")
            assertTrue(into.offers("item:armor of resistance|xdmg"))
            assertFalse(into.offers("item:bag of holding|xdmg"))
        }

    @Test
    fun aDruidsFormsFollowTheBeastShapesTable() =
        runTest {
            val player = CharacterPlayer(modern, mapOf(druid to "subclass:land|druid|xphb|xphb")).gain(druid).complete()
            assertFalse(player.rules().choices.any { it.topic == ChoiceTopic.KnownForms })
            player.gain(druid)

            val first = player.spec("$wildShape#forms:2")
            assertEquals(4, first.count)
            assertTrue(first.offers("monster:wolf|xmm") && first.offers("monster:rat|xmm"))
            assertFalse("Challenge Rating 1", first.offers("monster:brown bear|xmm"))
            assertFalse("it flies", first.offers("monster:owl|xmm"))
            player.choose(
                first.id.value,
                "monster:rat|xmm",
                "monster:wolf|xmm",
                "monster:cat|xmm",
                "monster:spider|xmm",
            )

            player.gain(druid)
            player.choose("$wildShape#swap:forms:3:out", "monster:cat|xmm")
            player.choose("$wildShape#swap:forms:3:in", "monster:riding horse|xmm")
            assertEquals(
                listOf("monster:rat|xmm", "monster:wolf|xmm", "monster:spider|xmm", "monster:riding horse|xmm"),
                player.held(ChoiceTopic.KnownForms),
            )
            assertEquals(
                emptyList<Any>(),
                player.evaluation().problems.filterIsInstance<RulesProblem.OptionNotAllowed>(),
            )

            repeat(5) { player.gain(druid) }
            assertEquals(2, player.spec("$wildShape#forms:8").count)
            // A long rest changes any of them, whatever level it was learned at.
            val early = player.spec("$wildShape#forms:2")
            assertTrue(early.offers("monster:brown bear|xmm") && early.offers("monster:owl|xmm"))
            assertFalse(early.offers("monster:swarm of bats|xmm"))
        }

    @Test
    fun aMoonDruidTurnsIntoStrongerBeasts() =
        runTest {
            val moon = "subclass:moon|druid|xphb|xphb"
            val player = CharacterPlayer(modern, mapOf(druid to moon))
            repeat(2) { player.gain(druid) }
            assertFalse(player.spec("$wildShape#forms:2").offers("monster:brown bear|xmm"))
            player.gain(druid).complete()
            assertTrue("a third of level 3", player.spec("$wildShape#forms:2").offers("monster:brown bear|xmm"))
            assertFalse(player.spec("$wildShape#forms:2").offers("monster:polar bear|xmm"))
            repeat(3) { player.gain(druid) }
            assertTrue(player.spec("$wildShape#forms:2").offers("monster:polar bear|xmm"))
            assertFalse("still no Fly Speed", player.spec("$wildShape#forms:2").offers("monster:owl|xmm"))
        }
}
