package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.rules.PendingDecision
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Every class played from 1 to 20 in its edition, a level at a time, with the first options of every
 * choice: at each level everything can be decided and nothing breaks a rule.
 */
@RunWith(Parameterized::class)
class LevelTwentyTest(
    private val classId: String,
    private val subclassId: String?,
    /** Cantrips and spells of the class at level 20, without those given. */
    private val cantrips: Int,
    private val spells: Int,
) {
    @Test
    fun everyLevelCanBeCompletedWithoutBreakingARule() =
        runTest {
            val edition = if (classId.endsWith("|xphb")) RulesEdition.Edition2024 else RulesEdition.Edition2014
            val player = CharacterPlayer(edition, listOfNotNull(subclassId?.let { classId to it }).toMap())

            repeat(20) { level ->
                player.gain(classId).complete()
                val evaluation = player.evaluation()
                assertEquals("problems at level ${level + 1}", emptyList<Any>(), evaluation.problems)
                val open = evaluation.pending.filter { it !is PendingDecision.Subclass || subclassId != null }
                assertEquals("pending at level ${level + 1}", emptyList<Any>(), open)
            }

            val rules = player.rules()
            val own = rules.choices.filter { it.id.value.startsWith("$classId#") || it.sourceId.value == subclassId }
            val held = { topic: ChoiceTopic ->
                own.filter { it.topic == topic }.flatMap { rules.heldPicks(it, player.log) }
            }
            assertEquals(cantrips, held(ChoiceTopic.Cantrips).distinct().size)
            assertEquals(spells, (held(ChoiceTopic.ClassSpells) + held(ChoiceTopic.Spells)).distinct().size)
        }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun classes(): List<Array<Any?>> =
            listOf(
                arrayOf("class:barbarian|xphb", null, 0, 0),
                arrayOf("class:barbarian|phb", "subclass:totem warrior|barbarian|phb|phb", 0, 0),
                arrayOf("class:bard|xphb", "subclass:lore|bard|xphb|xphb", 4, 22 + 2),
                arrayOf("class:bard|phb", "subclass:lore|bard|phb|phb", 4, 22 + 2),
                arrayOf("class:cleric|xphb", "subclass:life|cleric|xphb|phb", 5, 22),
                arrayOf("class:cleric|phb", "subclass:life|cleric|phb|phb", 5, 0),
                // The Circle of the Land adds a cantrip.
                arrayOf("class:druid|phb", "subclass:land|druid|phb|phb", 4 + 1, 0),
                // Its Primal Order, Magician, adds a cantrip.
                arrayOf("class:druid|xphb", "subclass:land|druid|xphb|xphb", 4 + 1, 22),
                arrayOf("class:fighter|xphb", "subclass:eldritch knight|fighter|xphb|xphb", 3, 13),
                arrayOf("class:fighter|phb", "subclass:eldritch knight|fighter|phb|phb", 3, 13),
                arrayOf("class:monk|xphb", null, 0, 0),
                arrayOf("class:monk|phb", "subclass:four elements|monk|phb|phb", 0, 0),
                arrayOf("class:paladin|xphb", "subclass:devotion|paladin|xphb|xphb", 0, 15),
                arrayOf("class:paladin|phb", null, 0, 0),
                arrayOf("class:ranger|xphb", null, 0, 15),
                arrayOf("class:ranger|phb", "subclass:hunter|ranger|phb|phb", 0, 11),
                arrayOf("class:rogue|xphb", "subclass:arcane trickster|rogue|xphb|xphb", 3, 13),
                arrayOf("class:rogue|phb", "subclass:scout|rogue|phb|xge", 0, 0),
                arrayOf("class:sorcerer|xphb", "subclass:draconic|sorcerer|xphb|xphb", 6, 22),
                arrayOf("class:sorcerer|phb", "subclass:draconic|sorcerer|phb|phb", 6, 15),
                // 15 known or prepared and the four spells of Mystic Arcanum.
                arrayOf("class:warlock|xphb", "subclass:fiend|warlock|xphb|xphb", 4, 15 + 4),
                arrayOf("class:warlock|phb", "subclass:fiend|warlock|phb|phb", 4, 15 + 4),
                arrayOf("class:wizard|xphb", "subclass:evoker|wizard|xphb|xphb", 5, 25),
                arrayOf("class:wizard|phb", null, 5, 0),
            )
    }
}
