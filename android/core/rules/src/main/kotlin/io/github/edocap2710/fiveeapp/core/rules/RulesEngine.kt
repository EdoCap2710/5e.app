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
        val calculator = SheetCalculator(catalog, resolution, effects)
        val sheet = calculator.sheet()
        return Evaluation(sheet, resolution.problems + calculator.equipmentProblems(sheet), resolution.pending)
    }

    /** The rule problems of [log]; empty if it is legal. */
    fun validate(log: CharacterLog): List<RulesProblem> = evaluate(log).problems

    /** The computed sheet of [log], computed even when the log has problems. */
    fun sheet(log: CharacterLog): CharacterSheet = evaluate(log).sheet
}

/** Computes the sheet from a [Resolution]: modifiers of the registry first, then every derived number. */
private class SheetCalculator(
    private val catalog: RulesCatalog,
    private val resolution: Resolution,
    effects: Map<FeatureId, FeatureEffect>,
) {
    private val overrides = resolution.overrides
    private val level = resolution.characterLevel
    private val baseProficiency = proficiencyBonus(level.coerceIn(1, MAX_CHARACTER_LEVEL))

    /** What the items in use do. Nothing an effect looks at depends on a score, so effects come before the scores. */
    private val itemModifiers: List<RuleModifier> =
        resolution.activeItems.flatMap { it.effect?.modifiers(contextOf(null, baseProficiency)).orEmpty() }
    private val proficiency =
        StatValue(
            baseProficiency +
                itemModifiers.filterIsInstance<RuleModifier.ProficiencyBonusIncrease>().sumOf { it.amount },
            overrides[StatKey.ProficiencyBonus],
        )
    private val pb = proficiency.value
    private val featureModifiers: List<Pair<FeatureId, RuleModifier>> =
        resolution.features.flatMap { feature ->
            effects[feature.id]?.modifiers(contextOf(feature, pb)).orEmpty().map { feature.id to it }
        }
    private val ownModifiers: List<RuleModifier> =
        resolution.species
            ?.effect
            ?.modifiers(contextOf(null, pb))
            .orEmpty() + featureModifiers.map { it.second }
    private val modifiers: List<RuleModifier> = itemModifiers + ownModifiers
    private val equippedScores = withIncreases(resolution.scores)
    private val scores =
        Ability.entries.fold(equippedScores) { scores, ability ->
            overrides[StatKey.AbilityScore(ability)]?.let { scores.with(ability, it) } ?: scores
        }
    private val halfProficiencies = modifiers.filterIsInstance<RuleModifier.HalfProficiency>()

    private fun contextOf(
        feature: ActiveFeature?,
        proficiencyBonus: Int,
    ) = EffectContext(
        edition = resolution.edition,
        characterLevel = level,
        sourceClassLevel = resolution.classes.firstOrNull { it.definition.id == feature?.sourceClassId }?.level ?: 0,
        proficiencyBonus = proficiencyBonus,
        armor = resolution.armor,
        shield = resolution.shield,
        offHandMelee = resolution.weapons.any { it.line?.offHand == true && !it.weapon.ranged },
        picks = feature?.let { picksOf(it.id) }.orEmpty(),
        pactSlotLevel = SpellSlots.pactMagic(pactLevels)?.slotLevel ?: 0,
    )

    /** What was picked for a feature: its choices are named `<feature id>#<path>`. */
    private fun picksOf(feature: FeatureId): Set<String> =
        resolution.otherChoices
            .filterKeys { it.value.startsWith("${feature.value}#") }
            .values
            .flatten()
            .toSet()

    /**
     * The increases of features (Primal Champion), which are the character's own, then those of items, then the scores
     * an item sets: those change nothing for who is stronger without them.
     */
    private fun withIncreases(base: AbilityScores): AbilityScores {
        val increases = (ownModifiers + itemModifiers).filterIsInstance<RuleModifier.AbilityScoreBonus>()
        val raised =
            increases.fold(base) { scores, bonus ->
                val before = scores[bonus.ability]
                val after = before + bonus.amount
                val capped = bonus.maximum?.let { maxOf(before, minOf(after, it)) } ?: after
                scores.with(bonus.ability, capped)
            }
        return modifiers.filterIsInstance<RuleModifier.AbilityScoreSet>().fold(raised) { scores, set ->
            scores.with(set.ability, maxOf(scores[set.ability], set.score))
        }
    }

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
                    AbilityLine(StatValue(equippedScores[it], overrides[StatKey.AbilityScore(it)]), mod(it))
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
            speed = walkingSpeed,
            specialSpeeds = specialSpeeds(),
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
            weaponAttacks = attacks.all(),
            grantedSpellcasting =
                catalog.spellSources.map { (source, ability) -> spellcastingLine(source, ability, className = null) },
            load =
                LoadSummary(
                    weight = resolution.carriedWeight,
                    attuned = resolution.attunedItems,
                    attunementLimit = attunementLimit,
                ),
        )
    }

    /** Initiative is a Dexterity check (both editions). */
    private val checkBonus get() = sumOf<RuleModifier.AbilityCheckBonus> { it.amount }

    private val attunementLimit
        get() = modifiers.filterIsInstance<RuleModifier.AttunementLimit>().maxOfOrNull { it.items } ?: ATTUNEMENT_LIMIT

    /** 2024: "You gain the Armor Class benefit of a Shield only if you have training with it." */
    private val shieldBonus: Int
        get() {
            val shield = resolution.shield ?: return 0
            val useless =
                resolution.edition == RulesEdition.Edition2024 && ArmorTraining.Shield !in resolution.armorTraining
            return if (useless) 0 else shield.armorClassBonus
        }

    /** What is worn without training and what is too much, once the [sheet] is known. */
    fun equipmentProblems(sheet: CharacterSheet): List<RulesProblem> =
        buildList {
            val training = resolution.armorTraining
            resolution.armor
                ?.takeUnless { it.trainsWearer || it.training in training }
                ?.let { add(RulesProblem.ArmorWithoutTraining(it.id)) }
            resolution.shield
                ?.takeUnless { ArmorTraining.Shield in training }
                ?.let { add(RulesProblem.ArmorWithoutTraining(it.id)) }
            val load = sheet.load
            if (load.attuned > load.attunementLimit) {
                add(RulesProblem.TooManyAttuned(load.attuned, load.attunementLimit))
            }
            val capacity = sheet.carryingCapacity.value
            if (load.weight > capacity) add(RulesProblem.TooMuchWeight(load.weight, capacity))
        }

    private fun savingThrows(): Map<Ability, CheckLine> =
        Ability.entries.associateWith { ability ->
            val level = if (ability in resolution.savingThrows) ProficiencyLevel.Proficient else ProficiencyLevel.None
            CheckLine(level, stat(StatKey.SavingThrow(ability), mod(ability) + level.bonus(pb) + itemBonus(ability)))
        }

    private fun itemBonus(save: Ability): Int =
        sumOf<RuleModifier.SavingThrowBonus> { if (save in it.abilities) it.amount else 0 }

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
            val fromAbilities =
                sumOf<RuleModifier.AbilityToSkills> {
                    if (skill in it.skills) maxOf(it.minimum, mod(it.ability)) else 0
                }
            CheckLine(level, stat(StatKey.SkillBonus(skill), mod(skill.ability) + bonus + fromAbilities + checkBonus))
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
        return mod(Ability.Dexterity) + half + checkBonus +
            sumOf<RuleModifier.InitiativeBonus> { it.amount } +
            // "You can add": nobody adds a penalty.
            sumOf<RuleModifier.InitiativeAbility> { mod(it.ability).coerceAtLeast(0) }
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
        val armorBased = armorBase() + shieldBonus
        val formulas =
            (modifiers.filterIsInstance<RuleModifier.ArmorClassFormula>() + unarmoredDefenses()).map { formula ->
                formula.base + formula.abilities.sumOf(::mod) + if (formula.allowsShield) shieldBonus else 0
            }
        return (formulas + armorBased).max() + sumOf<RuleModifier.ArmorClassBonus> { it.amount }
    }

    /** 2014: "If you already have the Unarmored Defense feature, you can't gain it again from another class." */
    private fun unarmoredDefenses(): List<RuleModifier.ArmorClassFormula> {
        val all = modifiers.filterIsInstance<RuleModifier.UnarmoredDefense>()
        // The features are in the order in which the classes were taken.
        val gained = if (resolution.edition == RulesEdition.Edition2014) all.take(1) else all
        return gained
            .filter { resolution.armor == null && (it.allowsShield || resolution.shield == null) }
            .map { RuleModifier.ArmorClassFormula(10, listOf(Ability.Dexterity, it.ability), it.allowsShield) }
    }

    private fun armorBase(): Int {
        val armor =
            resolution.armor?.takeUnless { RuleModifier.NoArmorBenefit in modifiers }
                ?: return 10 + mod(Ability.Dexterity)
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

    /** What heavy armour worn without the Strength for it takes from every speed. */
    private val armorPenalty: Int
        get() {
            val armor = resolution.armor
            val tooWeak =
                armor?.category == ArmorCategory.Heavy &&
                    armor.strengthRequirement?.let { scores.strength < it } == true &&
                    modifiers.none { it == RuleModifier.IgnoreHeavyArmorSpeedPenalty }
            return if (tooWeak) 10 else 0
        }

    /** Species speed (30 feet until a species is chosen), bonuses and [armorPenalty]. */
    private val walkingSpeed: StatValue<Int> by lazy {
        val base = resolution.species?.speed ?: 30
        val set = modifiers.filterIsInstance<RuleModifier.SpeedSet>().maxOfOrNull { it.feet } ?: 0
        stat(StatKey.Speed, maxOf(set, base + sumOf<RuleModifier.SpeedBonus> { it.amount } - armorPenalty))
    }

    /**
     * The best of the speeds given for each mode. One equal to the walking speed already has what changes that, a
     * correction by hand included; one with feet of its own takes the bonuses and the penalty itself.
     */
    private fun specialSpeeds(): Map<SpeedMode, StatValue<Int>> =
        buildMap {
            SpeedMode.entries.forEach { mode ->
                val key = StatKey.SpecialSpeed(mode)
                val bonus = sumOf<RuleModifier.SpeedBonus> { if (mode in it.modes) it.amount else 0 }
                val best =
                    modifiers.filterIsInstance<RuleModifier.SpecialSpeed>().filter { it.mode == mode }.maxOfOrNull {
                        it.feet?.let { feet -> feet + bonus - armorPenalty } ?: walkingSpeed.value
                    }
                if (best != null || key in overrides) put(mode, stat(key, best ?: 0))
            }
        }

    private val pactLevels: Int
        get() = casters().filter { it.progression == CasterProgression.Pact }.sumOf { it.level }

    private fun casters(): List<CasterClassLevel> =
        resolution.classes.mapNotNull { resolved ->
            resolved.activeSpellcasting?.let { CasterClassLevel(it.progression, resolved.level) }
        }

    private fun spellcasting(): List<SpellcastingLine> =
        resolution.classes.mapNotNull { resolved ->
            val casting = resolved.activeSpellcasting ?: return@mapNotNull null
            val classId = resolved.definition.id
            spellcastingLine(classId, casting.ability, className = Weapon.kindOf(classId))
        }

    /** [source] is a class, or what gives spells that come from none ([className] null). */
    private fun spellcastingLine(
        source: String,
        ability: Ability,
        className: String?,
    ): SpellcastingLine {
        val covers = { scope: SpellScope ->
            (scope.classes.isEmpty() || className in scope.classes) &&
                (scope.ability == null || scope.ability == ability)
        }
        val dc = sumOf<RuleModifier.SpellSaveDcBonus> { if (covers(it.scope)) it.amount else 0 }
        val attack = sumOf<RuleModifier.SpellAttackBonus> { if (covers(it.scope)) it.amount else 0 }
        return SpellcastingLine(
            classId = source,
            ability = ability,
            saveDc = stat(StatKey.SpellSaveDc(source), 8 + pb + mod(ability) + dc),
            attackBonus = stat(StatKey.SpellAttackBonus(source), pb + mod(ability) + attack),
        )
    }

    private fun pactMagic(): PactMagicLine? {
        val pact = SpellSlots.pactMagic(pactLevels) ?: return null
        return PactMagicLine(stat(StatKey.PactSlots, pact.slots), pact.slotLevel)
    }

    private fun carrying(): CarryingLimits {
        val larger = modifiers.any { it == RuleModifier.CountsAsLargerForCarrying }
        val size = if (larger) CarryingCapacity.largerSize(resolution.size) else resolution.size
        return CarryingCapacity.of(scores.strength, size)
    }

    private val attacks get() = AttackCalculator(resolution, modifiers, featureModifiers, pb, ::mod)
}
