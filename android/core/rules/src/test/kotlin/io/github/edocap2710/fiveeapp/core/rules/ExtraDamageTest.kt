package io.github.edocap2710.fiveeapp.core.rules

import io.github.edocap2710.fiveeapp.core.rules.RulesEdition.Edition2014
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition.Edition2024
import io.github.edocap2710.fiveeapp.core.rules.WeaponProperty.Finesse
import io.github.edocap2710.fiveeapp.core.rules.WeaponProperty.Heavy
import io.github.edocap2710.fiveeapp.core.rules.WeaponProperty.Light
import io.github.edocap2710.fiveeapp.core.rules.WeaponProperty.Loading
import io.github.edocap2710.fiveeapp.core.rules.WeaponProperty.Reach
import io.github.edocap2710.fiveeapp.core.rules.WeaponProperty.TwoHanded
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What attacks have besides their weapon: extra damage, more attacks, second weapons and magic ammunition. */
class ExtraDamageTest {
    private fun weapon(
        name: String,
        damage: String,
        vararg properties: WeaponProperty,
        ranged: Boolean = false,
    ) = Weapon(name, WeaponCategory.Martial, ranged, damage, properties.toSet())

    private val greatsword = weapon("greatsword", "2d6", Heavy, TwoHanded)
    private val longsword = weapon("longsword", "1d8")
    private val rapier = weapon("rapier", "1d8", Finesse)
    private val shortsword = weapon("shortsword", "1d6", Finesse, Light)
    private val dagger = weapon("dagger", "1d4", Finesse, Light)
    private val glaive = weapon("glaive", "1d10", Heavy, Reach, TwoHanded)
    private val longbow = weapon("longbow", "1d8", Heavy, TwoHanded, ranged = true).copy(ammunition = "arrow")
    private val crossbow = weapon("light crossbow", "1d8", Loading, TwoHanded, ranged = true)
    private val weapons = listOf(greatsword, longsword, rapier, shortsword, dagger, glaive, longbow, crossbow)

    /** Strength and Charisma 16, Dexterity 14, Intelligence 12. */
    private fun attacks(
        vararg held: Weapon,
        features: List<FeatureId> = emptyList(),
        level: Int = 1,
        edition: RulesEdition = Edition2014,
        catalog: List<Weapon> = weapons,
        items: List<ItemDefinition> = emptyList(),
        shield: Boolean = false,
        lines: List<InventoryLine> = emptyList(),
        spellcasting: Spellcasting? = null,
        picks: Decision? = null,
    ): List<WeaponAttack> {
        val definition =
            ClassDefinition(
                "class",
                HitDie.D8,
                Grants(
                    weapons = WeaponCategory.entries.map(WeaponProficiency::Category).toSet(),
                    armor = setOf(ArmorTraining.Shield),
                    features = features,
                ),
                spellcasting = spellcasting,
            )
        val inventory =
            held.mapIndexed { index, weapon -> InventoryLine(index + 1, weapon.id, inUse = true) } + lines +
                listOfNotNull(InventoryLine(90, "shield", inUse = true).takeIf { shield })
        val log =
            CharacterLog(
                edition,
                listOf(Fixtures.scores(16, 14, 10, 12, 10, 16)) +
                    List(level) { Decision.GainClassLevel("class") } +
                    listOfNotNull(picks) + Decision.SetInventory(Inventory(inventory)),
            )
        val rules =
            RulesCatalog(
                classes = listOf(definition),
                weapons = catalog,
                shields = listOf(Shield("shield")),
                items = items,
            )
        return RulesEngine(rules).sheet(log).weaponAttacks
    }

    private fun List<WeaponAttack>.of(weapon: Weapon) = first { it.weaponId == weapon.id }

    private fun WeaponAttack.extra(name: String) = extras.singleOrNull { it.name == name }

    @Test
    fun sneakAttackGrowsWithTheRogueLevelsOnFinesseAndRangedWeapons() {
        val feature = listOf(FeatureIds.ROGUE_SNEAK_ATTACK)
        val dice =
            listOf(1, 2, 3, 10, 19, 20).map { level ->
                attacks(rapier, features = feature, level = level).of(rapier).extra("Sneak Attack")?.dice
            }
        assertEquals(listOf("1d6", "1d6", "2d6", "5d6", "10d6", "10d6"), dice)
        val attacks = attacks(rapier, longbow, longsword, features = feature)
        assertEquals(ExtraUse.OncePerTurn, attacks.of(longbow).extra("Sneak Attack")?.use)
        assertNull(attacks.of(longsword).extra("Sneak Attack"))
    }

    @Test
    fun rageIsForStrengthAttacks() {
        val attacks = attacks(greatsword, longbow, features = listOf(FeatureIds.BARBARIAN_RAGE), level = 9)
        assertEquals(3, attacks.of(greatsword).extra("Rage")?.bonus)
        assertNull(attacks.of(longbow).extra("Rage"))
        // Not part of the damage the sheet gives as the weapon's.
        assertEquals(3, attacks.of(greatsword).damageBonus)
    }

    @Test
    fun divineSmiteGrowsWithTheSlotUpToFiveDice() {
        val attacks = attacks(longsword, longbow, features = listOf(FeatureIds.PALADIN_DIVINE_SMITE), level = 2)
        val smite = attacks.of(longsword).extra("Divine Smite")
        assertEquals("2d8", smite?.dice)
        assertEquals(listOf("2d8", "3d8", "5d8", "5d8"), listOf(1, 2, 4, 5).map { smite?.slotDice?.at(it) })
        assertNull(attacks.of(longbow).extra("Divine Smite"))
    }

    @Test
    fun theDomainGivesDivineStrikeItsType() {
        val attack = attacks(longsword, features = listOf(FeatureIds.divineStrike("nature")), level = 14).of(longsword)
        val strike = attack.extra("Divine Strike")
        assertEquals("2d8", strike?.dice)
        assertEquals(listOf("cold", "fire", "lightning"), strike?.damageTypes)
    }

    @Test
    fun theTwoEditionsOfAFeatDiffer() {
        val feats = listOf(FeatureIds.FEAT_GREAT_WEAPON_MASTER, FeatureIds.FEAT_SHARPSHOOTER)
        val in2014 = attacks(greatsword, longsword, longbow, features = feats)
        val master = in2014.of(greatsword).extra("Great Weapon Master")
        assertEquals(-5 to 10, master?.attackBonus to master?.bonus)
        assertTrue(in2014.of(longsword).extras.isEmpty())
        assertEquals(listOf("Sharpshooter"), in2014.of(longbow).extras.map { it.name })
        val in2024 = attacks(greatsword, longbow, features = feats, edition = Edition2024)
        val modern = in2024.of(greatsword).extra("Great Weapon Master")
        assertEquals(0 to 2, modern?.attackBonus to modern?.bonus)
        assertEquals(listOf("Great Weapon Master"), in2024.of(longbow).extras.map { it.name })
    }

    @Test
    fun lifedrinkerAndEldritchSmiteAreForThePactWeapon() {
        val features =
            listOf(
                FeatureIds.WARLOCK_PACT_OF_THE_BLADE,
                FeatureIds.WARLOCK_LIFEDRINKER,
                FeatureIds.WARLOCK_ELDRITCH_SMITE,
                FeatureIds.WARLOCK_THIRSTING_BLADE,
            )
        val pact = Spellcasting(Ability.Charisma, CasterProgression.Pact)
        val attacks = attacks(greatsword, dagger, features = features, level = 12, spellcasting = pact)
        val sword = attacks.of(greatsword)
        assertEquals(3, sword.extra("Lifedrinker")?.bonus)
        assertEquals("6d8", sword.extra("Eldritch Smite")?.dice)
        assertEquals(2, sword.attacksPerAction)
        assertTrue(attacks.of(dagger).extras.isEmpty())
        assertEquals(1, attacks.of(dagger).attacksPerAction)
    }

    @Test
    fun extraAttacksCountTheMostOfTheFeatures() {
        val both = listOf(FeatureIds.EXTRA_ATTACK, FeatureIds.FIGHTER_EXTRA_ATTACK)
        val counts = listOf(5, 11, 20).map { attacks(longsword, features = both, level = it).single().attacksPerAction }
        assertEquals(listOf(2, 3, 4), counts)
    }

    @Test
    fun loadingAllowsOneAttackWithoutTheFeat() {
        val extra = listOf(FeatureIds.EXTRA_ATTACK)
        assertEquals(1, attacks(crossbow, features = extra).single().attacksPerAction)
        val expert = extra + FeatureIds.FEAT_CROSSBOW_EXPERT
        assertEquals(2, attacks(crossbow, features = expert).single().attacksPerAction)
        // The one for firearms does nothing for crossbows.
        assertEquals(1, attacks(crossbow, features = extra + FeatureIds.FEAT_GUNNER).single().attacksPerAction)
    }

    @Test
    fun polearmMasterAddsAStrikeWithTheOtherEnd() {
        val magic = glaive.copy(id = "glaive +1", baseId = "glaive", magicBonus = 1, damageBonus = 1)
        val features = listOf(FeatureIds.FEAT_POLEARM_MASTER, FeatureIds.EXTRA_ATTACK)
        val attacks = attacks(magic, longsword, features = features, catalog = weapons + magic)
        val (strike, others) = attacks.partition { it.polearmStrike }
        assertEquals(listOf("glaive +1", "longsword"), others.map { it.weaponId })
        assertEquals("1d4", strike.single().damage)
        assertEquals("bludgeoning", strike.single().damageType)
        assertEquals(4, strike.single().damageBonus)
        assertEquals(1, strike.single().attacksPerAction)
    }

    @Test
    fun twoLightWeaponsGiveTheAttackOfTheSecond() {
        val attacks = attacks(shortsword, dagger, features = listOf(FeatureIds.EXTRA_ATTACK))
        assertEquals(listOf("shortsword", "dagger", "dagger"), attacks.map { it.weaponId })
        assertEquals(listOf(false, false, true), attacks.map { it.offHand })
        assertEquals(listOf(3, 3, 0), attacks.map { it.damageBonus })
        assertEquals(listOf(2, 2, 1), attacks.map { it.attacksPerAction })
    }

    @Test
    fun noSecondAttackWithOneLightWeaponOrAShield() {
        assertFalse(attacks(shortsword).any { it.offHand })
        assertFalse(attacks(shortsword, longsword).any { it.offHand })
        assertFalse(attacks(shortsword, dagger, shield = true).any { it.offHand })
        val pair = InventoryLine(1, "dagger", quantity = 2, inUse = true)
        assertEquals(listOf(false, true), attacks(lines = listOf(pair)).map { it.offHand })
    }

    @Test
    fun dualWielderDropsTheLightProperty() {
        val feat = listOf(FeatureIds.FEAT_DUAL_WIELDER)
        assertTrue(attacks(longsword, rapier, features = feat).any { it.offHand })
        assertFalse(attacks(longsword, greatsword, features = feat).any { it.offHand })
        // 2024: the first weapon still has to be light.
        assertFalse(attacks(longsword, rapier, features = feat, edition = Edition2024).any { it.offHand })
        val attacks = attacks(shortsword, longsword, features = feat, edition = Edition2024)
        assertEquals("longsword", attacks.single { it.offHand }.weaponId)
    }

    @Test
    fun duelingStaysWithASecondWeaponTheGameOnlySupposes() {
        val attacks = attacks(shortsword, dagger, features = listOf(FeatureIds.FIGHTING_STYLE_DUELING))
        assertEquals(5, attacks.of(shortsword).damageBonus)
    }

    @Test
    fun magicAmmunitionAddsToTheBowThatShootsIt() {
        val arrows = ItemDefinition("arrow +2", ammunition = Ammunition("arrow", attackBonus = 2, damageBonus = 2))
        val carried = listOf(InventoryLine(7, "arrow +2", quantity = 5))
        val attacks = attacks(longbow, crossbow, items = listOf(arrows), lines = carried)
        val shot = attacks.of(longbow).ammunition.single()
        assertEquals(attacks.of(longbow).attackBonus + 2, shot.attackBonus)
        assertEquals(DamageRoll("1d8", 4), shot.damage)
        assertEquals(7, shot.line)
        assertTrue(attacks.of(crossbow).ammunition.isEmpty())
        val spent = listOf(InventoryLine(7, "arrow +2", quantity = 0))
        assertTrue(attacks(longbow, items = listOf(arrows), lines = spent).single().ammunition.isEmpty())
    }

    @Test
    fun theBonusesTellWhatTheyAreMadeOf() {
        val sword = longsword.copy(id = "sword", magicBonus = 2, damageBonus = 2, requiresAttunement = true)
        val dueling = listOf(FeatureIds.FIGHTING_STYLE_DUELING)
        val line = InventoryLine(1, "sword", inUse = true, attuned = true)
        val attuned = attacks(lines = listOf(line), catalog = listOf(sword), features = dueling).single()
        assertEquals(
            mapOf(BonusSource.Ability to 3, BonusSource.Proficiency to 2, BonusSource.Magic to 2),
            attuned.attackParts,
        )
        assertEquals(
            mapOf(BonusSource.Ability to 3, BonusSource.Magic to 2, BonusSource.Feature to 2),
            attuned.damageParts,
        )
        assertFalse(attuned.unattuned)
        val plain = attacks(lines = listOf(line.copy(attuned = false)), catalog = listOf(sword)).single()
        assertTrue(plain.unattuned)
        assertEquals(5, plain.attackBonus)
    }
}
