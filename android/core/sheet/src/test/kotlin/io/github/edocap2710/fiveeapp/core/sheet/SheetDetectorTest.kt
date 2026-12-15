package io.github.edocap2710.fiveeapp.core.sheet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetDetectorTest {
    private fun fields(layout: SheetLayout) = Inventory.of(layout).map { FormFieldInfo(it.name, it.kind) }

    private fun recognized(fields: List<FormFieldInfo>): SheetDetection.Recognized {
        val detection = SheetDetector.detect(fields)
        assertTrue("got $detection", detection is SheetDetection.Recognized)
        return detection as SheetDetection.Recognized
    }

    @Test
    fun recognizesEveryBlankSheet() {
        SheetLayout.entries.forEach { layout ->
            val detection = recognized(fields(layout))
            assertEquals(layout, detection.template.layout)
            assertEquals(emptySet<String>(), detection.missingFields)
        }
    }

    @Test
    fun toleratesAFewDroppedAndAddedFields() {
        val all = fields(SheetLayout.Sheet2024)
        val dropped = all.filterIndexed { index, _ -> index % 25 == 0 }
        val altered = all - dropped.toSet() + (1..5).map { FormFieldInfo("extra_$it", FormFieldKind.Text) }
        val detection = recognized(altered)
        assertEquals(SheetEdition.Sheet2024, detection.template.edition)
        assertEquals(dropped.map { it.name }.toSet(), detection.missingFields)
    }

    @Test
    fun matchesNamesWhoseTrailingSpacesWereTrimmed() {
        val trimmed = fields(SheetLayout.Sheet2014).map { it.copy(name = it.name.trim()) }
        val detection = recognized(trimmed)
        assertEquals(SheetEdition.Sheet2014, detection.template.edition)
        assertEquals(emptySet<String>(), detection.missingFields)
    }

    @Test
    fun rejectsAPdfWithoutFields() {
        assertEquals(SheetDetection.NoFormFields, SheetDetector.detect(emptyList()))
    }

    @Test
    fun rejectsAnUnrelatedForm() {
        val form = listOf("Name", "Address", "Signature", "Date").map { FormFieldInfo(it, FormFieldKind.Text) }
        val detection = SheetDetector.detect(form)
        assertTrue("got $detection", detection is SheetDetection.Unknown)
        assertEquals(0f, (detection as SheetDetection.Unknown).similarity)
    }

    @Test
    fun rejectsAHalfMatchingForm() {
        val half = fields(SheetLayout.Sheet2014).take(150)
        assertTrue(SheetDetector.detect(half) is SheetDetection.Unknown)
    }

    @Test
    fun rejectsBothSheetsMergedIntoOneForm() {
        val merged = fields(SheetLayout.Sheet2014) + fields(SheetLayout.Sheet2024)
        assertTrue(SheetDetector.detect(merged) is SheetDetection.Unknown)
    }
}
