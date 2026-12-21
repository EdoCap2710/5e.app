package io.github.edocap2710.fiveeapp.feature.characters.portrait

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.edocap2710.fiveeapp.core.data.character.Portrait
import io.github.edocap2710.fiveeapp.core.data.character.PortraitRef
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import java.util.Locale

/** The picture of a character where it comes from: saved, or not saved yet. */
internal sealed interface PortraitPicture {
    data class Saved(
        val ref: PortraitRef,
    ) : PortraitPicture

    data class Draft(
        val portrait: Portrait,
    ) : PortraitPicture
}

/**
 * The portrait of the character [name], [size] wide and high; without a [picture], or until it is loaded, the first
 * letter of the name, or a figure while it has none. It says nothing to screen readers unless it has a [description]: the name is beside it.
 */
@Composable
internal fun CharacterPortrait(
    picture: PortraitPicture?,
    name: String,
    size: Dp,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    description: String? = null,
) {
    val semantics =
        if (description == null) {
            Modifier.clearAndSetSemantics {}
        } else {
            Modifier.clearAndSetSemantics {
                contentDescription = description
                role = Role.Image
            }
        }
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier.size(size).then(semantics),
    ) {
        Box(contentAlignment = Alignment.Center) {
            val initial = remember(name) { initialOf(name) }
            if (initial.isEmpty()) {
                Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(size / 2))
            } else {
                Text(
                    initial,
                    // The letter belongs to the picture: it does not grow with the font.
                    fontSize = with(LocalDensity.current) { (size * LETTER_SIZE).toSp() },
                    fontWeight = FontWeight.Medium,
                    fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                )
            }
            if (picture != null) {
                AsyncImage(
                    model =
                        when (picture) {
                            is PortraitPicture.Saved -> picture.ref
                            is PortraitPicture.Draft -> picture.portrait.jpeg
                        },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

private const val LETTER_SIZE = 0.45f

/** The first letter or digit of [name], as a capital, or else its first character; empty while it has no name. */
internal fun initialOf(name: String): String {
    val codePoints = name.codePoints().toArray()
    val first =
        codePoints.firstOrNull(Character::isLetterOrDigit)
            ?: codePoints.firstOrNull { !Character.isWhitespace(it) }
            ?: return ""
    return String(Character.toChars(first)).uppercase(Locale.ROOT)
}

@PreviewLightDark
@Composable
private fun CharacterPortraitPreview() {
    FiveeTheme(dynamicColor = false) {
        Surface {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                CharacterPortrait(picture = null, name = "Elminster", size = 48.dp)
                CharacterPortrait(picture = null, name = "Nim", size = 96.dp, shape = MaterialTheme.shapes.large)
            }
        }
    }
}
