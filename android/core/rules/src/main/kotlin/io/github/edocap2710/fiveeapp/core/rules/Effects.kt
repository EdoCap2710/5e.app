package io.github.edocap2710.fiveeapp.core.rules

/** What an effect may look at when it decides its modifiers. */
data class EffectContext(
    val edition: RulesEdition,
    val characterLevel: Int,
    /** Levels in the class that granted the feature; 0 for features not granted by a class. */
    val sourceClassLevel: Int,
    val proficiencyBonus: Int,
    val armor: Armor?,
    val shield: Shield?,
    /** A melee weapon is held in the other hand. */
    val offHandMelee: Boolean = false,
)

/** Which weapons a bonus is for. */
sealed interface WeaponScope {
    data object Melee : WeaponScope

    data object Ranged : WeaponScope

    data object UnarmedStrike : WeaponScope

    /** The [Weapon.kind]s of [kinds]. */
    data class Kinds(
        val kinds: Set<String>,
    ) : WeaponScope
}

/** Which spells a bonus is for; nothing given means all of them. */
data class SpellScope(
    /** Lowercase names of the classes whose spells it is for; spells that come from no class are then left out. */
    val classes: Set<String> = emptySet(),
    val ability: Ability? = null,
) {
    companion object {
        val All = SpellScope()
    }
}

/** A numeric change a feature makes to the computed sheet. */
sealed interface RuleModifier {
    /** An alternative AC calculation: [base] + the modifiers of [abilities]; only the best calculation counts. */
    data class ArmorClassFormula(
        val base: Int,
        val abilities: List<Ability>,
        val allowsShield: Boolean,
    ) : RuleModifier

    data class ArmorClassBonus(
        val amount: Int,
    ) : RuleModifier

    data class MaxHitPointsBonus(
        val amount: Int,
    ) : RuleModifier

    data class InitiativeBonus(
        val amount: Int,
    ) : RuleModifier

    data class SpeedBonus(
        val amount: Int,
    ) : RuleModifier

    data class PassiveBonus(
        val skill: Skill,
        val amount: Int,
    ) : RuleModifier

    /** Half the proficiency bonus on checks of [abilities] that do not already add it. */
    data class HalfProficiency(
        val abilities: Set<Ability>,
        val roundUp: Boolean,
        val appliesToInitiative: Boolean,
    ) : RuleModifier

    /** Medium armour adds up to [cap] Dexterity modifier instead of its own cap. */
    data class MediumArmorDexterityCap(
        val cap: Int,
    ) : RuleModifier

    data class RangedAttackBonus(
        val amount: Int,
    ) : RuleModifier

    /** A bonus to the attack and damage rolls of some weapons, on top of their own magic. */
    data class WeaponBonus(
        val scope: WeaponScope,
        val attack: Int = 0,
        val damage: Int = 0,
    ) : RuleModifier

    /** Proficiency with the weapons of [kinds] ([Weapon.kind]). */
    data class WeaponTraining(
        val kinds: Set<String>,
    ) : RuleModifier

    /** A bonus to damage with a melee weapon held in one hand and no weapon in the other. */
    data class OneHandedDamageBonus(
        val amount: Int,
    ) : RuleModifier

    /** A bonus to damage with thrown weapons. */
    data class ThrownDamageBonus(
        val amount: Int,
    ) : RuleModifier

    /** The extra attack of two-weapon fighting adds the ability modifier to its damage. */
    data object OffHandAbilityDamage : RuleModifier

    /**
     * A monk's Martial Arts: unarmed strikes and monk weapons use Dexterity if it is better, and a d[die] if it
     * is larger than their own. A null [die] is a monk in armour or with a shield, who has none of it.
     */
    data class MartialArts(
        val die: Int?,
    ) : RuleModifier

    /** The weapons of [kinds] ([Weapon.kind]) are monk weapons too: a kensei's, or a Dedicated Weapon. */
    data class MonkWeapons(
        val kinds: Set<String>,
    ) : RuleModifier

    /** Unarmed strikes deal a d[die] of [damageType] damage. */
    data class UnarmedStrikeDie(
        val die: Int,
        val damageType: String = "bludgeoning",
    ) : RuleModifier

    /** Raises a score by [amount], up to [maximum] if there is one. */
    data class AbilityScoreBonus(
        val ability: Ability,
        val amount: Int,
        val maximum: Int?,
    ) : RuleModifier

    /** The score is [score], unless it is higher without this. */
    data class AbilityScoreSet(
        val ability: Ability,
        val score: Int,
    ) : RuleModifier

    data class ProficiencyBonusIncrease(
        val amount: Int,
    ) : RuleModifier

    data class SavingThrowBonus(
        val amount: Int,
        val abilities: Set<Ability> = Ability.entries.toSet(),
    ) : RuleModifier

    /** A bonus to every ability check: skills, passive scores and initiative too. */
    data class AbilityCheckBonus(
        val amount: Int,
    ) : RuleModifier

    data class SpellAttackBonus(
        val amount: Int,
        val scope: SpellScope = SpellScope.All,
    ) : RuleModifier

    data class SpellSaveDcBonus(
        val amount: Int,
        val scope: SpellScope = SpellScope.All,
    ) : RuleModifier

    /** The walking speed is [feet], unless it is higher without this. */
    data class SpeedSet(
        val feet: Int,
    ) : RuleModifier

    /** The character can be attuned to [items] magic items. */
    data class AttunementLimit(
        val items: Int,
    ) : RuleModifier

    /** Heavy armour's Strength requirement does not reduce speed. */
    data object IgnoreHeavyArmorSpeedPenalty : RuleModifier

    /** Counts as one size larger for carrying capacity. */
    data object CountsAsLargerForCarrying : RuleModifier
}

/** The effect of a feature on computed numbers; it returns nothing when its conditions are not met. */
fun interface FeatureEffect {
    fun modifiers(context: EffectContext): List<RuleModifier>
}

/**
 * Registry ids of the features whose effect is computed. The rules data maps its entries onto these
 * ids; a feature missing from the registry is text only and its numbers can be overridden by hand.
 */
object FeatureIds {
    val BARBARIAN_UNARMORED_DEFENSE = FeatureId("barbarian:unarmored-defense")
    val BARBARIAN_FAST_MOVEMENT = FeatureId("barbarian:fast-movement")
    val BARD_JACK_OF_ALL_TRADES = FeatureId("bard:jack-of-all-trades")
    val FIGHTER_REMARKABLE_ATHLETE = FeatureId("fighter:remarkable-athlete")
    val MONK_MARTIAL_ARTS = FeatureId("monk:martial-arts")
    val MONK_UNARMORED_DEFENSE = FeatureId("monk:unarmored-defense")
    val MONK_UNARMORED_MOVEMENT = FeatureId("monk:unarmored-movement")
    val SORCERER_DRACONIC_RESILIENCE = FeatureId("sorcerer:draconic-resilience")
    val FIGHTING_STYLE_ARCHERY = FeatureId("fighting-style:archery")
    val FIGHTING_STYLE_DEFENSE = FeatureId("fighting-style:defense")
    val FIGHTING_STYLE_DUELING = FeatureId("fighting-style:dueling")
    val FIGHTING_STYLE_THROWN_WEAPONS = FeatureId("fighting-style:thrown-weapon-fighting")
    val FIGHTING_STYLE_TWO_WEAPONS = FeatureId("fighting-style:two-weapon-fighting")
    val FIGHTING_STYLE_UNARMED = FeatureId("fighting-style:unarmed-fighting")
    val FEAT_ALERT = FeatureId("feat:alert")
    val FEAT_DUAL_WIELDER = FeatureId("feat:dual-wielder")
    val FEAT_MEDIUM_ARMOR_MASTER = FeatureId("feat:medium-armor-master")
    val FEAT_MOBILE = FeatureId("feat:mobile")
    val FEAT_OBSERVANT = FeatureId("feat:observant")
    val FEAT_SPEEDY = FeatureId("feat:speedy")
    val FEAT_TAVERN_BRAWLER = FeatureId("feat:tavern-brawler")
    val FEAT_TOUGH = FeatureId("feat:tough")
    val ATTUNE_TO_FOUR = FeatureId("attunement:4")
    val ATTUNE_TO_FIVE = FeatureId("attunement:5")
    val ATTUNE_TO_SIX = FeatureId("attunement:6")
    val SPECIES_DWARVEN_TOUGHNESS = FeatureId("species:dwarven-toughness")
    val SPECIES_DWARF_HEAVY_ARMOR_SPEED = FeatureId("species:dwarf-heavy-armor-speed")
    val SPECIES_POWERFUL_BUILD = FeatureId("species:powerful-build")
}

/** The curated effects of common features, for both editions. Extend by adding entries to [registry]. */
object CuratedEffects {
    val registry: Map<FeatureId, FeatureEffect> =
        mapOf(
            // Both editions: 10 + Dex + Con without armour; a shield still counts.
            FeatureIds.BARBARIAN_UNARMORED_DEFENSE to
                FeatureEffect { context ->
                    listOfNotNull(
                        unarmoredFormula(context, Ability.Constitution, allowsShield = true),
                    )
                },
            // Both editions: +10 ft (gained at barbarian level 5) unless in heavy armour.
            FeatureIds.BARBARIAN_FAST_MOVEMENT to
                FeatureEffect { context ->
                    if (context.armor?.category == ArmorCategory.Heavy) {
                        emptyList()
                    } else {
                        listOf(RuleModifier.SpeedBonus(10))
                    }
                },
            // 2014: half proficiency (rounded down) on any ability check without it, initiative included.
            // 2024: only on skill checks, so initiative is unaffected.
            FeatureIds.BARD_JACK_OF_ALL_TRADES to
                FeatureEffect { context ->
                    listOf(
                        RuleModifier.HalfProficiency(
                            abilities = Ability.entries.toSet(),
                            roundUp = false,
                            appliesToInitiative = context.edition == RulesEdition.Edition2014,
                        ),
                    )
                },
            // 2014: half proficiency rounded up on Str, Dex and Con checks without it (initiative included).
            // 2024: advantage on initiative and Athletics instead, which changes no number.
            FeatureIds.FIGHTER_REMARKABLE_ATHLETE to
                FeatureEffect { context ->
                    when (context.edition) {
                        RulesEdition.Edition2014 -> {
                            listOf(
                                RuleModifier.HalfProficiency(
                                    abilities = setOf(Ability.Strength, Ability.Dexterity, Ability.Constitution),
                                    roundUp = true,
                                    appliesToInitiative = true,
                                ),
                            )
                        }

                        RulesEdition.Edition2024 -> {
                            emptyList()
                        }
                    }
                },
            // Both editions: 10 + Dex + Wis with neither armour nor shield.
            FeatureIds.MONK_UNARMORED_DEFENSE to
                FeatureEffect { context ->
                    if (context.shield != null) {
                        emptyList()
                    } else {
                        listOfNotNull(unarmoredFormula(context, Ability.Wisdom, allowsShield = false))
                    }
                },
            // Both editions: +10 ft at monk level 2, rising by 5 ft at 6, 10, 14 and 18, with neither armour nor shield.
            FeatureIds.MONK_UNARMORED_MOVEMENT to
                FeatureEffect { context ->
                    if (context.armor != null || context.shield != null || context.sourceClassLevel < 2) {
                        emptyList()
                    } else {
                        listOf(RuleModifier.SpeedBonus(10 + 5 * ((context.sourceClassLevel - 2) / 4)))
                    }
                },
            // 2014: +1 HP per sorcerer level, unarmoured AC 13 + Dex.
            // 2024 (subclass level 3): +3 HP then +1 per sorcerer level, i.e. also one per level; AC 10 + Dex + Cha.
            FeatureIds.SORCERER_DRACONIC_RESILIENCE to
                FeatureEffect { context ->
                    val formula =
                        when (context.edition) {
                            RulesEdition.Edition2014 -> {
                                RuleModifier.ArmorClassFormula(13, listOf(Ability.Dexterity), allowsShield = true)
                            }

                            RulesEdition.Edition2024 -> {
                                RuleModifier.ArmorClassFormula(
                                    10,
                                    listOf(Ability.Dexterity, Ability.Charisma),
                                    allowsShield = true,
                                )
                            }
                        }
                    listOfNotNull(
                        RuleModifier.MaxHitPointsBonus(context.sourceClassLevel),
                        formula.takeIf { context.armor == null },
                    )
                },
            // Both editions: +2 to attack rolls with ranged weapons.
            FeatureIds.FIGHTING_STYLE_ARCHERY to FeatureEffect { listOf(RuleModifier.RangedAttackBonus(2)) },
            // Both editions: +1 AC while wearing armour.
            FeatureIds.FIGHTING_STYLE_DEFENSE to
                FeatureEffect { context ->
                    if (context.armor == null) emptyList() else listOf(RuleModifier.ArmorClassBonus(1))
                },
            // Both editions: +2 damage with a melee weapon in one hand and no other weapon.
            FeatureIds.FIGHTING_STYLE_DUELING to FeatureEffect { listOf(RuleModifier.OneHandedDamageBonus(2)) },
            // Both editions: +2 damage on a ranged attack with a thrown weapon.
            FeatureIds.FIGHTING_STYLE_THROWN_WEAPONS to FeatureEffect { listOf(RuleModifier.ThrownDamageBonus(2)) },
            // Both editions: the ability modifier on the damage of the second weapon.
            FeatureIds.FIGHTING_STYLE_TWO_WEAPONS to FeatureEffect { listOf(RuleModifier.OffHandAbilityDamage) },
            // Both editions: unarmed strikes deal 1d6, or 1d8 without weapons or a shield in hand. The shield is
            // what stays in hand; a weapon is put away to strike without it.
            FeatureIds.FIGHTING_STYLE_UNARMED to
                FeatureEffect { context ->
                    listOf(RuleModifier.UnarmedStrikeDie(if (context.shield == null) 8 else 6))
                },
            // The die of the Monk table: d4, d6, d8, d10 in 2014 and one size more in 2024, growing at levels 5,
            // 11 and 17. Only without armour and shield.
            FeatureIds.MONK_MARTIAL_ARTS to
                FeatureEffect { context ->
                    if (context.armor != null || context.shield != null) {
                        listOf(RuleModifier.MartialArts(null))
                    } else {
                        val first = if (context.edition == RulesEdition.Edition2014) 4 else 6
                        val growth = listOf(5, 11, 17).count { context.sourceClassLevel >= it }
                        listOf(RuleModifier.MartialArts(first + 2 * growth))
                    }
                },
            // 2014: +1 AC with a melee weapon in each hand. The 2024 feat gives no bonus.
            FeatureIds.FEAT_DUAL_WIELDER to
                FeatureEffect { context ->
                    if (context.edition == RulesEdition.Edition2014 && context.offHandMelee) {
                        listOf(RuleModifier.ArmorClassBonus(1))
                    } else {
                        emptyList()
                    }
                },
            // Both editions: unarmed strikes deal 1d4.
            FeatureIds.FEAT_TAVERN_BRAWLER to FeatureEffect { listOf(RuleModifier.UnarmedStrikeDie(4)) },
            // Artificer (Magic Item Adept, Savant, Master) and 2024 Thief (Use Magic Device).
            FeatureIds.ATTUNE_TO_FOUR to FeatureEffect { listOf(RuleModifier.AttunementLimit(4)) },
            FeatureIds.ATTUNE_TO_FIVE to FeatureEffect { listOf(RuleModifier.AttunementLimit(5)) },
            FeatureIds.ATTUNE_TO_SIX to FeatureEffect { listOf(RuleModifier.AttunementLimit(6)) },
            // 2014: +5 initiative. 2024: add the proficiency bonus to initiative.
            FeatureIds.FEAT_ALERT to
                FeatureEffect { context ->
                    val bonus =
                        when (context.edition) {
                            RulesEdition.Edition2014 -> 5
                            RulesEdition.Edition2024 -> context.proficiencyBonus
                        }
                    listOf(RuleModifier.InitiativeBonus(bonus))
                },
            // 2014: medium armour adds up to +3 Dexterity.
            FeatureIds.FEAT_MEDIUM_ARMOR_MASTER to FeatureEffect { listOf(RuleModifier.MediumArmorDexterityCap(3)) },
            // 2014: +10 ft speed.
            FeatureIds.FEAT_MOBILE to FeatureEffect { listOf(RuleModifier.SpeedBonus(10)) },
            // 2014: +5 passive Perception and Investigation. The 2024 feat grants a proficiency choice instead.
            FeatureIds.FEAT_OBSERVANT to
                FeatureEffect { context ->
                    when (context.edition) {
                        RulesEdition.Edition2014 -> {
                            listOf(
                                RuleModifier.PassiveBonus(Skill.Perception, 5),
                                RuleModifier.PassiveBonus(Skill.Investigation, 5),
                            )
                        }

                        RulesEdition.Edition2024 -> {
                            emptyList()
                        }
                    }
                },
            // 2024: +10 ft speed.
            FeatureIds.FEAT_SPEEDY to FeatureEffect { listOf(RuleModifier.SpeedBonus(10)) },
            // Both editions: +2 HP per character level.
            FeatureIds.FEAT_TOUGH to
                FeatureEffect { context -> listOf(RuleModifier.MaxHitPointsBonus(2 * context.characterLevel)) },
            // Both editions (hill dwarf in 2014, dwarf in 2024): +1 HP per character level.
            FeatureIds.SPECIES_DWARVEN_TOUGHNESS to
                FeatureEffect { context -> listOf(RuleModifier.MaxHitPointsBonus(context.characterLevel)) },
            // 2014 dwarf: speed is not reduced by heavy armour.
            FeatureIds.SPECIES_DWARF_HEAVY_ARMOR_SPEED to
                FeatureEffect { listOf(RuleModifier.IgnoreHeavyArmorSpeedPenalty) },
            // Both editions: counts as one size larger for carrying capacity.
            FeatureIds.SPECIES_POWERFUL_BUILD to FeatureEffect { listOf(RuleModifier.CountsAsLargerForCarrying) },
        )

    private fun unarmoredFormula(
        context: EffectContext,
        secondAbility: Ability,
        allowsShield: Boolean,
    ): RuleModifier.ArmorClassFormula? =
        if (context.armor != null) {
            null
        } else {
            RuleModifier.ArmorClassFormula(10, listOf(Ability.Dexterity, secondAbility), allowsShield)
        }
}
