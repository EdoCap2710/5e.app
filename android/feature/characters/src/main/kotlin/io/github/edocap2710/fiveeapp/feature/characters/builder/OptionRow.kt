package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewFontScale
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.explain.BackgroundGifts
import io.github.edocap2710.fiveeapp.core.data.explain.EntryDigest
import io.github.edocap2710.fiveeapp.core.data.explain.EntryPart
import io.github.edocap2710.fiveeapp.core.data.explain.EntryText
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.header.Header
import io.github.edocap2710.fiveeapp.core.model.rules.AbilityGrant
import io.github.edocap2710.fiveeapp.core.render.CompactEntry
import io.github.edocap2710.fiveeapp.core.render.RenderCallbacks
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.labelRes
import io.github.edocap2710.fiveeapp.feature.characters.shortRes
import io.github.edocap2710.fiveeapp.feature.characters.signed
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** How a row is picked. */
internal enum class OptionControl {
    /** One of several. */
    Radio,

    /** Any of several, up to a number. */
    Checkbox,

    /** One of several, shown by the colour of the row. */
    Highlight,

    /** Not an option: something the character gets. */
    None,
}

/** What the row does when the player acts on it. */
internal class OptionRowActions(
    /** Picks the option; a row with nothing to pick opens its text instead. */
    val onPick: (() -> Unit)? = null,
    /** Opens the entry's page. */
    val onOpenEntry: ((EntryId) -> Unit)? = null,
    /** Opens or closes the text in place. */
    val onToggleText: (String, EntryPart) -> Unit = { _, _ -> },
)

/**
 * The row of an option, or of something the character gets, in every list of the builder: the [name], the
 * [source] book and, under them, what it does in a few words ([explanation]) with [detail] before it. The arrow
 * opens the whole text under the row, where the list is; the info button opens the entry ([entryId]) as a page.
 */
@Composable
internal fun OptionRow(
    name: String,
    actions: OptionRowActions,
    modifier: Modifier = Modifier,
    entryId: EntryId? = null,
    explanation: RowExplanation? = null,
    edition: RulesEdition = RulesEdition.Edition2024,
    detail: String? = null,
    source: String? = null,
    control: OptionControl = OptionControl.None,
    picked: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val highlighted = picked && control == OptionControl.Highlight
    val content = if (highlighted) colors.onSecondaryContainer else colors.onSurface
    val quiet = if (highlighted) colors.onSecondaryContainer else colors.onSurfaceVariant
    val toggle = explanation?.let { { actions.onToggleText(it.key, it.part) } }
    val top = remember { BringIntoViewRequester() }
    val textLabel = stringResource(if (explanation?.open == true) R.string.option_close else R.string.option_read, name)
    val readOnly = actions.onPick == null
    Column(modifier.fillMaxWidth()) {
        CompositionLocalProvider(LocalContentColor provides content) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(top)
                    .background(if (highlighted) colors.secondaryContainer else Color.Transparent)
                    .then(
                        if (!readOnly) {
                            Modifier.pick(control, picked, enabled, actions.onPick)
                        } else if (toggle != null) {
                            Modifier.clickable(onClickLabel = textLabel, onClick = toggle)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    OptionMark(control, picked, enabled)
                    Text(
                        name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = if (enabled) content else quiet,
                        modifier = Modifier.weight(1f).padding(start = textStart(control), top = 8.dp, bottom = 8.dp),
                    )
                    source?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelMedium,
                            color = quiet,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                    if (entryId != null && actions.onOpenEntry != null) {
                        InfoButton(name, { actions.onOpenEntry(entryId) })
                    }
                    if (explanation != null && toggle != null) {
                        // A row with nothing to pick is itself the button.
                        TextToggle(explanation.open, textLabel.takeUnless { readOnly }, toggle)
                    }
                }
                Description(
                    explanation,
                    edition,
                    detail,
                    quiet,
                    Modifier.padding(start = indent(control), end = 16.dp),
                    steady = control != OptionControl.None,
                )
            }
        }
        if (explanation != null && explanation.open && explanation.textRead) {
            val scope = rememberCoroutineScope()
            OptionText(
                text = explanation.text,
                onOpenEntry = actions.onOpenEntry,
                onClose = {
                    // The row first: closing a text taller than the screen would leave the list far below it.
                    scope.launch {
                        top.bringIntoView()
                        toggle?.invoke()
                    }
                },
            )
        }
    }
}

/**
 * Something the character gets, or an entry a step lists, explained like an option: the name, what gives it
 * ([detail]), what it does, and its text in place. [key] names the row; [opened] shows the text from the start.
 */
@Composable
internal fun EntryRow(
    name: String,
    id: EntryId?,
    key: String,
    state: BuilderUiState,
    actions: BuilderActions,
    modifier: Modifier = Modifier,
    detail: String? = null,
    opened: Boolean = false,
) {
    OptionRow(
        name = name,
        actions = OptionRowActions(onOpenEntry = actions.onOpenEntry, onToggleText = actions.onToggleText),
        modifier = modifier,
        entryId = id,
        explanation = id?.let { state.explanation(key, EntryPart(it), opened) },
        edition = state.edition,
        detail = detail,
    )
}

private fun Modifier.pick(
    control: OptionControl,
    picked: Boolean,
    enabled: Boolean,
    onPick: () -> Unit,
): Modifier =
    when (control) {
        OptionControl.Checkbox -> toggleable(picked, enabled = enabled, role = Role.Checkbox) { onPick() }
        OptionControl.Radio -> selectable(picked, enabled = enabled, role = Role.RadioButton, onClick = onPick)
        else -> clickable(enabled = enabled, onClick = onPick).semantics { selected = picked }
    }

@Composable
private fun OptionMark(
    control: OptionControl,
    picked: Boolean,
    enabled: Boolean,
) {
    val modifier = Modifier.padding(start = 16.dp, end = 12.dp)
    when (control) {
        OptionControl.Radio -> {
            RadioButton(picked, onClick = null, modifier = modifier, enabled = enabled)
        }

        OptionControl.Checkbox -> {
            Checkbox(picked, onCheckedChange = null, modifier = modifier, enabled = enabled)
        }

        else -> {}
    }
}

/** Between the mark, or the edge of the row, and the name. */
private fun textStart(control: OptionControl) =
    if (control == OptionControl.Radio || control == OptionControl.Checkbox) 0.dp else 16.dp

/** Where the text under the name starts: below it. */
private fun indent(control: OptionControl) =
    if (control == OptionControl.Radio || control == OptionControl.Checkbox) 52.dp else 16.dp

/** [label] is null for a decorative arrow. */
@Composable
private fun TextToggle(
    open: Boolean,
    label: String?,
    onToggle: () -> Unit,
) {
    val arrow = if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown
    if (label == null) {
        Icon(arrow, contentDescription = null, modifier = Modifier.padding(12.dp))
    } else {
        IconButton(onClick = onToggle) { Icon(arrow, contentDescription = label) }
    }
}

/**
 * The few words under the name. In a list ([steady]) a row seen before its digest was read keeps the room it had
 * reserved, so that the list does not move under the player's finger.
 */
@Composable
private fun Description(
    explanation: RowExplanation?,
    edition: RulesEdition,
    detail: String?,
    color: Color,
    modifier: Modifier = Modifier,
    steady: Boolean = true,
) {
    val waited = remember(explanation?.key) { steady && explanation?.waiting == true }
    val digest = explanation?.digest
    val replaced = explanation != null && explanation.open && explanation.text != null
    val text = if (digest == null || replaced) null else digestText(digest, explanation.part.id.kind, edition)
    if (detail == null && text.isNullOrEmpty() && !waited) return
    // The line of the name is as tall as its buttons: the text closes up to the name.
    Column(modifier.offset(y = -NameGap).padding(bottom = 12.dp - NameGap)) {
        detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = color) }
        if (!text.isNullOrEmpty() || (waited && !replaced)) {
            Text(
                text ?: AnnotatedString(""),
                style = MaterialTheme.typography.bodyMedium,
                color = color,
                minLines = if (waited) WAITING_LINES else 1,
                // Larger letters take more lines for the same words.
                maxLines = if (waited) WAITING_LINES else (DIGEST_LINES * LocalDensity.current.fontScale).roundToInt(),
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The whole text of the entry, in place of its digest. */
@Composable
private fun OptionText(
    text: EntryText?,
    onOpenEntry: ((EntryId) -> Unit)?,
    onClose: () -> Unit,
) {
    val callbacks =
        remember(onOpenEntry) { RenderCallbacks(onLinkClick = { onOpenEntry?.invoke(it) }, rollableDice = false) }
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp)) {
        if (text == null || (text.blocks.isEmpty() && text.header.fields.isEmpty())) {
            Hint(stringResource(R.string.option_no_text))
        } else {
            CompactEntry(text.blocks, header = text.header, kind = text.kind, callbacks = callbacks)
        }
        TextButton(onClick = onClose, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(R.string.option_less))
        }
    }
}

/** A digest in words: those of the entry in the content's language, the app's own in the player's. */
@Composable
internal fun digestText(
    digest: EntryDigest,
    kind: Kind,
    edition: RulesEdition,
): AnnotatedString {
    digest.background?.let { return backgroundText(it, edition) }
    // 2024: the background raises the ability scores, even for the species of older books.
    val raises = digest.increases?.takeIf { kind != Kind.Race || edition == RulesEdition.Edition2014 }
    val increase = raises?.let { increaseText(it) }
    val more = digest.more.joinToString(", ")
    return buildAnnotatedString {
        if (!increase.isNullOrEmpty()) {
            withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(increase) }
            if (digest.summary.isNotEmpty() || more.isNotEmpty()) append(SEPARATOR)
        }
        append(digest.summary)
        if (more.isNotEmpty()) {
            if (digest.summary.isNotEmpty()) append(" + ")
            append(more)
        }
    }
}

/** "Abilities Int, Wis, Cha · Feat Magic Initiate (Cleric) · Skills Insight, Religion". */
@Composable
private fun backgroundText(
    gifts: BackgroundGifts,
    edition: RulesEdition,
): AnnotatedString {
    val modern = edition == RulesEdition.Edition2024
    val abilities = gifts.abilities.map { stringResource(it.shortRes) }.joinToString(", ")
    val skills = gifts.skills.map { stringResource(it.labelRes) }.joinToString(", ")
    // 2024: a background of an older book gives an Origin feat of the player's choice.
    val feat = gifts.feat ?: if (modern) stringResource(R.string.option_origin_feat) else null
    val lines =
        listOf(
            R.string.option_abilities to abilities.takeIf { modern },
            R.string.builder_topic_feats to feat,
            R.string.builder_topic_skills to skills.ifEmpty { gifts.skillText },
            R.string.builder_topic_tools to gifts.tools,
            R.string.builder_topic_languages to gifts.languages,
        ).filterNot { it.second.isNullOrEmpty() }
            .map { (label, value) -> stringResource(label) to value.orEmpty() }
    return buildAnnotatedString {
        lines.forEachIndexed { index, (label, value) ->
            if (index > 0) append(SEPARATOR)
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(label) }
            append(" $value")
        }
    }
}

/** "+2 Dexterity, +1 Wisdom", "+1 Strength or Dexterity", "+1 to an ability of your choice". */
@Composable
private fun increaseText(increases: AbilityGrant): String {
    val or = stringResource(R.string.level_requirement_or)
    val fixed =
        increases.fixed.mapNotNull { (id, amount) ->
            Ability.fromId(id)?.let { "${signed(amount)} ${stringResource(it.labelRes)}" }
        }
    val chosen =
        increases.choices.flatMap { choice ->
            val abilities = choice.from.mapNotNull(Ability::fromId)
            val names = abilities.map { stringResource(it.labelRes) }
            choice.amounts.map { amount ->
                if (abilities.size == Ability.entries.size) {
                    stringResource(R.string.option_any_ability, signed(amount))
                } else {
                    val list = names.dropLast(1).joinToString(", ")
                    signed(amount) + " " + if (list.isEmpty()) names.joinToString() else "$list $or ${names.last()}"
                }
            }
        }
    return (fixed + chosen).joinToString(", ")
}

/** The empty space under a name, which the text below it takes back. */
private val NameGap = 8.dp

private const val SEPARATOR = " · "

/** Lines of a digest in a list; the rest is in the text. */
private const val DIGEST_LINES = 3

/** Lines kept for a digest that is still to be read. */
private const val WAITING_LINES = 2

private val previewPart = EntryPart(EntryId("feat:alert|xphb"))

private val previewText =
    EntryText(
        Kind.Feat,
        Header.Empty,
        listOf(Block.Paragraph(listOf(Inline.Text("You gain the following benefits.")))),
    )

@Composable
private fun OptionRowsPreviewContent() {
    val actions = OptionRowActions(onPick = {}, onOpenEntry = {})
    val alert =
        RowExplanation(
            "alert",
            previewPart,
            EntryDigest(
                "When you roll Initiative, you can add your Proficiency Bonus to the roll.",
                listOf("Initiative Swap"),
            ),
        )
    val acolyte =
        EntryDigest(
            background =
                BackgroundGifts(
                    abilities = listOf(Ability.Intelligence, Ability.Wisdom, Ability.Charisma),
                    feat = "Magic Initiate (Cleric)",
                    skills = listOf(Skill.Insight, Skill.Religion),
                    tools = "Calligrapher's Supplies",
                ),
        )
    val background = RowExplanation("acolyte", EntryPart(EntryId("background:acolyte|xphb")), acolyte)
    Surface {
        Column {
            OptionRow(
                "Alert",
                actions,
                entryId = alert.part.id,
                explanation = alert,
                source = "XPHB",
                control = OptionControl.Radio,
            )
            OptionRow(
                "Alert",
                actions,
                entryId = alert.part.id,
                explanation = alert.copy(open = true, text = previewText, textRead = true),
                source = "XPHB",
                control = OptionControl.Checkbox,
                picked = true,
            )
            OptionRow(
                "Acolyte",
                actions,
                entryId = background.part.id,
                explanation = background,
                source = "XPHB",
                control = OptionControl.Highlight,
                picked = true,
            )
        }
    }
}

@PreviewLightDark
@PreviewFontScale
@Preview(widthDp = 720)
@Composable
private fun OptionRowsPreview() {
    FiveeTheme(dynamicColor = false) { OptionRowsPreviewContent() }
}
