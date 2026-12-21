package io.github.edocap2710.fiveeapp.core.render

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.body.plainText
import io.github.edocap2710.fiveeapp.core.model.header.Abilities
import io.github.edocap2710.fiveeapp.core.model.header.AbilityScore
import io.github.edocap2710.fiveeapp.core.model.header.Header
import io.github.edocap2710.fiveeapp.core.model.header.HeaderField
import io.github.edocap2710.fiveeapp.core.model.image.ImageSettings
import io.github.edocap2710.fiveeapp.core.ui.isPlaceholderSubtitle
import io.github.edocap2710.fiveeapp.core.ui.label
import io.github.edocap2710.fiveeapp.core.ui.theme.LocalFiveeDecor
import io.github.edocap2710.fiveeapp.core.ui.theme.OrnamentedCard
import io.github.edocap2710.fiveeapp.core.ui.theme.cardTexture

/** Above this font scale, labels are stacked above their values instead of sitting beside them. */
private const val STACK_FONT_SCALE = 1.3f
private val AbilityRowMinWidth = 360.dp
private val FrameWidth = 1.5.dp
private val InnerFrameWidth = 0.75.dp
private val InnerFrameInset = 4.dp
private val CardPadding = 16.dp
private const val INNER_FRAME_ALPHA = 0.6f

/**
 * The top of a detail page (contract §5): the subtitle, a label/value grid of the fields, and for
 * monsters the ability-score row (after the `speed` field, as in a stat block).
 *
 * Values are English text from the pipeline; labels are localised from the field key, and an unknown
 * key is shown as is. [kind] only refines a few labels, such as the casting time of a spell.
 */
@Composable
fun HeaderCard(
    header: Header,
    modifier: Modifier = Modifier,
    callbacks: RenderCallbacks = RenderCallbacks(),
    kind: Kind? = null,
    images: ImageSettings = ImageSettings.Disabled,
) {
    // A subtitle that only names the kind in English ("Class") is shown as the localised kind label.
    val localised =
        if (kind != null && kind.isPlaceholderSubtitle(header.subtitle.plainText())) {
            header.copy(subtitle = listOf(Inline.Text(kind.label())))
        } else {
            header
        }
    HeaderCardContent(localised, modifier, callbacks, kind, images)
}

@Composable
private fun HeaderCardContent(
    header: Header,
    modifier: Modifier,
    callbacks: RenderCallbacks,
    kind: Kind?,
    images: ImageSettings,
) {
    val base = rememberRenderContext(callbacks, images)
    val valueStyle = MaterialTheme.typography.bodyMedium
    val ctx =
        remember(base, valueStyle) {
            base.copy(textStyle = valueStyle.copy(lineHeight = 1.4.em, lineBreak = LineBreak.Paragraph))
        }
    val abilitiesAt =
        header.fields
            .indexOfFirst { it.key == "speed" }
            .takeIf { it >= 0 } ?: header.fields.lastIndex
    if (header.fields.isEmpty() && header.abilities == null) {
        // A subtitle alone (a class feature's "Wizard Feature, Level 1") needs no card around it.
        if (header.subtitle.plainText().isNotBlank()) {
            InlineText(
                header.subtitle,
                ctx,
                modifier.widthIn(max = RenderDefaults.MaxContentWidth).fillMaxWidth(),
                style = MaterialTheme.typography.titleMedium.copy(fontStyle = FontStyle.Italic),
            )
        }
        return
    }
    val decor = LocalFiveeDecor.current
    val frame = decor.headerFrame
    val decoration = decor.cards.header
    OrnamentedCard(
        decoration = decoration,
        modifier = modifier.widthIn(max = RenderDefaults.MaxContentWidth).fillMaxWidth(),
        entrance = true,
    ) {
        Surface(
            shape = decor.headerShape,
            color = decor.headerContainer.takeOrElse { MaterialTheme.colorScheme.surfaceContainer },
            border = if (frame.isSpecified) BorderStroke(FrameWidth, frame) else null,
        ) {
            val innerFrame = decor.headerInnerFrameShape
            // At least CardOrnament.MaxInwardReach, so ornaments gripping the edge stay clear of the text.
            val padding =
                if (innerFrame != null && frame.isSpecified) {
                    Modifier
                        .padding(InnerFrameInset)
                        .border(InnerFrameWidth, frame.copy(alpha = INNER_FRAME_ALPHA), innerFrame)
                        .padding(CardPadding - InnerFrameInset)
                } else {
                    Modifier.padding(CardPadding)
                }
            Column(
                Modifier.cardTexture(decoration.texture).then(padding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SubtitleRow(header, ctx)
                val abilities = header.abilities
                if (abilities != null && header.fields.isEmpty()) AbilityRow(abilities.toList(), ctx)
                header.fields.forEachIndexed { index, field ->
                    FieldRow(field, kind, ctx)
                    if (abilities != null && index == abilitiesAt) AbilityRow(abilities.toList(), ctx)
                }
            }
        }
    }
}

/** The subtitle, with the monster token (contract §5.3) beside it when images are on. */
@Composable
private fun SubtitleRow(
    header: Header,
    ctx: RenderContext,
) {
    val subtitle = header.subtitle.plainText().isNotBlank()
    val token = header.token?.takeIf { ctx.images.enabled }
    val style = MaterialTheme.typography.titleMedium.copy(fontStyle = FontStyle.Italic)
    if (token == null) {
        if (subtitle) InlineText(header.subtitle, ctx, style = style)
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.weight(1f)) {
            if (subtitle) InlineText(header.subtitle, ctx, style = style)
        }
        TokenImage(token, ctx)
    }
}

@Composable
internal fun FieldRow(
    field: HeaderField,
    kind: Kind?,
    ctx: RenderContext,
) {
    val labelRes = fieldLabelRes(field.key, kind)
    val label = if (labelRes != null) stringResource(labelRes) else field.key
    val labelStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
    val color = headerLabelColor()
    if (LocalDensity.current.fontScale > STACK_FONT_SCALE) {
        Column {
            Text(label, style = labelStyle, color = color)
            InlineText(field.value, ctx)
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(label, style = labelStyle, color = color, modifier = Modifier.weight(LABEL_WEIGHT))
            InlineText(field.value, ctx, Modifier.weight(VALUE_WEIGHT))
        }
    }
}

private const val LABEL_WEIGHT = 0.35f
private const val VALUE_WEIGHT = 0.65f

/** The six abilities in stat-block order. */
private enum class Ability(
    @StringRes val abbreviation: Int,
    @StringRes val fullName: Int,
    val select: (Abilities) -> AbilityScore?,
) {
    Strength(R.string.ability_str, R.string.ability_str_full, { it.str }),
    Dexterity(R.string.ability_dex, R.string.ability_dex_full, { it.dex }),
    Constitution(R.string.ability_con, R.string.ability_con_full, { it.con }),
    Intelligence(R.string.ability_int, R.string.ability_int_full, { it.int }),
    Wisdom(R.string.ability_wis, R.string.ability_wis_full, { it.wis }),
    Charisma(R.string.ability_cha, R.string.ability_cha_full, { it.cha }),
}

private fun Abilities.toList(): List<Pair<Ability, AbilityScore>> =
    Ability.entries.mapNotNull { ability -> ability.select(this)?.let { ability to it } }

/** A signed modifier such as `+5` or `−1` (with a real minus sign). */
internal fun signed(value: Int): String = if (value >= 0) "+$value" else "−${-value}"

@Composable
private fun AbilityRow(
    abilities: List<Pair<Ability, AbilityScore>>,
    ctx: RenderContext,
) {
    if (abilities.isEmpty()) return
    val rule = LocalFiveeDecor.current.headerRule.takeOrElse { MaterialTheme.colorScheme.outlineVariant }
    HorizontalDivider(color = rule)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val perRow =
            if (maxWidth >= AbilityRowMinWidth && LocalDensity.current.fontScale <= STACK_FONT_SCALE) 6 else 3
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            abilities.chunked(perRow).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { (ability, score) -> AbilityCell(ability, score, ctx, Modifier.weight(1f)) }
                    // Keep a short last row aligned with the full ones.
                    repeat(perRow - row.size) { Column(Modifier.weight(1f)) {} }
                }
            }
        }
    }
    HorizontalDivider(color = rule)
}

@Composable
private fun headerLabelColor(): Color =
    LocalFiveeDecor.current.headerLabel.takeOrElse { MaterialTheme.colorScheme.onSurfaceVariant }

@Composable
private fun AbilityCell(
    ability: Ability,
    score: AbilityScore,
    ctx: RenderContext,
    modifier: Modifier,
) {
    val name = stringResource(ability.fullName)
    val special = score.special?.plainText()
    val value = score.score
    val mod = score.mod
    val save = score.save
    val description =
        when {
            special != null -> {
                stringResource(R.string.ability_description_special, name, special)
            }

            value != null && mod != null && save != null -> {
                stringResource(R.string.ability_description_save, name, value, signed(mod), save)
            }

            value != null && mod != null -> {
                stringResource(R.string.ability_description, name, value, signed(mod))
            }

            else -> {
                name
            }
        }
    Column(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(ability.abbreviation),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = headerLabelColor(),
        )
        val scoreStyle = ctx.textStyle.copy(textAlign = TextAlign.Center)
        if (score.special != null) {
            InlineText(score.special.orEmpty(), ctx, style = scoreStyle)
        } else if (value != null) {
            val text = if (mod != null) stringResource(R.string.ability_score_mod, value, signed(mod)) else "$value"
            Text(text, style = scoreStyle)
        }
        if (save != null) {
            Text(
                text = stringResource(R.string.ability_save, save),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The label of header field [key], or null for a key the app has no translation for (contract §5). */
@StringRes
internal fun fieldLabelRes(
    key: String,
    kind: Kind? = null,
): Int? =
    when (key) {
        "time" -> if (kind == Kind.Spell) R.string.header_field_casting_time else R.string.header_field_time
        "range" -> R.string.header_field_range
        "components" -> R.string.header_field_components
        "duration" -> R.string.header_field_duration
        "classes" -> R.string.header_field_classes
        "ac" -> R.string.header_field_ac
        "initiative" -> R.string.header_field_initiative
        "hp" -> R.string.header_field_hp
        "speed" -> R.string.header_field_speed
        "saves" -> R.string.header_field_saves
        "skills" -> R.string.header_field_skills
        "vulnerabilities" -> R.string.header_field_vulnerabilities
        "resistances" -> R.string.header_field_resistances
        "immunities" -> R.string.header_field_immunities
        "conditionImmunities" -> R.string.header_field_condition_immunities
        "gear" -> R.string.header_field_gear
        "senses" -> R.string.header_field_senses
        "languages" -> R.string.header_field_languages
        "cr" -> R.string.header_field_cr
        "damage" -> R.string.header_field_damage
        "properties" -> R.string.header_field_properties
        "mastery" -> R.string.header_field_mastery
        "strength" -> R.string.header_field_strength
        "stealth" -> R.string.header_field_stealth
        "weight" -> R.string.header_field_weight
        "value" -> R.string.header_field_value
        "charges" -> R.string.header_field_charges
        "hitDie" -> R.string.header_field_hit_die
        "primaryAbility" -> R.string.header_field_primary_ability
        "armor" -> R.string.header_field_armor
        "weapons" -> R.string.header_field_weapons
        "tools" -> R.string.header_field_tools
        "creatureType" -> R.string.header_field_creature_type
        "size" -> R.string.header_field_size
        "abilityScores" -> R.string.header_field_ability_scores
        "prerequisite" -> R.string.header_field_prerequisite
        "abilityIncrease" -> R.string.header_field_ability_increase
        "ability" -> R.string.header_field_ability
        "threat" -> R.string.header_field_threat
        "speakers" -> R.string.header_field_speakers
        "script" -> R.string.header_field_script
        "pantheon" -> R.string.header_field_pantheon
        "alignment" -> R.string.header_field_alignment
        "domains" -> R.string.header_field_domains
        "province" -> R.string.header_field_province
        "symbol" -> R.string.header_field_symbol
        "subtype" -> R.string.header_field_subtype
        "tier" -> R.string.header_field_tier
        "pb" -> R.string.header_field_pb
        "carryingCapacity" -> R.string.header_field_carrying_capacity
        "vehicle" -> R.string.header_field_vehicle
        "dimensions" -> R.string.header_field_dimensions
        "repeatable" -> R.string.header_field_repeatable
        else -> null
    }
