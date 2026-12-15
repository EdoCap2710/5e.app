package io.github.edocap2710.fiveeapp.core.rules

import io.github.edocap2710.fiveeapp.core.rules.Ability.Constitution
import io.github.edocap2710.fiveeapp.core.rules.Ability.Dexterity
import io.github.edocap2710.fiveeapp.core.rules.Ability.Strength
import io.github.edocap2710.fiveeapp.core.rules.Ability.Wisdom
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining.Heavy
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining.Light
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition.Edition2014
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition.Edition2024
import io.github.edocap2710.fiveeapp.core.rules.WeaponProperty.Finesse
import io.github.edocap2710.fiveeapp.core.rules.WeaponProperty.Thrown
import io.github.edocap2710.fiveeapp.core.rules.WeaponProperty.TwoHanded
import io.github.edocap2710.fiveeapp.core.rules.WeaponProperty.Versatile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the character carries: worn armour, wielded weapons, magic items, attunement and weight. */
class EquipmentTest {
    private val training = setOf(Light, Heavy, ArmorTraining.Shield)
    private val allWeapons = WeaponCategory.entries.map(WeaponProficiency::Category).toSet()

    /** A class with [feature] and [another], with d8 hit dice. */
    private fun classOf(
        feature: FeatureId? = null,
        another: FeatureId? = null,
        armor: Set<ArmorTraining> = training,
    ) = ClassDefinition(
        id = "class:test|phb",
        hitDie = HitDie.D8,
        startingGrants = Grants(armor = armor, weapons = allWeapons, features = listOfNotNull(feature, another)),
        spellcasting = Spellcasting(Wisdom, CasterProgression.Full),
    )

    private val longsword =
        Weapon(
            "item:longsword|phb",
            WeaponCategory.Martial,
            ranged = false,
            damage = "1d8",
            properties = setOf(Versatile),
            damageType = "slashing",
            versatileDamage = "1d10",
        )
    private val shortsword =
        Weapon(
            "item:shortsword|phb",
            WeaponCategory.Martial,
            ranged = false,
            damage = "1d6",
            properties = setOf(Finesse, WeaponProperty.Light),
        )
    private val scimitar = shortsword.copy(id = "item:scimitar|phb")
    private val dagger =
        Weapon(
            "item:dagger|phb",
            WeaponCategory.Simple,
            ranged = false,
            damage = "1d4",
            properties = setOf(Finesse, WeaponProperty.Light, Thrown),
        )
    private val greatclub =
        Weapon(
            "item:greatclub|phb",
            WeaponCategory.Simple,
            ranged = false,
            damage = "1d8",
            properties = setOf(TwoHanded),
        )
    private val dart =
        Weapon(
            "item:dart|phb",
            WeaponCategory.Simple,
            ranged = true,
            damage = "1d4",
            properties = setOf(Finesse, Thrown),
        )
    private val longbow = Weapon("item:longbow|phb", WeaponCategory.Martial, ranged = true, damage = "1d8")
    private val plate = Armor("item:plate armor|phb", ArmorCategory.Heavy, 18, strengthRequirement = 15)
    private val shield = Shield("item:shield|phb")

    private fun item(
        id: String,
        vararg modifiers: RuleModifier,
        attunement: Boolean = true,
        weight: Double = 0.0,
    ) = ItemDefinition(id, weight, attunement, FeatureEffect { modifiers.toList() })

    private fun evaluate(
        vararg lines: InventoryLine,
        edition: RulesEdition = Edition2014,
        definition: ClassDefinition = classOf(),
        level: Int = 1,
        scores: AbilityScores = AbilityScores.of(16, 14, 12, 10, 10, 10),
        coins: Coins = Coins(),
        armor: List<Armor> = listOf(plate),
        shields: List<Shield> = listOf(shield),
        weapons: List<Weapon> = listOf(longsword, shortsword, scimitar, dagger, greatclub, dart, longbow),
        items: List<ItemDefinition> = emptyList(),
        overrides: List<Decision.Override> = emptyList(),
    ): Evaluation {
        val catalog =
            RulesCatalog(
                classes = listOf(definition),
                armor = armor,
                shields = shields,
                weapons = weapons,
                items = items,
                spellSources = mapOf("feat:magic initiate|phb" to Wisdom),
            )
        val inventory = Inventory(lines.mapIndexed { index, line -> line.copy(key = index + 1) }, coins)
        val log =
            CharacterLog(
                edition,
                listOf(Decision.SetAbilityScores(AbilityScoreMethod.Manual, scores)) +
                    List(level) { Decision.GainClassLevel(definition.id) } +
                    Decision.SetInventory(inventory) + overrides,
            )
        return RulesEngine(catalog).evaluate(log)
    }

    private fun used(
        id: String,
        attuned: Boolean = false,
        offHand: Boolean = false,
        quantity: Int = 1,
    ) = InventoryLine(0, id, quantity = quantity, inUse = true, attuned = attuned, offHand = offHand)

    private fun CharacterSheet.attack(id: String) = weaponAttacks.single { it.weaponId == id }

    private fun WeaponAttack.roll() = DamageRoll(damage, damageBonus)

    private val Evaluation.equipmentProblems get() = problems.filterIsInstance<RulesProblem.Equipment>()

    // Armour and shields

    @Test
    fun magicArmorAndShieldAddTheirBonus() {
        val plus1 = plate.copy(id = "item:+1 plate armor|dmg", magicBonus = 1)
        val plus1Shield = Shield("item:+1 shield|dmg", 3, magicBonus = 1)
        val sheet =
            evaluate(used(plus1.id), used(plus1Shield.id), armor = listOf(plus1), shields = listOf(plus1Shield)).sheet
        assertEquals(22, sheet.armorClass.value)
    }

    @Test
    fun whatIsOnlyCarriedChangesNothing() {
        val sheet =
            evaluate(
                InventoryLine(0, plate.id),
                InventoryLine(0, shield.id),
                InventoryLine(0, longsword.id),
            ).sheet
        assertEquals(12, sheet.armorClass.value)
        assertEquals(emptyList<WeaponAttack>(), sheet.weaponAttacks)
    }

    @Test
    fun withoutAttunementArmorAndWeaponsAreMundane() {
        val armor = plate.copy(id = "item:demon armor|dmg", magicBonus = 1, requiresAttunement = true)
        val sentinel = Shield("item:shield of the hidden lord|bgdia", 4, magicBonus = 2, requiresAttunement = true)
        val sword =
            longsword.copy(
                id = "item:vorpal longsword|dmg",
                magicBonus = 3,
                damageBonus = 3,
                requiresAttunement = true,
            )

        fun sheet(attuned: Boolean) =
            evaluate(
                used(armor.id, attuned),
                used(sentinel.id, attuned),
                used(sword.id, attuned),
                armor = listOf(armor),
                shields = listOf(sentinel),
                weapons = listOf(sword),
            ).sheet
        assertEquals(20, sheet(attuned = false).armorClass.value)
        assertEquals(23, sheet(attuned = true).armorClass.value)
        assertEquals(5, sheet(attuned = false).attack(sword.id).attackBonus)
        assertEquals(8, sheet(attuned = true).attack(sword.id).attackBonus)
        assertEquals(6, sheet(attuned = true).attack(sword.id).damageBonus)
    }

    @Test
    fun ofTwoArmorsTheBetterOneCountsAndItIsAProblem() {
        val leather = Armor("item:leather armor|phb", ArmorCategory.Light, 11)
        val result =
            evaluate(used(leather.id), used(plate.id), used(shield.id), used(shield.id), armor = listOf(leather, plate))
        assertEquals(20, result.sheet.armorClass.value)
        assertEquals(
            listOf(RulesProblem.SeveralArmors(2), RulesProblem.SeveralShields(2)),
            result.equipmentProblems,
        )
    }

    @Test
    fun aShieldWithoutTrainingGivesItsArmorClassOnlyIn2014() {
        val untrained = classOf(armor = setOf(Light))
        val in2014 = evaluate(used(shield.id), definition = untrained)
        val in2024 = evaluate(used(shield.id), definition = untrained, edition = Edition2024)
        assertEquals(14, in2014.sheet.armorClass.value)
        assertEquals(12, in2024.sheet.armorClass.value)
        assertEquals(listOf(RulesProblem.ArmorWithoutTraining(shield.id)), in2024.equipmentProblems)
    }

    @Test
    fun armorThatTrainsItsWearerIsNoProblem() {
        val elven = Armor("item:elven chain|dmg", ArmorCategory.Medium, 13, magicBonus = 1, trainsWearer = true)
        assertEquals(emptyList<RulesProblem>(), evaluate(used(elven.id), armor = listOf(elven)).equipmentProblems)
    }

    // Magic items

    @Test
    fun itemBonusesNeedAttunementAndUse() {
        val ring =
            item("item:ring of protection|dmg", RuleModifier.ArmorClassBonus(1), RuleModifier.SavingThrowBonus(1))
        val items = listOf(ring)
        val worn = evaluate(used(ring.id), items = items).sheet
        val attuned = evaluate(used(ring.id, attuned = true), items = items).sheet
        val inThePack = evaluate(InventoryLine(0, ring.id, attuned = true), items = items).sheet
        assertEquals(listOf(12, 13, 12), listOf(worn, attuned, inThePack).map { it.armorClass.value })
        assertEquals(
            listOf(3, 4, 3),
            listOf(worn, attuned, inThePack).map {
                it.savingThrows
                    .getValue(Strength)
                    .bonus.value
            },
        )
        assertEquals(1, inThePack.load.attuned)
    }

    @Test
    fun twoOfTheSameItemCountOnceAndAreAProblem() {
        val old = item("item:ring of protection|dmg", RuleModifier.ArmorClassBonus(1))
        val new = old.copy(id = "item:ring of protection|xdmg")
        val cloak = item("item:cloak of protection|dmg", RuleModifier.ArmorClassBonus(1))
        val result =
            evaluate(
                used(old.id, attuned = true),
                used(new.id, attuned = true),
                used(cloak.id, attuned = true),
                items = listOf(old, new, cloak),
            )
        assertEquals(14, result.sheet.armorClass.value)
        assertEquals(listOf(RulesProblem.AttunedTwice(old.id)), result.equipmentProblems)
    }

    @Test
    fun aSetScoreReplacesALowerOneAndChangesWhatDependsOnIt() {
        val gauntlets = item("item:gauntlets of ogre power|dmg", RuleModifier.AbilityScoreSet(Strength, 19))

        fun sheet(strength: Int) =
            evaluate(
                used(gauntlets.id, attuned = true),
                used(longsword.id),
                items = listOf(gauntlets),
                scores = AbilityScores.of(strength, 10, 10, 10, 10, 10),
            ).sheet
        val weak = sheet(8)
        assertEquals(
            19,
            weak.abilities
                .getValue(Strength)
                .score.value,
        )
        assertEquals(6, weak.attack(longsword.id).attackBonus)
        assertEquals(285.0, weak.carryingCapacity.value, 0.0)
        assertEquals(
            20,
            sheet(20)
                .abilities
                .getValue(Strength)
                .score.value,
        )
    }

    @Test
    fun anIncreaseStopsAtItsMaximumAndRaisesHitPoints() {
        val belt = item("item:belt of dwarvenkind|dmg", RuleModifier.AbilityScoreBonus(Constitution, 2, 20))

        fun sheet(constitution: Int) =
            evaluate(
                used(belt.id, attuned = true),
                items = listOf(belt),
                level = 2,
                scores = AbilityScores.of(10, 10, constitution, 10, 10, 10),
            ).sheet
        assertEquals(
            16,
            sheet(14)
                .abilities
                .getValue(Constitution)
                .score.value,
        )
        // d8 at levels 1 and 2 with +3 each.
        assertEquals(8 + 5 + 6, sheet(14).maxHitPoints.value)
        assertEquals(
            20,
            sheet(19)
                .abilities
                .getValue(Constitution)
                .score.value,
        )
        assertEquals(
            22,
            sheet(22)
                .abilities
                .getValue(Constitution)
                .score.value,
        )
    }

    @Test
    fun aCorrectedScoreWinsOverTheItem() {
        val gauntlets = item("item:gauntlets of ogre power|dmg", RuleModifier.AbilityScoreSet(Strength, 19))
        val line =
            evaluate(
                used(gauntlets.id, attuned = true),
                items = listOf(gauntlets),
                overrides = listOf(Decision.Override(StatKey.AbilityScore(Strength), 12)),
            ).sheet.abilities.getValue(Strength)
        assertEquals(12, line.score.value)
        assertEquals(19, line.score.computed)
    }

    @Test
    fun checksAndInitiativeGainTheBonusOfALuckstone() {
        val stone =
            item("item:stone of good luck|dmg", RuleModifier.AbilityCheckBonus(1), RuleModifier.SavingThrowBonus(1))
        val sheet = evaluate(used(stone.id, attuned = true), items = listOf(stone)).sheet
        assertEquals(
            4,
            sheet.skills
                .getValue(Skill.Athletics)
                .bonus.value,
        )
        assertEquals(11, sheet.passivePerception.value)
        assertEquals(3, sheet.initiative.value)
    }

    @Test
    fun aHigherProficiencyBonusReachesEverything() {
        val stone = item("item:ioun stone, mastery|dmg", RuleModifier.ProficiencyBonusIncrease(1))
        val sheet = evaluate(used(stone.id, attuned = true), used(longsword.id), items = listOf(stone)).sheet
        assertEquals(3, sheet.proficiencyBonus.value)
        assertEquals(6, sheet.attack(longsword.id).attackBonus)
        assertEquals(
            11,
            sheet.spellcasting
                .single()
                .saveDc.value,
        )
    }

    @Test
    fun spellBonusesAreForTheirClassOrAbility() {
        val mine = SpellScope(setOf("test"))
        val rod = item("item:rod|dmg", RuleModifier.SpellSaveDcBonus(2, mine), RuleModifier.SpellAttackBonus(2))
        val other = item("item:grimoire|tce", RuleModifier.SpellSaveDcBonus(3, SpellScope(setOf("wizard"))))
        val mask = item("item:mask|bmt", RuleModifier.SpellSaveDcBonus(3, SpellScope(ability = Ability.Charisma)))
        val sheet =
            evaluate(
                used(rod.id, attuned = true),
                used(other.id, attuned = true),
                used(mask.id, attuned = true),
                items = listOf(rod, other, mask),
            ).sheet
        val ofClass = sheet.spellcasting.single()
        assertEquals(12, ofClass.saveDc.value)
        assertEquals(4, ofClass.attackBonus.value)
        // The spells of a feat belong to no class.
        val ofFeat = sheet.grantedSpellcasting.single()
        assertEquals("feat:magic initiate|phb", ofFeat.classId)
        assertEquals(10, ofFeat.saveDc.value)
        assertEquals(4, ofFeat.attackBonus.value)
    }

    @Test
    fun bootsSetAWalkingSpeedThatIsLower() {
        val boots = item("item:boots of striding and springing|dmg", RuleModifier.SpeedSet(30))
        val weak = AbilityScores.of(10, 10, 10, 10, 10, 10)
        val slow = evaluate(used(plate.id), scores = weak).sheet
        val fast = evaluate(used(plate.id), used(boots.id, attuned = true), items = listOf(boots), scores = weak).sheet
        assertEquals(20, slow.speed.value)
        assertEquals(30, fast.speed.value)
    }

    @Test
    fun attunementHasALimitThatFeaturesRaise() {
        val items = (1..4).map { item("item:trinket $it|dmg", RuleModifier.ArmorClassBonus(1)) }
        val lines = items.map { used(it.id, attuned = true) }.toTypedArray()
        val result = evaluate(*lines, items = items)
        assertEquals(listOf(RulesProblem.TooManyAttuned(4, 3)), result.equipmentProblems)
        // Shown as a problem, never blocked.
        assertEquals(16, result.sheet.armorClass.value)
        val artificer = classOf(FeatureIds.ATTUNE_TO_FOUR, FeatureIds.ATTUNE_TO_FIVE)
        val trained = evaluate(*lines, items = items, definition = artificer)
        assertEquals(5, trained.sheet.load.attunementLimit)
        assertEquals(emptyList<RulesProblem>(), trained.equipmentProblems)
    }

    @Test
    fun anUnknownItemIsCarriedWithoutAnyEffect() {
        val result =
            evaluate(
                used("item:gone|xyz", attuned = true),
                InventoryLine(0, name = "Grandmother's sword", inUse = true),
            )
        assertEquals(12, result.sheet.armorClass.value)
        assertEquals(emptyList<RulesProblem>(), result.problems.filterNot { it is RulesProblem.InvalidStandardArray })
    }

    // Weight

    @Test
    fun theWeightAddsItemsQuantitiesAndCoins() {
        val rope = ItemDefinition("item:rope|phb", weight = 5.0)
        val result =
            evaluate(
                InventoryLine(0, rope.id, quantity = 2),
                InventoryLine(0, name = "Idol", weight = 12.5),
                InventoryLine(0, name = "Feather"),
                items = listOf(rope),
                coins = Coins(copper = 10, silver = 20, electrum = 5, gold = 10, platinum = 5),
            )
        assertEquals(23.5, result.sheet.load.weight, 0.0)
        assertEquals(emptyList<RulesProblem>(), result.equipmentProblems)
    }

    @Test
    fun moreThanTheCapacityIsAProblem() {
        val anvil = ItemDefinition("item:anvil|phb", weight = 241.0)
        val result = evaluate(InventoryLine(0, anvil.id), items = listOf(anvil))
        assertEquals(listOf(RulesProblem.TooMuchWeight(241.0, 240.0)), result.equipmentProblems)
    }

    // Attacks

    @Test
    fun aVersatileWeaponHasItsDamageInTwoHandsUnlessAShieldIsHeld() {
        val alone = evaluate(used(longsword.id)).sheet.attack(longsword.id)
        assertEquals(DamageRoll("1d8", 3), alone.roll())
        assertEquals(DamageRoll("1d10", 3), alone.twoHanded)
        assertEquals("slashing", alone.damageType)
        assertNull(evaluate(used(longsword.id), used(shield.id)).sheet.attack(longsword.id).twoHanded)
    }

    @Test
    fun duelingAddsDamageWithOneHandedMeleeWeaponsOnly() {
        val style = classOf(FeatureIds.FIGHTING_STYLE_DUELING)
        val sheet =
            evaluate(used(longsword.id), used(greatclub.id), used(longbow.id), definition = style).sheet
        assertEquals(DamageRoll("1d8", 5), sheet.attack(longsword.id).roll())
        assertEquals(DamageRoll("1d10", 3), sheet.attack(longsword.id).twoHanded)
        assertEquals(3, sheet.attack(greatclub.id).damageBonus)
        assertEquals(2, sheet.attack(longbow.id).damageBonus)
        // "And no other weapons": not while fighting with two.
        val two = evaluate(used(shortsword.id), used(scimitar.id, offHand = true), definition = style).sheet
        assertEquals(3, two.attack(shortsword.id).damageBonus)
    }

    @Test
    fun theOffHandAttackLeavesTheModifierOutUnlessItIsNegative() {
        fun offHand(
            strength: Int,
            feature: FeatureId? = null,
        ) = evaluate(
            used(shortsword.id),
            used(scimitar.id, offHand = true),
            definition = classOf(feature),
            scores = AbilityScores.of(strength, strength, 10, 10, 10, 10),
        ).sheet.attack(scimitar.id)
        val plain = offHand(16)
        assertTrue(plain.offHand)
        assertEquals(5, plain.attackBonus)
        assertEquals(DamageRoll("1d6", 0), plain.roll())
        assertEquals(DamageRoll("1d6", -1), offHand(8).roll())
        assertEquals(DamageRoll("1d6", 3), offHand(16, FeatureIds.FIGHTING_STYLE_TWO_WEAPONS).roll())
    }

    @Test
    fun twoOfTheSameWeaponGiveAnAttackForEachHand() {
        val attacks = evaluate(used(shortsword.id, offHand = true, quantity = 2)).sheet.weaponAttacks
        assertEquals(listOf(false, true), attacks.map { it.offHand })
    }

    @Test
    fun aShieldAndAnOffHandWeaponAreAProblem() {
        val result = evaluate(used(shield.id), used(shortsword.id, offHand = true))
        assertEquals(listOf(RulesProblem.ShieldInOffHand), result.equipmentProblems)
    }

    @Test
    fun dualWielderGivesArmorClassOnlyIn2014() {
        val feat = classOf(FeatureIds.FEAT_DUAL_WIELDER)
        val lines = arrayOf(used(shortsword.id), used(scimitar.id, offHand = true))
        assertEquals(13, evaluate(*lines, definition = feat).sheet.armorClass.value)
        assertEquals(12, evaluate(used(shortsword.id), definition = feat).sheet.armorClass.value)
        assertEquals(12, evaluate(*lines, definition = feat, edition = Edition2024).sheet.armorClass.value)
    }

    @Test
    fun thrownWeaponFightingAddsDamageToThrownAttacks() {
        val style = classOf(FeatureIds.FIGHTING_STYLE_THROWN_WEAPONS)
        val sheet = evaluate(used(dagger.id), used(dart.id), definition = style).sheet
        assertEquals(DamageRoll("1d4", 3), sheet.attack(dagger.id).roll())
        assertEquals(DamageRoll("1d4", 5), sheet.attack(dagger.id).thrown)
        assertEquals(DamageRoll("1d4", 5), sheet.attack(dart.id).roll())
        assertNull(sheet.attack(dart.id).thrown)
    }

    @Test
    fun itemsAddDamageToTheirKindOfWeapon() {
        val band = item("item:band|icc", RuleModifier.WeaponBonus(WeaponScope.Melee, damage = 1))
        val bracers =
            item(
                "item:bracers of archery|dmg",
                RuleModifier.WeaponBonus(WeaponScope.Kinds(setOf("longbow", "shortbow")), damage = 2),
                RuleModifier.WeaponTraining(setOf("longbow", "shortbow")),
            )
        val untrained = classOf().let { it.copy(startingGrants = it.startingGrants.copy(weapons = emptySet())) }
        val sheet =
            evaluate(
                used(band.id, attuned = true),
                used(bracers.id, attuned = true),
                used(longsword.id),
                used(longbow.id),
                used(dart.id),
                items = listOf(band, bracers),
                definition = untrained,
            ).sheet
        assertEquals(4, sheet.attack(longsword.id).damageBonus)
        assertEquals(4, sheet.attack(longbow.id).damageBonus)
        assertTrue(sheet.attack(longbow.id).proficient)
        assertEquals(3, sheet.attack(dart.id).damageBonus)
    }

    @Test
    fun proficiencyWithAKindOfWeaponCoversMagicAndReprintedOnes() {
        val elf =
            classOf().let {
                it.copy(
                    startingGrants =
                        it.startingGrants.copy(weapons = setOf(WeaponProficiency.Specific("item:longsword|phb"))),
                )
            }
        val magic = longsword.copy(id = "item:flame tongue longsword|dmg", baseId = "item:longsword|xphb")
        val sheet =
            evaluate(
                used(magic.id),
                used(scimitar.id),
                definition = elf,
                weapons = listOf(magic, scimitar),
            ).sheet
        assertTrue(sheet.attack(magic.id).proficient)
        assertEquals(false, sheet.attack(scimitar.id).proficient)
    }

    // Monks

    private val monk = classOf(FeatureIds.MONK_MARTIAL_ARTS, armor = emptySet())
    private val agile = AbilityScores.of(10, 16, 10, 10, 10, 10)

    @Test
    fun martialArtsUseDexterityAndTheirDie() {
        fun sheet(
            edition: RulesEdition,
            level: Int,
        ) = evaluate(
            used(shortsword.id),
            used(dagger.id),
            used(greatclub.id),
            used(longsword.id),
            definition = monk,
            scores = agile,
            edition = edition,
            level = level,
        ).sheet
        val in2014 = sheet(Edition2014, 1)
        assertEquals(DamageRoll("1d4", 3), in2014.attack(WeaponAttack.UNARMED_STRIKE).roll())
        assertEquals(5, in2014.attack(WeaponAttack.UNARMED_STRIKE).attackBonus)
        assertEquals(DamageRoll("1d6", 3), in2014.attack(shortsword.id).roll())
        // Two-handed weapons are no monk weapons in 2014, but every simple melee weapon is in 2024.
        assertEquals(DamageRoll("1d8", 0), in2014.attack(greatclub.id).roll())
        val in2024 = sheet(Edition2024, 1)
        assertEquals(DamageRoll("1d6", 3), in2024.attack(WeaponAttack.UNARMED_STRIKE).roll())
        assertEquals(DamageRoll("1d8", 3), in2024.attack(greatclub.id).roll())
        // Martial and not light.
        assertEquals(DamageRoll("1d8", 0), in2024.attack(longsword.id).roll())
        val dice =
            listOf(1, 5, 11, 17).map { level ->
                listOf(Edition2014, Edition2024).map { sheet(it, level).attack(dagger.id).damage }
            }
        assertEquals(
            listOf(listOf("1d4", "1d6"), listOf("1d6", "1d8"), listOf("1d8", "1d10"), listOf("1d10", "1d12")),
            dice,
        )
    }

    @Test
    fun aMonkWithAShieldStrikesLikeAnybody() {
        val sheet = evaluate(used(shield.id), used(dagger.id), definition = monk, scores = agile).sheet
        assertEquals(DamageRoll("1", 0), sheet.attack(WeaponAttack.UNARMED_STRIKE).roll())
        assertEquals(2, sheet.attack(WeaponAttack.UNARMED_STRIKE).attackBonus)
        // Daggers are finesse weapons for everybody.
        assertEquals(DamageRoll("1d4", 3), sheet.attack(dagger.id).roll())
    }

    @Test
    fun unarmedStrikesAreListedForWhoTrainsThem() {
        assertEquals(emptyList<WeaponAttack>(), evaluate().sheet.weaponAttacks)
        val style = classOf(FeatureIds.FIGHTING_STYLE_UNARMED)
        assertEquals(
            DamageRoll("1d8", 3),
            evaluate(definition = style)
                .sheet.weaponAttacks
                .single()
                .roll(),
        )
        assertEquals(
            DamageRoll("1d6", 3),
            evaluate(used(shield.id), definition = style)
                .sheet.weaponAttacks
                .single()
                .roll(),
        )
        val brawler = classOf(FeatureIds.FEAT_TAVERN_BRAWLER)
        assertEquals(
            DamageRoll("1d4", 3),
            evaluate(definition = brawler)
                .sheet.weaponAttacks
                .single()
                .roll(),
        )
    }

    @Test
    fun wrapsAndClawsImproveTheUnarmedStrike() {
        val wraps =
            item(
                "item:+2 wraps of unarmed power|xdmg",
                RuleModifier.WeaponBonus(WeaponScope.UnarmedStrike, attack = 2, damage = 2),
                attunement = false,
            )
        val claws = item("item:claws|x", RuleModifier.UnarmedStrikeDie(8, "slashing"))
        val attack =
            evaluate(used(wraps.id), used(claws.id, attuned = true), used(shortsword.id), items = listOf(wraps, claws))
                .sheet
                .attack(WeaponAttack.UNARMED_STRIKE)
        assertEquals(7, attack.attackBonus)
        assertEquals(DamageRoll("1d8", 5), attack.roll())
        assertEquals("slashing", attack.damageType)
    }

    @Test
    fun unarmedDefenseGivesWayToArmorAndCountsMagicBonuses() {
        val definition = classOf(FeatureIds.MONK_UNARMORED_DEFENSE, armor = setOf(Heavy))
        val bracers =
            ItemDefinition(
                "item:bracers of defense|dmg",
                requiresAttunement = true,
                effect =
                    FeatureEffect { context ->
                        if (context.armor == null && context.shield == null) {
                            listOf(RuleModifier.ArmorClassBonus(2))
                        } else {
                            emptyList()
                        }
                    },
            )
        val scores = AbilityScores.of(16, 16, 10, 10, 14, 10)
        val bare =
            evaluate(
                used(bracers.id, attuned = true),
                definition = definition,
                scores = scores,
                items = listOf(bracers),
            )
        val armored =
            evaluate(
                used(bracers.id, attuned = true),
                used(plate.id),
                definition = definition,
                scores = scores,
                items = listOf(bracers),
            )
        assertEquals(10 + 3 + 2 + 2, bare.sheet.armorClass.value)
        assertEquals(18, armored.sheet.armorClass.value)
    }

    // The inventory itself

    @Test
    fun addingTheSameThingAgainRaisesItsQuantity() {
        val arrows = InventoryLine(0, "item:arrow|phb", quantity = 20)
        val inventory = Inventory().add(arrows).add(InventoryLine(0, longsword.id)).add(arrows)
        assertEquals(listOf(1 to 40, 2 to 1), inventory.lines.map { it.key to it.quantity })
        // A second longsword is another one while the first is in hand.
        val wielded = inventory.edit(2) { it.copy(inUse = true) }.add(InventoryLine(0, longsword.id))
        assertEquals(listOf(1, 2, 3), wielded.lines.map { it.key })
    }

    @Test
    fun aRemovedLineComesBackWhereItWas() {
        val inventory = Inventory().add(InventoryLine(0, "a")).add(InventoryLine(0, "b")).add(InventoryLine(0, "c"))
        val line = checkNotNull(inventory[2])
        assertEquals(inventory, inventory.remove(2).restore(line, 1))
        // Something added since took its key.
        val since = inventory.remove(3).add(InventoryLine(0, "d"))
        assertEquals(
            listOf("a" to 1, "b" to 2, "c" to 4, "d" to 3),
            since.restore(checkNotNull(inventory[3]), 2).lines.map { it.itemId to it.key },
        )
    }

    @Test
    fun theInventoryStandsForWhatWasEquippedBefore() {
        val log =
            CharacterLog(Edition2014, listOf(Decision.Equip(plate.id, shield.id, listOf(longsword.id))))
                .withInventory(Inventory(listOf(InventoryLine(1, shortsword.id, inUse = true))))
        val catalog = RulesCatalog(armor = listOf(plate), shields = listOf(shield), weapons = listOf(shortsword))
        val sheet = RulesEngine(catalog).sheet(log)
        assertEquals(10, sheet.armorClass.value)
        assertEquals(listOf(shortsword.id), sheet.weaponAttacks.map { it.weaponId })
        assertNull(log.withoutEquipment().inventory)
    }

    @Test
    fun coinsAreMadeOfCopper() {
        assertEquals(Coins(gold = 12, silver = 3, copper = 4), Coins.ofCopper(1234))
    }

    @Test
    fun theOffHandMarkDoesNotHideADexterityAttack() {
        val quick = evaluate(used(dagger.id, offHand = true), scores = agile).sheet.weaponAttacks.single()
        assertEquals(Dexterity, quick.ability)
        assertEquals(DamageRoll("1d4", 0), quick.roll())
    }
}
