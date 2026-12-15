package io.github.edocap2710.fiveeapp.core.render

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.header.Header
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme

/** Between the blocks of a [CompactEntry]. */
private val CompactSpacing = 8.dp

/** Long lists that the text of a row has no use for. */
private val PageOnlyFields = setOf("classes")

/**
 * The text of an entry inside a row or card of another screen: the fields of its header as plain lines, then
 * [blocks], in smaller type than on the entry's own page and without its card, ornaments and images. Like
 * [BodyContent] it does not scroll.
 */
@Composable
fun CompactEntry(
    blocks: List<Block>,
    modifier: Modifier = Modifier,
    header: Header = Header.Empty,
    kind: Kind? = null,
    callbacks: RenderCallbacks = RenderCallbacks(),
) {
    val base = rememberRenderContext(callbacks)
    val style = MaterialTheme.typography.bodyMedium
    val ctx = remember(base, style) { base.copy(textStyle = style.copy(lineHeight = 1.45.em), compact = true) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(CompactSpacing)) {
        val fields = header.fields.filterNot { it.key in PageOnlyFields }
        if (fields.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(CompactSpacing / 2)) {
                fields.forEach { FieldRow(it, kind, ctx) }
            }
        }
        RenderBlocks(blocks, ctx, spacing = CompactSpacing)
    }
}

@PreviewLightDark
@Composable
private fun CompactEntryPreview() {
    FiveeTheme(dynamicColor = false) {
        Surface {
            CompactEntry(
                Samples.fireballBody.blocks,
                Modifier.padding(16.dp),
                header = Samples.fireballHeader,
                kind = Kind.Spell,
                callbacks = RenderCallbacks(rollableDice = false),
            )
        }
    }
}
