package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.rules.AbilityScores
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.FeatureId
import io.github.edocap2710.fiveeapp.core.rules.Improvement
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.WeaponProficiency
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Weapons that features and feats ask for, and the damage type of Elemental Adept. */
class FeatureWeaponsTest {
    private val classic = RulesEdition.Edition2014
    private val modern = RulesEdition.Edition2024
    private val monk = "class:monk|phb"
    private val kensei = "subclass:kensei|monk|phb|xge"
    private val feature = "subclassfeature:way of the kensei|monk|phb|kensei|xge|3|xge"
    private val agile = AbilityScores.of(10, 18, 10, 10, 10, 10)

    private suspend fun CharacterPlayer.spec(id: String): ChoiceSpec = rules().choices.single { it.id.value == id }

    private fun ChoiceSpec.offers(id: String) = options.any { it.value == id }

    private suspend fun CharacterPlayer.attack(weapon: String) =
        evaluation().sheet.weaponAttacks.single { it.weaponId == weapon }

    @Test
    fun aKenseiTrainsWithAMeleeAndARangedWeaponThenThreeMore() =
        runTest {
            val player = CharacterPlayer(classic, mapOf(monk to kensei), agile)
            repeat(3) { player.gain(monk) }
            player.decide(Decision.ChooseSubclass(monk, kensei))
            val melee = player.spec("$feature#melee")
            val ranged = player.spec("$feature#ranged")

            assertTrue(melee.offers("item:longsword|phb") && melee.offers("item:handaxe|phb"))
            assertFalse("heavy", melee.offers("item:greatsword|phb"))
            assertFalse("special", melee.offers("item:lance|phb"))
            assertFalse("ranged", melee.offers("item:shortbow|phb"))
            assertTrue("the longbow is fine though heavy", ranged.offers("item:longbow|phb"))
            assertFalse(ranged.offers("item:heavy crossbow|phb") || ranged.offers("item:net|phb"))

            player.decide(Decision.Equip(weaponIds = listOf("item:longsword|phb")))
            assertEquals("Strength, no proficiency", 0, player.attack("item:longsword|phb").attackBonus)
            player.choose(melee.id.value, "item:longsword|phb").choose(ranged.id.value, "item:longbow|phb")
            // Proficient, and a monk weapon: Dexterity.
            assertEquals(6, player.attack("item:longsword|phb").attackBonus)

            repeat(14) { player.gain(monk) }
            val more =
                player
                    .rules()
                    .choices
                    .filter { it.topic == ChoiceTopic.FeatureWeapons }
                    .map { it.level }
            assertEquals(listOf(3, 3, 6, 11, 17), more)
        }

    @Test
    fun aDedicatedWeaponIsOneTheMonkIsProficientWith() =
        runTest {
            val dedicated = "classfeature:dedicated weapon|monk|phb|2|tce"
            val player = CharacterPlayer(classic, scores = agile)
            repeat(2) { player.gain(monk) }
            player.choose("$monk#optional:2", dedicated)

            val spec = player.spec("$dedicated#weapon")

            assertTrue("changes at every rest", spec.optional)
            assertTrue(spec.offers("item:shortbow|phb") && spec.offers("item:shortsword|phb"))
            assertFalse("a hill dwarf knows it, but not every martial weapon", spec.offers("item:longsword|phb"))
            assertTrue(spec.offers("item:warhammer|phb"))
            player.choose(spec.id.value, "item:warhammer|phb")
            player.decide(Decision.Equip(weaponIds = listOf("item:warhammer|phb")))
            assertEquals(6, player.attack("item:warhammer|phb").attackBonus)
        }

    @Test
    fun bothBladesingers() =
        runTest {
            val old = "subclass:bladesinging|wizard|phb|tce"
            val dance = "subclassfeature:bladesinging|wizard|phb|bladesinging|tce|2|tce"
            val player = CharacterPlayer(classic, mapOf("class:wizard|phb" to old))
            repeat(2) { player.gain("class:wizard|phb") }
            player.decide(Decision.ChooseSubclass("class:wizard|phb", old))
            val spec = player.spec("$dance#weapon")
            assertTrue(spec.offers("item:rapier|phb") && spec.offers("item:longsword|phb"))
            assertFalse(spec.offers("item:greatsword|phb") || spec.offers("item:shortbow|phb"))
            player.choose(spec.id.value, "item:rapier|phb")
            val weapons =
                player
                    .evaluation()
                    .sheet.proficiencies.weapons
            assertTrue(WeaponProficiency.Specific("item:rapier|phb") in weapons)

            val new = "subclass:bladesinger|wizard|xphb|frhof"
            val modernOne = CharacterPlayer(modern, mapOf("class:wizard|xphb" to new))
            repeat(3) { modernOne.gain("class:wizard|xphb") }
            modernOne.decide(Decision.ChooseSubclass("class:wizard|xphb", new))
            assertFalse(modernOne.rules().choices.any { it.topic == ChoiceTopic.FeatureWeapons })
            val training =
                modernOne
                    .evaluation()
                    .sheet.proficiencies.weapons
                    .filterIsInstance<WeaponProficiency.MeleeWithout>()
            assertEquals(1, training.size)
        }

    private fun feat(
        id: String,
        vararg picks: Pair<String, List<String>>,
    ) = Improvement.Feat(FeatureId(id), picks.associate { (path, options) -> ChoiceId(path) to options })

    @Test
    fun weaponMasterOfBothEditions() =
        runTest {
            val wizard = "class:wizard|phb"
            val player = CharacterPlayer(classic)
            repeat(4) { player.gain(wizard) }
            val four = listOf("item:longsword|phb", "item:longbow|phb", "item:whip|phb", "item:rapier|phb")
            val picks = "$wizard#feat:4:weapons" to four
            player.decide(Decision.ImproveAbilities(wizard, 4, feat("feat:weapon master|phb", picks)))
            assertEquals(4, player.spec("$wizard#feat:4:weapons").count)
            val trained =
                player
                    .evaluation()
                    .sheet.proficiencies.weapons
            assertTrue(four.all { WeaponProficiency.Specific(it) in trained })

            val rogue = "class:rogue|xphb"
            val other = CharacterPlayer(modern)
            repeat(4) { other.gain(rogue) }
            other.decide(Decision.ImproveAbilities(rogue, 4, feat("feat:weapon master|xphb")))
            val mastery = other.spec("$rogue#feat:4:mastery")
            assertEquals(ChoiceTopic.WeaponMastery, mastery.topic)
            assertTrue(mastery.offers("item:rapier|xphb"))
            assertFalse("no proficiency", mastery.offers("item:longsword|xphb"))
        }

    @Test
    fun elementalAdeptPicksADamageTypeEachTime() =
        runTest {
            val wizard = "class:wizard|phb"
            val player = CharacterPlayer(classic)
            repeat(8) { player.gain(wizard) }
            val adept = "feat:elemental adept|phb"
            player.decide(Decision.ImproveAbilities(wizard, 4, feat(adept, "$wizard#feat:4:damage" to listOf("fire"))))
            player.decide(Decision.ImproveAbilities(wizard, 8, feat(adept, "$wizard#feat:8:damage" to listOf("cold"))))

            assertEquals(DAMAGE_TYPES, player.spec("$wizard#feat:4:damage").options.map { it.value })
            assertEquals("it can be taken again", emptyList<Any>(), player.evaluation().problems)
        }
}
