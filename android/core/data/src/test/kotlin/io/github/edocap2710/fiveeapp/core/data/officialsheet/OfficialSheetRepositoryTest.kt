package io.github.edocap2710.fiveeapp.core.data.officialsheet

import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetModel
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetFixture
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.sheet.FillReport
import io.github.edocap2710.fiveeapp.core.sheet.SheetDetection
import io.github.edocap2710.fiveeapp.core.sheet.SheetEdition
import io.github.edocap2710.fiveeapp.core.sheet.SheetLayout
import io.github.edocap2710.fiveeapp.core.sheet.SheetTemplate
import io.github.edocap2710.fiveeapp.core.sheet.SheetTemplates
import io.github.edocap2710.fiveeapp.core.sheet.SheetText
import io.github.edocap2710.fiveeapp.core.sheet.SheetValues
import io.github.edocap2710.fiveeapp.core.sheet.pdf.FillResult
import io.github.edocap2710.fiveeapp.core.sheet.pdf.SheetPdf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

class OfficialSheetRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    /** Reads "PDFs" whose text says what they are, and "fills" them with the character's name. */
    private class FakePdf : SheetPdf {
        var report = FillReport(emptySet(), emptySet())

        override fun detect(pdf: InputStream): SheetDetection =
            when (
                val text =
                    pdf
                        .reader()
                        .readText()
                        .removePrefix(HEADER)
                        .substringBefore(' ')
            ) {
                "2014" -> SheetDetection.Recognized(SheetTemplates.of(SheetLayout.Sheet2014), emptySet())
                "2024" -> SheetDetection.Recognized(SheetTemplates.of(SheetLayout.Sheet2024), emptySet())
                "printable" -> SheetDetection.NoFormFields
                "filled" -> SheetDetection.AlreadyFilled
                "tax" -> SheetDetection.Unknown(SheetEdition.Sheet2014, similarity = 0.1f)
                "locked" -> SheetDetection.Unreadable(SheetDetection.Unreadable.Reason.Encrypted)
                "odd" -> throw IllegalStateException("not what the structure says")
                else -> SheetDetection.Unreadable(SheetDetection.Unreadable.Reason.Damaged).also { check(text != "") }
            }

        override fun fill(
            pdf: InputStream,
            values: (SheetTemplate) -> SheetValues,
            output: OutputStream,
        ): FillResult {
            val detection = detect(pdf)
            if (detection !is SheetDetection.Recognized) return FillResult.Rejected(detection)
            output.write("$HEADER filled ${values(detection.template).texts[SheetText.CharacterName]}".toByteArray())
            return FillResult.Filled(detection.template.edition, report)
        }
    }

    private val pdf = FakePdf()
    private val directory by lazy { File(folder.root, "sheets") }
    private val repository by lazy { FileOfficialSheetRepository(directory, { pdf }, { null }, Dispatchers.Unconfined) }

    private suspend fun import(text: String) = repository.import { (HEADER + text).byteInputStream() }

    private suspend fun character(name: String): CharacterSheetModel = SheetFixture().run { load(log(name)).model }

    @Test
    fun aSheetIsKeptForItsEdition() =
        runTest {
            assertEquals(emptyMap<RulesEdition, ImportedSheet>(), repository.sheets.first())

            assertEquals(SheetImport.Imported(RulesEdition.Edition2014), import("2014 first"))
            assertEquals(SheetImport.Imported(RulesEdition.Edition2024), import("2024"))
            assertEquals(SheetImport.Imported(RulesEdition.Edition2014), import("2014 another copy"))

            val sheets = repository.sheets.first()
            assertEquals(RulesEdition.entries.toSet(), sheets.keys)
            assertEquals("${HEADER}2014 another copy".length.toLong(), sheets[RulesEdition.Edition2014]?.sizeBytes)

            repository.remove(RulesEdition.Edition2014)
            assertEquals(setOf(RulesEdition.Edition2024), repository.sheets.first().keys)
        }

    @Test
    fun everyWrongFileHasItsReasonAndChangesNothing() =
        runTest {
            import("2024 the good one")
            val files = directory.list().orEmpty().toList()
            val reasons =
                mapOf(
                    "printable" to SheetRejection.NoFields,
                    "filled" to SheetRejection.AlreadyFilled,
                    "tax" to SheetRejection.NotACharacterSheet,
                    "locked" to SheetRejection.Encrypted,
                    "broken" to SheetRejection.Damaged,
                    "odd" to SheetRejection.Damaged,
                )
            reasons.forEach { (text, reason) -> assertEquals(text, SheetImport.Rejected(reason), import(text)) }
            val note = repository.import { "a shopping list".byteInputStream() }
            assertEquals(SheetImport.Rejected(SheetRejection.NotAPdf), note)
            assertEquals(SheetImport.Rejected(SheetRejection.Unreadable), repository.import { null })
            assertEquals(
                SheetImport.Rejected(SheetRejection.Unreadable),
                repository.import { throw IOException("gone") },
            )

            assertEquals(files, directory.list().orEmpty().toList())
        }

    @Test
    fun aCharacterIsWrittenOnTheSheetOfItsEdition() =
        runTest {
            import("2024")
            val output = File(folder.root, "out.pdf")

            assertEquals(SheetFilling.NoBlankSheet, repository.fill(character("cleric-2014"), output))
            assertFalse(output.exists())

            val filling = repository.fill(character("paladin-warlock"), output)
            assertEquals(SheetFilling.Filled(SheetNotes()), filling)
            assertTrue(output.readText().endsWith("filled Test"))
            // The blank sheet stays blank.
            assertEquals("${HEADER}2024", File(directory, "sheet-2024.pdf").readText())
        }

    @Test
    fun whatWasLostIsReportedBySection() =
        runTest {
            import("2024")
            pdf.report =
                FillReport(
                    missingFields = setOf("Text1"),
                    overflowing = setOf(SheetText.Equipment, SheetText.ClassFeatures),
                    unprintable = setOf(SheetText.CharacterName),
                )

            val filling = repository.fill(character("paladin-warlock"), File(folder.root, "out.pdf"))

            val notes = (filling as SheetFilling.Filled).notes
            assertEquals(setOf(SheetSection.Features, SheetSection.Equipment), notes.cut)
            assertEquals(setOf(SheetSection.Identity), notes.unprintable)
            assertTrue(notes.incompleteForm)
        }

    @Test
    fun aBrokenStoredSheetFailsWithoutLeavingAFile() =
        runTest {
            import("2024")
            File(directory, "sheet-2024.pdf").writeText("${HEADER}odd")
            val output = File(folder.root, "out.pdf")

            assertEquals(SheetFilling.Failed, repository.fill(character("paladin-warlock"), output))
            assertFalse(output.exists())
        }

    private companion object {
        const val HEADER = "%PDF-"
    }
}
