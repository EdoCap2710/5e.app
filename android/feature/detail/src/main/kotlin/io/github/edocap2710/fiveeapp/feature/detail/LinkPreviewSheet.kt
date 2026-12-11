package io.github.edocap2710.fiveeapp.feature.detail

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.dice.DiceOutcome
import io.github.edocap2710.fiveeapp.core.model.header.Header
import io.github.edocap2710.fiveeapp.core.model.image.ImageSettings
import io.github.edocap2710.fiveeapp.core.render.BodyContent
import io.github.edocap2710.fiveeapp.core.render.HeaderCard
import io.github.edocap2710.fiveeapp.core.render.RenderCallbacks
import io.github.edocap2710.fiveeapp.core.ui.component.ScreenPlaceholder
import io.github.edocap2710.fiveeapp.core.ui.label
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme

/** Events of the link preview sheet. */
internal data class PreviewActions(
    val onBack: () -> Unit = {},
    val onOpen: () -> Unit = {},
    val onDismiss: () -> Unit = {},
)

/**
 * Modal bottom sheet previewing the entry a link points to: name, kind and source, header card and the
 * start of the body, scrollable. Links inside the sheet (reported through [callbacks]) replace its page;
 * [PreviewActions.onBack] and the system back gesture return to the previous page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LinkPreviewSheet(
    preview: LinkPreview,
    callbacks: RenderCallbacks,
    actions: PreviewActions,
    dice: DiceOutcome?,
    diceActions: DiceActions,
    modifier: Modifier = Modifier,
    images: ImageSettings = ImageSettings.Disabled,
) {
    ModalBottomSheet(
        onDismissRequest = actions.onDismiss,
        modifier = modifier,
        sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden),
    ) {
        BackHandler(enabled = preview.canGoBack, onBack = actions.onBack)
        PreviewHeaderRow(page = preview.current, canGoBack = preview.canGoBack, actions = actions)
        HorizontalDivider()
        Box(modifier = Modifier.weight(1f, fill = false)) {
            // A new page starts at the top.
            key(preview.pages.size, preview.current.entryId) {
                PreviewPageContent(page = preview.current, callbacks = callbacks, images = images)
            }
        }
        if (dice != null) {
            DiceRollCard(outcome = dice, actions = diceActions, modifier = Modifier.fillMaxWidth().padding(16.dp))
        }
    }
}

@Composable
private fun PreviewHeaderRow(
    page: PreviewPage,
    canGoBack: Boolean,
    actions: PreviewActions,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (canGoBack) {
            IconButton(onClick = actions.onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.preview_back))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            val content = page.content
            if (content is DetailContent.Loaded) {
                Text(
                    text = content.name,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(R.string.detail_kind_source, content.kind.label(), sourceLine(content)),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Button(onClick = actions.onOpen, enabled = page.content is DetailContent.Loaded) {
            Text(stringResource(R.string.preview_open))
        }
    }
}

@Composable
private fun PreviewPageContent(
    page: PreviewPage,
    callbacks: RenderCallbacks,
    images: ImageSettings = ImageSettings.Disabled,
) {
    when (val content = page.content) {
        DetailContent.Loading -> {
            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        DetailContent.NotFound -> {
            ScreenPlaceholder(
                title = stringResource(R.string.detail_not_found_title),
                message = stringResource(R.string.detail_not_found_message),
            )
        }

        is DetailContent.Loaded -> {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (page.sourceDisabled) {
                    Text(
                        text = stringResource(R.string.preview_source_disabled, content.source),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                HeaderCard(header = content.header, callbacks = callbacks, kind = content.kind, images = images)
                BodyContent(blocks = content.blocks, callbacks = callbacks, images = images)
                if (page.truncated) {
                    Text(
                        text = stringResource(R.string.preview_truncated),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private val previewPage =
    PreviewPage(
        entryId = EntryId("condition:prone|xphb"),
        content =
            DetailContent.Loaded(
                name = "Prone",
                kind = Kind.Condition,
                source = "XPHB",
                page = 365,
                edition = Edition.Modern,
                header = Header.Empty,
                blocks =
                    listOf(
                        Block.Paragraph(listOf(Inline.Text("A prone creature's only movement option is to crawl."))),
                    ),
            ),
        truncated = true,
    )

@PreviewLightDark
@Composable
private fun LinkPreviewPagePreview() {
    FiveeTheme(dynamicColor = false) {
        Column {
            PreviewHeaderRow(page = previewPage, canGoBack = true, actions = PreviewActions())
            PreviewPageContent(page = previewPage, callbacks = RenderCallbacks())
        }
    }
}
