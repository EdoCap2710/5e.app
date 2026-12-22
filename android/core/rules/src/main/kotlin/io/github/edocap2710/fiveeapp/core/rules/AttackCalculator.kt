package io.github.edocap2710.fiveeapp.core.rules

/**
 * The attacks with the weapons in use, then the unarmed strike of who has something to gain from it. Every
 * weapon in use is one the character may draw, so nothing here supposes that all are held at once; a weapon
 * marked as held in the off hand is the exception, as two-weapon fighting is about exactly that.
 */
internal class AttackCalculator(
    private val resolution: Resolution,
    private val modifiers: List<RuleModifier>,
    /** Those of [modifiers] that come from a feature, with it. */
    featureModifiers: List<Pair<FeatureId, RuleModifier>>,
    private val proficiencyBonus: Int,
    private val mod: (Ability) -> Int,
) {
    private val isMonk = modifiers.any { it is RuleModifier.MartialArts }

    /** The Martial Arts die, or null without its benefits. */
    private val martialArts = modifiers.filterIsInstance<RuleModifier.MartialArts>().mapNotNull { it.die }.maxOrNull()
    private val training = modifiers.filterIsInstance<RuleModifier.WeaponTraining>().flatMap { it.kinds }
    private val monkWeapons = modifiers.filterIsInstance<RuleModifier.MonkWeapons>().flatMap { it.kinds }.toSet()
    private val magicWeaponAbilities =
        modifiers.filterIsInstance<RuleModifier.MagicWeaponAbility>().map { it.ability }
    private val attacksPerAction = modifiers.filterIsInstance<RuleModifier.AttacksPerAction>()

    /** The damage of features on top of a hit, once for a feature that comes twice. */
    private val extras =
        featureModifiers
            .mapNotNull { (feature, modifier) -> (modifier as? RuleModifier.ExtraDamage)?.let { feature to it } }
            .distinctBy { (_, extra) -> extra.name }
    private val fightsWithTwoWeapons = resolution.weapons.any { it.line?.offHand == true }

    /** One weapon as it is held: each is a row of its own. */
    private data class Grip(
        val held: HeldWeapon,
        val offHand: Boolean,
    )

    fun all(): List<WeaponAttack> {
        val grips =
            resolution.weapons.flatMap { held ->
                val offHand = held.line?.offHand == true
                // Two daggers on one line: one in each hand.
                val inMainHand = !offHand || held.line.quantity > 1
                listOfNotNull(
                    Grip(held, offHand = false).takeIf { inMainHand },
                    Grip(held, offHand = true).takeIf { offHand },
                )
            }
        val attacks = WeaponBonds(grips).attacks()
        return attacks.flatMapIndexed { index, attack ->
            listOfNotNull(attack, polearmStrike(grips[index], attack))
        } + listOfNotNull(secondWeapon(grips, attacks), unarmedStrike())
    }

    /**
     * The extra attack two light weapons in use allow, when the player marked neither as held in the off hand: that
     * of the best pair.
     */
    private fun secondWeapon(
        grips: List<Grip>,
        attacks: List<WeaponAttack>,
    ): WeaponAttack? {
        if (fightsWithTwoWeapons || resolution.shield != null) return null
        val pairs =
            grips.indices.flatMap { main ->
                grips.indices
                    .filter { it != main || (grips[main].held.line?.quantity ?: 1) > 1 }
                    .filter { allowsSecond(grips[main].held.weapon, grips[it].held.weapon) }
                    .map { attacks[main] to weaponAttack(grips[it].copy(offHand = true)) }
            }
        // The better weapon of the pair stays in the main hand.
        return pairs
            .maxWithOrNull(compareBy({ (main, second) -> worth(main) + worth(second) }, { (main, _) -> worth(main) }))
            ?.second
    }

    /** 2014: two light melee weapons. 2024: any two light weapons. Dual Wielder has its own rule in each edition. */
    private fun allowsSecond(
        main: Weapon,
        second: Weapon,
    ): Boolean {
        val dualWielder = RuleModifier.DualWielding in modifiers
        val anyOneHanded = dualWielder && !second.ranged && WeaponProperty.TwoHanded !in second.properties
        return when (resolution.edition) {
            RulesEdition.Edition2014 -> {
                val mainAllowed = main.isLight || (dualWielder && WeaponProperty.TwoHanded !in main.properties)
                !main.ranged && !second.ranged && mainAllowed && (second.isLight || anyOneHanded)
            }

            RulesEdition.Edition2024 -> {
                main.isLight && (second.isLight || anyOneHanded)
            }
        }
    }

    private val Weapon.isLight: Boolean get() = WeaponProperty.Light in properties

    /** The bonus action of Polearm Master: the numbers of [attack] with a d4. */
    private fun polearmStrike(
        grip: Grip,
        attack: WeaponAttack,
    ): WeaponAttack? {
        val weapon = grip.held.weapon
        if (RuleModifier.PolearmStrike !in modifiers || grip.offHand || !isPolearm(weapon)) return null
        return attack.copy(
            damage = POLEARM_DIE,
            damageType = "bludgeoning",
            twoHanded = null,
            thrown = null,
            polearmStrike = true,
            attacksPerAction = 1,
        )
    }

    private fun isPolearm(weapon: Weapon): Boolean =
        weapon.kind in setOf("quarterstaff", "spear") ||
            when (resolution.edition) {
                RulesEdition.Edition2014 -> {
                    weapon.kind in setOf("glaive", "halberd")
                }

                RulesEdition.Edition2024 -> {
                    !weapon.ranged && weapon.properties.containsAll(setOf(WeaponProperty.Heavy, WeaponProperty.Reach))
                }
            }

    /**
     * Bonds are with one weapon each and the inventory does not say which, so they go where they give the best
     * attacks: the highest attack bonus and average damage, then the most over the same weapons without a bond.
     */
    private inner class WeaponBonds(
        private val grips: List<Grip>,
    ) {
        private val bonds = modifiers.filterIsInstance<RuleModifier.WeaponBond>()
        private val pactAbilities =
            modifiers.filterIsInstance<RuleModifier.PactWeaponAbility>().map { it.ability }.toSet()
        private val pactImprovement =
            modifiers.filterIsInstance<RuleModifier.PactWeaponImprovement>().firstOrNull()
        private val unbound = grips.map { weaponAttack(it) }
        private val byWorth =
            compareBy<Map<Int, WeaponAttack>>(
                { bound -> bound.values.sumOf(::worth) },
                { bound -> bound.entries.sumOf { (index, attack) -> worth(attack) - worth(unbound[index]) } },
            )

        fun attacks(): List<WeaponAttack> {
            val bound = best(0, emptyMap())
            return unbound.mapIndexed { index, attack -> bound[index] ?: attack }
        }

        /** The best attacks for the bonds from [next] on, by the place of their grip, with [bound] settled. */
        private fun best(
            next: Int,
            bound: Map<Int, WeaponAttack>,
        ): Map<Int, WeaponAttack> {
            val bond = bonds.getOrNull(next) ?: return bound
            val options =
                grips.indices
                    .filter { it !in bound && fits(bond, grips[it].held.weapon) }
                    .map { best(next + 1, bound + (it to boundAttack(bond, grips[it]))) }
            // Without this bond another one may have the only weapon that suits both.
            return (options + listOf(best(next + 1, bound))).maxWith(byWorth)
        }

        private fun fits(
            bond: RuleModifier.WeaponBond,
            weapon: Weapon,
        ): Boolean =
            when (bond.weapons) {
                BondableWeapons.OneHanded -> {
                    WeaponProperty.TwoHanded !in weapon.properties && isProficient(weapon)
                }

                BondableWeapons.Pact -> {
                    !weapon.ranged || weapon.magic || weapon.kind in pactImprovement?.kinds.orEmpty()
                }
            }

        private fun boundAttack(
            bond: RuleModifier.WeaponBond,
            grip: Grip,
        ): WeaponAttack {
            val abilities = setOfNotNull(bond.ability)
            if (bond.weapons != BondableWeapons.Pact) return weaponAttack(grip, abilities)
            val weapon = grip.held.weapon
            val improved =
                pactImprovement?.takeIf { weapon.magicBonus == 0 && weapon.damageBonus == 0 }?.bonus ?: 0
            val pactWeapon =
                weapon.copy(magicBonus = weapon.magicBonus + improved, damageBonus = weapon.damageBonus + improved)
            return weaponAttack(
                grip.copy(held = grip.held.copy(weapon = pactWeapon)),
                abilities + pactAbilities,
                trained = true,
                pact = true,
            )
        }
    }

    private fun worth(attack: WeaponAttack): Double = attack.attackBonus + averageOf(attack.damage) + attack.damageBonus

    private fun isProficient(weapon: Weapon): Boolean =
        weapon.kind in training || resolution.weaponProficiencies.any { it.covers(weapon) }

    /**
     * [abilities] can be used instead of Strength or Dexterity; [trained] makes the character proficient; [pact] is
     * for the pact weapon.
     */
    private fun weaponAttack(
        grip: Grip,
        abilities: Set<Ability> = emptySet(),
        trained: Boolean = false,
        pact: Boolean = false,
    ): WeaponAttack {
        val (held, offHand) = grip
        val weapon = held.weapon
        val properties = weapon.properties
        val monkDie = martialArts?.takeIf { isMonkWeapon(weapon) }
        val ability = abilityOf(weapon, dexterityToo = monkDie != null, abilities)
        val proficient = trained || isProficient(weapon)
        val bonus = bonusesFor(weapon)
        val attackParts =
            mapOf(
                BonusSource.Ability to mod(ability),
                BonusSource.Proficiency to if (proficient) proficiencyBonus else 0,
                BonusSource.Magic to weapon.magicBonus,
                BonusSource.Feature to
                    bonus.attack + if (weapon.ranged) sumOf<RuleModifier.RangedAttackBonus> { it.amount } else 0,
            )
        val attack = attackParts.values.sum()

        // The extra attack adds no ability modifier unless it is negative.
        val addsAbility = !offHand || RuleModifier.OffHandAbilityDamage in modifiers
        val abilityDamage = if (addsAbility) mod(ability) else minOf(0, mod(ability))
        val damage = abilityDamage + weapon.damageBonus + bonus.damage
        val twoHanded = WeaponProperty.TwoHanded in properties
        val dueling =
            if (weapon.ranged || twoHanded || fightsWithTwoWeapons) {
                0
            } else {
                sumOf<RuleModifier.OneHandedDamageBonus> { it.amount }
            }
        val thrownBonus =
            if (WeaponProperty.Thrown in properties) sumOf<RuleModifier.ThrownDamageBonus> { it.amount } else 0
        val dice = larger(weapon.damage, monkDie)
        // A ranged weapon with the property (a dart) is always thrown.
        val always = if (weapon.ranged) thrownBonus else 0
        return WeaponAttack(
            weaponId = weapon.id,
            ability = ability,
            proficient = proficient,
            attackBonus = attack,
            damage = dice,
            damageBonus = damage + dueling + always,
            damageType = weapon.damageType,
            twoHanded =
                weapon.versatileDamage
                    ?.takeIf { !offHand && !fightsWithTwoWeapons && resolution.shield == null }
                    ?.let { DamageRoll(larger(it, monkDie), damage) }
                    ?.takeIf { it != DamageRoll(dice, damage + dueling) },
            thrown = DamageRoll(dice, damage + dueling + thrownBonus).takeIf { !weapon.ranged && thrownBonus > 0 },
            offHand = offHand,
            line = held.line?.key,
            attacksPerAction = if (offHand) 1 else attacksPerAction(weapon, pact),
            unattuned = held.unattuned,
            extras = extrasOf(ability) { it.isFor(weapon, pact, proficient) },
            ammunition =
                resolution.ammunition
                    .filter { it.ammunition.kind == weapon.ammunition }
                    .map { (itemId, line, magic) ->
                        AmmunitionShot(
                            itemId,
                            line,
                            attack + magic.attackBonus,
                            DamageRoll(dice, damage + dueling + always + magic.damageBonus),
                        )
                    },
            attackParts = attackParts.filterValues { it != 0 },
            damageParts =
                mapOf(
                    BonusSource.Ability to abilityDamage,
                    BonusSource.Magic to weapon.damageBonus,
                    BonusSource.Feature to bonus.damage + dueling + always,
                ).filterValues { it != 0 },
        )
    }

    private fun attacksPerAction(
        weapon: Weapon,
        pact: Boolean,
    ): Int {
        val crossbow = weapon.kind.endsWith("crossbow")
        val loading = WeaponProperty.Loading in weapon.properties && RuleModifier.IgnoreLoading(crossbow) !in modifiers
        if (loading) return 1
        return attacksPerAction.filter { pact || !it.pactWeapon }.maxOfOrNull { it.attacks } ?: 1
    }

    private fun AttackFilter.isFor(
        weapon: Weapon,
        pact: Boolean,
        proficient: Boolean,
    ): Boolean =
        (if (weapon.ranged) ranged else melee) &&
            (!finesseOrRanged || weapon.ranged || WeaponProperty.Finesse in weapon.properties) &&
            (!heavy || WeaponProperty.Heavy in weapon.properties) &&
            (!magic || weapon.magic) &&
            (!pactWeapon || pact) &&
            (!this.proficient || proficient)

    /** True if unarmed strikes count; what asks something of a weapon never is for them. */
    private val AttackFilter.isForUnarmed: Boolean
        get() = unarmed && melee && !finesseOrRanged && !heavy && !magic && !pactWeapon

    /** The extra damage of attacks with [ability] whose filter [applies]. */
    private fun extrasOf(
        ability: Ability,
        applies: (AttackFilter) -> Boolean,
    ): List<AttackExtra> =
        extras
            .filter { (_, extra) -> extra.attacks.ability in setOf(null, ability) && applies(extra.attacks) }
            .map { (feature, extra) ->
                AttackExtra(
                    name = extra.name,
                    feature = feature,
                    dice = extra.dice,
                    bonus = extra.bonus + (extra.ability?.let { maxOf(extra.abilityMinimum, mod(it)) } ?: 0),
                    damageTypes = extra.damageTypes,
                    use = extra.use,
                    attackBonus = extra.attackBonus,
                    slotDice = extra.slotDice,
                )
            }

    /**
     * Str for melee, Dex for ranged, the better of the two for finesse and monk weapons; one of [others], or the one
     * a feature allows with magic weapons, if it is better still.
     */
    private fun abilityOf(
        weapon: Weapon,
        dexterityToo: Boolean,
        others: Set<Ability>,
    ): Ability {
        val usual =
            when {
                WeaponProperty.Finesse in weapon.properties || (dexterityToo && !weapon.ranged) -> betterOfBoth()
                weapon.ranged -> Ability.Dexterity
                else -> Ability.Strength
            }
        val withMagic = if (weapon.magic) magicWeaponAbilities else emptyList()
        // The first of equals: the usual one.
        return (listOf(usual) + others + withMagic).maxBy(mod)
    }

    private fun betterOfBoth(): Ability =
        if (mod(Ability.Dexterity) > mod(Ability.Strength)) Ability.Dexterity else Ability.Strength

    /**
     * 2014: shortswords and simple melee weapons without the two-handed or heavy property. 2024: simple melee
     * weapons, and martial melee weapons with the light property.
     */
    private fun isMonkWeapon(weapon: Weapon): Boolean {
        if (weapon.kind in monkWeapons) return true
        if (weapon.ranged) return false
        val simple = weapon.category == WeaponCategory.Simple
        return when (resolution.edition) {
            RulesEdition.Edition2014 -> {
                weapon.kind == "shortsword" ||
                    (simple && weapon.properties.none { it == WeaponProperty.TwoHanded || it == WeaponProperty.Heavy })
            }

            RulesEdition.Edition2024 -> {
                simple || WeaponProperty.Light in weapon.properties
            }
        }
    }

    /**
     * Anybody can strike for 1 + Strength (both editions); the attack is listed for those with Martial Arts, a
     * larger die or a bonus for it.
     */
    private fun unarmedStrike(): WeaponAttack? {
        val dice = modifiers.filterIsInstance<RuleModifier.UnarmedStrikeDie>()
        val bonuses =
            modifiers.filterIsInstance<RuleModifier.WeaponBonus>().filter { it.scope == WeaponScope.UnarmedStrike }
        if (!isMonk && dice.isEmpty() && bonuses.isEmpty()) return null
        val best = dice.maxByOrNull { it.die }
        val ability = if (martialArts != null) betterOfBoth() else Ability.Strength
        val type = best?.takeIf { it.die > (martialArts ?: 0) }?.damageType ?: "bludgeoning"
        val die = maxOf(best?.die ?: 0, martialArts ?: 0)
        val attackParts =
            mapOf(
                BonusSource.Ability to mod(ability),
                BonusSource.Proficiency to proficiencyBonus,
                BonusSource.Feature to bonuses.sumOf { it.attack },
            )
        val damageParts =
            mapOf(
                BonusSource.Ability to mod(ability),
                BonusSource.Feature to bonuses.sumOf { it.damage } + meleeDamage,
            )
        return WeaponAttack(
            weaponId = WeaponAttack.UNARMED_STRIKE,
            ability = ability,
            proficient = true,
            attackBonus = attackParts.values.sum(),
            damage = if (die == 0) "1" else "1d$die",
            damageBonus = damageParts.values.sum(),
            damageType = type,
            attacksPerAction = attacksPerAction.filterNot { it.pactWeapon }.maxOfOrNull { it.attacks } ?: 1,
            extras = extrasOf(ability) { it.isForUnarmed },
            attackParts = attackParts.filterValues { it != 0 },
            damageParts = damageParts.filterValues { it != 0 },
        )
    }

    private val meleeDamage =
        modifiers
            .filterIsInstance<RuleModifier.WeaponBonus>()
            .filter { it.scope == WeaponScope.Melee }
            .sumOf { it.damage }

    private class Bonus(
        val attack: Int,
        val damage: Int,
    )

    private fun bonusesFor(weapon: Weapon): Bonus {
        val applicable =
            modifiers.filterIsInstance<RuleModifier.WeaponBonus>().filter { bonus ->
                when (val scope = bonus.scope) {
                    WeaponScope.Melee -> !weapon.ranged
                    WeaponScope.Ranged -> weapon.ranged
                    WeaponScope.UnarmedStrike -> false
                    is WeaponScope.Kinds -> weapon.kind in scope.kinds
                }
            }
        return Bonus(applicable.sumOf { it.attack }, applicable.sumOf { it.damage })
    }

    /** [dice], or one die of [die] sides if that is larger on average. */
    private fun larger(
        dice: String,
        die: Int?,
    ): String {
        if (die == null) return dice
        return if ((die + 1) / 2.0 > averageOf(dice)) "1d$die" else dice
    }

    /** The average of `2d6`; 0 for what is no dice. */
    private fun averageOf(dice: String): Double {
        val count = dice.substringBefore('d').toIntOrNull()
        val sides = dice.substringAfter('d', "").toIntOrNull()
        return if (count != null && sides != null) count * (sides + 1) / 2.0 else 0.0
    }

    private inline fun <reified T : RuleModifier> sumOf(amount: (T) -> Int): Int =
        modifiers.filterIsInstance<T>().sumOf(amount)

    private companion object {
        const val POLEARM_DIE = "1d4"
    }
}
