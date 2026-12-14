package io.github.edocap2710.fiveeapp.core.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.core.ui.theme.LocalFiveeDecor
import io.github.edocap2710.fiveeapp.core.ui.theme.OrnamentedCard
import io.github.edocap2710.fiveeapp.core.ui.theme.cardTexture

/**
 * An empty, missing or not-yet-loaded state: an optional [icon] in a tonal circle, a [title] that names the
 * state, a [message] that says what to do next and an optional [action] (usually one button that does it).
 * Centred in the space it gets, unless [alignment] says otherwise (a screen with the keyboard open keeps it
 * near the top). A theme with header-card ornaments shows them on a card around it, so empty screens carry
 * the theme too.
 */
@Composable
fun ScreenPlaceholder(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: Painter? = null,
    alignment: Alignment.Vertical = Alignment.CenterVertically,
    action: (@Composable () -> Unit)? = null,
) {
    val decor = LocalFiveeDecor.current
    val decoration = decor.cards.header
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp, alignment),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (decoration.ornaments.isEmpty()) {
            PlaceholderContent(title, message, icon, action, Modifier.widthIn(max = MaxCardWidth))
        } else {
            val frame = decor.headerFrame
            OrnamentedCard(decoration, Modifier.widthIn(max = MaxCardWidth), entrance = true) {
                Surface(
                    shape = decor.headerShape,
                    color = decor.headerContainer.takeOrElse { MaterialTheme.colorScheme.surfaceContainer },
                    border = if (frame.isSpecified) BorderStroke(1.5.dp, frame) else null,
                ) {
                    PlaceholderContent(
                        title,
                        message,
                        icon,
                        action,
                        Modifier.cardTexture(decoration.texture).padding(24.dp),
                    )
                }
            }
        }
    }
}

private val MaxCardWidth = 480.dp

@Composable
private fun PlaceholderContent(
    title: String,
    message: String,
    icon: Painter?,
    action: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (icon != null) {
            Box(
                modifier =
                    Modifier
                        .padding(bottom = 16.dp)
                        .size(IconDiscSize)
                        .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (action != null) {
            Box(Modifier.padding(top = 20.dp)) { action() }
        }
    }
}

private val IconDiscSize = 64.dp

@PreviewLightDark
@Composable
private fun ScreenPlaceholderPreview() {
    FiveeTheme(dynamicColor = false) {
        ScreenPlaceholder(
            title = "No favorites yet",
            message = "Tap the star on an entry to keep it here.",
            icon = rememberVectorPainter(Icons.Filled.Star),
            action = { Button(onClick = {}) { Text("Browse categories") } },
        )
    }
}
