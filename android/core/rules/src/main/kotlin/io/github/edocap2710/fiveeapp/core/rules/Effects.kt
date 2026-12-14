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
)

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
    val MONK_UNARMORED_DEFENSE = FeatureId("monk:unarmored-defense")
    val MONK_UNARMORED_MOVEMENT = FeatureId("monk:unarmored-movement")
    val SORCERER_DRACONIC_RESILIENCE = FeatureId("sorcerer:draconic-resilience")
    val FIGHTING_STYLE_ARCHERY = FeatureId("fighting-style:archery")
    val FIGHTING_STYLE_DEFENSE = FeatureId("fighting-style:defense")
    val FEAT_ALERT = FeatureId("feat:alert")
    val FEAT_MEDIUM_ARMOR_MASTER = FeatureId("feat:medium-armor-master")
    val FEAT_MOBILE = FeatureId("feat:mobile")
    val FEAT_OBSERVANT = FeatureId("feat:observant")
    val FEAT_SPEEDY = FeatureId("feat:speedy")
    val FEAT_TOUGH = FeatureId("feat:tough")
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
