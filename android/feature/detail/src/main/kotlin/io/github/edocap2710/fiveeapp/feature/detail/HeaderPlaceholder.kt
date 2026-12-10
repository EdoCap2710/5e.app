package io.github.edocap2710.fiveeapp.feature.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.body.plainText
import io.github.edocap2710.fiveeapp.core.model.header.Header
import io.github.edocap2710.fiveeapp.core.model.header.HeaderField
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme

/**
 * Temporary header of the detail page: the subtitle and the fields as plain text, labelled with
 * their raw keys. It is replaced by `HeaderCard` from `:core:render` (localised labels, links,
 * monster abilities) when that lands.
 */
@Composable
internal fun HeaderPlaceholder(
    header: Header,
    modifier: Modifier = Modifier,
) {
    if (header.subtitle.isEmpty() && header.fields.isEmpty()) return
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val subtitle = header.subtitle.plainText()
        if (subtitle.isNotEmpty()) {
            Text(text = subtitle, style = MaterialTheme.typography.titleMedium)
        }
        header.fields.forEach { field ->
            Text(
                text =
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(field.key) }
                        append(" ")
                        append(field.value.plainText())
                    },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun HeaderPlaceholderPreview() {
    FiveeTheme(dynamicColor = false) {
        HeaderPlaceholder(
            header =
                Header(
                    subtitle = listOf(Inline.Text("Level 3 Evocation")),
                    fields =
                        listOf(
                            HeaderField("time", listOf(Inline.Text("Action"))),
                            HeaderField("range", listOf(Inline.Text("150 feet"))),
                        ),
                ),
        )
    }
}
