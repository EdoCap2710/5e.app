package io.github.edocap2710.fiveeapp.feature.characters.builder

import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceOption
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceSpec
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceTopic
import io.github.edocap2710.fiveeapp.core.model.EntryId

/** How the player narrowed a list of options. */
data class OptionListView(
    val filter: String = "",
    /** Only the spells of this level. */
    val spellLevel: Int? = null,
    /** Every option, even when the list would show only the picked ones or its first rows. */
    val showAll: Boolean = false,
)

/**
 * The rows of a list of options to pick [count] from. A long list whose picks are all made ([complete]) folds
 * up to them until the player asks for the rest or takes one back: a step can hold several lists of dozens of
 * options.
 */
internal data class OptionList(
    /** The id of the choice, or [FEATS_KEY]: names the list's view and its lazy items. */
    val key: String,
    val options: List<ChoiceOption>,
    val selected: List<String>,
    val count: Int,
    val complete: Boolean,
    val view: OptionListView,
    /** Options the character has from elsewhere. */
    val known: Set<String> = emptySet(),
    val labelOf: (ChoiceOption) -> String,
) {
    private val long = options.size > FILTER_THRESHOLD
    val folded: Boolean get() = complete && !view.showAll && long
    val hasFilter: Boolean get() = long && !folded

    /** The spell levels to filter by, when there are several. */
    val spellLevels: List<Int> =
        options
            .mapNotNull { it.spellLevel }
            .distinct()
            .sorted()
            .takeIf { it.size > 1 && !folded }
            .orEmpty()

    private val matching: List<ChoiceOption> =
        options.filter { option ->
            option.value in selected || (!folded && matches(option))
        }

    /** A caster of high level has hundreds of spells to pick from: the rest comes when asked for. */
    val rows: List<ChoiceOption> = if (view.showAll) matching else matching.take(maxOf(FIRST_ROWS, selected.size))
    val hasMore: Boolean get() = folded || rows.size < matching.size

    private fun matches(option: ChoiceOption): Boolean =
        labelOf(option).contains(view.filter.trim(), ignoreCase = true) &&
            view.spellLevel in setOf(null, option.spellLevel)

    fun isPicked(option: ChoiceOption): Boolean = option.value in selected

    fun isEnabled(option: ChoiceOption): Boolean =
        isPicked(option) || (option.value !in known && (count == 1 || selected.size < count))

    companion object {
        /** The list of the feats of an Ability Score Improvement. */
        const val FEATS_KEY = "feats"

        /** Option lists longer than this get a filter field. */
        private const val FILTER_THRESHOLD = 12

        /** Rows shown of a long list until the player filters it or asks for the rest. */
        private const val FIRST_ROWS = 60
    }
}

/** The options of [spec] as a list of rows, or null when it shows something else (chips, dice, a hint). */
internal fun BuilderUiState.optionList(
    spec: ChoiceSpec,
    labelOf: (ChoiceOption) -> String,
): OptionList? {
    if (spec.topic == ChoiceTopic.Gold) return null
    val options = optionsOf(spec)
    val words = options.all { it.entryId == null && it.items.isEmpty() }
    if (options.isEmpty() || (words && !explainsOptions(spec, options))) return null
    return OptionList(
        key = spec.id.value,
        options = options,
        selected = selections[spec.id].orEmpty(),
        count = spec.count,
        complete = remaining(spec.id) == 0,
        view = lists[spec.id.value] ?: OptionListView(),
        known = alreadyKnown(spec),
        labelOf = labelOf,
    )
}

/** The feats an improvement offers, with the one picked. */
internal fun BuilderUiState.featList(labelOf: (ChoiceOption) -> String): OptionList? {
    val slot = rules.improvements.firstOrNull { it.level == level } ?: return null
    val picked = improvement.featId
    return OptionList(
        key = OptionList.FEATS_KEY,
        options = slot.feats,
        selected = listOfNotNull(picked),
        count = 1,
        complete = picked != null,
        view = lists[OptionList.FEATS_KEY] ?: OptionListView(),
        known = featsTakenElsewhere(slot.slot),
        labelOf = labelOf,
    )
}

/** The feats the improvement of the level offers. */
internal val BuilderUiState.improvementFeats: List<ChoiceOption>
    get() =
        rules.improvements
            .firstOrNull { it.level == level }
            ?.feats
            .orEmpty()

/** A lazy item of the cards of a step's choices; a card is its [Head], its [Option]s and its [Foot]. */
internal sealed interface ChoiceItem {
    /** The choice whose card it belongs to. */
    val group: String
    val key: String

    /** The feat whose choices follow, explained once for all of them. */
    data class Giver(
        val id: EntryId,
        override val group: String,
    ) : ChoiceItem {
        override val key: String get() = "$group/giver"
    }

    data class Head(
        val spec: ChoiceSpec,
        val list: OptionList?,
    ) : ChoiceItem {
        override val group: String get() = spec.id.value
        override val key: String get() = "$group/head"
    }

    data class Option(
        val spec: ChoiceSpec,
        val list: OptionList,
        val option: ChoiceOption,
    ) : ChoiceItem {
        override val group: String get() = spec.id.value
        override val key: String get() = "$group/option/${option.value}"
    }

    data class Foot(
        val spec: ChoiceSpec,
        val hasMore: Boolean,
    ) : ChoiceItem {
        override val group: String get() = spec.id.value
        override val key: String get() = "$group/foot"
    }
}

/** The cards of [choices] laid out as lazy items, so that a list of dozens of options scrolls like any other. */
internal fun BuilderUiState.choiceItems(
    choices: List<ChoiceSpec>,
    labelOf: (ChoiceOption) -> String,
): List<ChoiceItem> {
    val explained = mutableSetOf<EntryId>()
    return choices.flatMap { spec ->
        val list = optionList(spec, labelOf)
        val giver = spec.giver?.takeIf(explained::add)?.let { ChoiceItem.Giver(it, spec.id.value) }
        val rows =
            list
                ?.rows
                .orEmpty()
                .distinctBy { it.value }
                .map { ChoiceItem.Option(spec, checkNotNull(list), it) }
        listOfNotNull(giver, ChoiceItem.Head(spec, list)) + rows + ChoiceItem.Foot(spec, list?.hasMore == true)
    }
}
