package io.github.edocap2710.fiveeapp.core.rules

import io.github.edocap2710.fiveeapp.core.rules.Ability.Charisma
import io.github.edocap2710.fiveeapp.core.rules.Ability.Dexterity
import io.github.edocap2710.fiveeapp.core.rules.Ability.Intelligence
import io.github.edocap2710.fiveeapp.core.rules.Ability.Strength
import io.github.edocap2710.fiveeapp.core.rules.FeatureIds.ARTIFICER_BATTLE_READY
import io.github.edocap2710.fiveeapp.core.rules.FeatureIds.WARLOCK_HEX_WARRIOR
import io.github.edocap2710.fiveeapp.core.rules.FeatureIds.WARLOCK_IMPROVED_PACT_WEAPON
import io.github.edocap2710.fiveeapp.core.rules.FeatureIds.WARLOCK_PACT_OF_THE_BLADE
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition.Edition2014
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition.Edition2024
import io.github.edocap2710.fiveeapp.core.rules.WeaponProperty.Finesse
import io.github.edocap2710.fiveeapp.core.rules.WeaponProperty.TwoHanded
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Attacks that use Charisma or Intelligence: Hex Warrior, Pact of the Blade, Battle Ready. */
class WeaponAbilityTest {
    private val longsword = Weapon("longsword", WeaponCategory.Martial, ranged = false, damage = "1d8")
    private val rapier =
        Weapon("rapier", WeaponCategory.Martial, ranged = false, damage = "1d8", properties = setOf(Finesse))
    private val dagger =
        Weapon("dagger", WeaponCategory.Simple, ranged = false, damage = "1d4", properties = setOf(Finesse))
    private val greatsword =
        Weapon("greatsword", WeaponCategory.Martial, ranged = false, damage = "2d6", properties = setOf(TwoHanded))
    private val longbow =
        Weapon("longbow", WeaponCategory.Martial, ranged = true, damage = "1d8", properties = setOf(TwoHanded))
    private val magicBow = longbow.copy(id = "oathbow", baseId = "longbow", magic = true)
    private val weapons = listOf(longsword, rapier, dagger, greatsword, longbow, magicBow)

    /** Strength 8, Dexterity 14, and 18 in Intelligence and Charisma, at level 1. */
    private fun attacks(
        vararg held: Weapon,
        features: List<FeatureId>,
        edition: RulesEdition = Edition2014,
        proficiencies: Set<WeaponProficiency> = WeaponCategory.entries.map(WeaponProficiency::Category).toSet(),
        catalog: List<Weapon> = weapons,
        offHand: Weapon? = null,
        scores: Decision = Fixtures.scores(8, 14, 10, 18, 10, 18),
    ): Map<String, WeaponAttack> {
        val definition =
            ClassDefinition("class", HitDie.D8, Grants(weapons = proficiencies, features = features))
        val lines =
            held.mapIndexed { index, weapon ->
                InventoryLine(index + 1, weapon.id, inUse = true, offHand = weapon == offHand)
            }
        val log =
            CharacterLog(
                edition,
                listOf(scores, Decision.GainClassLevel("class"), Decision.SetInventory(Inventory(lines))),
            )
        return RulesEngine(RulesCatalog(classes = listOf(definition), weapons = catalog))
            .sheet(log)
            .weaponAttacks
            .associateBy { it.weaponId }
    }

    private val Map<String, WeaponAttack>.abilities get() = mapValues { it.value.ability }

    @Test
    fun hexWarriorUsesCharismaWithOneWeaponWithoutTwoHands() {
        val attacks = attacks(greatsword, dagger, longsword, features = listOf(WARLOCK_HEX_WARRIOR))
        assertEquals(
            mapOf("greatsword" to Strength, "dagger" to Dexterity, "longsword" to Charisma),
            attacks.abilities,
        )
        assertEquals(2 + 4, attacks.getValue("longsword").attackBonus)
        assertEquals(4, attacks.getValue("longsword").damageBonus)
    }

    @Test
    fun hexWarriorWantsProficiency() {
        val simple = setOf<WeaponProficiency>(WeaponProficiency.Category(WeaponCategory.Simple))
        val attacks = attacks(longsword, dagger, features = listOf(WARLOCK_HEX_WARRIOR), proficiencies = simple)
        assertEquals(mapOf("longsword" to Strength, "dagger" to Charisma), attacks.abilities)
    }

    @Test
    fun equalWeaponsGoToTheOneThatGainsMore() {
        val attacks = attacks(rapier, longsword, features = listOf(WARLOCK_HEX_WARRIOR))
        assertEquals(mapOf("rapier" to Dexterity, "longsword" to Charisma), attacks.abilities)
    }

    @Test
    fun aBetterDexterityStays() {
        val attacks =
            attacks(
                rapier,
                features = listOf(WARLOCK_HEX_WARRIOR),
                scores = Fixtures.scores(8, 18, 10, 10, 10, 14),
            )
        assertEquals(mapOf("rapier" to Dexterity), attacks.abilities)
    }

    @Test
    fun theOffHandWeaponIsNotTheBondedOneWhileAnotherIsBetter() {
        val attacks = attacks(rapier, dagger, features = listOf(WARLOCK_HEX_WARRIOR), offHand = dagger)
        assertEquals(mapOf("rapier" to Charisma, "dagger" to Dexterity), attacks.abilities)
    }

    @Test
    fun the2014PactWeaponGivesProficiencyButKeepsItsAbility() {
        val attacks =
            attacks(greatsword, features = listOf(WARLOCK_PACT_OF_THE_BLADE), proficiencies = emptySet())
        assertTrue(attacks.getValue("greatsword").proficient)
        assertEquals(mapOf("greatsword" to Strength), attacks.abilities)
    }

    @Test
    fun hexWarriorReachesThePactWeaponWhateverItsType() {
        val features = listOf(WARLOCK_HEX_WARRIOR, WARLOCK_PACT_OF_THE_BLADE)
        val attacks = attacks(greatsword, longsword, dagger, features = features)
        assertEquals(
            mapOf("greatsword" to Charisma, "longsword" to Charisma, "dagger" to Dexterity),
            attacks.abilities,
        )
    }

    @Test
    fun the2024PactWeaponUsesCharismaAndGivesProficiency() {
        val attacks =
            attacks(
                greatsword,
                dagger,
                features = listOf(WARLOCK_PACT_OF_THE_BLADE),
                edition = Edition2024,
                proficiencies = emptySet(),
            )
        assertEquals(mapOf("greatsword" to Charisma, "dagger" to Dexterity), attacks.abilities)
        assertTrue(attacks.getValue("greatsword").proficient)
        assertFalse(attacks.getValue("dagger").proficient)
    }

    @Test
    fun aPactWeaponShootsOnlyIfItIsMagicOrImproved() {
        fun ability(
            weapon: Weapon,
            more: FeatureId? = null,
        ) = attacks(
            weapon,
            features = listOf(WARLOCK_HEX_WARRIOR, WARLOCK_PACT_OF_THE_BLADE) + listOfNotNull(more),
        ).values.single()
        assertEquals(Dexterity, ability(longbow).ability)
        assertEquals(Charisma, ability(magicBow).ability)
        val improved = ability(longbow, WARLOCK_IMPROVED_PACT_WEAPON)
        assertEquals(Charisma, improved.ability)
        assertEquals(2 + 4 + 1, improved.attackBonus)
        assertEquals(4 + 1, improved.damageBonus)
    }

    @Test
    fun aMagicBonusIsNotImproved() {
        val sword = longsword.copy(id = "+2 longsword", baseId = "longsword", magicBonus = 2, magic = true)
        val attack =
            attacks(
                sword,
                features = listOf(WARLOCK_PACT_OF_THE_BLADE, WARLOCK_IMPROVED_PACT_WEAPON),
                catalog = listOf(sword),
            ).values.single()
        assertEquals(2 - 1 + 2, attack.attackBonus)
    }

    @Test
    fun battleReadyUsesIntelligenceWithEveryMagicWeapon() {
        val sword = longsword.copy(id = "+1 longsword", baseId = "longsword", magicBonus = 1, magic = true)
        val attacks =
            attacks(
                sword,
                magicBow,
                rapier,
                features = listOf(ARTIFICER_BATTLE_READY),
                catalog = weapons + sword,
            )
        assertEquals(
            mapOf("+1 longsword" to Intelligence, "oathbow" to Intelligence, "rapier" to Dexterity),
            attacks.abilities,
        )
        assertEquals(2 + 4 + 1, attacks.getValue("+1 longsword").attackBonus)
    }
}
