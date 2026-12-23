package io.github.edocap2710.fiveeapp.core.rules

/** When damage on top of a weapon's own is dealt. */
enum class ExtraUse {
    /** On every hit, with nothing to do or decide. */
    EveryHit,

    /** On one hit each turn, as far as the text's conditions hold (Sneak Attack). */
    OncePerTurn,

    /** While something is active: a rage, a flaming blade, a spell on the target. */
    WhileActive,

    /** It costs a die, a charge or a use of the feature. */
    Limited,

    /** It costs a spell slot. */
    SpellSlot,

    /** Only against some targets or in some circumstances, which its text tells. */
    Sometimes,
}

/** The attacks some damage is for; as it is, those with any weapon. */
data class AttackFilter(
    val melee: Boolean = true,
    val ranged: Boolean = true,
    /** Unarmed strikes too. */
    val unarmed: Boolean = false,
    /** Only attacks that use this ability. */
    val ability: Ability? = null,
    /** Only finesse and ranged weapons. */
    val finesseOrRanged: Boolean = false,
    val heavy: Boolean = false,
    val magic: Boolean = false,
    /** Only the pact weapon. */
    val pactWeapon: Boolean = false,
    /** Only attacks the character is proficient with. */
    val proficient: Boolean = false,
)

/** Dice that grow with the spell slot: [base] and one more for each slot level, up to [maximum], of [die] sides. */
data class SlotDice(
    val base: Int,
    val die: Int,
    val maximum: Int = Int.MAX_VALUE,
) {
    fun at(slotLevel: Int): String = "${minOf(base + slotLevel, maximum)}d$die"
}

/** Damage an attack can deal on top of its own: Sneak Attack, a rage, Divine Smite. */
data class AttackExtra(
    /** What it is called in the rules. */
    val name: String,
    /** The feature that gives it, if it comes from one. */
    val feature: FeatureId? = null,
    /** `3d6`; null if it is only a [bonus]. */
    val dice: String? = null,
    val bonus: Int = 0,
    /** More than one is the player's choice; none is the weapon's own type. */
    val damageTypes: List<String> = emptyList(),
    val use: ExtraUse = ExtraUse.EveryHit,
    /** What using it adds to the attack roll: -5 for the 2014 Sharpshooter. */
    val attackBonus: Int = 0,
    /** Set for what costs a spell slot of any level; [dice] are then those of the lowest one. */
    val slotDice: SlotDice? = null,
)

/**
 * The curated damage features of both editions, checked against their text. Damage a feature deals by itself, not on
 * top of a hit, is no part of an attack and is not here.
 */
internal object CuratedExtraDamage {
    private const val NECROTIC = "necrotic"
    private const val RADIANT = "radiant"
    private const val PSYCHIC = "psychic"
    private const val FORCE = "force"
    private const val COLD = "cold"
    private const val FIRE = "fire"
    private const val LIGHTNING = "lightning"
    private const val THUNDER = "thunder"

    /** 2014 says "weapon attack", which an unarmed strike is; 2024 says "with a weapon", which it is not. */
    private fun EffectContext.weaponAttacks() = AttackFilter(unarmed = edition == RulesEdition.Edition2014)

    private val EffectContext.rageDamage: Int get() = 2 + listOf(9, 16).count { sourceClassLevel >= it }

    /** The strongest of [steps] the class level reaches; the first is there from the start. */
    private fun <T> EffectContext.atLevel(
        first: T,
        vararg steps: Pair<Int, T>,
    ): T = steps.lastOrNull { (level, _) -> sourceClassLevel >= level }?.second ?: first

    private fun strength(context: EffectContext) =
        AttackFilter(
            ranged = context.edition == RulesEdition.Edition2024,
            unarmed = true,
            ability = Ability.Strength,
        )

    private fun one(extra: (EffectContext) -> RuleModifier.ExtraDamage?) =
        FeatureEffect { context -> listOfNotNull(extra(context)) }

    /** The damage of a feature that also adds [ability] to initiative. */
    private fun withInitiative(
        ability: Ability,
        extra: (EffectContext) -> RuleModifier.ExtraDamage,
    ) = FeatureEffect { context -> listOf(RuleModifier.InitiativeAbility(ability), extra(context)) }

    private fun divineStrike(vararg types: String) =
        one { context ->
            RuleModifier.ExtraDamage(
                "Divine Strike",
                context.atLevel("1d8", 14 to "2d8"),
                damageTypes = types.toList(),
                use = ExtraUse.OncePerTurn,
                attacks = context.weaponAttacks(),
            )
        }

    /** The 2014 domains: each has the type of its god. */
    private val divineStrikes =
        mapOf(
            "death" to divineStrike(NECROTIC),
            "forge" to divineStrike(FIRE),
            "life" to divineStrike(RADIANT),
            "nature" to divineStrike(COLD, FIRE, LIGHTNING),
            "order" to divineStrike(PSYCHIC),
            "tempest" to divineStrike(THUNDER),
            "trickery" to divineStrike("poison"),
            "twilight" to divineStrike(RADIANT),
            "war" to divineStrike(),
        ).mapKeys { (domain, _) -> FeatureIds.divineStrike(domain) }

    private val barbarian =
        mapOf(
            FeatureIds.BARBARIAN_RAGE to
                one { context ->
                    RuleModifier.ExtraDamage(
                        "Rage",
                        bonus = context.rageDamage,
                        use = ExtraUse.WhileActive,
                        attacks = strength(context),
                    )
                },
            FeatureIds.BARBARIAN_BRUTAL_STRIKE to
                one { context ->
                    RuleModifier.ExtraDamage(
                        "Brutal Strike",
                        context.atLevel("1d10", 17 to "2d10"),
                        use = ExtraUse.OncePerTurn,
                        attacks = strength(context),
                    )
                },
            FeatureIds.BARBARIAN_DIVINE_FURY to
                one { context ->
                    RuleModifier.ExtraDamage(
                        "Divine Fury",
                        "1d6",
                        context.sourceClassLevel / 2,
                        damageTypes = listOf(NECROTIC, RADIANT),
                        use = ExtraUse.WhileActive,
                        attacks = AttackFilter(unarmed = true),
                    )
                },
            FeatureIds.BARBARIAN_FRENZY to
                one { context ->
                    RuleModifier.ExtraDamage(
                        "Frenzy",
                        "${context.rageDamage}d6",
                        use = ExtraUse.WhileActive,
                        attacks = strength(context),
                    )
                },
            FeatureIds.BARBARIAN_ELEMENTAL_CLEAVER to
                one { context ->
                    RuleModifier.ExtraDamage(
                        "Elemental Cleaver",
                        context.atLevel("1d6", 14 to "2d6"),
                        damageTypes = listOf("acid", COLD, FIRE, THUNDER, LIGHTNING),
                        use = ExtraUse.WhileActive,
                    )
                },
        )

    private val fighter =
        mapOf(
            FeatureIds.FIGHTER_COMBAT_SUPERIORITY to
                one { context ->
                    RuleModifier.ExtraDamage(
                        "Superiority Die",
                        context.atLevel("1d8", 10 to "1d10", 18 to "1d12"),
                        use = ExtraUse.Limited,
                        attacks = AttackFilter(unarmed = true),
                    )
                },
            FeatureIds.FIGHTER_PSIONIC_STRIKE to
                one { context ->
                    RuleModifier.ExtraDamage(
                        "Psionic Strike",
                        context.atLevel("1d6", 5 to "1d8", 11 to "1d10", 17 to "1d12"),
                        ability = Ability.Intelligence,
                        damageTypes = listOf(FORCE),
                        use = ExtraUse.Limited,
                    )
                },
            FeatureIds.FIGHTER_GIANTS_MIGHT to
                one { context ->
                    RuleModifier.ExtraDamage(
                        "Giant's Might",
                        context.atLevel("1d6", 10 to "1d8", 18 to "1d10"),
                        use = ExtraUse.WhileActive,
                        attacks = AttackFilter(unarmed = true),
                    )
                },
        )

    private val paladin =
        mapOf(
            FeatureIds.PALADIN_DIVINE_SMITE to
                one {
                    val dice = SlotDice(base = 1, die = 8, maximum = 5)
                    RuleModifier.ExtraDamage(
                        "Divine Smite",
                        dice.at(1),
                        damageTypes = listOf(RADIANT),
                        use = ExtraUse.SpellSlot,
                        attacks = AttackFilter(ranged = false),
                        slotDice = dice,
                    )
                },
            FeatureIds.PALADIN_RADIANT_STRIKES to
                one { context ->
                    val modern = context.edition == RulesEdition.Edition2024
                    RuleModifier.ExtraDamage(
                        if (modern) "Radiant Strikes" else "Improved Divine Smite",
                        "1d8",
                        damageTypes = listOf(RADIANT),
                        attacks = AttackFilter(ranged = false, unarmed = modern),
                    )
                },
        )

    private val ranger =
        mapOf(
            FeatureIds.RANGER_FAVORED_FOE to
                one { context ->
                    RuleModifier.ExtraDamage(
                        "Favored Foe",
                        context.atLevel("1d4", 6 to "1d6", 14 to "1d8"),
                        use = ExtraUse.WhileActive,
                        attacks = AttackFilter(unarmed = true),
                    )
                },
            FeatureIds.RANGER_COLOSSUS_SLAYER to
                one { context ->
                    RuleModifier
                        .ExtraDamage(
                            "Colossus Slayer",
                            "1d8",
                            use = ExtraUse.OncePerTurn,
                            attacks = context.weaponAttacks(),
                        ).takeIf { "Colossus Slayer" in context.picks }
                },
            // The first turn of each combat only.
            FeatureIds.RANGER_DREAD_AMBUSHER to
                withInitiative(Ability.Wisdom) { context ->
                    RuleModifier.ExtraDamage(
                        "Dread Ambusher",
                        "1d8",
                        use = ExtraUse.Sometimes,
                        attacks = context.weaponAttacks(),
                    )
                },
            // The 2024 version of the same feature.
            FeatureIds.RANGER_DREADFUL_STRIKE to
                withInitiative(Ability.Wisdom) { context ->
                    RuleModifier.ExtraDamage(
                        "Dreadful Strike",
                        context.atLevel("2d6", 11 to "2d8"),
                        damageTypes = listOf(PSYCHIC),
                        use = ExtraUse.Limited,
                    )
                },
            FeatureIds.RANGER_DREADFUL_STRIKES to
                one { context -> oncePerTurn("Dreadful Strikes", context.atLevel("1d4", 11 to "1d6"), PSYCHIC) },
            FeatureIds.RANGER_POLAR_STRIKES to
                one { context -> oncePerTurn("Polar Strikes", context.atLevel("1d4", 11 to "1d6"), COLD) },
            FeatureIds.RANGER_GATHERED_SWARM to
                one { context ->
                    oncePerTurn("Gathered Swarm", context.atLevel("1d6", 11 to "1d8"), "piercing")
                        .copy(attacks = AttackFilter(unarmed = true))
                },
            FeatureIds.RANGER_PLANAR_WARRIOR to
                one { context ->
                    oncePerTurn("Planar Warrior", context.atLevel("1d8", 11 to "2d8"), FORCE)
                        .copy(attacks = context.weaponAttacks())
                },
            FeatureIds.RANGER_SLAYERS_PREY to
                one { context -> oncePerTurn("Slayer's Prey", "1d6").copy(attacks = context.weaponAttacks()) },
        )

    private val warlock =
        mapOf(
            // 2014: always, the Charisma modifier. 2024: a die once per turn.
            FeatureIds.WARLOCK_LIFEDRINKER to
                one { context ->
                    val pact = AttackFilter(pactWeapon = true)
                    if (context.edition == RulesEdition.Edition2014) {
                        RuleModifier.ExtraDamage(
                            "Lifedrinker",
                            ability = Ability.Charisma,
                            abilityMinimum = 1,
                            damageTypes = listOf(NECROTIC),
                            attacks = pact,
                        )
                    } else {
                        oncePerTurn("Lifedrinker", "1d6", NECROTIC, PSYCHIC, RADIANT).copy(attacks = pact)
                    }
                },
            // Pact Magic slots are all of one level.
            FeatureIds.WARLOCK_ELDRITCH_SMITE to
                one { context ->
                    RuleModifier.ExtraDamage(
                        "Eldritch Smite",
                        SlotDice(base = 1, die = 8).at(context.pactSlotLevel),
                        damageTypes = listOf(FORCE),
                        use = ExtraUse.SpellSlot,
                        attacks = AttackFilter(pactWeapon = true),
                    )
                },
            FeatureIds.WARLOCK_GENIES_WRATH to
                one { context ->
                    RuleModifier.ExtraDamage(
                        "Genie's Wrath",
                        bonus = context.proficiencyBonus,
                        use = ExtraUse.OncePerTurn,
                        attacks = AttackFilter(unarmed = true),
                    )
                },
        )

    private val others =
        mapOf(
            FeatureIds.ROGUE_SNEAK_ATTACK to
                one { context ->
                    RuleModifier.ExtraDamage(
                        "Sneak Attack",
                        "${(context.sourceClassLevel + 1) / 2}d6",
                        use = ExtraUse.OncePerTurn,
                        attacks = AttackFilter(finesseOrRanged = true),
                    )
                },
            FeatureIds.ROGUE_ASSASSINATE to
                one { context ->
                    RuleModifier.ExtraDamage(
                        "Assassinate",
                        bonus = context.sourceClassLevel,
                        use = ExtraUse.Sometimes,
                        attacks = AttackFilter(finesseOrRanged = true),
                    )
                },
            FeatureIds.CLERIC_BLESSED_STRIKES to
                one { context ->
                    // The 2024 feature is a choice, the optional one of Tasha's is not.
                    if (context.edition == RulesEdition.Edition2014) {
                        oncePerTurn("Blessed Strikes", "1d8", RADIANT).copy(attacks = context.weaponAttacks())
                    } else {
                        oncePerTurn("Divine Strike", context.atLevel("1d8", 14 to "2d8"), NECROTIC, RADIANT)
                            .takeIf { "Divine Strike" in context.picks }
                    }
                },
            FeatureIds.DRUID_ELEMENTAL_FURY to
                one { context ->
                    oncePerTurn(
                        "Primal Strike",
                        context.atLevel("1d8", 15 to "2d8"),
                        COLD,
                        FIRE,
                        LIGHTNING,
                        THUNDER,
                    ).takeIf { "Primal Strike" in context.picks }
                },
            FeatureIds.DRUID_SYMBIOTIC_ENTITY to
                one {
                    RuleModifier.ExtraDamage(
                        "Symbiotic Entity",
                        "1d6",
                        damageTypes = listOf(NECROTIC),
                        use = ExtraUse.WhileActive,
                        attacks = AttackFilter(ranged = false, unarmed = true),
                    )
                },
            FeatureIds.BARD_PSYCHIC_BLADES to
                one { context ->
                    RuleModifier.ExtraDamage(
                        "Psychic Blades",
                        context.atLevel("2d6", 5 to "3d6", 10 to "5d6", 15 to "8d6"),
                        damageTypes = listOf(PSYCHIC),
                        use = ExtraUse.Limited,
                        attacks = AttackFilter(unarmed = true),
                    )
                },
            FeatureIds.BARD_BLADE_FLOURISH to
                one { context ->
                    RuleModifier.ExtraDamage(
                        "Blade Flourish",
                        context.atLevel("1d6", 5 to "1d8", 10 to "1d10", 15 to "1d12"),
                        use = ExtraUse.Limited,
                    )
                },
            FeatureIds.ARTIFICER_ARCANE_JOLT to
                one { context ->
                    RuleModifier.ExtraDamage(
                        "Arcane Jolt",
                        context.atLevel("2d6", 15 to "4d6"),
                        damageTypes = listOf(FORCE),
                        use = ExtraUse.Limited,
                        attacks = AttackFilter(magic = true),
                    )
                },
        )

    private val feats =
        mapOf(
            // 2014: -5 to hit for +10. 2024: the proficiency bonus, as part of the Attack action.
            FeatureIds.FEAT_GREAT_WEAPON_MASTER to
                one { context ->
                    if (context.edition == RulesEdition.Edition2014) {
                        RuleModifier.ExtraDamage(
                            GREAT_WEAPON_MASTER,
                            bonus = 10,
                            use = ExtraUse.Sometimes,
                            attacks = AttackFilter(ranged = false, heavy = true, proficient = true),
                            attackBonus = -5,
                        )
                    } else {
                        RuleModifier.ExtraDamage(
                            GREAT_WEAPON_MASTER,
                            bonus = context.proficiencyBonus,
                            use = ExtraUse.Sometimes,
                            attacks = AttackFilter(heavy = true),
                        )
                    }
                },
            // The 2024 feat adds no damage.
            FeatureIds.FEAT_SHARPSHOOTER to
                one { context ->
                    RuleModifier
                        .ExtraDamage(
                            "Sharpshooter",
                            bonus = 10,
                            use = ExtraUse.Sometimes,
                            attacks = AttackFilter(melee = false, proficient = true),
                            attackBonus = -5,
                        ).takeIf { context.edition == RulesEdition.Edition2014 }
                },
            FeatureIds.FEAT_CHARGER to
                one { context ->
                    RuleModifier
                        .ExtraDamage(
                            "Charger",
                            "1d8",
                            use = ExtraUse.Sometimes,
                            attacks = AttackFilter(ranged = false, unarmed = true),
                        ).takeIf { context.edition == RulesEdition.Edition2024 }
                },
        )

    private fun strikeOfTheGiants(
        dice: String,
        vararg types: String,
    ) = one {
        RuleModifier.ExtraDamage(
            "Strike of the Giants",
            dice,
            damageTypes = types.toList(),
            use = ExtraUse.Limited,
        )
    }

    private val giants =
        mapOf(
            "cloud" to strikeOfTheGiants("1d4", THUNDER),
            "fire" to strikeOfTheGiants("1d10", FIRE),
            "frost" to strikeOfTheGiants("1d6", COLD),
            "hill" to strikeOfTheGiants("1d6"),
            "stone" to strikeOfTheGiants("1d6", FORCE),
            "storm" to strikeOfTheGiants("1d6", LIGHTNING),
        ).mapKeys { (giant, _) -> FeatureIds.strikeOfTheGiants(giant) }

    /** Features that give more attacks, not more damage. */
    private val attacks =
        mapOf(
            FeatureIds.EXTRA_ATTACK to FeatureEffect { listOf(RuleModifier.AttacksPerAction(2)) },
            FeatureIds.FIGHTER_EXTRA_ATTACK to
                FeatureEffect { context ->
                    listOf(RuleModifier.AttacksPerAction(context.atLevel(2, 11 to 3, 20 to 4)))
                },
            FeatureIds.WARLOCK_THIRSTING_BLADE to
                FeatureEffect { listOf(RuleModifier.AttacksPerAction(2, pactWeapon = true)) },
            FeatureIds.WARLOCK_DEVOURING_BLADE to
                FeatureEffect { listOf(RuleModifier.AttacksPerAction(3, pactWeapon = true)) },
            FeatureIds.FEAT_POLEARM_MASTER to FeatureEffect { listOf(RuleModifier.PolearmStrike) },
            FeatureIds.FEAT_CROSSBOW_EXPERT to FeatureEffect { listOf(RuleModifier.IgnoreLoading(crossbows = true)) },
            FeatureIds.FEAT_GUNNER to FeatureEffect { listOf(RuleModifier.IgnoreLoading(crossbows = false)) },
        )

    val registry: Map<FeatureId, FeatureEffect> =
        divineStrikes + barbarian + fighter + paladin + ranger + warlock + others + feats + giants + attacks

    private const val GREAT_WEAPON_MASTER = "Great Weapon Master"

    private fun oncePerTurn(
        name: String,
        dice: String,
        vararg types: String,
    ) = RuleModifier.ExtraDamage(name, dice, damageTypes = types.toList(), use = ExtraUse.OncePerTurn)
}
