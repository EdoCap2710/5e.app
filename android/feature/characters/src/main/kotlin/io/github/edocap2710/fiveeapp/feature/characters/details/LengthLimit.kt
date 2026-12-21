package io.github.edocap2710.fiveeapp.feature.characters.details

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import io.github.edocap2710.fiveeapp.feature.characters.R

/**
 * Keeps a text field within [maxLength]. A change that makes it too long is refused as a whole and the field says so:
 * cutting it would lose the end of the text unnoticed.
 */
@Stable
internal class LengthLimit(
    private val maxLength: Int,
) {
    /** The length of the last change, if it was refused. */
    private var refused by mutableStateOf<Int?>(null)

    val isExceeded: Boolean get() = refused != null

    fun accepts(
        current: String,
        next: String,
    ): Boolean {
        val accepted = next.length <= maxLength || next.length < current.length
        refused = next.length.takeUnless { accepted }
        return accepted
    }

    /** How long the [text] is, once that gets close to the limit. */
    fun notice(text: String): (@Composable () -> Unit)? {
        val length = refused ?: text.length
        if (length < maxLength * NEARLY_FULL) return null
        return { Text(stringResource(R.string.details_length, length, maxLength)) }
    }

    private companion object {
        const val NEARLY_FULL = 0.9f
    }
}

@Composable
internal fun rememberLengthLimit(maxLength: Int): LengthLimit = remember(maxLength) { LengthLimit(maxLength) }
