package io.github.edocap2710.fiveeapp.feature.characters.builder

import io.github.edocap2710.fiveeapp.core.data.explain.EntryDigest
import io.github.edocap2710.fiveeapp.core.data.explain.EntryPart
import io.github.edocap2710.fiveeapp.core.data.explain.EntryText
import io.github.edocap2710.fiveeapp.core.data.explain.ExplanationSource
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceOption
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceSpec
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceTopic
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.rules.Grants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * What the builder can say about the entries on screen, read as they come up. A part that is missing from
 * [digests] or [texts] is still to be read; one that is null there has nothing to say.
 */
data class Explanations(
    val digests: Map<EntryPart, EntryDigest?> = emptyMap(),
    val texts: Map<EntryPart, EntryText?> = emptyMap(),
    /** Keys of the rows whose text the player opened, or closed when it was open from the start. */
    val toggled: Set<String> = emptySet(),
)

/** What a row says of its entry: a digest in the list, the whole text once [open]. */
internal data class RowExplanation(
    /** Names the row: the same entry can be in two lists. */
    val key: String,
    val part: EntryPart,
    val digest: EntryDigest? = null,
    /** The digest is on its way: the row keeps room for it. */
    val waiting: Boolean = false,
    val open: Boolean = false,
    val text: EntryText? = null,
    /** True when [text] was read, even if there is none. */
    val textRead: Boolean = false,
)

/** The explanation of [part] in the row [key]; a row that opens by itself passes [opened]. */
internal fun BuilderUiState.explanation(
    key: String,
    part: EntryPart,
    opened: Boolean = false,
): RowExplanation =
    RowExplanation(
        key = key,
        part = part,
        digest = explanations.digests[part],
        waiting = part.hasDigest && part !in explanations.digests,
        open = (key in explanations.toggled) != opened,
        text = explanations.texts[part],
        textRead = part in explanations.texts,
    )

internal val EntryId.kind: Kind get() = Kind.fromId(value.substringBefore(':'))

/** A spell's row says its level and school; everything else that is explained has a digest. */
private val EntryPart.hasDigest: Boolean get() = id.kind != Kind.Spell

/** Topics whose options are words everybody at the table knows: skills, tools, weapons, abilities, equipment. */
private val selfExplanatory =
    setOf(
        ChoiceTopic.Skills,
        ChoiceTopic.Expertise,
        ChoiceTopic.Tools,
        ChoiceTopic.Languages,
        ChoiceTopic.SkillsOrTools,
        ChoiceTopic.Proficiencies,
        ChoiceTopic.Weapons,
        ChoiceTopic.WeaponMastery,
        ChoiceTopic.FeatureWeapons,
        ChoiceTopic.ProficiencySwap,
        ChoiceTopic.CustomOrigin,
        ChoiceTopic.SavingThrows,
        ChoiceTopic.Resistances,
        ChoiceTopic.AbilityIncrease,
        ChoiceTopic.Alternative,
        ChoiceTopic.SpellAbility,
        ChoiceTopic.EquipmentOption,
        ChoiceTopic.EquipmentItem,
        ChoiceTopic.EquipmentMode,
        ChoiceTopic.Gold,
    )

private val featureKinds = setOf(Kind.ClassFeature, Kind.SubclassFeature)

/** The feature whose text describes the options of this choice ("Divine Order"), when a feature offers them. */
private val ChoiceSpec.featureId: EntryId?
    get() =
        EntryId(id.value.substringBefore('#'))
            .takeIf { topic == ChoiceTopic.FeatureOption && it.kind in featureKinds }

/**
 * Where [option] is explained: its entry, or its section in the text of the feature that offers it. Null when
 * its name says it all.
 */
internal fun ChoiceSpec.partOf(option: ChoiceOption): EntryPart? {
    if (topic in selfExplanatory) return null
    option.entryId?.let { return EntryPart(it) }
    // Options the app names itself (creature types, terrains) are stored in lower case.
    val title = option.name?.takeIf { it.first().isUpperCase() } ?: return null
    return featureId?.let { EntryPart(it, title) }
}

/** True when the options of [spec] are rows with their explanation, false for a short list of words. */
internal fun BuilderUiState.explainsOptions(
    spec: ChoiceSpec,
    options: List<ChoiceOption>,
): Boolean =
    options.any { option ->
        val part = spec.partOf(option)
        part != null && (part !in explanations.digests || explanations.digests[part] != null)
    }

/** The feat or optional feature that opens this choice, unless the player picks it right above. */
internal val ChoiceSpec.giver: EntryId?
    get() = sourceId.takeIf { improvement == null && it.kind in setOf(Kind.Feat, Kind.OptFeature) }

/** The name of what gives the character the feat or feature [id]: a background, a species, a class. */
internal fun BuilderUiState.sourceOf(id: EntryId): String? {
    val gives = { grants: Grants? -> grants?.features.orEmpty().any { it.value == id.value } }
    val owner =
        backgroundId?.takeIf { gives(rules.catalog.backgrounds[it]?.grants) }
            ?: speciesId?.takeIf { gives(rules.catalog.species[it]?.grants) }
    return owner?.let { rules.entries[EntryId(it)]?.name }
        ?: rules.choices.firstOrNull { id.value in selections[it.id].orEmpty() }?.sourceName
}

/** The feats that [grants] give without asking. */
private fun featsOf(grants: Grants?): List<EntryId> =
    grants
        ?.features
        .orEmpty()
        .map { EntryId(it.value) }
        .filter { it.kind == Kind.Feat }

internal val BuilderUiState.backgroundFeats: List<EntryId>
    get() = featsOf(backgroundId?.let { rules.catalog.backgrounds[it] }?.grants)

internal val BuilderUiState.speciesFeats: List<EntryId>
    get() = featsOf(speciesId?.let { rules.catalog.species[it] }?.grants)

/** The features the class and the subclass give at the level being decided, or at the first one. */
internal val BuilderUiState.classFeatures: List<EntryId>
    get() {
        val current = taken ?: log.levels.firstOrNull() ?: return emptyList()
        val ofClass = rules.catalog.classes[current.classId]?.progression
        val ofSubclass = log.subclassOf(current.classId)?.let { rules.catalog.subclasses[it] }?.progression
        return listOfNotNull(ofClass, ofSubclass)
            .flatMap { it[current.level]?.features.orEmpty() }
            .map { EntryId(it.value) }
            .filter { it.kind in featureKinds }
            .distinct()
    }

/** Everything [step] says a digest of, in the order it is shown. */
internal fun BuilderUiState.explainedIn(step: BuilderStep): List<EntryPart> {
    val entries = { ids: List<EntryId> -> ids.map { EntryPart(it) } }
    val parts =
        when (step) {
            BuilderStep.Class -> {
                entries(subclasses.map { it.id } + classFeatures)
            }

            BuilderStep.Species -> {
                entries(speciesFeats + species.map { it.id })
            }

            BuilderStep.Background -> {
                entries(backgroundFeats + backgrounds.map { it.id })
            }

            BuilderStep.LevelClass -> {
                entries(classFeatures)
            }

            BuilderStep.Subclass -> {
                entries(subclasses.map { it.id })
            }

            BuilderStep.Improvement -> {
                entries(improvementFeats.mapNotNull { it.entryId }) + explainedChoices(step)
            }

            BuilderStep.Choices, BuilderStep.Spells -> {
                explainedChoices(step)
            }

            BuilderStep.Recap -> {
                entries(
                    recap
                        ?.features
                        .orEmpty()
                        .map { EntryId(it.value) }
                        .filter { ':' in it.value },
                )
            }

            else -> {
                emptyList()
            }
        }
    return parts.filter { it.hasDigest }.distinct()
}

private fun BuilderUiState.explainedChoices(step: BuilderStep): List<EntryPart> =
    choicesOf(step).flatMap { spec ->
        // Hundreds of plans can be on offer: only the rows on screen are read, and the others as they come up.
        val rows = optionList(spec, { it.name ?: it.value })?.rows ?: optionsOf(spec)
        listOfNotNull(spec.giver?.let { EntryPart(it) }) + rows.mapNotNull(spec::partOf)
    }

/** What is read whole as soon as [step] shows it: the feats that come with a species or a background. */
internal fun BuilderUiState.openedIn(step: BuilderStep): List<EntryPart> =
    when (step) {
        BuilderStep.Species -> speciesFeats.map { EntryPart(it) }
        BuilderStep.Background -> backgroundFeats.map { EntryPart(it) }
        else -> emptyList()
    }

/**
 * Reads the explanations the builder shows, each once: the digests in small batches, first those asked for
 * last, and a text when its row opens. [update] changes the [Explanations] on screen.
 */
internal class Explainer(
    private val source: ExplanationSource,
    private val scope: CoroutineScope,
    private val update: ((Explanations) -> Explanations) -> Unit,
) {
    private val digested = mutableSetOf<EntryPart>()
    private val read = mutableSetOf<EntryPart>()
    private var digesting: Job? = null

    /** Reads the first digests of [parts] and the [texts], for a screen that is about to show them. */
    suspend fun prepare(
        parts: List<EntryPart>,
        texts: List<EntryPart>,
    ) {
        digestBatch(parts.filter { it !in digested }.take(BATCH_SIZE))
        texts.filter { it !in read }.forEach { part ->
            val text = source.text(part)
            read += part
            update { it.copy(texts = it.texts + (part to text)) }
        }
    }

    /** Reads the digests of [parts] in this order, instead of what was still to be read before. */
    fun digest(parts: List<EntryPart>) {
        digesting?.cancel()
        val missing = parts.distinct().filter { it !in digested }
        if (missing.isEmpty()) return
        digesting =
            scope.launch {
                missing.chunked(BATCH_SIZE).forEach { digestBatch(it) }
            }
    }

    private suspend fun digestBatch(batch: List<EntryPart>) {
        if (batch.isEmpty()) return
        val found = source.digests(batch)
        digested += batch
        update { it.copy(digests = it.digests + batch.associateWith(found::get)) }
    }

    /** Reads the whole text of [part]. */
    fun read(part: EntryPart) {
        if (!read.add(part)) return
        scope.launch {
            val text = source.text(part)
            update { it.copy(texts = it.texts + (part to text)) }
        }
    }

    private companion object {
        /** About two screens of rows. */
        const val BATCH_SIZE = 24
    }
}
