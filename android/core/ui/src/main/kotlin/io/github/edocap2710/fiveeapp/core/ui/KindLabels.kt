package io.github.edocap2710.fiveeapp.core.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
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
