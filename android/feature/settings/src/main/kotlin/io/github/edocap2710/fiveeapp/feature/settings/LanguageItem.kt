package io.github.edocap2710.fiveeapp.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.edocap2710.fiveeapp.core.data.prefs.AppLanguage
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme

/**
 * The "Language" row: the phone's language or one of the app's translations, each named in its own
 * language (and marked as such, so a screen reader pronounces it right).
 */
@Composable
internal fun LanguageItem(
    selected: AppLanguage,
    onSelected: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    ChoiceItem(
        title = stringResource(R.string.settings_language),
        options = AppLanguage.entries,
        selected = selected,
        label = { it.label() },
        onSelected = onSelected,
        modifier = modifier,
    )
}

@Composable
private fun AppLanguage.label(): AnnotatedString {
    val text = stringResource(labelRes)
    val tag = tag ?: return AnnotatedString(text)
    return buildAnnotatedString { withStyle(SpanStyle(localeList = LocaleList(tag))) { append(text) } }
}

/** "Phone language", translated; otherwise the language's own name, the same in every translation. */
private val AppLanguage.labelRes: Int
    get() =
        when (this) {
            AppLanguage.System -> R.string.settings_language_system
            AppLanguage.English -> R.string.settings_language_name_en
            AppLanguage.Italian -> R.string.settings_language_name_it
            AppLanguage.French -> R.string.settings_language_name_fr
            AppLanguage.German -> R.string.settings_language_name_de
            AppLanguage.Spanish -> R.string.settings_language_name_es
        }

@PreviewLightDark
@Composable
private fun LanguageDialogPreview() {
    FiveeTheme(dynamicColor = false) {
        ChoiceDialog(
            title = stringResource(R.string.settings_language),
            options = AppLanguage.entries,
            selected = AppLanguage.Italian,
            label = { it.label() },
            onSelected = {},
            onDismiss = {},
        )
    }
}
