package io.github.edocap2710.fiveeapp.feature.characters.details

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fitInside
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.WindowInsetsRulers
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.character.CharacterProfile
import io.github.edocap2710.fiveeapp.core.data.character.CharacteristicSuggestion
import io.github.edocap2710.fiveeapp.core.data.character.CharacteristicSuggestions
import io.github.edocap2710.fiveeapp.core.data.character.DetailsDraft
import io.github.edocap2710.fiveeapp.core.data.character.ProfileField
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.portrait.PortraitActions
import io.github.edocap2710.fiveeapp.feature.characters.portrait.PortraitField
import io.github.edocap2710.fiveeapp.feature.characters.sheet.BalancedGrid
import kotlinx.serialization.Serializable

/** What the form of the roleplay details can ask for; forwarded to a [DetailsEditor]. */
internal data class DetailsActions(
    val onText: (ProfileField, String) -> Unit = { _, _ -> },
    val onSuggestion: (ProfileField, String) -> Unit = { _, _ -> },
    val onRoll: (ProfileField) -> Unit = {},
    val portrait: PortraitActions = PortraitActions(),
) {
    companion object {
        fun of(editor: DetailsEditor) =
            DetailsActions(
                onText = editor::onText,
                onSuggestion = editor::onSuggestion,
                onRoll = editor::onRoll,
                portrait =
                    PortraitActions(
                        onPicked = editor::onPicturePicked,
                        onCrop = editor::onCrop,
                        onCropCancelled = editor::onCropCancelled,
                        onPictureRejected = editor::onPictureRejected,
                        onRejectionSeen = editor::onPictureRejectedSeen,
                        onRemove = editor::onRemovePortrait,
                    ),
            )
    }
}

/** Where the form opens: at [field], and with its editor open when the player wants to [write] it. */
@Serializable
data class DetailsStart(
    val field: ProfileField,
    val write: Boolean = false,
)

/**
 * The portrait and every field of the roleplay details of the character [name]. Short texts and those with
 * suggestions are written in place, long ones in an editor of their own.
 */
@Composable
internal fun ProfileForm(
    state: DetailsUiState,
    name: String,
    actions: DetailsActions,
    modifier: Modifier = Modifier,
    start: DetailsStart? = null,
) {
    var writing by rememberSaveable { mutableStateOf(start?.takeIf { it.write }?.field) }
    var choosing by rememberSaveable { mutableStateOf<ProfileField?>(null) }
    val profile = state.details.profile
    Column(
        modifier
            .fillMaxSize()
            // Whatever is under the form (buttons, the app's bar) already takes part of the keyboard's height.
            .fitInside(WindowInsetsRulers.Ime.current)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.details_optional),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PortraitField(
            portrait = state.details.portrait,
            name = name,
            picture = state.picture,
            rejected = state.pictureRejected,
            actions = actions.portrait,
        )
        ProfileGroup.entries.forEach { group ->
            GroupTitle(group, scrollHere = start != null && start.field in group.fields)
            GroupFields(
                group = group,
                profile = profile,
                suggestions = state.suggestions,
                actions = actions,
                onWrite = { writing = it },
                onChoose = { choosing = it },
            )
        }
    }
    writing?.let { field ->
        LongTextEditor(
            title = stringResource(field.labelRes),
            text = profile[field],
            maxLength = field.maxLength,
            onChange = { actions.onText(field, it) },
            onClose = { writing = null },
        )
    }
    choosing?.let { field ->
        val suggestions = state.suggestions[field]
        // Empty while they load, after the process was closed with the suggestions open.
        if (suggestions.isNotEmpty()) {
            SuggestionsSheet(
                field = field,
                suggestions = suggestions,
                picked = SuggestedText(profile[field], suggestions.map { it.text }, field.suggestionCount).picked,
                onToggle = { actions.onSuggestion(field, it) },
                onClose = { choosing = null },
            )
        }
    }
}

@Composable
private fun GroupTitle(
    group: ProfileGroup,
    scrollHere: Boolean,
) {
    val requester = remember { BringIntoViewRequester() }
    var scrolled by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Taller than any screen, so that the title ends at the top rather than just in view.
        if (scrollHere && !scrolled) requester.bringIntoView(Rect(Offset.Zero, Size(1f, SCROLL_HEIGHT)))
        scrolled = true
    }
    Text(
        stringResource(group.labelRes),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp).bringIntoViewRequester(requester).semantics { heading() },
    )
}

private const val SCROLL_HEIGHT = 10_000f

/** The fields of [group] in order; neighbouring short ones share rows. */
@Composable
private fun GroupFields(
    group: ProfileGroup,
    profile: CharacterProfile,
    suggestions: CharacteristicSuggestions,
    actions: DetailsActions,
    onWrite: (ProfileField) -> Unit,
    onChoose: (ProfileField) -> Unit,
) {
    group.fields.runsOfShort().forEach { run ->
        val field = run.first()
        when {
            run.size > 1 -> {
                BalancedGrid(
                    cells = run.map { short -> { cell -> ShortField(short, profile[short], actions, cell) } },
                    columns = listOf(run.size, 3, 2).filter { run.size % it == 0 },
                    minCellWidth = 132.dp,
                )
            }

            !field.isLong -> {
                ShortField(field, profile[field], actions)
            }

            field.isCharacteristic -> {
                CharacteristicField(field, profile[field], suggestions[field], actions, onChoose)
            }

            else -> {
                LongField(field, profile[field], onWrite)
            }
        }
    }
}

/** These fields with each run of neighbouring short ones together. */
private fun List<ProfileField>.runsOfShort(): List<List<ProfileField>> =
    fold(emptyList()) { runs, field ->
        val last = runs.lastOrNull()
        if (last != null && !field.isLong && !last.last().isLong) {
            runs.dropLast(1) + listOf(last + field)
        } else {
            runs + listOf(listOf(field))
        }
    }

@Composable
private fun ShortField(
    field: ProfileField,
    text: String,
    actions: DetailsActions,
    modifier: Modifier = Modifier,
) {
    val limit = rememberLengthLimit(field.maxLength)
    val names = field == ProfileField.PlayerName || field == ProfileField.FactionName
    OutlinedTextField(
        value = text,
        onValueChange = { if (limit.accepts(text, it)) actions.onText(field, it) },
        label = { Text(stringResource(field.labelRes), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingText = limit.notice(text),
        isError = limit.isExceeded,
        singleLine = true,
        keyboardOptions =
            KeyboardOptions(
                capitalization = if (names) KeyboardCapitalization.Words else KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
        modifier = modifier.fillMaxWidth(),
    )
}

/** A trait, ideal, bond or flaw, with the suggestions of the background if it has any. */
@Composable
private fun CharacteristicField(
    field: ProfileField,
    text: String,
    suggestions: List<CharacteristicSuggestion>,
    actions: DetailsActions,
    onChoose: (ProfileField) -> Unit,
) {
    val label = stringResource(field.labelRes)
    val limit = rememberLengthLimit(field.maxLength)
    Column {
        OutlinedTextField(
            value = text,
            onValueChange = { if (limit.accepts(text, it)) actions.onText(field, it) },
            label = { Text(label) },
            supportingText = limit.notice(text),
            isError = limit.isExceeded,
            minLines = 2,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )
        if (suggestions.isNotEmpty()) {
            val choose = stringResource(R.string.details_choose_for, label)
            val roll = stringResource(R.string.details_roll_for, label)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = { onChoose(field) },
                    modifier = Modifier.semantics { contentDescription = choose },
                ) { Text(stringResource(R.string.details_choose)) }
                TextButton(
                    onClick = { actions.onRoll(field) },
                    modifier = Modifier.semantics { contentDescription = roll },
                ) { Text(stringResource(R.string.details_roll)) }
            }
        }
    }
}

private const val PREVIEW_LINES = 5

/** The beginning of a long text; tapping it opens the editor. */
@Composable
private fun LongField(
    field: ProfileField,
    text: String,
    onWrite: (ProfileField) -> Unit,
) {
    val edit = stringResource(R.string.summary_edit)
    // Outlined and spaced like the text fields around it, which leave room for their label.
    OutlinedCard(
        shape = OutlinedTextFieldDefaults.shape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = edit, role = Role.Button) { onWrite(field) }
                .heightIn(min = 72.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                stringResource(field.labelRes),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text.ifBlank { stringResource(R.string.details_write) },
                style = MaterialTheme.typography.bodyLarge,
                color =
                    if (text.isBlank()) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                maxLines = PREVIEW_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal val previewDetails =
    DetailsUiState(
        loading = false,
        details =
            DetailsDraft(
                CharacterProfile(
                    alignment = "Chaotic Good",
                    personalityTraits = "I hum when I am nervous.",
                    age = "24",
                    eyes = "Green",
                    backstory = "Nim was born in a tavern.\n\nNobody knows which one.",
                ),
            ),
        suggestions =
            CharacteristicSuggestions(
                ideals = listOf(CharacteristicSuggestion("Change. Nothing should stay as it is.", "Chaotic")),
            ),
    )

@PreviewLightDark
@Preview(widthDp = 900)
@Composable
private fun ProfileFormPreview() {
    FiveeTheme(dynamicColor = false) {
        ProfileForm(previewDetails, name = "Nim", actions = DetailsActions())
    }
}
