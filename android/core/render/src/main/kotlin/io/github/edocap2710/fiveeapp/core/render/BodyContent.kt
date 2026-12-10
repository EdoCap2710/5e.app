package io.github.edocap2710.fiveeapp.core.render

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.body.plainText
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme

/** Interactions the renderer reports to its host; the renderer itself never navigates. */
@Immutable
data class RenderCallbacks(
    /** An internal link (`Inline.Link`) was tapped. */
    val onLinkClick: (EntryId) -> Unit = {},
    /** A rollable dice span was tapped; the argument is the normalised expression (contract §4.7). */
    val onDiceClick: (expression: String) -> Unit = {},
    /** An external `http(s)` link was tapped. */
    val onUrlClick: (href: String) -> Unit = {},
)

/**
 * Renders the blocks of an entry body (contract §4.3): the public entry point of `:core:render`.
 *
 * Phase 2 placeholder: every block is shown as its plain text. The real renderer replaces the
 * body of this function (and adds the inline-span, table, list and inset renderers behind it)
 * without changing its signature, so callers can integrate now.
 */
@Composable
fun BodyContent(
    blocks: List<Block>,
    modifier: Modifier = Modifier,
    callbacks: RenderCallbacks = RenderCallbacks(),
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            val text = block.plainText()
            if (text.isNotEmpty()) Text(text = text, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@PreviewLightDark
@Composable
private fun BodyContentPreview() {
    FiveeTheme(dynamicColor = false) {
        BodyContent(
            blocks =
                listOf(
                    Block.Paragraph(listOf(Inline.Text("Each creature in the area makes a Dexterity saving throw."))),
                    Block.Section(
                        title = listOf(Inline.Text("At Higher Levels")),
                        blocks = listOf(Block.Paragraph(listOf(Inline.Text("The damage increases by 1d6.")))),
                    ),
                ),
        )
    }
}
