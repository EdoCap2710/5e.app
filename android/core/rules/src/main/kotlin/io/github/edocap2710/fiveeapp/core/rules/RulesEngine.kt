package io.github.edocap2710.fiveeapp.core.rules

/**
 * The 5e rules engine: derives the computed sheet of a [CharacterLog] and validates it. Pure: the same
 * log, catalog and registry always give the same result, and an illegal log never throws.
 */
class RulesEngine(
    private val catalog: RulesCatalog,
    private val effects: Map<FeatureId, FeatureEffect> = CuratedEffects.registry,
) {
    /** The sheet, the rule problems and the decisions still pending for [log]. */
    fun evaluate(log: CharacterLog): Evaluation {
        val resolution = Resolution(catalog, log.edition, log.decisions)
        val sheet = SheetCalculator(resolution, effects).sheet()
        return Evaluation(sheet, resolution.problems.toList(), resolution.pending)
    }

    /** The rule problems of [log]; empty if it is legal. */
    fun validate(log: CharacterLog): List<RulesProblem> = evaluate(log).problems

    /** The computed sheet of [log], computed even when the log has problems. */
    fun sheet(log: CharacterLog): CharacterSheet = evaluate(log).sheet
}

/** Computes the sheet from a [Resolution]: modifiers of the registry first, then every derived number. */
private class SheetCalculator(
    private val resolution: Resolution,
    effects: Map<FeatureId, FeatureEffect>,
) {
    private val overrides = resolution.overrides
    private val level = resolution.characterLevel
    private val proficiency =
        StatValue(proficiencyBonus(level.coerceIn(1, MAX_CHARACTER_LEVEL)), overrides[StatKey.ProficiencyBonus])
    private val pb = proficiency.value
    private val scores =
        Ability.entries.fold(resolution.scores) { scores, ability ->
            overrides[StatKey.AbilityScore(ability)]?.let { scores.with(ability, it) } ?: scores
        }
    private val modifiers: List<RuleModifier> =
        resolution.features.flatMap { feature ->
            val effect = effects[feature.id] ?: return@flatMap emptyList()
            effect.modifiers(
                EffectContext(
                    edition = resolution.edition,
                    characterLevel = level,
                    sourceClassLevel =
                        resolution.classes.firstOrNull { it.definition.id == feature.sourceClassId }?.level ?: 0,
                    proficiencyBonus = pb,
                    armor = resolution.armor,
                    shield = resolution.shield,
                ),
            )
        }
    private val halfProficiencies = modifiers.filterIsInstance<RuleModifier.HalfProficiency>()

    private fun mod(ability: Ability): Int = abilityModifier(scores[ability])

    private fun stat(
        key: StatKey,
        computed: Int,
    ): StatValue<Int> = StatValue(computed, overrides[key])

    private inline fun <reified T : RuleModifier> sumOf(amount: (T) -> Int): Int =
        modifiers.filterIsInstance<T>().sumOf(amount)

    fun sheet(): CharacterSheet {
        val skills = skills()
        val carrying = carrying()
        return CharacterSheet(
            edition = resolution.edition,
            characterLevel = level,
            classes = resolution.classes.map { ClassSummary(it.definition.id, it.level, it.subclass?.id) },
            speciesId = resolution.species?.id,
            backgroundId = resolution.background?.id,
            size = resolution.size,
            abilities =
                Ability.entries.associateWith {
                    AbilityLine(StatValue(resolution.scores[it], overrides[StatKey.AbilityScore(it)]), mod(it))
                },
            proficiencyBonus = proficiency,
            savingThrows = savingThrows(),
            skills = skills,
            passivePerception = passive(Skill.Perception, skills),
            passiveInvestigation = passive(Skill.Investigation, skills),
            passiveInsight = passive(Skill.Insight, skills),
            initiative = stat(StatKey.Initiative, initiative()),
            maxHitPoints = stat(StatKey.MaxHitPoints, maxHitPoints()),
            hitDice =
                resolution.levels
                    .groupingBy { it.definition.hitDie }
                    .eachCount()
                    .toSortedMap()
                    .mapValues { (die, count) -> stat(StatKey.HitDice(die), count) },
            armorClass = stat(StatKey.ArmorClass, armorClass()),
            speed = stat(StatKey.Speed, speed()),
            spellcasting = spellcasting(),
            spellSlots =
                SpellSlots
                    .slots(resolution.edition, casters().filter { it.progression != CasterProgression.Pact })
                    .mapIndexed { index, slots -> stat(StatKey.SpellSlots(index + 1), slots) },
            pactMagic = pactMagic(),
            carryingCapacity = StatValue(carrying.carry, overrides[StatKey.CarryingCapacity]?.toDouble()),
            dragLiftPush = StatValue(carrying.dragLiftPush, overrides[StatKey.DragLiftPush]?.toDouble()),
            proficiencies =
                ProficiencySummary(
                    armor = resolution.armorTraining.toSet(),
                    weapons = resolution.weaponProficiencies.toSet(),
                    tools = resolution.tools.toSet(),
                    toolExpertise = resolution.toolExpertise.toSet(),
                    languages = resolution.languages.toSet(),
                ),
            features = resolution.features.map { it.id }.distinct(),
            otherChoices = resolution.otherChoices.toMap(),
            weaponAttacks = resolution.weapons.map(::weaponAttack),
        )
    }

    private fun savingThrows(): Map<Ability, CheckLine> =
        Ability.entries.associateWith { ability ->
            val level = if (ability in resolution.savingThrows) ProficiencyLevel.Proficient else ProficiencyLevel.None
            CheckLine(level, stat(StatKey.SavingThrow(ability), mod(ability) + level.bonus(pb)))
        }

    private fun skills(): Map<Skill, CheckLine> =
        Skill.entries.associateWith { skill ->
            val half = halfProficiencies.filter { skill.ability in it.abilities }
            val level =
                when {
                    skill in resolution.expertise -> ProficiencyLevel.Expertise
                    skill in resolution.skills -> ProficiencyLevel.Proficient
                    half.isNotEmpty() -> ProficiencyLevel.Half
                    else -> ProficiencyLevel.None
                }
            val bonus = level.bonus(pb, roundHalfUp = half.any { it.roundUp })
            CheckLine(level, stat(StatKey.SkillBonus(skill), mod(skill.ability) + bonus))
        }

    private fun passive(
        skill: Skill,
        skills: Map<Skill, CheckLine>,
    ): StatValue<Int> {
        val bonus =
            modifiers
                .filterIsInstance<RuleModifier.PassiveBonus>()
                .filter {
                    it.skill == skill
                }.sumOf { it.amount }
        return stat(StatKey.Passive(skill), 10 + skills.getValue(skill).bonus.value + bonus)
    }

    private fun initiative(): Int {
        val half =
            halfProficiencies
                .filter { it.appliesToInitiative && Ability.Dexterity in it.abilities }
                .maxOfOrNull { ProficiencyLevel.Half.bonus(pb, it.roundUp) } ?: 0
        return mod(Ability.Dexterity) + half + sumOf<RuleModifier.InitiativeBonus> { it.amount }
    }

    /**
     * Maximum at the first character level, then the average or the roll of each level; each level adds
     * the current Constitution modifier and gives at least 1 hit point.
     */
    private fun maxHitPoints(): Int {
        val constitution = mod(Ability.Constitution)
        val fromLevels =
            resolution.levels.withIndex().sumOf { (index, taken) ->
                val die = taken.definition.hitDie
                val gain =
                    if (index == 0) {
                        die.sides
                    } else {
                        when (val hitPoints = taken.hitPoints) {
                            HitPointGain.Average -> die.average
                            is HitPointGain.Rolled -> hitPoints.value
                        }
                    }
                maxOf(1, gain + constitution)
            }
        return fromLevels + sumOf<RuleModifier.MaxHitPointsBonus> { it.amount }
    }

    /** The best of the armour (or 10 + Dex) and every alternative formula, with shield and bonuses. */
    private fun armorClass(): Int {
        val shieldBonus = resolution.shield?.armorClassBonus ?: 0
        val armorBased = armorBase() + shieldBonus
        val formulas =
            modifiers.filterIsInstance<RuleModifier.ArmorClassFormula>().map { formula ->
                formula.base + formula.abilities.sumOf(::mod) + if (formula.allowsShield) shieldBonus else 0
            }
        return (formulas + armorBased).max() + sumOf<RuleModifier.ArmorClassBonus> { it.amount }
    }

    private fun armorBase(): Int {
        val armor = resolution.armor ?: return 10 + mod(Ability.Dexterity)
        val dexterity = mod(Ability.Dexterity)
        val dexterityPart =
            when (armor.category) {
                ArmorCategory.Heavy -> {
                    0
                }

                ArmorCategory.Light -> {
                    armor.dexterityCap?.let { minOf(dexterity, it) } ?: dexterity
                }

                ArmorCategory.Medium -> {
                    val featCap =
                        modifiers.filterIsInstance<RuleModifier.MediumArmorDexterityCap>().maxOfOrNull {
                            it.cap
                        }
                    val cap = listOfNotNull(armor.dexterityCap, featCap).maxOrNull()
                    cap?.let { minOf(dexterity, it) } ?: dexterity
                }
            }
        return armor.baseArmorClass + armor.magicBonus + dexterityPart
    }

    /** Species speed (30 feet until a species is chosen), bonuses, and heavy armour worn without the Strength. */
    private fun speed(): Int {
        val base = resolution.species?.speed ?: 30
        val armor = resolution.armor
        val tooWeak =
            armor?.category == ArmorCategory.Heavy &&
                armor.strengthRequirement?.let { scores.strength < it } == true &&
                modifiers.none { it == RuleModifier.IgnoreHeavyArmorSpeedPenalty }
        return maxOf(0, base + sumOf<RuleModifier.SpeedBonus> { it.amount } - if (tooWeak) 10 else 0)
    }

    private fun casters(): List<CasterClassLevel> =
        resolution.classes.mapNotNull { resolved ->
            resolved.activeSpellcasting?.let { CasterClassLevel(it.progression, resolved.level) }
        }

    private fun spellcasting(): List<SpellcastingLine> =
        resolution.classes.mapNotNull { resolved ->
            val casting = resolved.activeSpellcasting ?: return@mapNotNull null
            val classId = resolved.definition.id
            SpellcastingLine(
                classId = classId,
                ability = casting.ability,
                saveDc = stat(StatKey.SpellSaveDc(classId), 8 + pb + mod(casting.ability)),
                attackBonus = stat(StatKey.SpellAttackBonus(classId), pb + mod(casting.ability)),
            )
        }

    private fun pactMagic(): PactMagicLine? {
        val pactLevels = casters().filter { it.progression == CasterProgression.Pact }.sumOf { it.level }
        val pact = SpellSlots.pactMagic(pactLevels) ?: return null
        return PactMagicLine(stat(StatKey.PactSlots, pact.slots), pact.slotLevel)
    }

    private fun carrying(): CarryingLimits {
        val larger = modifiers.any { it == RuleModifier.CountsAsLargerForCarrying }
        val size = if (larger) CarryingCapacity.largerSize(resolution.size) else resolution.size
        return CarryingCapacity.of(scores.strength, size)
    }

    /** Str for melee, Dex for ranged, the better of the two for finesse weapons. */
    private fun weaponAttack(weapon: Weapon): WeaponAttack {
        val ability =
            when {
                WeaponProperty.Finesse in weapon.properties -> {
                    if (mod(Ability.Dexterity) > mod(Ability.Strength)) Ability.Dexterity else Ability.Strength
                }

                weapon.ranged -> {
                    Ability.Dexterity
                }

                else -> {
                    Ability.Strength
                }
            }
        val proficient = resolution.weaponProficiencies.any { it.covers(weapon) }
        val rangedBonus = if (weapon.ranged) sumOf<RuleModifier.RangedAttackBonus> { it.amount } else 0
        return WeaponAttack(
            weaponId = weapon.id,
            ability = ability,
            proficient = proficient,
            attackBonus = mod(ability) + (if (proficient) pb else 0) + weapon.magicBonus + rangedBonus,
            damage = weapon.damage,
            damageBonus = mod(ability) + weapon.magicBonus,
        )
    }
}
