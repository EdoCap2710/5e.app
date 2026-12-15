package io.github.edocap2710.fiveeapp.feature.characters.details

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.R

/**
 * A whole screen to write a long text in, called [title]. [onChange] gets every change at once: closing the editor,
 * in whatever way, loses nothing.
 */
@Composable
internal fun LongTextEditor(
    title: String,
    text: String,
    maxLength: Int,
    onChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    FullScreenDialog(onClose) {
        LongTextScreen(title, text, maxLength, onChange, onClose)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LongTextScreen(
    title: String,
    text: String,
    maxLength: Int,
    onChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    // The text is kept by whoever gets the changes; a saved state has no room for it, only for the cursor.
    var cursor by rememberSaveable { mutableIntStateOf(text.length) }
    var value by remember { mutableStateOf(TextFieldValue(text, TextRange(cursor.coerceAtMost(text.length)))) }
    val limit = rememberLengthLimit(maxLength)
    val focus = remember { FocusRequester() }
    // There may be just something to read: the keyboard waits for a tap, unless there is nothing yet.
    LaunchedEffect(Unit) { if (text.isEmpty()) focus.requestFocus() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.characters_back),
                        )
                    }
                },
                actions = { TextButton(onClick = onClose) { Text(stringResource(R.string.details_done)) } },
            )
        },
        modifier = Modifier.imePadding(),
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            val clear = Color.Transparent
            TextField(
                value = value,
                onValueChange = { next ->
                    if (limit.accepts(value.text, next.text)) {
                        val changed = next.text != value.text
                        value = next
                        cursor = next.selection.end
                        if (changed) onChange(next.text)
                    }
                },
                textStyle = MaterialTheme.typography.bodyLarge,
                supportingText = limit.notice(value.text),
                isError = limit.isExceeded,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors =
                    TextFieldDefaults.colors(
                        focusedContainerColor = clear,
                        unfocusedContainerColor = clear,
                        focusedIndicatorColor = clear,
                        unfocusedIndicatorColor = clear,
                    ),
                modifier =
                    Modifier
                        .widthIn(max = MaxTextWidth)
                        .fillMaxSize()
                        .focusRequester(focus)
                        .semantics { contentDescription = title },
            )
        }
    }
}

/** Lines longer than this are hard to read. */
private val MaxTextWidth = 720.dp

@PreviewLightDark
@Composable
private fun LongTextPreview() {
    FiveeTheme(dynamicColor = false) {
        LongTextScreen("Character backstory", "Nim was born in a tavern.\n\nNobody knows which one.", 50_000, {}, {})
    }
}
