package io.github.edocap2710.fiveeapp.core.sheet

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.edocap2710.fiveeapp.core.sheet.pdf.FillResult
import io.github.edocap2710.fiveeapp.core.sheet.pdf.PdfSheetFiller
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Fills the real official blank sheets with a sample character and renders the result to PNG for inspection.
 *
 * The sheets are WotC copyright and never part of the repo: push them to `<external files dir>/sheets/` of the test
 * app (or pass `-Pandroid.testInstrumentationRunnerArguments.sheetsDir=<dir>`); each test is skipped when its sheet
 * is absent. `2024-official.pdf` is the character sheet linked by the D&D Beyond Basic Rules. Output goes to `<external files dir>/sheet-shots/`.
 */
@RunWith(AndroidJUnit4::class)
class OfficialSheetFillTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val filesDir = checkNotNull(context.getExternalFilesDir(null))
    private val sheetsDir =
        InstrumentationRegistry.getArguments().getString("sheetsDir")?.let(::File)
            ?: File(filesDir, "sheets")
    private val outputDir = File(filesDir, "sheet-shots").apply { mkdirs() }
    private val filler = PdfSheetFiller(context)

    private fun sheet(name: String): File {
        val file = File(sheetsDir, name)
        assumeTrue("blank sheet $file not available", file.canRead())
        return file
    }

    @Test
    fun fillsThe2014Sheet() = fillAndRender("5E_CharacterSheet_Fillable.pdf", SheetEdition.Sheet2014, "filled-2014")

    @Test
    fun fillsThe2024Sheet() = fillAndRender("2024-official.pdf", SheetEdition.Sheet2024, "filled-2024")

    @Test
    fun fillsThe2024SheetOfTheBook() = fillAndRender("2024-fillable.pdf", SheetEdition.Sheet2024, "filled-2024-book")

    @Test
    fun rejectsThePrintable2024Sheet() {
        val file = sheet("2024-printable.pdf")
        assertEquals(SheetDetection.NoFormFields, file.inputStream().use(filler::detect))
    }

    @Test
    fun rejectsSomethingThatIsNotAPdf() {
        val detection = "not a pdf".byteInputStream().use(filler::detect)
        assertEquals(SheetDetection.Unreadable(SheetDetection.Unreadable.Reason.Damaged), detection)
    }

    private fun fillAndRender(
        blank: String,
        edition: SheetEdition,
        outputName: String,
    ) {
        val input = sheet(blank)
        val output = File(outputDir, "$outputName.pdf")
        val result =
            input.inputStream().use { pdf ->
                output.outputStream().use { out -> filler.fill(pdf, { SampleCharacter.values }, out) }
            }
        assertTrue("got $result", result is FillResult.Filled)
        result as FillResult.Filled
        assertEquals(edition, result.edition)
        assertEquals(FillReport(emptySet(), emptySet()), result.report)

        // A filled sheet can be opened again, and is told apart from a blank one.
        assertEquals(SheetDetection.AlreadyFilled, output.inputStream().use(filler::detect))

        render(output, outputName)
    }

    private fun render(
        pdf: File,
        name: String,
    ) {
        ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                for (index in 0 until renderer.pageCount) {
                    renderer.openPage(index).use { page ->
                        val bitmap =
                            Bitmap.createBitmap(page.width * SCALE, page.height * SCALE, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        File(outputDir, "$name-p${index + 1}.png").outputStream().use {
                            bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it)
                        }
                        bitmap.recycle()
                    }
                }
            }
        }
    }

    private companion object {
        const val SCALE = 2
        const val PNG_QUALITY = 100
    }
}
