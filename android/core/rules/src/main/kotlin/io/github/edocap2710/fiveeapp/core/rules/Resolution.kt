package io.github.edocap2710.fiveeapp.core.rules

/** One class level, in the order the levels were taken. */
internal data class TakenLevel(
    val definition: ClassDefinition,
    val hitPoints: HitPointGain,
)

/** Levels in one class and its subclass, once resolved. */
internal data class ResolvedClass(
    val definition: ClassDefinition,
    val level: Int,
    val subclass: SubclassDefinition?,
) {
    /** The Spellcasting feature in effect at this level, if any; a subclass's (Eldritch Knight…) comes first. */
    val activeSpellcasting: Spellcasting?
        get() = (subclass?.spellcasting ?: definition.spellcasting)?.takeIf { level >= it.firstLevel }
}

internal data class ActiveFeature(
    val id: FeatureId,
    val sourceClassId: String?,
)

/** A weapon in use and the inventory line it is on, if the character keeps an inventory. */
internal data class HeldWeapon(
    val weapon: Weapon,
    val line: InventoryLine? = null,
    /** Its magic does not work without attunement. */
    val unattuned: Boolean = false,
)

/** Magic ammunition the character carries and the inventory line it is on. */
internal data class CarriedAmmunition(
    val itemId: String,
    val line: Int,
    val ammunition: Ammunition,
)

/**
 * Folds a decision log into the character's resolved state: class levels, subclasses, ability scores,
 * proficiencies, features and choices, collecting rule problems and pending decisions on the way.
 * Multiclass prerequisites are checked against the scores at the character level of each new class.
 */
internal class Resolution(
    private val catalog: RulesCatalog,
    val edition: RulesEdition,
    private val decisions: List<Decision>,
    private val checkMulticlassPrerequisites: Boolean = true,
) {
    val problems = mutableListOf<RulesProblem>()
    private val pendingDecisions = mutableListOf<PendingDecision>()
    private val pendingChoices = mutableListOf<PendingDecision>()

    private var scoresDecision: Decision.SetAbilityScores? = null
    private var speciesDecision: Decision.ChooseSpecies? = null
    private var backgroundDecision: Decision.ChooseBackground? = null
    private var backgroundIncreases: Map<Ability, Int>? = null
    private val subclassDecisions = linkedMapOf<String, String>()
    private val improvementDecisions = linkedMapOf<Pair<String, Int>, Improvement>()
    private val choiceDecisions = linkedMapOf<ChoiceId, List<String>>()
    private var equipDecision: Decision.Equip? = null
    private var inventory: Inventory? = null
    private var ignoredLevels = 0

    /** Class level decisions read so far, unknown classes included. */
    private var levelDecisions = 0

    val levels = mutableListOf<TakenLevel>()
    val overrides = linkedMapOf<StatKey, Int>()

    lateinit var classes: List<ResolvedClass>
        private set
    var species: SpeciesDefinition? = null
        private set
    var size: Size = Size.Medium
        private set
    var background: BackgroundDefinition? = null
        private set
    var armor: Armor? = null
        private set
    var shield: Shield? = null
        private set
    val weapons = mutableListOf<HeldWeapon>()
    val ammunition = mutableListOf<CarriedAmmunition>()

    /** Items in use whose magic works, once per item: effects of the same name do not add up (both editions). */
    val activeItems = mutableListOf<ItemDefinition>()

    /** Pounds, coins included. */
    var carriedWeight = 0.0
        private set
    var attunedItems = 0
        private set

    val features = mutableListOf<ActiveFeature>()
    val savingThrows = linkedSetOf<Ability>()
    val skills = linkedSetOf<Skill>()
    val expertise = linkedSetOf<Skill>()
    val armorTraining = linkedSetOf<ArmorTraining>()
    val weaponProficiencies = linkedSetOf<WeaponProficiency>()
    val tools = linkedSetOf<String>()
    val toolExpertise = linkedSetOf<String>()
    val languages = linkedSetOf<String>()
    val otherChoices = linkedMapOf<ChoiceId, List<String>>()

    /** Ability scores with every increase applied, before manual overrides. */
    lateinit var scores: AbilityScores
        private set

    private val usedChoiceIds = mutableSetOf<ChoiceId>()
    private val expandedFeats = mutableSetOf<FeatureId>()

    /** How many times each repeatable feat was taken again, outside Ability Score Improvements. */
    private val takenAgain = mutableMapOf<FeatureId, Int>()
    private val fixedExpertise = mutableSetOf<Skill>()
    private val expertiseRequests = mutableListOf<Pair<ChoiceId, String>>()
    private val increases = mutableListOf<ScoreIncrease>()

    private data class ScoreIncrease(
        val ability: Ability,
        val amount: Int,
        val maximum: Int,
    )

    init {
        decisions.forEach(::fold)
        if (ignoredLevels > 0) problems += RulesProblem.TooManyLevels(levels.size + ignoredLevels)
        resolveSpeciesAndBackground()
        resolveClasses()
        resolveEquipment()
        resolveGrants()
        resolveScores()
    }

    val characterLevel: Int get() = levels.size

    /** Every pending decision: basics first, then subclasses and improvements, then choices. */
    val pending: List<PendingDecision> get() = pendingDecisions + pendingChoices

    private fun fold(decision: Decision) {
        when (decision) {
            is Decision.SetAbilityScores -> {
                scoresDecision = decision
            }

            is Decision.ChooseSpecies -> {
                speciesDecision = decision
            }

            is Decision.ChooseBackground -> {
                backgroundDecision = decision
            }

            is Decision.SetBackgroundAbilityIncreases -> {
                backgroundIncreases = decision.increases
            }

            is Decision.GainClassLevel -> {
                gainLevel(decision)
            }

            is Decision.ChooseSubclass -> {
                subclassDecisions[decision.classId] = decision.subclassId
            }

            is Decision.ImproveAbilities -> {
                improvementDecisions[decision.classId to decision.classLevel] = decision.improvement
            }

            is Decision.MakeChoice -> {
                choiceDecisions[decision.choiceId] = decision.options
            }

            is Decision.Equip -> {
                equipDecision = decision
            }

            is Decision.SetInventory -> {
                inventory = decision.inventory
            }

            // Kept for the sheet: the engine has nothing to compute from them.
            is Decision.SetAttacks -> {}

            is Decision.Override -> {
                if (decision.value == null) overrides.remove(decision.key) else overrides[decision.key] = decision.value
            }
        }
    }

    private fun gainLevel(decision: Decision.GainClassLevel) {
        levelDecisions++
        val definition = catalog.classes[decision.classId]
        if (definition == null) {
            problems += RulesProblem.UnknownReference(ReferenceKind.Class, decision.classId)
            return
        }
        if (levels.size >= MAX_CHARACTER_LEVEL) {
            ignoredLevels++
            return
        }
        val classLevel = levels.count { it.definition.id == definition.id } + 1
        var hitPoints = decision.hitPoints
        if (hitPoints is HitPointGain.Rolled && hitPoints.value !in 1..definition.hitDie.sides) {
            problems +=
                RulesProblem.HitPointRollOutOfRange(definition.id, classLevel, hitPoints.value, definition.hitDie)
            hitPoints = HitPointGain.Rolled(hitPoints.value.coerceIn(1, definition.hitDie.sides))
        }
        if (checkMulticlassPrerequisites && classLevel == 1 && levels.isNotEmpty()) {
            checkMulticlass(definition)
        }
        levels += TakenLevel(definition, hitPoints)
    }

    private fun checkMulticlass(newClass: ClassDefinition) {
        // By level, not by position in the log: editing an early decision moves it to the end.
        val then = CharacterLog(edition, decisions).upToLevel(levelDecisions - 1)
        val scoresThen = Resolution(catalog, edition, then.decisions, checkMulticlassPrerequisites = false).scores
        val involved = levels.map { it.definition }.distinctBy { it.id } + newClass
        involved
            .filterNot { it.multiclassRequirement.isMetBy(scoresThen) }
            .forEach {
                problems += RulesProblem.MulticlassPrerequisiteNotMet(newClass.id, it.id, it.multiclassRequirement)
            }
    }

    private fun resolveClasses() {
        val levelsByClass = levels.groupBy { it.definition.id }
        classes =
            levelsByClass.values.map { classLevels ->
                val definition = classLevels.first().definition
                ResolvedClass(definition, classLevels.size, resolveSubclass(definition, classLevels.size))
            }
        subclassDecisions
            .filterKeys { it !in levelsByClass }
            .forEach { (classId, subclassId) -> problems += RulesProblem.SubclassNotAvailable(classId, subclassId) }
        if (levels.isEmpty()) pendingDecisions += PendingDecision.FirstClassLevel
        classes
            .filter { it.subclass == null && it.level >= it.definition.subclassLevel }
            .forEach { pendingDecisions += PendingDecision.Subclass(it.definition.id) }
        resolveImprovementSlots()
    }

    private fun resolveSubclass(
        definition: ClassDefinition,
        level: Int,
    ): SubclassDefinition? {
        val subclassId = subclassDecisions[definition.id] ?: return null
        val subclass = catalog.subclasses[subclassId]
        return when {
            subclass == null -> {
                problems += RulesProblem.UnknownReference(ReferenceKind.Subclass, subclassId)
                null
            }

            subclass.classId != definition.id || level < definition.subclassLevel -> {
                problems += RulesProblem.SubclassNotAvailable(definition.id, subclassId)
                null
            }

            else -> {
                subclass
            }
        }
    }

    private fun resolveImprovementSlots() {
        improvementDecisions.keys
            .filterNot { (classId, classLevel) -> isImprovementSlot(classId, classLevel) }
            .forEach { (classId, classLevel) ->
                problems += RulesProblem.AbilityScoreImprovementNotAvailable(classId, classLevel)
            }
        classes.forEach { resolved ->
            resolved.definition.abilityScoreImprovementLevels
                .filter { it <= resolved.level && (resolved.definition.id to it) !in improvementDecisions }
                .sorted()
                .forEach { pendingDecisions += PendingDecision.AbilityScoreImprovement(resolved.definition.id, it) }
        }
    }

    private fun isImprovementSlot(
        classId: String,
        classLevel: Int,
    ): Boolean {
        val resolved = classes.firstOrNull { it.definition.id == classId } ?: return false
        return classLevel in resolved.definition.abilityScoreImprovementLevels && classLevel <= resolved.level
    }

    private fun resolveSpeciesAndBackground() {
        if (scoresDecision == null) pendingDecisions += PendingDecision.AbilityScores
        val speciesChoice = speciesDecision
        species = speciesChoice?.let { lookup(catalog.species, it.speciesId, ReferenceKind.Species) }
        if (speciesChoice == null) pendingDecisions += PendingDecision.Species
        species?.let { resolveSize(it, speciesChoice?.size) }

        val backgroundChoice = backgroundDecision
        background = backgroundChoice?.let { lookup(catalog.backgrounds, it.backgroundId, ReferenceKind.Background) }
        if (backgroundChoice == null) pendingDecisions += PendingDecision.Background
        val needsIncreases = background?.abilityOptions?.isNotEmpty() == true
        if (needsIncreases && backgroundIncreases == null) {
            pendingDecisions += PendingDecision.BackgroundAbilityIncreases
        }
    }

    private fun resolveSize(
        definition: SpeciesDefinition,
        chosen: Size?,
    ) {
        size =
            when {
                chosen != null && chosen in definition.sizes -> {
                    chosen
                }

                chosen != null -> {
                    problems += RulesProblem.SizeNotAvailable(definition.id, chosen)
                    definition.sizes.firstOrNull() ?: Size.Medium
                }

                definition.sizes.size > 1 -> {
                    pendingDecisions += PendingDecision.SpeciesSize
                    if (Size.Medium in definition.sizes) Size.Medium else definition.sizes.first()
                }

                else -> {
                    definition.sizes.firstOrNull() ?: Size.Medium
                }
            }
    }

    private fun resolveEquipment() {
        val carried = inventory
        if (carried != null) {
            resolveInventory(carried)
            return
        }
        val equip = equipDecision ?: return
        armor = equip.armorId?.let { lookup(catalog.armor, it, ReferenceKind.Armor) }
        shield = equip.shieldId?.let { lookup(catalog.shields, it, ReferenceKind.Shield) }
        equip.weaponIds.mapNotNullTo(weapons) { id ->
            lookup(catalog.weapons, id, ReferenceKind.Weapon)?.let { HeldWeapon(it) }
        }
    }

    /** What an item the catalog does not know does is for the player to add: it is no problem. */
    private fun resolveInventory(carried: Inventory) {
        val inUse = carried.lines.filter { it.inUse && it.quantity > 0 }

        fun <T> used(map: Map<String, T>): List<Pair<InventoryLine, T>> =
            inUse.mapNotNull { line -> line.itemId?.let { map[it] }?.let { line to it } }

        val armors =
            used(catalog.armor).map { (line, worn) ->
                if (worn.requiresAttunement && !line.attuned) worn.copy(magicBonus = 0) else worn
            }
        val shields =
            used(catalog.shields).map { (line, held) ->
                if (held.requiresAttunement && !line.attuned) {
                    held.copy(armorClassBonus = held.armorClassBonus - held.magicBonus, magicBonus = 0)
                } else {
                    held
                }
            }
        armor = armors.maxByOrNull { it.baseArmorClass + it.magicBonus }
        shield = shields.maxByOrNull { it.armorClassBonus }
        used(catalog.weapons).mapTo(weapons) { (line, weapon) ->
            val mundane = weapon.requiresAttunement && !line.attuned
            HeldWeapon(
                weapon = if (mundane) weapon.copy(magicBonus = 0, damageBonus = 0) else weapon,
                line = line,
                unattuned = mundane,
            )
        }
        // Ammunition is carried, not wielded.
        carried.lines.filter { it.quantity > 0 }.mapNotNullTo(ammunition) { line ->
            catalog.items[line.itemId]?.let { item ->
                item.ammunition?.let { CarriedAmmunition(item.id, line.key, it) }
            }
        }
        used(catalog.items)
            .filter { (line, item) -> item.effect != null && (line.attuned || !item.requiresAttunement) }
            .map { it.second }
            .distinctBy { Weapon.kindOf(it.id) }
            .toCollection(activeItems)
        carriedWeight =
            carried.coins.weight +
            carried.lines.sumOf { (it.weight ?: catalog.items[it.itemId]?.weight ?: 0.0) * it.quantity }
        val attuned = carried.lines.filter { it.attuned }
        attunedItems = attuned.size

        if (armors.size > 1) problems += RulesProblem.SeveralArmors(armors.size)
        if (shields.size > 1) problems += RulesProblem.SeveralShields(shields.size)
        if (shields.isNotEmpty() && weapons.any { it.line?.offHand == true }) problems += RulesProblem.ShieldInOffHand
        attuned
            .mapNotNull { it.itemId }
            .groupBy(Weapon::kindOf)
            .values
            .filter { it.size > 1 }
            .forEach { problems += RulesProblem.AttunedTwice(it.first()) }
    }

    private fun <T> lookup(
        map: Map<String, T>,
        id: String,
        kind: ReferenceKind,
    ): T? =
        map[id] ?: run {
            problems += RulesProblem.UnknownReference(kind, id)
            null
        }

    private fun resolveGrants() {
        species?.let { apply(it.grants, sourceClassId = null, embedded = null) }
        background?.let { apply(it.grants, sourceClassId = null, embedded = null) }
        classes.forEachIndexed { index, resolved ->
            val classId = resolved.definition.id
            val entryGrants =
                if (index ==
                    0
                ) {
                    resolved.definition.startingGrants
                } else {
                    resolved.definition.multiclassGrants
                }
            apply(entryGrants, classId, embedded = null)
            for (level in 1..resolved.level) {
                resolved.definition.progression[level]?.let { apply(it, classId, embedded = null) }
                resolved.subclass
                    ?.progression
                    ?.get(level)
                    ?.let { apply(it, classId, embedded = null) }
            }
        }
        improvementDecisions
            .filterKeys { (classId, classLevel) -> isImprovementSlot(classId, classLevel) }
            .forEach { (slot, improvement) -> applyImprovement(slot.first, slot.second, improvement) }
        resolveExpertise()
        (choiceDecisions.keys - usedChoiceIds).forEach { problems += RulesProblem.ChoiceNotAvailable(it) }
    }

    private fun applyImprovement(
        classId: String,
        classLevel: Int,
        improvement: Improvement,
    ) {
        when (improvement) {
            is Improvement.Increase -> {
                val values = improvement.increases.values.sorted()
                if (values == listOf(2) || values == listOf(1, 1)) {
                    improvement.increases.forEach { (ability, amount) ->
                        increases += ScoreIncrease(ability, amount, ABILITY_SCORE_CAP)
                    }
                } else {
                    problems +=
                        RulesProblem.InvalidAbilityScoreImprovement(classId, classLevel, improvement.increases)
                }
            }

            is Improvement.Feat -> {
                val feat =
                    catalog.improvementFeats[ClassLevel(classId, classLevel)]?.takeIf { it.id == improvement.featId }
                        ?: catalog.feats[improvement.featId]
                if (feat == null) {
                    problems += RulesProblem.UnknownReference(ReferenceKind.Feat, improvement.featId.value)
                    return
                }
                if (!expandedFeats.add(feat.id) && !feat.repeatable) {
                    problems += RulesProblem.DuplicateFeat(feat.id)
                    return
                }
                features += ActiveFeature(feat.id, classId)
                apply(feat.grants, classId, embedded = improvement.choices)
                (
                    improvement.choices.keys -
                        feat.grants.choices
                            .map { it.id }
                            .toSet()
                ).forEach { problems += RulesProblem.ChoiceNotAvailable(it) }
            }
        }
    }

    private fun apply(
        grants: Grants,
        sourceClassId: String?,
        embedded: Map<ChoiceId, List<String>>?,
    ) {
        savingThrows += grants.savingThrows
        skills += grants.skills
        fixedExpertise += grants.expertise
        armorTraining += grants.armor
        weaponProficiencies += grants.weapons
        tools += grants.tools
        languages += grants.languages
        grants.abilityIncreases.forEach { (ability, amount) ->
            increases += ScoreIncrease(ability, amount, ABILITY_SCORE_CAP)
        }
        grants.features.forEach { addFeature(it, sourceClassId) }
        grants.choices.forEach { applyChoice(it, sourceClassId, embedded) }
    }

    private fun addFeature(
        id: FeatureId,
        sourceClassId: String?,
    ) {
        features += ActiveFeature(id, sourceClassId)
        val feat = catalog.feats[id] ?: return
        if (expandedFeats.add(id)) {
            apply(feat.grants, sourceClassId, embedded = null)
        } else if (feat.repeatable) {
            val time = takenAgain.getOrDefault(id, 0)
            takenAgain[id] = time + 1
            catalog.repeatedFeats[id]?.getOrNull(time)?.let { apply(it.grants, sourceClassId, embedded = null) }
        } else {
            problems += RulesProblem.DuplicateFeat(id)
        }
    }

    private fun applyChoice(
        choice: ChoiceDefinition,
        sourceClassId: String?,
        embedded: Map<ChoiceId, List<String>>?,
    ) {
        if (embedded == null) usedChoiceIds += choice.id
        val selection = if (embedded == null) choiceDecisions[choice.id] else embedded[choice.id]
        if (selection == null && choice.optional) return
        if (selection == null) {
            pendingChoices += PendingDecision.Choice(choice.id, choice.kind, choice.count)
            return
        }
        val distinct = selection.distinct()
        selection
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .forEach { problems += RulesProblem.DuplicateOption(choice.id, it) }
        if (distinct.size > choice.count) {
            problems += RulesProblem.TooManyOptions(choice.id, distinct.size, choice.count)
        }
        // An optional choice may be left half made: taking one of Tasha's features asks for no other.
        if (distinct.size < choice.count && !choice.optional) {
            pendingChoices += PendingDecision.Choice(choice.id, choice.kind, choice.count - distinct.size)
        }
        distinct.take(choice.count).forEach { option ->
            when {
                !isAllowed(choice, option) -> problems += RulesProblem.OptionNotAllowed(choice.id, option)
                option !in choice.replaced -> applyOption(choice, option, sourceClassId)
            }
        }
    }

    private fun isAllowed(
        choice: ChoiceDefinition,
        option: String,
    ): Boolean {
        if (choice.options.isNotEmpty() && option !in choice.options) return false
        return when (choice.kind) {
            ChoiceKind.Skill -> Skill.fromId(option) != null

            ChoiceKind.SavingThrow, ChoiceKind.AbilityIncrease -> Ability.fromId(option) != null

            // Expertise is checked against proficiencies once every source is applied.
            ChoiceKind.Expertise,
            ChoiceKind.Tool,
            ChoiceKind.SkillOrTool,
            ChoiceKind.Language,
            ChoiceKind.Feature,
            ChoiceKind.Other,
            -> true
        }
    }

    private fun applyOption(
        choice: ChoiceDefinition,
        option: String,
        sourceClassId: String?,
    ) {
        when (choice.kind) {
            ChoiceKind.Skill -> {
                skills += Skill.fromId(option)!!
            }

            ChoiceKind.Expertise -> {
                expertiseRequests += choice.id to option
            }

            ChoiceKind.SavingThrow -> {
                savingThrows += Ability.fromId(option)!!
            }

            ChoiceKind.AbilityIncrease -> {
                increases += ScoreIncrease(Ability.fromId(option)!!, choice.amount, choice.maximum)
            }

            ChoiceKind.Tool -> {
                tools += option
            }

            ChoiceKind.SkillOrTool -> {
                val skill = Skill.fromId(option)
                if (skill != null) skills += skill else tools += option
            }

            ChoiceKind.Language -> {
                languages += option
            }

            ChoiceKind.Feature -> {
                addFeature(FeatureId(option), sourceClassId)
            }

            ChoiceKind.Other -> {
                otherChoices[choice.id] = otherChoices[choice.id].orEmpty() + option
            }
        }
    }

    private fun resolveExpertise() {
        expertise += fixedExpertise.filter { it in skills }
        expertiseRequests.forEach { (choiceId, option) ->
            val skill = Skill.fromId(option)
            when {
                skill != null && skill in skills -> expertise += skill
                skill == null && option in tools -> toolExpertise += option
                else -> problems += RulesProblem.ExpertiseWithoutProficiency(choiceId, option)
            }
        }
    }

    private fun resolveScores() {
        var current = baseScores()
        val fromBackground =
            backgroundIncreases
                ?.let { chosen ->
                    if (isValidBackgroundIncrease(chosen)) {
                        chosen.map { (ability, amount) -> ScoreIncrease(ability, amount, ABILITY_SCORE_CAP) }
                    } else {
                        problems += RulesProblem.InvalidBackgroundIncreases(chosen)
                        null
                    }
                }.orEmpty()
        (fromBackground + increases).forEach { (ability, amount, maximum) ->
            val before = current[ability]
            val target = before + amount
            current =
                if (target > maximum) {
                    problems += RulesProblem.AbilityAboveCap(ability, target, maximum)
                    current.with(ability, maxOf(before, maximum))
                } else {
                    current.with(ability, target)
                }
        }
        scores = current
    }

    private fun isValidBackgroundIncrease(chosen: Map<Ability, Int>): Boolean {
        val options = background?.abilityOptions.orEmpty()
        val values = chosen.values.sorted()
        return options.containsAll(chosen.keys) && (values == listOf(1, 2) || values == listOf(1, 1, 1))
    }

    private fun baseScores(): AbilityScores {
        val decision = scoresDecision ?: return AbilityScores.all(10)
        val scores = decision.scores
        when (decision.method) {
            AbilityScoreMethod.StandardArray -> {
                if (!StandardArray.matches(scores)) problems += RulesProblem.InvalidStandardArray(scores)
            }

            AbilityScoreMethod.PointBuy -> {
                checkRange(scores, PointBuy.scoreRange)
                val cost = PointBuy.totalCost(scores)
                if (cost != null && cost > PointBuy.BUDGET) {
                    problems += RulesProblem.PointBuyOverBudget(cost, PointBuy.BUDGET)
                }
            }

            AbilityScoreMethod.Rolled -> {
                checkRange(scores, FourD6DropLowest.scoreRange)
            }

            AbilityScoreMethod.Manual -> {
                checkRange(scores, manualScoreRange)
            }
        }
        return scores
    }

    private fun checkRange(
        scores: AbilityScores,
        range: IntRange,
    ) {
        Ability.entries
            .filter { scores[it] !in range }
            .forEach { problems += RulesProblem.AbilityScoreOutOfRange(it, scores[it], range) }
    }
}
