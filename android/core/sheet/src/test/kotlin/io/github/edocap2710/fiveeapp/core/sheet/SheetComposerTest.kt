package io.github.edocap2710.fiveeapp.core.sheet

import io.github.edocap2710.fiveeapp.core.rules.Skill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetComposerTest {
    private fun composer(
        edition: SheetEdition,
        boxes: List<FormBox> = Inventory.of(edition).map { it.toFormBox() },
    ) = SheetComposer(SheetTemplates.of(edition), boxes, FakeFont, FakeFont)

    /** A short value for every text field and every mark of [edition]. */
    private fun everything(edition: SheetEdition): SheetValues {
        val template = SheetTemplates.of(edition)
        return SheetValues(texts = template.texts.keys.associateWith { "7" }, marks = template.marks.keys)
    }

    @Test
    fun fillsEveryFieldOfBothSheetsWithoutLosses() {
        SheetEdition.entries.forEach { edition ->
            val template = SheetTemplates.of(edition)
            val composed = composer(edition).compose(everything(edition))
            assertEquals(FillReport(emptySet(), emptySet()), composed.report)
            val textFields = template.fieldNames.filter { Inventory.byName(edition).getValue(it).type == "text" }
            assertEquals(textFields.toSet(), composed.fields.map { it.field }.toSet())
            val flowTails =
                template.texts.values.flatten().filterIsInstance<TextTarget.Flow>().flatMap {
                    it.fields
                        .drop(
                            1,
                        )
                }
            assertEquals(
                flowTails.toSet(),
                composed.fields
                    .filter { it.value.isEmpty() }
                    .map { it.field }
                    .toSet(),
            )
            assertTrue(composed.checks.all { it.checked })
            val pageTexts =
                template.texts.values
                    .flatten()
                    .count { it is TextTarget.PageText }
            assertEquals(pageTexts, composed.pageTexts.size)
        }
    }

    @Test
    fun clearsFieldsWithoutAValue() {
        val composed = composer(SheetEdition.Sheet2014).compose(SheetValues())
        assertTrue(composed.fields.all { it.value.isEmpty() && it.parts.all { part -> part.runs.isEmpty() } })
        assertTrue(composed.checks.none { it.checked })
        assertTrue(composed.pageTexts.isEmpty())
    }

    @Test
    fun repeatsTheNameOnEveryPageThatHasIt() {
        val values = SheetValues(texts = mapOf(SheetText.CharacterName to "Élodie"))
        val composed = composer(SheetEdition.Sheet2014).compose(values)
        val names = composed.fields.filter { it.value == "Élodie" }.map { it.field }
        assertEquals(listOf("CharacterName", "CharacterName 2"), names)
    }

    @Test
    fun sharesOneFieldBetweenTwoColumns() {
        val values = SheetValues(texts = mapOf(SheetText.Background to "Sage", SheetText.Class to "Wizard"))
        val composed = composer(SheetEdition.Sheet2024).compose(values)
        val paint = composed.fields.single { it.field.matches(Regex("text_2[a-z]+")) }
        val (background, klass) = paint.parts.map { it.runs.single() }
        assertEquals("Sage", background.text)
        assertEquals("Wizard", klass.text)
        val width =
            Inventory
                .byName(SheetEdition.Sheet2024)
                .getValue(paint.field)
                .rect.width
        assertTrue(klass.x >= width * 0.55f)
        assertTrue(paint.value.startsWith("Sage ") && paint.value.endsWith(" Wizard"))
    }

    @Test
    fun flowsLongFeaturesIntoTheAdditionalBox() {
        val features = List(80) { "Feature $it: a line of description." }.joinToString("\n")
        val values = SheetValues(texts = mapOf(SheetText.FeaturesAndTraits to features))
        val composed = composer(SheetEdition.Sheet2014).compose(values)
        val first = composed.fields.single { it.field == "Features and Traits" }
        val second = composed.fields.single { it.field == "Feat+Traits" }
        assertTrue(first.value.startsWith("Feature 0:"))
        assertTrue(second.value.endsWith("Feature 79: a line of description."))
        assertFalse(SheetText.FeaturesAndTraits in composed.report.overflowing)
    }

    @Test
    fun reportsTextThatDoesNotFit() {
        val values = SheetValues(texts = mapOf(SheetText.Ideals to "word ".repeat(3000)))
        val composed = composer(SheetEdition.Sheet2014).compose(values)
        assertEquals(setOf<SheetField>(SheetText.Ideals), composed.report.overflowing)
    }

    @Test
    fun drawsTextOnThePageWhereTheSheetHasNoField() {
        val values =
            SheetValues(
                texts =
                    mapOf(
                        SpellSlotsTotal(1) to "4",
                        SheetText.SpellcastingAbility to "Intelligence",
                    ),
            )
        val composed = composer(SheetEdition.Sheet2024).compose(values)
        assertEquals(
            listOf("4", "Intelligence"),
            composed.pageTexts
                .sortedBy {
                    it.rect.x0
                }.reversed()
                .map {
                    it.layout.runs
                        .single()
                        .text
                },
        )
        assertTrue(composed.pageTexts.all { it.page == 1 })
    }

    @Test
    fun writesATextMarkForThe2014Inspiration() {
        val composed = composer(SheetEdition.Sheet2014).compose(SheetValues(marks = setOf(SheetMark.Inspiration)))
        assertEquals(MarkTarget.TEXT_MARK, composed.fields.single { it.field == "Inspiration" }.value)
    }

    @Test
    fun reportsFieldsMissingFromThePdfAndFillsTheRest() {
        val boxes = Inventory.of(SheetEdition.Sheet2014).map { it.toFormBox() }.filter { it.name != "AC" }
        val values = SheetValues(texts = mapOf(SheetText.ArmorClass to "15", SheetText.Speed to "30"))
        val composed = composer(SheetEdition.Sheet2014, boxes).compose(values)
        assertEquals(setOf("AC"), composed.report.missingFields)
        assertEquals("30", composed.fields.single { it.field == "Speed" }.value)
    }

    @Test
    fun resolvesRenamedFieldsAndOtherOnStates() {
        val boxes =
            Inventory.of(SheetEdition.Sheet2014).map { box ->
                box.toFormBox().let {
                    val states = if (it.onStates.isEmpty()) it.onStates else setOf("On")
                    it.copy(name = it.name.trim(), onStates = states)
                }
            }
        val values =
            SheetValues(texts = mapOf(SheetText.Species to "Elf"), marks = setOf(SkillProficiency(Skill.Arcana)))
        val composed = composer(SheetEdition.Sheet2014, boxes).compose(values)
        assertEquals(emptySet<String>(), composed.report.missingFields)
        assertEquals("Elf", composed.fields.single { it.field == "Race" }.value)
        assertEquals(CheckPaint("Check Box 25", "On", true), composed.checks.single { it.checked })
    }
}
