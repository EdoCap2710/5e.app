package io.github.edocap2710.fiveeapp.feature.characters.attack

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetExtra
import io.github.edocap2710.fiveeapp.core.data.sheet.signed
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.BonusSource
import io.github.edocap2710.fiveeapp.core.rules.ExtraUse
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.labelRes

/** When the damage applies; null for what every hit deals, which says nothing more. */
@get:StringRes
internal val ExtraUse.labelRes: Int?
    get() =
        when (this) {
            ExtraUse.EveryHit -> null
            ExtraUse.OncePerTurn -> R.string.attack_use_once_per_turn
            ExtraUse.WhileActive -> R.string.attack_use_while_active
            ExtraUse.Limited -> R.string.attack_use_limited
            ExtraUse.SpellSlot -> R.string.attack_use_spell_slot
            ExtraUse.Sometimes -> R.string.attack_use_sometimes
        }

/** `+3d6 fire`; [damage] differs from its own with a higher spell slot. */
internal fun SheetExtra.amount(damage: String = this.damage): String =
    listOf("+$damage", damageTypes.joinToString("/")).filter { it.isNotEmpty() }.joinToString(" ")

/** `+3d6 Sneak Attack · once per turn`. */
@Composable
internal fun SheetExtra.summary(): String =
    listOfNotNull(
        listOfNotNull(amount(), name).joinToString(" "),
        use.labelRes?.let { stringResource(it) },
    ).joinToString(" · ")

/** `Strength +3 · Proficiency +2 · Magic +1`. */
@Composable
internal fun Map<BonusSource, Int>.explained(ability: Ability?): String =
    map { (source, value) ->
        val label =
            when (source) {
                BonusSource.Ability -> ability?.labelRes ?: R.string.attack_part_other
                BonusSource.Proficiency -> R.string.attack_part_proficiency
                BonusSource.Magic -> R.string.attack_part_magic
                BonusSource.Feature -> R.string.attack_part_other
            }
        "${stringResource(label)} ${signed(value)}"
    }.joinToString(" · ")
