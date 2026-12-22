package io.github.edocap2710.fiveeapp.feature.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntryVersion
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.image.ImageSettings
import io.github.edocap2710.fiveeapp.core.render.BodyContent
import io.github.edocap2710.fiveeapp.core.render.RenderCallbacks
import io.github.edocap2710.fiveeapp.core.render.RenderDefaults
import io.github.edocap2710.fiveeapp.core.render.bodyContentItems
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.core.ui.theme.subclassAccent

/** What the class page's subclass controls report. */
data class ClassPageActions(
    val onOpenPicker: () -> Unit = {},
    val onDismissPicker: () -> Unit = {},
    /** A subclass was picked; the source names the version when the user picked one. `null` clears the choice. */
    val onSelect: (SubclassOption?, String?) -> Unit = { _, _ -> },
    /** The full page of a subclass was asked for. */
    val onOpenSubclass: (EntryId) -> Unit = {},
)

private val SubclassShape = RoundedCornerShape(12.dp)
private val RuleWidth = 4.dp
private val ItemGap = 12.dp

/**
 * The items of a class page ([ClassPage.items]): class body blocks through the shared renderer, the
 * subclass selector, and at each subclass level either a prompt to choose one or the chosen subclass's
 * features, set apart by the theme's [subclassAccent].
 */
internal fun LazyListScope.classPageItems(
    page: ClassPage,
    callbacks: RenderCallbacks,
    images: ImageSettings,
    onOpenPicker: () -> Unit,
) {
    val run = mutableListOf<Block>()

    fun flush() {
        if (run.isEmpty()) return
        bodyContentItems(blocks = run.toList(), callbacks = callbacks, images = images)
        run.clear()
    }
    page.items.forEach { entry ->
        when (entry) {
            is ClassPageItem.Body -> {
                run += entry.block
            }

            is ClassPageItem.SubclassSelector -> {
                flush()
                item(key = "subclassSelector-${entry.aboveTable}", contentType = "subclassSelector") {
                    ContentWidth { SubclassSelector(chosen = page.chosen, onOpenPicker = onOpenPicker) }
                }
            }

            is ClassPageItem.ChooseSubclass -> {
                flush()
                item(key = "chooseSubclass-${entry.level}", contentType = "chooseSubclass") {
                    ContentWidth { ChooseSubclassRow(level = entry.level, onClick = onOpenPicker) }
                }
            }

            is ClassPageItem.SubclassFeatures -> {
                flush()
                item(key = "subclassFeatures-${entry.level}", contentType = "subclassFeatures") {
                    ContentWidth {
                        SubclassFeatures(
                            name = page.chosen?.name.orEmpty(),
                            blocks = entry.blocks,
                            callbacks = callbacks,
                            images = images,
                        )
                    }
                }
            }
        }
    }
    flush()
}

/** The same width limit and spacing as the body blocks around it. */
@Composable
private fun ContentWidth(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(bottom = ItemGap), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = RenderDefaults.MaxContentWidth).fillMaxWidth()) { content() }
    }
}

/** "Subclass: [Oath of Devotion ▾]" under the class features heading; opens the picker. */
@Composable
internal fun SubclassSelector(
    chosen: ChosenSubclass?,
    onOpenPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.detail_subclass),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AssistChip(
            onClick = onOpenPicker,
            label = { Text(chosen?.name ?: stringResource(R.string.detail_subclass_choose)) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
        )
    }
}

/** A level where subclass features come and no subclass is chosen: tapping it opens the picker. */
@Composable
internal fun ChooseSubclassRow(
    level: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.subclassAccent()
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = SubclassShape,
        color = accent.container,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, accent.rule),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.AddCircle, contentDescription = null, tint = accent.rule)
            Column {
                Text(
                    text = stringResource(R.string.detail_subclass_choose_level, level),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = stringResource(R.string.detail_subclass_choose_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The chosen subclass's features of one level: a tinted card with a side rule and the subclass's name. */
@Composable
internal fun SubclassFeatures(
    name: String,
    blocks: List<Block>,
    callbacks: RenderCallbacks,
    images: ImageSettings,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.subclassAccent()
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = SubclassShape,
        color = accent.container,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier =
                Modifier
                    .drawBehind {
                        val width = RuleWidth.toPx()
                        val x = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
                        drawRect(accent.rule, topLeft = Offset(x, 0f), size = Size(width, size.height))
                    }.padding(start = RuleWidth + 12.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(shape = CircleShape, color = accent.chip, contentColor = accent.onChip) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
            BodyContent(blocks = blocks, callbacks = callbacks, images = images)
        }
    }
}

/**
 * The class's subclasses, one row per name: tapping a row picks its preferred version, a source chip
 * picks that version, the arrow opens the subclass's own page, and "No subclass" clears the choice.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SubclassPickerSheet(
    page: ClassPage,
    actions: ClassPageActions,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(onDismissRequest = actions.onDismissPicker, modifier = modifier) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            Text(
                text = stringResource(R.string.detail_subclass_choose),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { heading() },
            )
            LazyColumn {
                if (page.chosen != null) {
                    item(key = "none") {
                        ListItem(
                            onClick = { actions.onSelect(null, null) },
                            leadingContent = { Icon(Icons.Filled.Clear, contentDescription = null) },
                        ) {
                            Text(stringResource(R.string.detail_subclass_none))
                        }
                    }
                }
                items(page.subclasses, key = { it.name }) { option ->
                    SubclassOptionRow(option = option, chosen = page.chosen, actions = actions)
                }
            }
        }
    }
}

@Composable
private fun SubclassOptionRow(
    option: SubclassOption,
    chosen: ChosenSubclass?,
    actions: ClassPageActions,
) {
    val selected = chosen?.name == option.name
    val mixedEditions =
        option.versions
            .map { it.edition }
            .distinct()
            .size > 1
    ListItem(
        onClick = { actions.onSelect(option, null) },
        selected = selected,
        leadingContent = {
            if (selected) Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.detail_subclass_chosen))
        },
        supportingContent = {
            if (option.versions.size > 1) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    option.versions.forEach { version ->
                        FilterChip(
                            selected = chosen?.id == version.id,
                            onClick = { actions.onSelect(option, version.source) },
                            label = { Text(versionLabel(version, mixedEditions)) },
                        )
                    }
                }
            } else {
                Text(option.versions.first().source)
            }
        },
        trailingContent = {
            IconButton(onClick = { actions.onOpenSubclass(chosenOrPreferred(option, chosen)) }) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = stringResource(R.string.detail_subclass_open, option.name),
                )
            }
        },
    ) {
        Text(option.name)
    }
}

private fun chosenOrPreferred(
    option: SubclassOption,
    chosen: ChosenSubclass?,
): EntryId = chosen?.id?.takeIf { id -> option.versions.any { it.id == id } } ?: option.id

private val previewDevotion =
    SubclassOption(
        "Oath of Devotion",
        listOf(
            EntryVersion(EntryId("subclass:devotion|paladin|xphb|xphb"), "XPHB", Edition.Modern),
            EntryVersion(EntryId("subclass:devotion|paladin|xphb|phb"), "PHB", Edition.Classic),
        ),
    )

private val previewPage =
    ClassPage(
        items = emptyList(),
        subclasses =
            listOf(
                previewDevotion,
                SubclassOption(
                    "Oath of Glory",
                    listOf(EntryVersion(EntryId("subclass:glory|paladin|xphb|xphb"), "XPHB", Edition.Modern)),
                ),
            ),
        chosen = ChosenSubclass("Oath of Devotion", previewDevotion.id, "XPHB"),
    )

@PreviewLightDark
@Composable
private fun SubclassRowsPreview() {
    FiveeTheme(dynamicColor = false) {
        Surface {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(ItemGap)) {
                SubclassSelector(chosen = null, onOpenPicker = {})
                ChooseSubclassRow(level = 3, onClick = {})
                SubclassFeatures(
                    name = "Oath of Devotion",
                    blocks =
                        listOf(
                            Block.Section(
                                title = listOf(Inline.Text("Level 3: Sacred Weapon")),
                                level = 1,
                                blocks = listOf(Block.Paragraph(listOf(Inline.Text("Your weapon shines.")))),
                            ),
                        ),
                    callbacks = RenderCallbacks(),
                    images = ImageSettings.Disabled,
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun SubclassPickerSheetPreview() {
    FiveeTheme(dynamicColor = false) {
        SubclassPickerSheet(page = previewPage, actions = ClassPageActions())
    }
}
