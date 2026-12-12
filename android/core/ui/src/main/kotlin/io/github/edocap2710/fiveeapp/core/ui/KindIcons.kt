package io.github.edocap2710.fiveeapp.core.ui

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import io.github.edocap2710.fiveeapp.core.model.Kind

/**
 * Icon of a [Kind] (Material Symbols, outlined): a wand for spells, a skull for monsters, a shield for
 * classes... Kinds that are never browsed on their own borrow the icon of their parent kind.
 */
@get:DrawableRes
val Kind.iconRes: Int
    get() =
        when (this) {
            Kind.Spell -> R.drawable.ic_kind_spell
            Kind.Monster -> R.drawable.ic_kind_monster
            Kind.Item -> R.drawable.ic_kind_item
            Kind.ItemProperty -> R.drawable.ic_kind_itemproperty
            Kind.ItemMastery -> R.drawable.ic_kind_itemmastery
            Kind.Class, Kind.Subclass -> R.drawable.ic_kind_class
            Kind.ClassFeature, Kind.SubclassFeature -> R.drawable.ic_kind_optfeature
            Kind.Race -> R.drawable.ic_kind_race
            Kind.Background -> R.drawable.ic_kind_background
            Kind.Feat -> R.drawable.ic_kind_feat
            Kind.OptFeature -> R.drawable.ic_kind_optfeature
            Kind.Condition -> R.drawable.ic_kind_condition
            Kind.Disease -> R.drawable.ic_kind_disease
            Kind.Status -> R.drawable.ic_kind_status
            Kind.VariantRule -> R.drawable.ic_kind_variantrule
            Kind.Action -> R.drawable.ic_kind_action
            Kind.Sense -> R.drawable.ic_kind_sense
            Kind.Skill -> R.drawable.ic_kind_skill
            Kind.Table -> R.drawable.ic_kind_table
            Kind.Trap -> R.drawable.ic_kind_trap
            Kind.Hazard -> R.drawable.ic_kind_hazard
            Kind.Language -> R.drawable.ic_kind_language
            Kind.Deity -> R.drawable.ic_kind_deity
            Kind.Unknown -> R.drawable.ic_categories
        }

@Composable
fun Kind.icon(): Painter = painterResource(iconRes)
