package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.character.CharacterDocument
import io.github.edocap2710.fiveeapp.core.data.character.CharacterRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRules
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRulesLoader
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceOption
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceSpec
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceTopic
import io.github.edocap2710.fiveeapp.core.data.rules.RulesSource
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScoreMethod
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.DiceRoller
import io.github.edocap2710.fiveeapp.core.rules.Evaluation
import io.github.edocap2710.fiveeapp.core.rules.FourD6DropLowest
import io.github.edocap2710.fiveeapp.core.rules.PendingDecision
import io.github.edocap2710.fiveeapp.core.rules.ProficiencyLevel
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem
import io.github.edocap2710.fiveeapp.core.rules.Size
import io.github.edocap2710.fiveeapp.feature.characters.fallbackName
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything the builder screen shows. */
data class BuilderUiState(
    val loading: Boolean = true,
    /** True when an existing character is edited. */
    val editing: Boolean = false,
    val edition: RulesEdition = RulesEdition.Edition2024,
    val step: BuilderStep = BuilderStep.Class,
    val steps: List<BuilderStep> = BuilderStep.entries,
    val classes: List<PickItem> = emptyList(),
    val subclasses: List<PickItem> = emptyList(),
    val species: List<PickItem> = emptyList(),
    val backgrounds: List<PickItem> = emptyList(),
    val log: CharacterLog = CharacterLog(RulesEdition.Edition2024),
    val rules: CharacterRules = CharacterRules.Empty,
    val evaluation: Evaluation? = null,
    val abilities: AbilityDraft = AbilityDraft(),
    val increases: IncreaseDraft = IncreaseDraft(),
    val name: String = "",
    /** Set once the character is saved: the screen then leaves for it. */
    val savedId: Long? = null,
) {
    val classId: String? get() =
        log.decisions
            .filterIsInstance<Decision.GainClassLevel>()
            .firstOrNull()
            ?.classId
    val subclassId: String? get() =
        log.decisions
            .filterIsInstance<Decision.ChooseSubclass>()
            .lastOrNull()
            ?.subclassId
    val speciesId: String? get() = species()?.speciesId
    val size: Size? get() = species()?.size
    val backgroundId: String?
        get() =
            log.decisions
                .filterIsInstance<Decision.ChooseBackground>()
                .lastOrNull()
                ?.backgroundId
    val selections: Map<ChoiceId, List<String>> get() = log.selections

    /** The sizes the species offers, when it offers more than one. */
    val sizes: Set<Size>
        get() =
            speciesId
                ?.let { rules.catalog.species[it]?.sizes }
                .orEmpty()
                .takeIf { it.size > 1 }
                .orEmpty()

    /** True when the class picks its subclass at level 1 (2014 cleric, sorcerer, warlock). */
    val needsSubclass: Boolean get() = classId?.let { rules.catalog.classes[it]?.subclassLevel } == 1

    val backgroundAbilities: Set<Ability>
        get() = backgroundId?.let { rules.catalog.backgrounds[it]?.abilityOptions }.orEmpty()

    /** Fixed increases of a 2014 species. */
    val speciesIncreases: Map<Ability, Int>
        get() =
            speciesId
                ?.let {
                    rules.catalog.species[it]
                        ?.grants
                        ?.abilityIncreases
                }.orEmpty()

    fun choicesOf(step: BuilderStep): List<ChoiceSpec> = rules.choices.filter { it.step == step }

    /** Picks still missing for [id]. */
    fun remaining(id: ChoiceId): Int =
        evaluation
            ?.pending
            ?.filterIsInstance<PendingDecision.Choice>()
            ?.firstOrNull { it.choiceId == id }
            ?.remaining ?: 0

    /** Steps with something still to decide. */
    val incompleteSteps: Set<BuilderStep>
        get() {
            val pending = evaluation?.pending.orEmpty()
            val choiceSteps =
                pending
                    .filterIsInstance<PendingDecision.Choice>()
                    .mapNotNull { choice -> rules.choices.firstOrNull { it.id == choice.choiceId }?.step }
            val basics =
                pending.mapNotNull {
                    when (it) {
                        PendingDecision.FirstClassLevel, is PendingDecision.Subclass -> BuilderStep.Class

                        PendingDecision.Species, PendingDecision.SpeciesSize -> BuilderStep.Species

                        PendingDecision.Background -> BuilderStep.Background

                        PendingDecision.AbilityScores,
                        PendingDecision.BackgroundAbilityIncreases,
                        -> BuilderStep.Abilities

                        else -> null
                    }
                }
            val unnamed = if (name.isBlank()) listOf(BuilderStep.Details) else emptyList()
            return (choiceSteps + basics + unnamed).toSet()
        }

    /**
     * The options of [spec]; expertise in "any proficiency" offers the character's skill and tool
     * proficiencies as they are now.
     */
    fun optionsOf(spec: ChoiceSpec): List<ChoiceOption> {
        val offered = if (spec.topic == ChoiceTopic.Expertise && spec.anyOption) proficiencies() else spec.options
        if (spec.topic == ChoiceTopic.Gold) return emptyList()
        // A pick that is no longer offered (a spell taken out of the spellbook, a book turned off) stays
        // visible, so the player can see the problem and take it back.
        val gone = selections[spec.id].orEmpty() - offered.map { it.value }.toSet()
        return offered + gone.map(::optionOf)
    }

    private fun optionOf(value: String): ChoiceOption {
        if (':' !in value) return ChoiceOption(value)
        val entry = rules.entries[EntryId(value)]
        return ChoiceOption(value, entry?.name ?: EntryId(value).fallbackName(), entry?.id, entry?.source)
    }

    /** The skills and tools the character is proficient in. */
    private fun proficiencies(): List<ChoiceOption> {
        val sheet = evaluation?.sheet ?: return emptyList()
        val skills =
            sheet.skills
                .filterValues { it.proficiency in proficient }
                .keys
                .map { ChoiceOption.of(it, edition) }
        val tools = sheet.proficiencies.tools.map(::optionOf)
        return skills + tools
    }

    /**
     * The options of [spec] the character already has from elsewhere: a second proficiency in the same skill,
     * tool or language would be wasted, and the rules let the player take another one.
     */
    fun alreadyKnown(spec: ChoiceSpec): Set<String> {
        val sheet = evaluation?.sheet ?: return emptySet()
        val skills =
            sheet.skills
                .filterValues { it.proficiency in proficient }
                .keys
                .map { it.id }
        val known =
            when (spec.topic) {
                ChoiceTopic.Skills -> skills
                ChoiceTopic.Tools -> sheet.proficiencies.tools
                ChoiceTopic.SkillsOrTools -> skills + sheet.proficiencies.tools
                ChoiceTopic.Languages -> sheet.proficiencies.languages
                else -> emptyList()
            }
        return known.toSet() - selections[spec.id].orEmpty().toSet()
    }

    /** True for the prepared spells of a class whose spellbook is still empty: they are picked from it. */
    fun waitsForSpellbook(spec: ChoiceSpec): Boolean =
        spec.topic == ChoiceTopic.ClassSpells &&
            rules.choices.any { it.topic == ChoiceTopic.Spellbook && it.sourceId == spec.sourceId }

    /** Rules problems of the picks of the choice [id]. */
    fun problemsOf(id: ChoiceId): List<RulesProblem> = evaluation?.problems.orEmpty().filter { it.choiceId == id }

    private fun species(): Decision.ChooseSpecies? =
        log.decisions.filterIsInstance<Decision.ChooseSpecies>().lastOrNull()
}

private val proficient = setOf(ProficiencyLevel.Proficient, ProficiencyLevel.Expertise)

/** The choice a problem is about, if it is about one. */
internal val RulesProblem.choiceId: ChoiceId?
    get() =
        when (this) {
            is RulesProblem.TooManyOptions -> choiceId
            is RulesProblem.OptionNotAllowed -> choiceId
            is RulesProblem.DuplicateOption -> choiceId
            is RulesProblem.ExpertiseWithoutProficiency -> choiceId
            is RulesProblem.ChoiceNotAvailable -> choiceId
            else -> null
        }

/**
 * State holder of the level-1 builder. The draft is a [CharacterLog]: every pick edits it, and the rules
 * (catalog, choices, options) and the engine's evaluation are recomputed from it. Picks that the current
 * class, species or background no longer offer are dropped, and what the character wears is derived from
 * its starting equipment. The draft survives process death in [savedState].
 */
class BuilderViewModel(
    private val characterId: Long?,
    private val characters: CharacterRepository,
    private val preferences: UserPreferencesRepository,
    private val loader: CharacterRulesLoader,
    private val source: RulesSource,
    private val savedState: SavedStateHandle,
    private val roller: DiceRoller = DiceRoller.from(),
) : ViewModel() {
    private val state = MutableStateFlow(BuilderUiState(editing = characterId != null))
    val uiState: StateFlow<BuilderUiState> = state.asStateFlow()

    private var visibility = ContentVisibility()
    private var resolveJob: Job? = null
    private val subclassesByClass = mutableMapOf<String, List<PickItem>>()
    private var saving = false

    init {
        viewModelScope.launch { start() }
    }

    private suspend fun start() {
        val settings = preferences.preferences.first()
        val draft = savedState.get<String>(KEY_DRAFT)?.let(CharacterDocument::decode)
        val saved = characterId?.let { characters.character(it).first() }
        val log =
            draft?.toLog()
                ?: saved?.log
                ?: CharacterLog(
                    if (settings.edition == Edition.Classic) RulesEdition.Edition2014 else RulesEdition.Edition2024,
                )
        val edition = if (log.edition == RulesEdition.Edition2014) Edition.Classic else Edition.Modern
        visibility = settings.visibility.copy(edition = edition)
        val scores = log.decisions.filterIsInstance<Decision.SetAbilityScores>().lastOrNull()
        val increases = log.decisions.filterIsInstance<Decision.SetBackgroundAbilityIncreases>().lastOrNull()
        state.update {
            it.copy(
                edition = log.edition,
                log = log,
                step = savedState.get<String>(KEY_STEP)?.let { step -> BuilderStep.valueOf(step) } ?: it.step,
                name = savedState.get<String>(KEY_NAME) ?: saved?.name.orEmpty(),
                abilities = scores?.let(AbilityDraft::of) ?: it.abilities,
                increases = increases?.let { decision -> IncreaseDraft.of(decision.increases) } ?: it.increases,
            )
        }
        val parents = source.parents(Kind.Race, visibility)
        val classes = source.members(Kind.Class, EntryFilter.None, visibility).map(::pick)
        val species = source.members(Kind.Race, EntryFilter.None, visibility).filter { it.id !in parents }.map(::pick)
        val backgrounds = source.members(Kind.Background, EntryFilter.None, visibility).map(::pick)
        state.update { it.copy(classes = classes, species = species, backgrounds = backgrounds) }
        resolve(log)
    }

    private fun pick(summary: EntrySummary) = PickItem(summary.id, summary.name, summary.sources)

    /** Recomputes the rules and the evaluation of [log], then publishes them; a newer edit cancels this one. */
    private fun resolve(log: CharacterLog) {
        state.update { it.copy(log = log) }
        saveDraft()
        resolveJob?.cancel()
        resolveJob =
            viewModelScope.launch {
                var current = log
                var rules: CharacterRules
                var evaluation: Evaluation
                var rounds = 0
                while (true) {
                    rules = loader.load(current, visibility)
                    val offered = rules.choices.map { it.id }.toSet()
                    val stale = { decision: Decision ->
                        decision is Decision.MakeChoice && decision.choiceId !in offered
                    }
                    val kept = current.copy(decisions = current.decisions.filterNot(stale))
                    evaluation = rules.evaluate(kept)
                    val equip = rules.suggestedEquipment(evaluation).takeUnless { it == Decision.Equip() }
                    val next = kept.replacing(equip)
                    if (next == current || ++rounds >= MAX_ROUNDS) break
                    current = next
                }
                val classId =
                    current.decisions
                        .filterIsInstance<Decision.GainClassLevel>()
                        .firstOrNull()
                        ?.classId
                val subclasses = subclassesFor(classId, rules)
                state.update {
                    it.copy(
                        loading = false,
                        log = current,
                        rules = rules,
                        evaluation = evaluation,
                        subclasses = subclasses,
                        steps = stepsFor(rules, evaluation),
                    )
                }
                if (current != log) saveDraft()
            }
    }

    private suspend fun subclassesFor(
        classId: String?,
        rules: CharacterRules,
    ): List<PickItem> {
        if (classId == null || rules.catalog.classes[classId]?.subclassLevel != 1) return emptyList()
        return subclassesByClass[classId]
            ?: source
                .members(Kind.Subclass, EntryFilter(values = mapOf("class" to setOf(classId))), visibility)
                .map(::pick)
                .also { subclassesByClass[classId] = it }
    }

    /** The spells step only for characters with spells to pick or a spellcasting class. */
    private fun stepsFor(
        rules: CharacterRules,
        evaluation: Evaluation,
    ): List<BuilderStep> {
        val casts =
            rules.choices.any { it.step == BuilderStep.Spells } ||
                rules.grantedSpells.isNotEmpty() ||
                evaluation.sheet.spellcasting.isNotEmpty()
        return BuilderStep.entries.filter { it != BuilderStep.Spells || casts }
    }

    private fun edit(change: (CharacterLog) -> CharacterLog) = resolve(change(state.value.log))

    // Navigation between steps

    fun onStep(step: BuilderStep) {
        state.update { it.copy(step = step) }
        savedState[KEY_STEP] = step.name
        // The scores the step shows at first (the standard array in order) count once the player sees them.
        val hasScores =
            state.value.log.decisions
                .any { it is Decision.SetAbilityScores }
        if (step == BuilderStep.Abilities && !hasScores) updateAbilities { it }
    }

    fun onNext() {
        val steps = state.value.steps
        steps.getOrNull(steps.indexOf(state.value.step) + 1)?.let(::onStep)
    }

    fun onPrevious() {
        val steps = state.value.steps
        steps.getOrNull(steps.indexOf(state.value.step) - 1)?.let(::onStep)
    }

    // Class, species, background

    fun onSelectClass(id: EntryId) {
        if (id.value == state.value.classId) return
        edit { it.withClass(id.value) }
    }

    fun onSelectSubclass(id: EntryId) {
        val classId = state.value.classId ?: return
        edit { it.withSubclass(classId, id.value) }
    }

    fun onSelectSpecies(id: EntryId) {
        if (id.value == state.value.speciesId) return
        edit { it.replacing(Decision.ChooseSpecies(id.value)) }
    }

    fun onSelectSize(size: Size) {
        val speciesId = state.value.speciesId ?: return
        edit { it.replacing(Decision.ChooseSpecies(speciesId, size)) }
    }

    fun onSelectBackground(id: EntryId) {
        if (id.value == state.value.backgroundId) return
        state.update { it.copy(increases = IncreaseDraft()) }
        edit {
            it.replacing(Decision.ChooseBackground(id.value)).replacing<Decision.SetBackgroundAbilityIncreases>(null)
        }
    }

    // Ability scores

    fun onScoreMethod(method: AbilityScoreMethod) = updateAbilities { it.copy(method = method) }

    fun onStandardScore(
        ability: Ability,
        value: Int,
    ) = updateAbilities { it.withStandard(ability, value) }

    fun onPointBuy(
        ability: Ability,
        delta: Int,
    ) = updateAbilities { it.withPointBuy(ability, delta) }

    fun onRoll() =
        updateAbilities {
            it.withRolls(FourD6DropLowest.rollSet(roller).map { roll -> RolledScore(roll.total, roll.dice) })
        }

    fun onAssignRoll(
        ability: Ability,
        index: Int,
    ) = updateAbilities { it.withRoll(ability, index) }

    fun onManualScore(
        ability: Ability,
        delta: Int,
    ) = updateAbilities { it.withManual(ability, delta) }

    private fun updateAbilities(change: (AbilityDraft) -> AbilityDraft) {
        val draft = change(state.value.abilities)
        state.update { it.copy(abilities = draft) }
        val scores = draft.scores()
        edit { log -> log.replacing(scores?.let { Decision.SetAbilityScores(draft.method, it) }) }
    }

    fun onIncreaseMode(mode: IncreaseMode) = updateIncreases { it.copy(mode = mode) }

    fun onPlusTwo(ability: Ability) =
        updateIncreases { it.copy(plusTwo = ability, plusOne = it.plusOne.takeUnless { one -> one == ability }) }

    fun onPlusOne(ability: Ability) =
        updateIncreases { it.copy(plusOne = ability, plusTwo = it.plusTwo.takeUnless { two -> two == ability }) }

    fun onOneOfThree(ability: Ability) = updateIncreases { it.withOne(ability) }

    private fun updateIncreases(change: (IncreaseDraft) -> IncreaseDraft) {
        val draft = change(state.value.increases)
        state.update { it.copy(increases = draft) }
        val increases = draft.increases(state.value.backgroundAbilities)
        edit { log -> log.replacing(increases?.let(Decision::SetBackgroundAbilityIncreases)) }
    }

    // Choices

    /** [value] was tapped among the options of the choice [spec]. */
    fun onToggleOption(
        spec: ChoiceSpec,
        value: String,
    ) {
        val current = state.value.selections[spec.id].orEmpty()
        edit { it.withChoice(spec.id, toggled(current, value, spec.count)) }
    }

    /** Rolls the starting gold of [spec] (`5d4 × 10`) and records it in gold pieces. */
    fun onRollGold(spec: ChoiceSpec) {
        val label = spec.label ?: return
        val dice = label.substringBefore(" ×").trim()
        val multiplier = label.substringAfter("× ", "1").trim().toIntOrNull() ?: 1
        val count = dice.substringBefore('d').toIntOrNull() ?: return
        val sides = dice.substringAfter('d').toIntOrNull() ?: return
        val gold = (1..count).sumOf { roller.roll(sides) } * multiplier
        edit { it.withChoice(spec.id, listOf(gold.toString())) }
    }

    // Name and save

    fun onNameChange(name: String) {
        state.update { it.copy(name = name) }
        savedState[KEY_NAME] = name
    }

    /** Saves the character; the screen leaves once [BuilderUiState.savedId] is set. */
    fun onSave() {
        val current = state.value
        if (current.name.isBlank() || current.loading || saving) return
        saving = true
        viewModelScope.launch {
            resolveJob?.join()
            val log = state.value.log
            val names =
                log
                    .entryIds()
                    .mapNotNull { id ->
                        state.value.rules.entries[id]
                            ?.let { id to it.name }
                    }.toMap()
            val id =
                if (characterId == null) {
                    characters.create(current.name, log, names)
                } else {
                    characters.update(characterId, current.name, log, names)
                    characterId
                }
            savedState.remove<String>(KEY_DRAFT)
            state.update { it.copy(savedId = id) }
        }
    }

    private fun saveDraft() {
        val log = state.value.log
        savedState[KEY_DRAFT] = CharacterDocument.of(log, emptyMap()).encode()
    }

    companion object {
        private const val KEY_DRAFT = "draft"
        private const val KEY_STEP = "step"
        private const val KEY_NAME = "name"

        /** Dropping stale picks and deriving the equipment settle in one or two rounds. */
        private const val MAX_ROUNDS = 4
    }
}
