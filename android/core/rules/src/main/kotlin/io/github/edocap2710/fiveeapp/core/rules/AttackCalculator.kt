package io.github.edocap2710.fiveeapp.core.rules

/**
 * The attacks with the weapons in use, then the unarmed strike of who has something to gain from it. Every
 * weapon in use is one the character may draw, so nothing here supposes that all are held at once; a weapon
 * marked as held in the off hand is the exception, as two-weapon fighting is about exactly that.
 */
internal class AttackCalculator(
    private val resolution: Resolution,
    private val modifiers: List<RuleModifier>,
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
        return WeaponBonds(grips).attacks() + listOfNotNull(unarmedStrike())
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
            )
        }

        private fun worth(attack: WeaponAttack): Double =
            attack.attackBonus + averageOf(attack.damage) + attack.damageBonus
    }

    private fun isProficient(weapon: Weapon): Boolean =
        weapon.kind in training || resolution.weaponProficiencies.any { it.covers(weapon) }

    /** [abilities] can be used instead of Strength or Dexterity; [trained] makes the character proficient. */
    private fun weaponAttack(
        grip: Grip,
        abilities: Set<Ability> = emptySet(),
        trained: Boolean = false,
    ): WeaponAttack {
        val (held, offHand) = grip
        val weapon = held.weapon
        val properties = weapon.properties
        val monkDie = martialArts?.takeIf { isMonkWeapon(weapon) }
        val ability = abilityOf(weapon, dexterityToo = monkDie != null, abilities)
        val proficient = trained || isProficient(weapon)
        val bonus = bonusesFor(weapon)
        val attack =
            mod(ability) + (if (proficient) proficiencyBonus else 0) + weapon.magicBonus + bonus.attack +
                if (weapon.ranged) sumOf<RuleModifier.RangedAttackBonus> { it.amount } else 0

        // The extra attack adds no ability modifier unless it is negative.
        val addsAbility = !offHand || RuleModifier.OffHandAbilityDamage in modifiers
        val damage = (if (addsAbility) mod(ability) else minOf(0, mod(ability))) + weapon.damageBonus + bonus.damage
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
        return WeaponAttack(
            weaponId = WeaponAttack.UNARMED_STRIKE,
            ability = ability,
            proficient = true,
            attackBonus = mod(ability) + proficiencyBonus + bonuses.sumOf { it.attack },
            damage = if (die == 0) "1" else "1d$die",
            damageBonus = mod(ability) + bonuses.sumOf { it.damage } + meleeDamage,
            damageType = type,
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
}
