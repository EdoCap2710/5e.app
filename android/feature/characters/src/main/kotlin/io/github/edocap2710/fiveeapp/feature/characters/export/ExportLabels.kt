package io.github.edocap2710.fiveeapp.feature.characters.export

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.edocap2710.fiveeapp.core.data.character.CharacterRejection
import io.github.edocap2710.fiveeapp.core.data.officialsheet.SheetNotes
import io.github.edocap2710.fiveeapp.core.data.officialsheet.SheetRejection
import io.github.edocap2710.fiveeapp.core.data.officialsheet.SheetSection
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.feature.characters.R

/**
 * Where Wizards of the Coast publishes the blank fillable sheet. The 2024 one is the "Download Character Sheet" link
 * of the D&D Beyond Basic Rules. The app only opens the address in the browser.
 */
internal val RulesEdition.blankSheetUrl: String
    get() =
        when (this) {
            RulesEdition.Edition2014 -> {
                "https://media.wizards.com/2016/dnd/downloads/5E_CharacterSheet_Fillable.pdf"
            }

            RulesEdition.Edition2024 -> {
                "https://media.dndbeyond.com/compendium-images/br/ph/character-sheet.pdf"
            }
        }

@get:StringRes
internal val RulesEdition.sheetLabelRes: Int
    get() =
        when (this) {
            RulesEdition.Edition2014 -> R.string.export_sheet_2014
            RulesEdition.Edition2024 -> R.string.export_sheet_2024
        }

@get:StringRes
internal val SheetRejection.messageRes: Int
    get() =
        when (this) {
            SheetRejection.Unreadable -> R.string.export_reject_unreadable
            SheetRejection.NotAPdf -> R.string.export_reject_not_pdf
            SheetRejection.Damaged -> R.string.export_reject_damaged
            SheetRejection.Encrypted -> R.string.export_reject_encrypted
            SheetRejection.NoFields -> R.string.export_reject_no_fields
            SheetRejection.AlreadyFilled -> R.string.export_reject_filled
            SheetRejection.NotACharacterSheet -> R.string.export_reject_other_form
        }

@get:StringRes
internal val CharacterRejection.messageRes: Int
    get() =
        when (this) {
            CharacterRejection.Unreadable -> R.string.import_reject_unreadable
            CharacterRejection.NotACharacter -> R.string.import_reject_other_file
            CharacterRejection.Damaged -> R.string.import_reject_damaged
            CharacterRejection.Newer -> R.string.import_reject_newer
        }

@get:StringRes
private val SheetSection.labelRes: Int
    get() =
        when (this) {
            SheetSection.Identity -> R.string.export_section_identity
            SheetSection.Numbers -> R.string.export_section_numbers
            SheetSection.Attacks -> R.string.sheet_section_attacks
            SheetSection.Spells -> R.string.summary_spells
            SheetSection.Proficiencies -> R.string.sheet_proficiencies
            SheetSection.Features -> R.string.summary_features
            SheetSection.Equipment -> R.string.summary_equipment
            SheetSection.Roleplay -> R.string.details_title
        }

@Composable
private fun Set<SheetSection>.label(): String = map { stringResource(it.labelRes) }.joinToString(", ")

/** What did not go into its own box, and what was lost, one sentence each. */
@Composable
internal fun SheetNotes.lines(): List<String> =
    listOfNotNull(
        attacksInText.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.export_note_attacks, it, it) },
        spellsInText.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.export_note_spells, it, it) },
        cut.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.export_note_cut, it.label()) },
        unprintable.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.export_note_unprintable, it.label()) },
        stringResource(R.string.export_note_incomplete).takeIf { incompleteForm },
    )
