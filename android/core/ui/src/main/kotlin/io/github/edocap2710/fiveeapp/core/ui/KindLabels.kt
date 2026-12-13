package io.github.edocap2710.fiveeapp.core.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.HomeGroup
import io.github.edocap2710.fiveeapp.core.model.Kind

/** Localised singular name of a [Kind] (contract §2.2 "UI label"; `race` is shown as "Species"). */
@get:StringRes
val Kind.labelRes: Int
    get() =
        when (this) {
            Kind.Spell -> R.string.kind_spell
            Kind.Monster -> R.string.kind_monster
            Kind.Item -> R.string.kind_item
            Kind.ItemProperty -> R.string.kind_itemproperty
            Kind.ItemMastery -> R.string.kind_itemmastery
            Kind.Class -> R.string.kind_class
            Kind.Subclass -> R.string.kind_subclass
            Kind.ClassFeature -> R.string.kind_classfeature
            Kind.SubclassFeature -> R.string.kind_subclassfeature
            Kind.Race -> R.string.kind_race
            Kind.Background -> R.string.kind_background
            Kind.Feat -> R.string.kind_feat
            Kind.OptFeature -> R.string.kind_optfeature
            Kind.Condition -> R.string.kind_condition
            Kind.Disease -> R.string.kind_disease
            Kind.Status -> R.string.kind_status
            Kind.VariantRule -> R.string.kind_variantrule
            Kind.Action -> R.string.kind_action
            Kind.Sense -> R.string.kind_sense
            Kind.Skill -> R.string.kind_skill
            Kind.Table -> R.string.kind_table
            Kind.Trap -> R.string.kind_trap
            Kind.Hazard -> R.string.kind_hazard
            Kind.Language -> R.string.kind_language
            Kind.Deity -> R.string.kind_deity
            Kind.Unknown -> R.string.kind_unknown
        }

@Composable
fun Kind.label(): String = stringResource(labelRes)

/** Localised plural name of a [Kind], used for list titles and search group headers. */
@get:StringRes
val Kind.pluralLabelRes: Int
    get() =
        when (this) {
            Kind.Spell -> R.string.kind_plural_spell
            Kind.Monster -> R.string.kind_plural_monster
            Kind.Item -> R.string.kind_plural_item
            Kind.ItemProperty -> R.string.kind_plural_itemproperty
            Kind.ItemMastery -> R.string.kind_plural_itemmastery
            Kind.Class -> R.string.kind_plural_class
            Kind.Subclass -> R.string.kind_plural_subclass
            Kind.ClassFeature -> R.string.kind_plural_classfeature
            Kind.SubclassFeature -> R.string.kind_plural_subclassfeature
            Kind.Race -> R.string.kind_plural_race
            Kind.Background -> R.string.kind_plural_background
            Kind.Feat -> R.string.kind_plural_feat
            Kind.OptFeature -> R.string.kind_plural_optfeature
            Kind.Condition -> R.string.kind_plural_condition
            Kind.Disease -> R.string.kind_plural_disease
            Kind.Status -> R.string.kind_plural_status
            Kind.VariantRule -> R.string.kind_plural_variantrule
            Kind.Action -> R.string.kind_plural_action
            Kind.Sense -> R.string.kind_plural_sense
            Kind.Skill -> R.string.kind_plural_skill
            Kind.Table -> R.string.kind_plural_table
            Kind.Trap -> R.string.kind_plural_trap
            Kind.Hazard -> R.string.kind_plural_hazard
            Kind.Language -> R.string.kind_plural_language
            Kind.Deity -> R.string.kind_plural_deity
            Kind.Unknown -> R.string.kind_plural_unknown
        }

@Composable
fun Kind.pluralLabel(): String = stringResource(pluralLabelRes)

/** Localised title of a home-screen group. */
@get:StringRes
val HomeGroup.labelRes: Int
    get() =
        when (this) {
            HomeGroup.Character -> R.string.group_character
            HomeGroup.GameMaster -> R.string.group_game_master
            HomeGroup.Rules -> R.string.group_rules
        }

@Composable
fun HomeGroup.label(): String = stringResource(labelRes)

/**
 * The English subtitles the pipeline writes for entries that have nothing more specific to say than
 * their kind (contract §5.1: `Class`, `Species` / `Race`, `Background`, …). They are placeholders, so
 * the app shows its own localised kind label instead.
 */
private val placeholderSubtitles: Map<Kind, Set<String>> =
    mapOf(
        Kind.Class to setOf("Class"),
        Kind.Race to setOf("Race", "Species"),
        Kind.Background to setOf("Background"),
        Kind.Feat to setOf("Feat"),
        Kind.Condition to setOf("Condition"),
        Kind.Disease to setOf("Disease"),
        Kind.Status to setOf("Status"),
        Kind.Action to setOf("Action"),
        Kind.Sense to setOf("Sense"),
        Kind.Skill to setOf("Skill"),
        Kind.Table to setOf("Table"),
        Kind.Trap to setOf("Trap"),
        Kind.Hazard to setOf("Hazard"),
        Kind.Language to setOf("Language"),
    )

/** True when [subtitle] only names this kind in English (a contract §5.1 placeholder). */
fun Kind.isPlaceholderSubtitle(subtitle: String): Boolean = subtitle.trim() in placeholderSubtitles[this].orEmpty()

/** The second line of a list row: the subtitle, with a kind placeholder replaced by the localised kind label. */
@Composable
fun EntrySummary.subtitleLabel(): String? = subtitle?.let { if (kind.isPlaceholderSubtitle(it)) kind.label() else it }

/** How many sources a list row names before it only counts the rest. */
private const val SHOWN_SOURCES = 2

/**
 * The sources of a list row, compactly: `XPHB`, `XPHB · WoW`, or the first one and how many more
 * (`XPHB +2`) when there are more than [SHOWN_SOURCES].
 */
@Composable
fun sourcesLabel(sources: List<String>): String =
    when {
        sources.size <= 1 -> sources.firstOrNull().orEmpty()
        sources.size <= SHOWN_SOURCES -> stringResource(R.string.sources_pair, sources[0], sources[1])
        else -> stringResource(R.string.sources_more, sources[0], sources.size - 1)
    }
