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
    /** What the player picked for the feature itself ("Thaumaturge"). */
    val picks: Set<String> = emptySet(),
    /** The level of the Pact Magic slots, 0 without them. */
    val pactSlotLevel: Int = 0,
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

/** The weapons a character can bond with, one at a time. */
enum class BondableWeapons {
    /** Any weapon the character is proficient with, without the two-handed property (Hex Warrior). */
    OneHanded,

    /** A melee weapon, which may stand for a conjured one, or a magic weapon (Pact of the Blade). */
    Pact,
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

    /**
     * Unarmored Defense: without armour, 10 + Dexterity + [ability]. In 2014 a character that has it cannot gain it
     * again from another class.
     */
    data class UnarmoredDefense(
        val ability: Ability,
        /** False if it is lost with a shield in hand. */
        val allowsShield: Boolean,
    ) : RuleModifier

    /** Armour gives this body nothing. */
    data object NoArmorBenefit : RuleModifier

    data class ArmorClassBonus(
        val amount: Int,
    ) : RuleModifier

    data class MaxHitPointsBonus(
        val amount: Int,
    ) : RuleModifier

    data class InitiativeBonus(
        val amount: Int,
    ) : RuleModifier

    /** The modifier of [ability] can be added to initiative. */
    data class InitiativeAbility(
        val ability: Ability,
    ) : RuleModifier

    /** A bonus to the walking speed and, as far as the character has them, to the speeds of [modes]. */
    data class SpeedBonus(
        val amount: Int,
        val modes: Set<SpeedMode> = SpeedMode.entries.toSet(),
    ) : RuleModifier

    /** A speed of [feet], or one equal to the walking speed if null; the best of several counts. */
    data class SpecialSpeed(
        val mode: SpeedMode,
        val feet: Int? = null,
    ) : RuleModifier

    data class PassiveBonus(
        val skill: Skill,
        val amount: Int,
    ) : RuleModifier

    /** Adds the modifier of [ability], at least [minimum], to checks with [skills]. */
    data class AbilityToSkills(
        val skills: Set<Skill>,
        val ability: Ability,
        val minimum: Int,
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

    /** Attacks with magic weapons can use [ability] instead of Strength or Dexterity. */
    data class MagicWeaponAbility(
        val ability: Ability,
    ) : RuleModifier

    /** The attacks with one weapon of [weapons] can use [ability], if given, instead of Strength or Dexterity. */
    data class WeaponBond(
        val weapons: BondableWeapons,
        val ability: Ability? = null,
    ) : RuleModifier

    /** The pact weapon can use [ability] too. */
    data class PactWeaponAbility(
        val ability: Ability,
    ) : RuleModifier

    /** The pact weapon can be of the ranged [kinds] too and, without a bonus of its own, has one of [bonus]. */
    data class PactWeaponImprovement(
        val kinds: Set<String>,
        val bonus: Int,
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

    /** Damage on top of a weapon's own with the attacks of [attacks]. */
    data class ExtraDamage(
        /** What the rules call it; the same name twice counts once. */
        val name: String,
        val dice: String? = null,
        val bonus: Int = 0,
        /** Its modifier, at least [abilityMinimum], adds to [bonus]. */
        val ability: Ability? = null,
        val abilityMinimum: Int = Int.MIN_VALUE,
        /** More than one is the player's choice; none is the weapon's own type. */
        val damageTypes: List<String> = emptyList(),
        val use: ExtraUse = ExtraUse.EveryHit,
        val attacks: AttackFilter = AttackFilter(),
        /** What using it adds to the attack roll. */
        val attackBonus: Int = 0,
        val slotDice: SlotDice? = null,
    ) : RuleModifier

    /** The Attack action has [attacks] attacks, or only those with the [pactWeapon]; the most of several counts. */
    data class AttacksPerAction(
        val attacks: Int,
        val pactWeapon: Boolean = false,
    ) : RuleModifier

    /** A bonus action strikes with the other end of a polearm for a d4. */
    data object PolearmStrike : RuleModifier

    /** The loading property does not limit the attacks with crossbows, or with all other weapons. */
    data class IgnoreLoading(
        val crossbows: Boolean,
    ) : RuleModifier

    /** Two-weapon fighting works with one-handed melee weapons that are not light. */
    data object DualWielding : RuleModifier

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
    val EXTRA_ATTACK = FeatureId("extra-attack")
    val ARTIFICER_ARCANE_JOLT = FeatureId("artificer:arcane-jolt")
    val BARBARIAN_BRUTAL_STRIKE = FeatureId("barbarian:brutal-strike")
    val BARBARIAN_DIVINE_FURY = FeatureId("barbarian:divine-fury")
    val BARBARIAN_ELEMENTAL_CLEAVER = FeatureId("barbarian:elemental-cleaver")
    val BARBARIAN_FRENZY = FeatureId("barbarian:frenzy")
    val BARBARIAN_RAGE = FeatureId("barbarian:rage")
    val BARD_BLADE_FLOURISH = FeatureId("bard:blade-flourish")
    val BARD_PSYCHIC_BLADES = FeatureId("bard:psychic-blades")
    val CLERIC_BLESSED_STRIKES = FeatureId("cleric:blessed-strikes")
    val DRUID_ELEMENTAL_FURY = FeatureId("druid:elemental-fury")
    val DRUID_SYMBIOTIC_ENTITY = FeatureId("druid:symbiotic-entity")
    val FIGHTER_COMBAT_SUPERIORITY = FeatureId("fighter:combat-superiority")
    val FIGHTER_EXTRA_ATTACK = FeatureId("fighter:extra-attack")
    val FIGHTER_GIANTS_MIGHT = FeatureId("fighter:giants-might")
    val FIGHTER_PSIONIC_STRIKE = FeatureId("fighter:psionic-strike")
    val PALADIN_DIVINE_SMITE = FeatureId("paladin:divine-smite")
    val PALADIN_RADIANT_STRIKES = FeatureId("paladin:radiant-strikes")
    val RANGER_COLOSSUS_SLAYER = FeatureId("ranger:colossus-slayer")
    val RANGER_DREAD_AMBUSHER = FeatureId("ranger:dread-ambusher")
    val RANGER_DREADFUL_STRIKE = FeatureId("ranger:dreadful-strike")
    val RANGER_DREADFUL_STRIKES = FeatureId("ranger:dreadful-strikes")
    val RANGER_FAVORED_FOE = FeatureId("ranger:favored-foe")
    val RANGER_GATHERED_SWARM = FeatureId("ranger:gathered-swarm")
    val RANGER_PLANAR_WARRIOR = FeatureId("ranger:planar-warrior")
    val RANGER_POLAR_STRIKES = FeatureId("ranger:polar-strikes")
    val RANGER_SLAYERS_PREY = FeatureId("ranger:slayers-prey")
    val ROGUE_ASSASSINATE = FeatureId("rogue:assassinate")
    val ROGUE_SNEAK_ATTACK = FeatureId("rogue:sneak-attack")
    val WARLOCK_DEVOURING_BLADE = FeatureId("warlock:devouring-blade")
    val WARLOCK_ELDRITCH_SMITE = FeatureId("warlock:eldritch-smite")
    val WARLOCK_GENIES_WRATH = FeatureId("warlock:genies-wrath")
    val WARLOCK_LIFEDRINKER = FeatureId("warlock:lifedrinker")
    val WARLOCK_THIRSTING_BLADE = FeatureId("warlock:thirsting-blade")
    val BARBARIAN_UNARMORED_DEFENSE = FeatureId("barbarian:unarmored-defense")
    val BARBARIAN_FAST_MOVEMENT = FeatureId("barbarian:fast-movement")
    val BARD_JACK_OF_ALL_TRADES = FeatureId("bard:jack-of-all-trades")
    val ARTIFICER_BATTLE_READY = FeatureId("artificer:battle-ready")
    val BARBARIAN_ASPECT_OF_THE_WILDS = FeatureId("barbarian:aspect-of-the-wilds")
    val BARBARIAN_PRIMAL_CHAMPION = FeatureId("barbarian:primal-champion")
    val BARBARIAN_STORM_HERALD = FeatureId("barbarian:storm-herald")
    val BARD_DANCE_UNARMORED_DEFENSE = FeatureId("bard:dance-unarmored-defense")
    val CLERIC_DIVINE_ORDER = FeatureId("cleric:divine-order")
    val DRUID_AQUATIC_AFFINITY = FeatureId("druid:aquatic-affinity")
    val DRUID_PRIMAL_ORDER = FeatureId("druid:primal-order")
    val FIGHTER_REMARKABLE_ATHLETE = FeatureId("fighter:remarkable-athlete")
    val MONK_BODY_AND_MIND = FeatureId("monk:body-and-mind")
    val MONK_MARTIAL_ARTS = FeatureId("monk:martial-arts")
    val MONK_UNARMORED_DEFENSE = FeatureId("monk:unarmored-defense")
    val MONK_UNARMORED_MOVEMENT = FeatureId("monk:unarmored-movement")
    val PALADIN_AURA_OF_ALACRITY = FeatureId("paladin:aura-of-alacrity")
    val RANGER_DEFT_EXPLORER_ROVING = FeatureId("ranger:deft-explorer-roving")
    val RANGER_ROVING = FeatureId("ranger:roving")
    val ROGUE_SECOND_STORY_WORK = FeatureId("rogue:second-story-work")
    val ROGUE_SUPERIOR_MOBILITY = FeatureId("rogue:superior-mobility")
    val SORCERER_WIND_SOUL = FeatureId("sorcerer:wind-soul")
    val WARLOCK_GIFT_OF_THE_DEPTHS = FeatureId("warlock:gift-of-the-depths")
    val WARLOCK_GIFT_OF_THE_SEA = FeatureId("warlock:gift-of-the-sea")
    val WARLOCK_HEX_WARRIOR = FeatureId("warlock:hex-warrior")
    val WARLOCK_IMPROVED_PACT_WEAPON = FeatureId("warlock:improved-pact-weapon")
    val WARLOCK_PACT_OF_THE_BLADE = FeatureId("warlock:pact-of-the-blade")
    val SORCERER_DRACONIC_RESILIENCE = FeatureId("sorcerer:draconic-resilience")
    val FIGHTING_STYLE_ARCHERY = FeatureId("fighting-style:archery")
    val FIGHTING_STYLE_DEFENSE = FeatureId("fighting-style:defense")
    val FIGHTING_STYLE_DUELING = FeatureId("fighting-style:dueling")
    val FIGHTING_STYLE_THROWN_WEAPONS = FeatureId("fighting-style:thrown-weapon-fighting")
    val FIGHTING_STYLE_TWO_WEAPONS = FeatureId("fighting-style:two-weapon-fighting")
    val FIGHTING_STYLE_UNARMED = FeatureId("fighting-style:unarmed-fighting")
    val FEAT_ALERT = FeatureId("feat:alert")
    val FEAT_ATHLETE = FeatureId("feat:athlete")
    val FEAT_BOON_OF_SPEED = FeatureId("feat:boon-of-speed")
    val FEAT_CHILD_OF_THE_SEA = FeatureId("feat:child-of-the-sea")
    val FEAT_CHARGER = FeatureId("feat:charger")
    val FEAT_CROSSBOW_EXPERT = FeatureId("feat:crossbow-expert")
    val FEAT_GREAT_WEAPON_MASTER = FeatureId("feat:great-weapon-master")
    val FEAT_GUNNER = FeatureId("feat:gunner")
    val FEAT_POLEARM_MASTER = FeatureId("feat:polearm-master")
    val FEAT_SHARPSHOOTER = FeatureId("feat:sharpshooter")
    val FEAT_DUAL_WIELDER = FeatureId("feat:dual-wielder")
    val FEAT_MARK_OF_PASSAGE = FeatureId("feat:mark-of-passage")
    val FEAT_MEDIUM_ARMOR_MASTER = FeatureId("feat:medium-armor-master")
    val FEAT_MOBILE = FeatureId("feat:mobile")
    val FEAT_OBSERVANT = FeatureId("feat:observant")
    val FEAT_SPEEDY = FeatureId("feat:speedy")
    val FEAT_SQUAT_NIMBLENESS = FeatureId("feat:squat-nimbleness")
    val FEAT_TAVERN_BRAWLER = FeatureId("feat:tavern-brawler")
    val FEAT_TOUGH = FeatureId("feat:tough")
    val FEAT_TRANSMUTED_ANATOMY = FeatureId("feat:transmuted-anatomy")
    val ATTUNE_TO_FOUR = FeatureId("attunement:4")
    val ATTUNE_TO_FIVE = FeatureId("attunement:5")
    val ATTUNE_TO_SIX = FeatureId("attunement:6")
    val INITIATIVE_CHARISMA = FeatureId("initiative:charisma")
    val INITIATIVE_INTELLIGENCE = FeatureId("initiative:intelligence")
    val INITIATIVE_PROFICIENCY = FeatureId("initiative:proficiency")
    val SPECIES_HARE_TRIGGER = FeatureId("species:hare-trigger")
    val SPECIES_DWARVEN_TOUGHNESS = FeatureId("species:dwarven-toughness")
    val SPECIES_DWARF_HEAVY_ARMOR_SPEED = FeatureId("species:dwarf-heavy-armor-speed")
    val SPECIES_POWERFUL_BUILD = FeatureId("species:powerful-build")

    /** The 2014 Divine Strike of one domain, by its short name. */
    fun divineStrike(domain: String) = FeatureId("cleric:divine-strike-$domain")

    /** The Strike of the Giants of one kind of giant. */
    fun strikeOfTheGiants(giant: String) = FeatureId("feat:strike-of-the-giants-$giant")
}

/** The curated effects of common features, for both editions. Extend by adding entries to [registry]. */
object CuratedEffects {
    val registry: Map<FeatureId, FeatureEffect> =
        mapOf(
            // Both editions: 10 + Dex + Con without armour; a shield still counts.
            FeatureIds.BARBARIAN_UNARMORED_DEFENSE to
                FeatureEffect { listOf(RuleModifier.UnarmoredDefense(Ability.Constitution, allowsShield = true)) },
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
                FeatureEffect { listOf(RuleModifier.UnarmoredDefense(Ability.Wisdom, allowsShield = false)) },
            // 2024 College of Dance: 10 + Dex + Cha with neither armour nor shield.
            FeatureIds.BARD_DANCE_UNARMORED_DEFENSE to
                FeatureEffect { listOf(RuleModifier.UnarmoredDefense(Ability.Charisma, allowsShield = false)) },
            // Level 20: "Your maximum for those scores is now 24" in 2014, "to a maximum of 25" in 2024.
            FeatureIds.BARBARIAN_PRIMAL_CHAMPION to
                FeatureEffect { context ->
                    val maximum = if (context.edition == RulesEdition.Edition2014) 24 else 25
                    increasesOfFour(maximum, Ability.Strength, Ability.Constitution)
                },
            // 2024, level 20.
            FeatureIds.MONK_BODY_AND_MIND to
                FeatureEffect { increasesOfFour(maximum = 25, Ability.Dexterity, Ability.Wisdom) },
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
                    val armor =
                        RuleModifier.ArmorClassBonus(1).takeIf {
                            context.edition == RulesEdition.Edition2014 && context.offHandMelee
                        }
                    listOfNotNull(RuleModifier.DualWielding, armor)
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
            // Swashbuckler; War Magic and Chronurgy; Oath of the Watchers. The Gloom Stalker's is with its damage.
            FeatureIds.INITIATIVE_CHARISMA to
                FeatureEffect { listOf(RuleModifier.InitiativeAbility(Ability.Charisma)) },
            FeatureIds.INITIATIVE_INTELLIGENCE to
                FeatureEffect { listOf(RuleModifier.InitiativeAbility(Ability.Intelligence)) },
            FeatureIds.INITIATIVE_PROFICIENCY to
                FeatureEffect { context -> listOf(RuleModifier.InitiativeBonus(context.proficiencyBonus)) },
            FeatureIds.SPECIES_HARE_TRIGGER to
                FeatureEffect { context -> listOf(RuleModifier.InitiativeBonus(context.proficiencyBonus)) },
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
        ) + CuratedSkills.registry + CuratedSpeeds.registry + CuratedWeaponAbilities.registry +
            CuratedExtraDamage.registry

    private fun increasesOfFour(
        maximum: Int,
        vararg abilities: Ability,
    ) = abilities.map { RuleModifier.AbilityScoreBonus(it, 4, maximum) }
}

/** 2024: the Wisdom modifier (at least +1) on two Intelligence skills, for one of the roles of each order. */
private object CuratedSkills {
    val registry: Map<FeatureId, FeatureEffect> =
        mapOf(
            FeatureIds.CLERIC_DIVINE_ORDER to wisdomIn("Thaumaturge", Skill.Arcana, Skill.Religion),
            FeatureIds.DRUID_PRIMAL_ORDER to wisdomIn("Magician", Skill.Arcana, Skill.Nature),
        )

    private fun wisdomIn(
        role: String,
        vararg skills: Skill,
    ) = FeatureEffect { context ->
        if (role in context.picks) {
            listOf(RuleModifier.AbilityToSkills(skills.toSet(), Ability.Wisdom, minimum = 1))
        } else {
            emptyList()
        }
    }
}

/**
 * The lasting climbing, flying and swimming speeds of features, and the bonuses to speed that come with nothing else. Those that hold only while something is active
 * (Dragon Wings, Stormborn of the 2024 Circle of the Sea), out of doors (the 2014 Tempest Domain's Stormborn) or
 * until the next rest (Bestial Soul) change no number.
 */
private object CuratedSpeeds {
    val registry: Map<FeatureId, FeatureEffect> =
        mapOf(
            // "While you aren't wearing Heavy armor" is about the +10 ft. only.
            FeatureIds.RANGER_ROVING to
                FeatureEffect { context ->
                    val bonus = RuleModifier.SpeedBonus(10).takeIf { context.armor?.category != ArmorCategory.Heavy }
                    listOfNotNull(bonus) + asWalking(SpeedMode.Climb, SpeedMode.Swim)
                },
            FeatureIds.RANGER_DEFT_EXPLORER_ROVING to
                FeatureEffect {
                    listOf(walking(5)) + asWalking(SpeedMode.Climb, SpeedMode.Swim)
                },
            // The paladin's own part of the aura. 2014 says "walking speed".
            FeatureIds.PALADIN_AURA_OF_ALACRITY to
                FeatureEffect { context ->
                    listOf(
                        if (context.edition ==
                            RulesEdition.Edition2014
                        ) {
                            walking(10)
                        } else {
                            RuleModifier.SpeedBonus(10)
                        },
                    )
                },
            FeatureIds.FEAT_BOON_OF_SPEED to FeatureEffect { listOf(RuleModifier.SpeedBonus(30)) },
            FeatureIds.FEAT_MARK_OF_PASSAGE to FeatureEffect { listOf(RuleModifier.SpeedBonus(5)) },
            FeatureIds.FEAT_SQUAT_NIMBLENESS to FeatureEffect { listOf(walking(5)) },
            FeatureIds.FEAT_TRANSMUTED_ANATOMY to FeatureEffect { listOf(RuleModifier.SpeedBonus(5)) },
            FeatureIds.ROGUE_SECOND_STORY_WORK to FeatureEffect { asWalking(SpeedMode.Climb) },
            // "If you have a climbing or swimming speed, this increase applies to that speed as well."
            FeatureIds.ROGUE_SUPERIOR_MOBILITY to
                FeatureEffect { listOf(RuleModifier.SpeedBonus(10, setOf(SpeedMode.Climb, SpeedMode.Swim))) },
            FeatureIds.BARBARIAN_ASPECT_OF_THE_WILDS to
                FeatureEffect { context ->
                    context.picks.flatMap { animal ->
                        when (animal) {
                            "Panther" -> asWalking(SpeedMode.Climb)
                            "Salmon" -> asWalking(SpeedMode.Swim)
                            else -> emptyList()
                        }
                    }
                },
            // Storm Soul, at level 6, goes by the environment chosen for the Storm Aura.
            FeatureIds.BARBARIAN_STORM_HERALD to
                FeatureEffect { context ->
                    if (context.sourceClassLevel >= 6 && "Sea" in context.picks) {
                        listOf(RuleModifier.SpecialSpeed(SpeedMode.Swim, 30))
                    } else {
                        emptyList()
                    }
                },
            FeatureIds.DRUID_AQUATIC_AFFINITY to FeatureEffect { asWalking(SpeedMode.Swim) },
            FeatureIds.SORCERER_WIND_SOUL to
                FeatureEffect { listOf(RuleModifier.SpecialSpeed(SpeedMode.Fly, 60)) },
            FeatureIds.WARLOCK_GIFT_OF_THE_DEPTHS to FeatureEffect { asWalking(SpeedMode.Swim) },
            FeatureIds.WARLOCK_GIFT_OF_THE_SEA to
                FeatureEffect { listOf(RuleModifier.SpecialSpeed(SpeedMode.Swim, 40)) },
            // The 2014 feat makes climbing cheaper instead.
            FeatureIds.FEAT_ATHLETE to
                FeatureEffect { context ->
                    if (context.edition == RulesEdition.Edition2024) asWalking(SpeedMode.Climb) else emptyList()
                },
            FeatureIds.FEAT_CHILD_OF_THE_SEA to FeatureEffect { asWalking(SpeedMode.Swim) },
        )

    private fun walking(feet: Int) = RuleModifier.SpeedBonus(feet, modes = emptySet())

    private fun asWalking(vararg modes: SpeedMode) = modes.map { RuleModifier.SpecialSpeed(it) }
}

/** Features that let some weapons use another ability than Strength or Dexterity. */
private object CuratedWeaponAbilities {
    val registry: Map<FeatureId, FeatureEffect> =
        mapOf(
            // Both editions of the Battle Smith: Intelligence with magic weapons.
            FeatureIds.ARTIFICER_BATTLE_READY to
                FeatureEffect { listOf(RuleModifier.MagicWeaponAbility(Ability.Intelligence)) },
            // One weapon touched after a long rest and, with Pact of the Blade, the pact weapon as well. The same
            // feature holds Hexblade's Curse.
            FeatureIds.WARLOCK_HEX_WARRIOR to
                FeatureEffect { context ->
                    listOf(
                        RuleModifier.ExtraDamage(
                            "Hexblade's Curse",
                            bonus = context.proficiencyBonus,
                            use = ExtraUse.WhileActive,
                            attacks = AttackFilter(unarmed = true),
                        ),
                        RuleModifier.WeaponBond(BondableWeapons.OneHanded, Ability.Charisma),
                        RuleModifier.PactWeaponAbility(Ability.Charisma),
                    )
                },
            // Both editions: proficiency with the weapon. Only the 2024 one lets it use Charisma.
            FeatureIds.WARLOCK_PACT_OF_THE_BLADE to
                FeatureEffect { context ->
                    val ability = Ability.Charisma.takeIf { context.edition == RulesEdition.Edition2024 }
                    listOf(RuleModifier.WeaponBond(BondableWeapons.Pact, ability))
                },
            FeatureIds.WARLOCK_IMPROVED_PACT_WEAPON to
                FeatureEffect {
                    val bows = setOf("shortbow", "longbow", "light crossbow", "heavy crossbow")
                    listOf(RuleModifier.PactWeaponImprovement(bows, bonus = 1))
                },
        )
}
