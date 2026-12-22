package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.character.CharacterDocument
import io.github.edocap2710.fiveeapp.core.data.character.CharacterDraft
import io.github.edocap2710.fiveeapp.core.data.character.CharacterRepository
import io.github.edocap2710.fiveeapp.core.data.character.DetailsDraft
import io.github.edocap2710.fiveeapp.core.data.explain.EntryPart
import io.github.edocap2710.fiveeapp.core.data.explain.ExplanationSource
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterLibrary
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRules
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRulesLoader
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceOption
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceSpec
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceTopic
import io.github.edocap2710.fiveeapp.core.data.rules.GrantedSpell
import io.github.edocap2710.fiveeapp.core.data.rules.RulesSource
import io.github.edocap2710.fiveeapp.core.data.rules.content
import io.github.edocap2710.fiveeapp.core.data.rules.withBooksOf
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScoreMethod
import io.github.edocap2710.fiveeapp.core.rules.CasterProgression
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.CharacterSheet
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.ClassLevel
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.DiceRoller
import io.github.edocap2710.fiveeapp.core.rules.Evaluation
import io.github.edocap2710.fiveeapp.core.rules.FourD6DropLowest
import io.github.edocap2710.fiveeapp.core.rules.HitDie
import io.github.edocap2710.fiveeapp.core.rules.HitPointGain
import io.github.edocap2710.fiveeapp.core.rules.Improvement
import io.github.edocap2710.fiveeapp.core.rules.MAX_CHARACTER_LEVEL
import io.github.edocap2710.fiveeapp.core.rules.PendingDecision
import io.github.edocap2710.fiveeapp.core.rules.ProficiencyLevel
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem
import io.github.edocap2710.fiveeapp.core.rules.Size
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.rules.WeaponProficiency
import io.github.edocap2710.fiveeapp.core.rules.abilityModifier
import io.github.edocap2710.fiveeapp.core.ui.books.BookChange
import io.github.edocap2710.fiveeapp.core.ui.books.BookShelf
import io.github.edocap2710.fiveeapp.feature.characters.booksAfter
import io.github.edocap2710.fiveeapp.feature.characters.details.DetailsEditor
import io.github.edocap2710.fiveeapp.feature.characters.details.DetailsSources
import io.github.edocap2710.fiveeapp.feature.characters.fallbackName
import io.github.edocap2710.fiveeapp.feature.characters.readable
import io.github.edocap2710.fiveeapp.feature.characters.shelfOf
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/** Everything the builder screen shows. */
data class BuilderUiState(
    val loading: Boolean = true,
    /** True when an existing character is edited. */
    val editing: Boolean = false,
    /** True when a saved character has changes that leaving would lose; a new one is kept as a draft. */
    val changed: Boolean = false,
    val edition: RulesEdition = RulesEdition.Edition2024,
    /** The books of the character, all of its edition; null until they are known. */
    val shelf: BookShelf? = null,
    val step: BuilderStep = BuilderStep.Class,
    val steps: List<BuilderStep> = CHARACTER_STEPS,
    /** The character level being decided, 2 or more; null while the whole character is edited. */
    val level: Int? = null,
    /** True when the builder was opened for a level of a saved character: it leaves from the level's last step. */
    val levelOnly: Boolean = false,
    /** The classes [level] can be taken in. */
    val levelClasses: List<LevelClassItem> = emptyList(),
    val improvement: ImprovementDraft = ImprovementDraft(),
    /** What [level] changes. */
    val recap: LevelRecap? = null,
    /** The character just before [level], for its scores then. */
    val scoresBefore: Map<Ability, Int> = emptyMap(),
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
    /** What the options and features on screen do, as far as it was read. */
    val explanations: Explanations = Explanations(),
    /** The lists of options the player filtered or unfolded, by the id of their choice. */
    val lists: Map<String, OptionListView> = emptyMap(),
    /** Set once the character is saved: the screen then leaves for it. */
    val savedId: Long? = null,
    /** The choice the builder was opened for: its step shows it first. */
    val focus: String? = null,
    /** What the classes of the list are like, by class. */
    val classFacts: Map<EntryId, ClassFacts> = emptyMap(),
) {
    val classId: String? get() =
        log.decisions
            .filterIsInstance<Decision.GainClassLevel>()
            .firstOrNull()
            ?.classId

    /** True when going back stays in the builder: at an earlier step, or at the character a level is part of. */
    val canGoBack: Boolean get() = steps.indexOf(step) > 0 || (level != null && !levelOnly)

    /** Those of the class, species and background still to pick: the later steps get their options from them. */
    val missingPicks: List<BuilderStep>
        get() =
            listOfNotNull(
                BuilderStep.Class.takeIf { classId == null },
                BuilderStep.Species.takeIf { speciesId == null },
                BuilderStep.Background.takeIf { backgroundId == null },
            )

    /** The class and class level of [level]. */
    val taken: ClassLevel? get() = level?.let { log.levels.getOrNull(it - 1) }

    /** The class whose subclass is picked here: that of the level, or the first one at level 1. */
    val subclassId: String? get() = (taken?.classId ?: classId)?.let(log::subclassOf)
    val characterLevel: Int get() = log.characterLevel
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
        get() {
            val written =
                speciesId
                    ?.let {
                        rules.catalog.species[it]
                            ?.grants
                            ?.abilityIncreases
                    }.orEmpty()
            // Those of a customized origin are picks.
            val moved =
                rules.choices
                    .filter { it.topic == ChoiceTopic.AbilityIncrease && it.step == BuilderStep.Species }
                    .flatMap { spec ->
                        selections[spec.id].orEmpty().mapNotNull(Ability::fromId).map { it to spec.amount }
                    }
            return written + moved
        }

    /** What the player can swap of the species, once they customize the origin (2014, Tasha's). */
    val originSwaps: List<ChoiceSpec>
        get() = choicesOf(BuilderStep.Species).filter { it.topic != ChoiceTopic.CustomOrigin }

    /** The switch for customizing the origin, for the species that allow it. */
    val customOrigin: ChoiceSpec?
        get() = choicesOf(BuilderStep.Species).firstOrNull { it.topic == ChoiceTopic.CustomOrigin }

    /** The choices of [step] that the level being decided brings, or those of level 1; what is optional comes last. */
    fun choicesOf(step: BuilderStep): List<ChoiceSpec> =
        rules.choices
            .filter { it.step == step && it.level == (level ?: 1) }
            .sortedBy { it.rank }

    /** True when [spec] has every pick it can take; an optional one is not, however little it asks. */
    fun isFilled(spec: ChoiceSpec): Boolean =
        if (spec.optional) selections[spec.id].orEmpty().size >= spec.count else remaining(spec.id) == 0

    /** Picks still missing for [id]. */
    fun remaining(id: ChoiceId): Int =
        evaluation
            ?.pending
            ?.filterIsInstance<PendingDecision.Choice>()
            ?.firstOrNull { it.choiceId == id }
            ?.remaining ?: 0

    /** Pending decisions with the level that asks for them, in the order of the levels. */
    val pendingByLevel: List<Pair<Int, PendingDecision>>
        get() =
            evaluation
                ?.pending
                .orEmpty()
                .map { levelOf(it, log, rules) to it }
                .sortedBy { it.first }

    /** What the level being decided still needs; everything when the whole character is edited. */
    val pending: List<PendingDecision>
        get() = pendingByLevel.filter { level == null || it.first == level }.map { it.second }

    /**
     * 2014 clerics, druids, paladins and wizards prepare spells anew after every long rest: there is nothing
     * to pick, only how many. The class is that of the level being decided, or the first one.
     */
    val dailyPreparation: Int?
        get() {
            val current = taken?.classId ?: classId ?: return null
            val casting = rules.catalog.classes[current]?.spellcasting ?: return null
            val sheet = evaluation?.sheet ?: return null
            val picked = rules.choices.any { it.sourceId.value == current && it.topic == ChoiceTopic.ClassSpells }
            if (edition != RulesEdition.Edition2014 || picked) return null
            if (sheet.spellcasting.none { it.classId == current }) return null
            val score = sheet.abilities[casting.ability]?.score?.value ?: return null
            val classLevel = sheet.classes.firstOrNull { it.classId == current }?.level ?: return null
            // Full casters add their level, the others half of it.
            val divisor = if (casting.progression == CasterProgression.Full) 1 else 2
            return maxOf(1, abilityModifier(score) + classLevel / divisor)
        }

    /** Steps with something still to decide. */
    val incompleteSteps: Set<BuilderStep>
        get() {
            val unnamed = if (level == null && name.isBlank()) listOf(BuilderStep.Details) else emptyList()
            return (pending.map { pendingStep(it, this) } + unnamed).toSet()
        }

    /** The spells given at the level being decided, or at level 1. */
    val grantedSpells: List<GrantedSpell> get() = rules.grantedSpells.filter { it.level == (level ?: 1) }

    /**
     * The options of [spec]; expertise in "any proficiency" offers the character's skill and tool
     * proficiencies as they are now.
     */
    fun optionsOf(spec: ChoiceSpec): List<ChoiceOption> {
        val offered =
            when {
                spec.topic != ChoiceTopic.Expertise -> spec.options

                spec.anyOption -> proficiencies()

                // Expertise among some skills (a wizard's Scholar) still needs proficiency in them.
                else -> proficiencies().map { it.value }.let { own -> spec.options.filter { it.value in own } }
            }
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
     * tool or language would be wasted (the rules let the player take another one), and so would a spell the
     * same class already has or an option that cannot be taken twice.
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
                ChoiceTopic.Skills -> {
                    if (spec.raisesKnown) expertiseSkills(sheet) else skills
                }

                ChoiceTopic.SavingThrows -> {
                    sheet.savingThrows
                        .filterValues { it.proficiency in proficient }
                        .keys
                        .map { it.id }
                }

                ChoiceTopic.Weapons -> {
                    knownWeapons(sheet)
                }

                ChoiceTopic.ProficiencySwap -> {
                    knownWeapons(sheet) + sheet.proficiencies.tools
                }

                ChoiceTopic.Expertise -> {
                    expertiseSkills(sheet)
                }

                ChoiceTopic.Tools -> {
                    sheet.proficiencies.tools
                }

                ChoiceTopic.SkillsOrTools -> {
                    skills + sheet.proficiencies.tools
                }

                ChoiceTopic.Languages -> {
                    sheet.proficiencies.languages
                }

                ChoiceTopic.Feats, ChoiceTopic.OptionalFeatures -> {
                    featuresTaken(sheet)
                }

                ChoiceTopic.Spells, ChoiceTopic.Cantrips, ChoiceTopic.ClassSpells, ChoiceTopic.Spellbook -> {
                    spellsHeld(
                        spec,
                    )
                }

                ChoiceTopic.FeatureOption,
                ChoiceTopic.WeaponMastery,
                ChoiceTopic.FeatureWeapons,
                ChoiceTopic.Plans,
                ChoiceTopic.KnownForms,
                -> {
                    pickedElsewhere(spec)
                }

                else -> {
                    emptyList()
                }
            }
        return known.toSet() - selections[spec.id].orEmpty().toSet()
    }

    private fun expertiseSkills(sheet: CharacterSheet): List<String> =
        sheet.skills
            .filterValues { it.proficiency == ProficiencyLevel.Expertise }
            .keys
            .map { it.id }

    private fun knownWeapons(sheet: CharacterSheet): List<String> =
        sheet.proficiencies.weapons
            .filterIsInstance<WeaponProficiency.Specific>()
            .map { it.weaponId }

    /** Feats and optional features the character has and cannot take again. */
    private fun featuresTaken(sheet: CharacterSheet): List<String> =
        sheet.features.filter { rules.catalog.feats[it]?.repeatable != true }.map { it.value }

    /** True if the character is proficient in the skill [option], or picked it and got expertise for it. */
    fun becomesExpertise(option: ChoiceOption): Boolean {
        val skill = Skill.fromId(option.value) ?: return false
        val level =
            evaluation
                ?.sheet
                ?.skills
                ?.get(skill)
                ?.proficiency ?: return false
        val picked = rules.choices.any { it.raisesKnown && option.value in selections[it.id].orEmpty() }
        return level == ProficiencyLevel.Expertise || (level == ProficiencyLevel.Proficient && !picked)
    }

    /** Feats the character cannot take again at the improvement [slot]. */
    fun featsTakenElsewhere(slot: ClassLevel): Set<String> {
        val here = (log.improvementAt(slot) as? Improvement.Feat)?.featId?.value
        val sheet = evaluation?.sheet ?: return emptySet()
        return sheet.features
            .filter { id ->
                val feat =
                    rules.catalog.feats[id] ?: rules.catalog.improvementFeats.values
                        .firstOrNull { it.id == id }
                feat != null && !feat.repeatable
            }.map { it.value }
            .toSet() - setOfNotNull(here)
    }

    /** Spells that the class of [spec] already has, from another choice or always prepared. */
    private fun spellsHeld(spec: ChoiceSpec): List<String> {
        val known = rules.knownSpells(log)
        val own = known.filter { it.choice == spec.id }
        val classId = own.firstOrNull()?.classId ?: rules.classOf(spec.sourceId) ?: return emptyList()
        // Preparing from the spellbook is the point of it: the book and the prepared spells are told apart.
        val book = spec.topic == ChoiceTopic.Spellbook
        return known
            .filter { it.classId == classId && it.choice != spec.id && (it.inSpellbook == book) }
            .map { it.id.value }
    }

    /**
     * Options the character has from the other choices like [spec]: with the same name, as earlier favored enemies, or
     * for weapons, plans and forms of the same feature.
     */
    private fun pickedElsewhere(spec: ChoiceSpec): List<String> =
        rules.choices
            .filter { it.id != spec.id && it.topic == spec.topic }
            .filter { it.label == spec.label || (it.topic in groupedBySource && it.sourceId == spec.sourceId) }
            .flatMap { rules.heldPicks(it, log) }

    /** Other sources of the spells picked in [spec]: having one twice wastes a pick, which the rules allow. */
    fun repeatedSpells(spec: ChoiceSpec): Map<String, List<String>> {
        if (spec.topic !in CharacterRules.SPELL_TOPICS) return emptyMap()
        val picked = rules.heldPicks(spec, log)
        return rules
            .repeatedSpells(log)
            .filterKeys { it.value in picked }
            .map { (id, sources) -> id.value to (sources - spec.sourceName).distinct().ifEmpty { sources.distinct() } }
            .toMap()
    }

    /** True for the prepared spells of a class whose spellbook is still empty: they are picked from it. */
    fun waitsForSpellbook(spec: ChoiceSpec): Boolean =
        spec.topic == ChoiceTopic.ClassSpells &&
            rules.choices.any { it.topic == ChoiceTopic.Spellbook && it.sourceId == spec.sourceId }

    /** Rules problems of the picks of the choice [id]. */
    fun problemsOf(id: ChoiceId): List<RulesProblem> = evaluation?.problems.orEmpty().filter { it.choiceId == id }

    /** Rules problems of the improvement at [slot]. */
    fun problemsOf(slot: ClassLevel): List<RulesProblem> =
        evaluation?.problems.orEmpty().filter {
            it is RulesProblem.InvalidAbilityScoreImprovement && ClassLevel(it.classId, it.classLevel) == slot
        }

    private fun species(): Decision.ChooseSpecies? =
        log.decisions.filterIsInstance<Decision.ChooseSpecies>().lastOrNull()
}

/**
 * This state with every list whose last pick was just made, or one taken back, folded again: what the player
 * had unfolded was to make that pick.
 */
private fun BuilderUiState.foldingCompleted(before: BuilderUiState): BuilderUiState =
    copy(
        lists =
            lists.mapValues { (id, view) ->
                val changed = (remaining(ChoiceId(id)) == 0) != (before.remaining(ChoiceId(id)) == 0)
                if (changed) view.copy(showAll = false) else view
            },
    )

/** This state without the texts and lists the player opened: another level has its own. */
private fun BuilderUiState.withListsClosed(): BuilderUiState =
    copy(explanations = explanations.copy(toggled = emptySet()), lists = emptyMap())

/** The steps of the whole character; [BuilderStep.Levels] and [BuilderStep.Spells] only when there is something. */
private val CHARACTER_STEPS =
    listOf(
        BuilderStep.Edition,
        BuilderStep.Class,
        BuilderStep.Species,
        BuilderStep.Background,
        BuilderStep.Abilities,
        BuilderStep.Choices,
        BuilderStep.Equipment,
        BuilderStep.Spells,
        BuilderStep.Levels,
        BuilderStep.Roleplay,
        BuilderStep.Details,
    )

/** Topics whose choices of one source are all about the same thing, whatever their names. */
private val groupedBySource = setOf(ChoiceTopic.FeatureWeapons, ChoiceTopic.Plans, ChoiceTopic.KnownForms)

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
 * State holder of the builder. The draft is a [CharacterLog]: every pick edits it, and the rules (catalog,
 * choices, options) and the engine's evaluation are recomputed from it. Picks that the draft no longer
 * offers are dropped, and what a character wears is derived from its starting equipment. The draft survives
 * process death in [savedState]. A new character is also kept in [drafting] from its first pick, so leaving the
 * builder loses nothing: [draftKey] opens it again. Changes to a saved one are only told ([BuilderUiState.changed]).
 *
 * The steps are those of the whole character, or of one level after the first ([BuilderUiState.level]):
 * gaining a level and changing an earlier one are the same steps. [levelUp] opens the builder of a saved
 * character on a new level, [start] on one of its decisions.
 */
class BuilderViewModel(
    private val characterId: Long?,
    private val levelUp: Boolean,
    private val start: BuilderStart?,
    private val characters: CharacterRepository,
    private val preferences: UserPreferencesRepository,
    private val loader: CharacterRulesLoader,
    private val library: CharacterLibrary,
    private val source: RulesSource,
    private val savedState: SavedStateHandle,
    private val detailsSources: DetailsSources,
    private val drafting: DraftSaving,
    private val draftKey: String? = null,
    explanations: ExplanationSource = ExplanationSource.None,
    private val roller: DiceRoller = DiceRoller.from(),
) : ViewModel() {
    private val levelOnly = levelUp || (start != null && start.level > 1)
    private val state =
        MutableStateFlow(
            if (characterId == null) {
                BuilderUiState(step = BuilderStep.Edition)
            } else {
                BuilderUiState(editing = true, levelOnly = levelOnly, steps = CHARACTER_STEPS - BuilderStep.Edition)
            },
        )
    val uiState: StateFlow<BuilderUiState> = state.asStateFlow()

    private var visibility = ContentVisibility()
    private var resolveJob: Job? = null
    private var relistJob: Job? = null
    private val subclassesByClass = mutableMapOf<String, List<PickItem>>()
    private var saving = false
    private val resolver = LogResolver(loader)
    private val explainer =
        Explainer(explanations, viewModelScope) { change ->
            state.update { it.copy(explanations = change(it.explanations)) }
        }

    /** Names stored with the character, for entries the content no longer has. */
    private var storedNames: Map<EntryId, String> = emptyMap()

    private val writtenDetails = MutableStateFlow<DetailsDraft?>(null)

    /** What a saved character was when it was opened, to tell whether it changed; null until it is shown. */
    private var opened: CharacterLog? = null

    /** False until the state shows what is being built: before that there is nothing to keep. */
    private var restored = false
    private var openedName = ""

    /** True when what changed since is no longer known, only that something did. */
    private var changedBefore = savedState[KEY_CHANGED] ?: false

    /** The key of the draft of this builder and of its roleplay details, once there is one. */
    private fun ownKey(): String =
        savedState.get<String>(KEY_DRAFT_KEY) ?: UUID.randomUUID().toString().also { savedState[KEY_DRAFT_KEY] = it }

    /** The roleplay details: they stay out of the log, and nothing here depends on them. */
    val details =
        DetailsEditor(
            scope = viewModelScope,
            source = detailsSources.suggestions,
            cropper = detailsSources.cropper,
            savedState = savedState,
            onChange = {
                writtenDetails.value = it
                onEdited()
            },
        )

    init {
        viewModelScope.launch { start() }
        viewModelScope.launch {
            writtenDetails.filterNotNull().collect { details -> detailsSources.drafts.write(ownKey(), details) }
        }
    }

    private suspend fun start() {
        val settings = preferences.preferences.first()
        val draft = savedState.get<String>(KEY_DRAFT)?.let(CharacterDocument::decode)
        val left = if (draft == null) draftKey?.let { drafting.read(it) } else null
        if (left != null) {
            savedState[KEY_DRAFT_KEY] = left.key
            savedState[KEY_NAME] = left.name
            savedState[KEY_STEP] = left.step
        }
        val saved = characterId?.let { characters.character(it).first() }
        storedNames = saved?.names ?: left?.document?.entryNames().orEmpty()
        details.open(
            savedState.get<String>(KEY_DRAFT_KEY)?.let { detailsSources.drafts.read(it) }
                ?: saved?.let { DetailsDraft(it.profile, characters.portrait(it.id)) }
                ?: DetailsDraft(),
        )
        val log =
            (draft ?: left?.document)?.toLog()
                ?: saved?.log?.let { if (levelUp) nextLevelOf(it) else it }?.withBooks()
                ?: newLog(
                    if (settings.edition ==
                        Edition.Classic
                    ) {
                        RulesEdition.Edition2014
                    } else {
                        RulesEdition.Edition2024
                    },
                )
        val scores = log.decisions.filterIsInstance<Decision.SetAbilityScores>().lastOrNull()
        val increases = log.decisions.filterIsInstance<Decision.SetBackgroundAbilityIncreases>().lastOrNull()
        state.update {
            it.copy(
                edition = log.edition,
                log = log,
                level = savedState[KEY_LEVEL] ?: openedLevel(log),
                step =
                    savedState.get<String>(KEY_STEP)?.let { name -> BuilderStep.entries.find { it.name == name } }
                        ?: start?.step
                        ?: it.step,
                focus = start?.choice,
                lists = start?.choice?.let { choice -> mapOf(choice to OptionListView(showAll = true)) }.orEmpty(),
                name = savedState.get<String>(KEY_NAME) ?: saved?.name.orEmpty(),
                abilities = scores?.let(AbilityDraft::of) ?: it.abilities,
                increases = increases?.let { decision -> IncreaseDraft.of(decision.increases) } ?: it.increases,
            )
        }
        state.value.level?.let { level ->
            state.update {
                it.copy(
                    step = if (levelUp && !savedState.contains(KEY_STEP)) BuilderStep.LevelClass else it.step,
                    improvement = improvementDraft(log, level),
                )
            }
        }
        openedName = state.value.name
        restored = true
        list(log)
        resolve(log)
    }

    /** A character saved before it could have books of its own gets the nearest ones of its edition. */
    private suspend fun CharacterLog.withBooks(): CharacterLog =
        if (books == null) copy(books = library.startingBooks(edition.content)) else this

    private suspend fun newLog(edition: RulesEdition) =
        CharacterLog(edition, books = library.startingBooks(edition.content))

    /** Lists the classes, species and backgrounds of the books of [log]. */
    private suspend fun list(log: CharacterLog) {
        visibility = library.visibility(log, preferences.preferences.first().visibility)
        subclassesByClass.clear()
        // What the character is built from stays in the lists when its book is turned off.
        val books = visibility.withBooksOf(log)
        val parents = source.parents(Kind.Race, books)
        val classes = source.members(Kind.Class, EntryFilter.None, books).map(::pick)
        val species = source.members(Kind.Race, EntryFilter.None, books).filter { it.id !in parents }.map(::pick)
        val backgrounds = source.members(Kind.Background, EntryFilter.None, books).map(::pick)
        val facts = loader.entries(classes.map { it.id }).mapValues { (_, entry) -> ClassFacts.of(entry) }
        state.update {
            it.copy(
                classes = classes,
                species = species,
                backgrounds = backgrounds,
                classFacts = facts,
                shelf = library.catalog().shelfOf(log, visibility),
            )
        }
    }

    /** Shows [log] with its own edition and books, and its lists read again. */
    private fun relist(log: CharacterLog) {
        resolveJob?.cancel()
        state.update { it.copy(loading = true, log = log, edition = log.edition) }
        relistJob?.cancel()
        relistJob =
            viewModelScope.launch {
                list(log)
                resolve(log)
            }
    }

    /** The level the builder was opened for, if any. */
    private fun openedLevel(log: CharacterLog): Int? =
        when {
            levelUp -> log.characterLevel.takeIf { it > 1 }
            else -> start?.level?.takeIf { it in 2..log.characterLevel }
        }

    private fun pick(summary: EntrySummary) = PickItem(summary.id, summary.name.readable(), summary.sources)

    /** Recomputes the rules and the evaluation of [log], then publishes them; a newer edit cancels this one. */
    private fun resolve(log: CharacterLog) {
        state.update { it.copy(log = log) }
        details.onBackground(state.value.backgroundId?.let(::EntryId))
        saveDraft()
        resolveJob?.cancel()
        resolveJob =
            viewModelScope.launch {
                // A level up leaves what the character wears alone; building derives it.
                val resolved = resolver.resolve(log, visibility, wearStartingEquipment = !levelOnly)
                val level = state.value.level
                val around = level?.let { levelContext(resolved, it) }
                val subclasses = subclassesFor(subclassClass(resolved, level))
                val publish = { current: BuilderUiState ->
                    current
                        .copy(
                            loading = false,
                            log = resolved.log,
                            rules = resolved.rules,
                            evaluation = resolved.evaluation,
                            subclasses = subclasses,
                            levelClasses = around?.classes.orEmpty(),
                            recap = around?.recap,
                            scoresBefore = around?.scoresBefore.orEmpty(),
                            steps = if (level == null) characterSteps(resolved) else levelSteps(resolved, level),
                        ).foldingCompleted(current)
                        .let { next ->
                            // A pick can take a step away (another class brings no feat): stay on the nearest one.
                            if (next.step in next.steps) next else next.copy(step = next.steps.first())
                        }
                }
                // What an edit brings up on the step in view (subclasses, the background's feat) comes explained.
                val shown = publish(state.value)
                explainer.prepare(shown.explainedIn(shown.step), shown.openedIn(shown.step))
                state.update(publish)
                if (opened == null) opened = resolved.log
                saveDraft()
                explain()
            }
    }

    /** Reads what the entries of the current step do, then those of the next one, so that it opens complete. */
    private fun explain() {
        val current = state.value
        val next = current.steps.getOrNull(current.steps.indexOf(current.step) + 1)
        val steps = listOfNotNull(current.step, next)
        explainer.digest(steps.flatMap(current::explainedIn))
        steps.flatMap(current::openedIn).forEach(explainer::read)
    }

    private class LevelContext(
        val classes: List<LevelClassItem>,
        val recap: LevelRecap?,
        val scoresBefore: Map<Ability, Int>,
    )

    /** The character level [level] of [resolved] compared with the level before it, and the classes it can be in. */
    private suspend fun levelContext(
        resolved: ResolvedLog,
        level: Int,
    ): LevelContext {
        val log = resolved.log
        val before = snapshot(log.upToLevel(level - 1))
        val after =
            if (level == log.characterLevel) {
                LevelSnapshot(log, resolved.rules, resolved.evaluation)
            } else {
                snapshot(log.upToLevel(level))
            }
        val picks = state.value.classes.associateBy { it.id }
        val held =
            before.log.levels
                .groupingBy { it.classId }
                .eachCount()
        val classes =
            loader.nextClasses(before.log, picks.keys.toList(), visibility).map { candidate ->
                val entry = resolved.rules.entries[candidate.id]
                val item =
                    picks[candidate.id]
                        ?: PickItem(
                            candidate.id,
                            entry?.name ?: candidate.id.fallbackName(),
                            listOfNotNull(entry?.source),
                        )
                LevelClassItem(item, held[candidate.id.value] ?: 0, candidate.unmet)
            }
        return LevelContext(
            classes = classes,
            recap = recapOf(before, after),
            scoresBefore = before.sheet.abilities.mapValues { it.value.score.value },
        )
    }

    private suspend fun snapshot(log: CharacterLog): LevelSnapshot {
        val rules = loader.load(log, visibility)
        return LevelSnapshot(log, rules, rules.evaluate(log))
    }

    /** The class that picks its subclass here: at the level being decided, or at level 1. */
    private fun subclassClass(
        resolved: ResolvedLog,
        level: Int?,
    ): String? {
        val taken = resolved.log.levels.getOrNull((level ?: 1) - 1) ?: return null
        return taken.classId.takeIf {
            resolved.rules.catalog.classes[it]
                ?.subclassLevel == taken.level
        }
    }

    private suspend fun subclassesFor(classId: String?): List<PickItem> {
        if (classId == null) return emptyList()
        val books = visibility.withBooksOf(state.value.log)
        return subclassesByClass[classId]
            ?: source
                .members(Kind.Subclass, EntryFilter(values = mapOf("class" to setOf(classId))), books)
                .map(::pick)
                .also { subclassesByClass[classId] = it }
    }

    /** The spells step only for characters with spells to pick or a casting class, the levels once there are some. */
    private fun characterSteps(resolved: ResolvedLog): List<BuilderStep> {
        val rules = resolved.rules
        val casts =
            rules.choices.any { it.level == 1 && it.step == BuilderStep.Spells } ||
                rules.grantedSpells.any { it.level == 1 } ||
                resolved.evaluation.sheet.spellcasting
                    .isNotEmpty()
        return CHARACTER_STEPS.filter {
            when (it) {
                BuilderStep.Edition -> characterId == null
                BuilderStep.Spells -> casts
                BuilderStep.Levels -> resolved.log.characterLevel > 1
                else -> true
            }
        }
    }

    /** The class and what the level brings: nothing is asked that the level does not give. */
    private fun levelSteps(
        resolved: ResolvedLog,
        level: Int,
    ): List<BuilderStep> {
        val rules = resolved.rules
        val choices =
            rules.choices
                .filter { it.level == level }
                .map { it.step }
                .toSet()
        return listOfNotNull(
            BuilderStep.LevelClass,
            BuilderStep.Subclass.takeIf { subclassClass(resolved, level) != null },
            BuilderStep.Improvement.takeIf { rules.improvements.any { it.level == level } },
            BuilderStep.Choices.takeIf { it in choices },
            BuilderStep.Spells.takeIf { it in choices || rules.grantedSpells.any { spell -> spell.level == level } },
            BuilderStep.Recap,
        )
    }

    private fun edit(change: (CharacterLog) -> CharacterLog) = resolve(change(state.value.log))

    // Navigation between steps

    fun onStep(step: BuilderStep) {
        state.update { it.copy(step = step, explanations = it.explanations.copy(toggled = emptySet())) }
        savedState[KEY_STEP] = step.name
        keepDraft()
        if (!state.value.loading) explain()
        // The scores the step shows at first (the standard array in order) count once the player sees them.
        val hasScores =
            state.value.log.decisions
                .any { it is Decision.SetAbilityScores }
        if (step == BuilderStep.Abilities && !hasScores) updateAbilities { it }
    }

    // Levels after the first

    /** Opens the character level [level] at [step]; the first one is the builder itself. */
    fun onOpenLevel(
        level: Int,
        step: BuilderStep = BuilderStep.LevelClass,
    ) {
        val log = state.value.log
        if (level !in 2..log.characterLevel) {
            showCharacter(BuilderStep.Details)
            return
        }
        savedState[KEY_LEVEL] = level
        savedState[KEY_STEP] = step.name
        state.update {
            it.withListsClosed().copy(
                level = level,
                step = step,
                improvement = improvementDraft(log, level),
                loading = true,
            )
        }
        resolve(log)
    }

    /** The level after the one being decided, gained when there is none yet. */
    fun onNextLevel() {
        val level = state.value.level ?: return
        if (level < state.value.characterLevel) onOpenLevel(level + 1) else onGainLevel()
    }

    /** One more level, in the class of the last one until the player picks another. */
    fun onGainLevel() {
        val log = state.value.log
        val next = nextLevelOf(log)
        if (next == log || saving) return
        viewModelScope.launch {
            // Opened to level up a saved character: the level just decided is kept before the next one starts.
            if (levelOnly && state.value.level != null) {
                resolveJob?.join()
                store()
                changedBefore = false
                writtenDetails.value = null
                opened = null
                openedName = state.value.name
            }
            state.update { it.copy(log = nextLevelOf(it.log)) }
            onOpenLevel(state.value.log.characterLevel)
        }
    }

    /** Leaves the level being decided for the list of levels of the character being built. */
    fun onLevelDone() = showCharacter(BuilderStep.Levels)

    private fun showCharacter(step: BuilderStep) {
        savedState.remove<Int>(KEY_LEVEL)
        savedState[KEY_STEP] = step.name
        state.update { it.withListsClosed().copy(level = null, step = step, loading = true) }
        resolve(state.value.log)
    }

    /** Takes the last level back, with what it brought. */
    fun onRemoveLastLevel() {
        val log = state.value.log
        if (log.characterLevel < 2) return
        viewModelScope.launch {
            val shorter = resolver.withoutLastLevel(log, visibility).log
            state.update { it.copy(log = shorter) }
            showCharacter(if (shorter.characterLevel > 1) BuilderStep.Levels else BuilderStep.Details)
        }
    }

    fun onSelectLevelClass(id: EntryId) {
        val level = state.value.level ?: return
        if (state.value.taken?.classId == id.value) return
        edit { log -> log.withLevel(level) { Decision.GainClassLevel(id.value) } }
        state.update { it.copy(improvement = improvementDraft(it.log, level)) }
    }

    fun onHitPoints(gain: HitPointGain) {
        val level = state.value.level ?: return
        edit { log -> log.withLevel(level) { it.copy(hitPoints = gain) } }
    }

    fun onRollHitPoints() {
        val die = levelHitDie() ?: return
        onHitPoints(HitPointGain.Rolled(roller.roll(die.sides)))
    }

    /** Changes the rolled value by hand: the dice may have been rolled at the table. */
    fun onAdjustHitPoints(delta: Int) {
        val die = levelHitDie() ?: return
        val level = state.value.level ?: return
        val gain =
            state.value.log
                .gainAt(level)
                ?.hitPoints
        val value = (gain as? HitPointGain.Rolled)?.value ?: die.average
        onHitPoints(HitPointGain.Rolled((value + delta).coerceIn(1, die.sides)))
    }

    private fun levelHitDie(): HitDie? =
        state.value.taken?.let {
            state.value.rules.catalog.classes[it.classId]
                ?.hitDie
        }

    fun onImprovementMode(mode: ImprovementMode) = updateImprovement { it.withMode(mode) }

    fun onImproveAbility(ability: Ability) = updateImprovement { it.withAbility(ability) }

    fun onSelectFeat(id: String) {
        onShowAllOptions(OptionList.FEATS_KEY, all = false)
        updateImprovement { it.copy(featId = id) }
    }

    private fun updateImprovement(change: (ImprovementDraft) -> ImprovementDraft) {
        val slot = state.value.taken ?: return
        val draft = change(state.value.improvement)
        val improvement = draft.improvement()
        val current = state.value.log.improvementAt(slot)
        state.update { it.copy(improvement = draft) }
        // The same feat keeps the choices already made for it.
        val same = (current as? Improvement.Feat)?.featId == (improvement as? Improvement.Feat)?.featId
        if (improvement is Improvement.Feat && same) return
        edit { it.withImprovement(slot, improvement) }
    }

    private fun improvementDraft(
        log: CharacterLog,
        level: Int,
    ): ImprovementDraft = ImprovementDraft.of(log.levels.getOrNull(level - 1)?.let(log::improvementAt))

    /** [log] with one more level in the class of its last one; unchanged without a class or at level 20. */
    private fun nextLevelOf(log: CharacterLog): CharacterLog {
        val last = log.levels.lastOrNull()
        return if (last == null || log.characterLevel >= MAX_CHARACTER_LEVEL) log else log.withNextLevel(last.classId)
    }

    fun onNext() {
        val steps = state.value.steps
        steps.getOrNull(steps.indexOf(state.value.step) + 1)?.let(::onStep)
    }

    fun onPrevious() {
        val steps = state.value.steps
        steps.getOrNull(steps.indexOf(state.value.step) - 1)?.let(::onStep)
    }

    /** The system's Back: the step before, or from the first step of a level the levels of the character. */
    fun onBack() {
        val current = state.value
        if (current.steps.indexOf(current.step) > 0) {
            onPrevious()
        } else if (current.canGoBack) {
            onLevelDone()
        }
    }

    /** The last words written may still be on their way: a new character keeps them. */
    override fun onCleared() {
        if (characterId == null && !saving) writtenDetails.value?.let { drafting.writeDetails(ownKey(), it) }
    }

    // Edition and books

    /**
     * The rules of the character. Every pick but the ability scores belongs to an edition, so another one starts
     * the character over.
     */
    fun onEdition(edition: RulesEdition) {
        val current = state.value
        if (edition == current.edition || current.loading) return
        val scores = current.log.decisions.filterIsInstance<Decision.SetAbilityScores>()
        state.update { it.copy(increases = IncreaseDraft(), lists = emptyMap(), loading = true) }
        viewModelScope.launch { relist(newLog(edition).copy(decisions = scores)) }
    }

    /** The books of this character only; what it is already built from stays. */
    fun onBooks(change: BookChange) {
        val shelf = state.value.shelf ?: return
        viewModelScope.launch {
            val catalog = library.catalog()
            val log = state.value.log
            relist(log.copy(books = catalog.booksAfter(log, shelf, change)))
        }
    }

    // Class, species, background

    fun onSelectClass(id: EntryId) {
        if (id.value == state.value.classId) return
        edit { it.withClass(id.value) }
    }

    fun onSelectSubclass(id: EntryId) {
        val classId = state.value.taken?.classId ?: state.value.classId ?: return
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

    // Lists of options and what they do

    /** Opens or closes the text of [part] under its row, which [key] names. */
    fun onToggleText(
        key: String,
        part: EntryPart,
    ) {
        explainer.read(part)
        state.update {
            val toggled = it.explanations.toggled
            it.copy(explanations = it.explanations.copy(toggled = if (key in toggled) toggled - key else toggled + key))
        }
    }

    fun onFilterOptions(
        list: String,
        filter: String,
    ) = updateList(list) { it.copy(filter = filter) }

    /** Shows only the spells of [level], or all of them when it is null. */
    fun onFilterSpellLevel(
        list: String,
        level: Int?,
    ) = updateList(list) { it.copy(spellLevel = level) }

    fun onShowAllOptions(
        list: String,
        all: Boolean = true,
    ) = updateList(list) { it.copy(showAll = all) }

    private fun updateList(
        list: String,
        change: (OptionListView) -> OptionListView,
    ) {
        state.update { it.copy(lists = it.lists + (list to change(it.lists[list] ?: OptionListView()))) }
        // Other rows may have come up.
        if (!state.value.loading) explain()
    }

    // Choices

    /** [value] was tapped among the options of the choice [spec]. */
    fun onToggleOption(
        spec: ChoiceSpec,
        value: String,
    ) {
        val current = state.value.selections[spec.id].orEmpty()
        val picks = toggled(current, value, spec.count)
        // An optional choice never misses a pick, so its list is folded here once it has them all.
        if (spec.optional && picks.size == spec.count) onShowAllOptions(spec.id.value, all = false)
        edit { it.withChoice(spec, picks) }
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
        onEdited()
    }

    /** Saves the character; the screen leaves once [BuilderUiState.savedId] is set. */
    fun onSave() {
        val current = state.value
        if (current.name.isBlank() || current.loading || saving) return
        saving = true
        viewModelScope.launch {
            resolveJob?.join()
            val id = store()
            savedState.remove<String>(KEY_DRAFT)
            savedState.remove<String>(KEY_DRAFT_KEY)?.let {
                if (characterId == null) drafting.delete(it)
                detailsSources.drafts.delete(it)
            }
            state.update { it.copy(savedId = id) }
        }
    }

    /** Writes the draft as it is to the repository; returns the character's id. */
    private suspend fun store(): Long {
        val current = state.value
        val log = current.log
        val names = namesIn(current)
        val written = details.details
        if (characterId == null) return characters.create(current.name, log, names, written.profile, written.portrait)
        characters.update(characterId, current.name, log, names)
        characters.updateProfile(characterId, written.profile)
        characters.setPortrait(characterId, written.portrait)
        return characterId
    }

    /** The names of the entries of the draft, for when the content no longer has them. */
    private fun namesIn(current: BuilderUiState): Map<EntryId, String> =
        current.log
            .entryIds()
            .mapNotNull { id -> (current.rules.entries[id]?.name ?: storedNames[id])?.let { id to it } }
            .toMap()

    private fun saveDraft() {
        val log = state.value.log
        savedState[KEY_DRAFT] = CharacterDocument.of(log, emptyMap()).encode()
        onEdited()
    }

    /** Something may have changed: a new character is kept, a saved one knows that leaving would lose it. */
    private fun onEdited() {
        keepDraft()
        val opened = opened ?: return
        val current = state.value
        val changed =
            current.editing &&
                (changedBefore || writtenDetails.value != null || current.name != openedName || current.log != opened)
        savedState[KEY_CHANGED] = changed
        state.update { it.copy(changed = changed) }
    }

    /** Keeps a new character from its first pick on; one with nothing in it is not worth coming back to. */
    private fun keepDraft() {
        val current = state.value
        if (characterId != null || saving || !restored) return
        val started =
            current.log.decisions.any { it !is Decision.SetAbilityScores } ||
                // The scores a step shows at first are nobody's pick.
                current.abilities != AbilityDraft() ||
                current.name.isNotBlank() ||
                writtenDetails.value != null
        if (!started && !savedState.contains(KEY_DRAFT_KEY)) return
        // A draft opens on the whole character: the level being decided is one of its levels.
        val step = if (current.level == null) current.step else BuilderStep.Levels
        drafting.write(
            CharacterDraft(ownKey(), current.name, CharacterDocument.of(current.log, namesIn(current)), step.name),
        )
    }

    companion object {
        private const val KEY_DRAFT = "draft"
        private const val KEY_STEP = "step"
        private const val KEY_NAME = "name"
        private const val KEY_LEVEL = "level"
        private const val KEY_CHANGED = "changed"

        /** Names the draft and its roleplay details, once there is one. */
        private const val KEY_DRAFT_KEY = "details"
    }
}
