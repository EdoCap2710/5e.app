package io.github.edocap2710.fiveeapp.core.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.core.ui.theme.LocalFiveeDecor
import io.github.edocap2710.fiveeapp.core.ui.theme.OrnamentedCard
import io.github.edocap2710.fiveeapp.core.ui.theme.cardTexture

/**
 * Centred title and message: the body of a screen that is not built yet, or an empty state. A theme with
 * header-card ornaments shows them on a card around the text, so empty screens carry the theme too.
 */
@Composable
fun ScreenPlaceholder(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    val decor = LocalFiveeDecor.current
    val decoration = decor.cards.header
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (decoration.ornaments.isEmpty()) {
            PlaceholderText(title, message)
        } else {
            val frame = decor.headerFrame
            OrnamentedCard(decoration, Modifier.widthIn(max = MaxCardWidth), entrance = true) {
                Surface(
                    shape = decor.headerShape,
                    color = decor.headerContainer.takeOrElse { MaterialTheme.colorScheme.surfaceContainer },
                    border = if (frame.isSpecified) BorderStroke(1.5.dp, frame) else null,
                ) {
                    PlaceholderText(title, message, Modifier.cardTexture(decoration.texture).padding(24.dp))
                }
            }
        }
    }
}

private val MaxCardWidth = 480.dp

@Composable
private fun PlaceholderText(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Text(text = message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
}

@PreviewLightDark
@Composable
private fun ScreenPlaceholderPreview() {
    FiveeTheme(dynamicColor = false) {
        ScreenPlaceholder(title = "Title", message = "Message that explains the empty state.")
    }
}
