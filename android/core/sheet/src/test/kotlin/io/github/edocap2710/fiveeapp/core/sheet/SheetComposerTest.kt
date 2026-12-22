package io.github.edocap2710.fiveeapp.core.sheet

import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.Skill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetComposerTest {
    private fun composer(
        layout: SheetLayout,
        boxes: List<FormBox> = Inventory.of(layout).map { it.toFormBox() },
    ) = SheetComposer(SheetTemplates.of(layout), boxes, FakeFont, FakeFont)

    /** A short value for every text field and every mark of [layout]. */
    private fun everything(layout: SheetLayout): SheetValues {
        val template = SheetTemplates.of(layout)
        return SheetValues(texts = template.texts.keys.associateWith { "7" }, marks = template.marks.keys)
    }

    @Test
    fun fillsEveryFieldOfEverySheetWithoutLosses() {
        SheetLayout.entries.forEach { layout ->
            val template = SheetTemplates.of(layout)
            val composed = composer(layout).compose(everything(layout))
            assertEquals(FillReport(emptySet(), emptySet()), composed.report)
            val textFields = template.fieldNames.filter { Inventory.byName(layout).getValue(it).type == "text" }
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
    fun severalSpeedsStandOneAboveTheOther() {
        val speeds = SheetValues(texts = mapOf(SheetText.Speed to "40 ft.\nClimb 40 ft.\nSwim 40 ft."))
        SheetLayout.entries.forEach { layout ->
            val target =
                SheetTemplates
                    .of(layout)
                    .texts
                    .getValue(SheetText.Speed)
                    .single() as TextTarget.Box
            val composed = composer(layout).compose(speeds)
            val field = composed.fields.single { it.field == target.field }
            assertEquals("40 ft., Climb 40 ft., Swim 40 ft.", field.value)
            val runs = field.parts.single().runs
            assertEquals(listOf("40 ft.", "Climb 40 ft.", "Swim 40 ft."), runs.map { it.text })
            assertEquals(runs, runs.sortedByDescending { it.baseline })
            assertTrue("$layout", runs.last().baseline > 0)
            assertEquals(emptySet<SheetField>(), composed.report.overflowing)
        }
    }

    @Test
    fun clearsFieldsWithoutAValue() {
        val composed = composer(SheetLayout.Sheet2014).compose(SheetValues())
        assertTrue(composed.fields.all { it.value.isEmpty() && it.parts.all { part -> part.runs.isEmpty() } })
        assertTrue(composed.checks.none { it.checked })
        assertTrue(composed.pageTexts.isEmpty())
    }

    @Test
    fun repeatsTheNameOnEveryPageThatHasIt() {
        val values = SheetValues(texts = mapOf(SheetText.CharacterName to "Élodie"))
        val composed = composer(SheetLayout.Sheet2014).compose(values)
        val names = composed.fields.filter { it.value == "Élodie" }.map { it.field }
        assertEquals(listOf("CharacterName", "CharacterName 2"), names)
    }

    @Test
    fun sharesOneFieldBetweenTwoColumns() {
        val values = SheetValues(texts = mapOf(SheetText.Background to "Sage", SheetText.Class to "Wizard"))
        val composed = composer(SheetLayout.Sheet2024Book).compose(values)
        val paint = composed.fields.single { it.field.matches(Regex("text_2[a-z]+")) }
        val (background, klass) = paint.parts.map { it.runs.single() }
        assertEquals("Sage", background.text)
        assertEquals("Wizard", klass.text)
        val width =
            Inventory
                .byName(SheetLayout.Sheet2024Book)
                .getValue(paint.field)
                .rect.width
        assertTrue(klass.x >= width * 0.55f)
        assertTrue(paint.value.startsWith("Sage ") && paint.value.endsWith(" Wizard"))
    }

    @Test
    fun flowsLongFeaturesIntoTheAdditionalBox() {
        val features = List(80) { "Feature $it: a line of description." }.joinToString("\n")
        val values = SheetValues(texts = mapOf(SheetText.FeaturesAndTraits to features))
        val composed = composer(SheetLayout.Sheet2014).compose(values)
        val first = composed.fields.single { it.field == "Features and Traits" }
        val second = composed.fields.single { it.field == "Feat+Traits" }
        assertTrue(first.value.startsWith("Feature 0:"))
        assertTrue(second.value.endsWith("Feature 79: a line of description."))
        assertFalse(SheetText.FeaturesAndTraits in composed.report.overflowing)
    }

    @Test
    fun flowsAListThroughItsBoxesInColumns() {
        val lines = listOf(SheetLine.Heading("WIZARD")) + List(120) { SheetLine.Item("Feature $it") }
        val values = SheetValues(lists = mapOf(SheetText.FeaturesAndTraits to SheetList(lines)))
        val composed = composer(SheetLayout.Sheet2014).compose(values)
        val first = composed.fields.single { it.field == "Features and Traits" }
        val second = composed.fields.single { it.field == "Feat+Traits" }
        assertTrue(first.value.startsWith("WIZARD\n• Feature 0\n"))
        assertTrue(second.value.endsWith("• Feature 119"))
        // The box of the second page is twice as wide.
        val bullets =
            second.parts
                .single()
                .runs
                .filter { it.text == "•" }
        assertTrue(bullets.map { it.x }.distinct().size >= 2)
        assertEquals(emptySet<SheetField>(), composed.report.overflowing)
    }

    @Test
    fun reportsAListThatDoesNotFitAndCharactersItCannotPrint() {
        val long = SheetList(List(2000) { SheetLine.Item("Thing $it") })
        val foreign = SheetList(listOf(SheetLine.Item("Common", label = "Мира")))
        val values = SheetValues(lists = mapOf(SheetText.Equipment to long, SheetText.FeaturesAndTraits to foreign))
        val report = composer(SheetLayout.Sheet2014).compose(values).report
        assertEquals(setOf<SheetField>(SheetText.Equipment), report.overflowing)
        assertEquals(setOf<SheetField>(SheetText.FeaturesAndTraits), report.unprintable)
    }

    @Test
    fun reportsTextThatDoesNotFit() {
        val values = SheetValues(texts = mapOf(SheetText.Ideals to "word ".repeat(3000)))
        val composed = composer(SheetLayout.Sheet2014).compose(values)
        assertEquals(setOf<SheetField>(SheetText.Ideals), composed.report.overflowing)
    }

    @Test
    fun reportsCharactersTheFontCannotPrint() {
        val values =
            SheetValues(texts = mapOf(SheetText.CharacterName to "Мира", SheetText.Bonds to "Who? Her."))
        val composed = composer(SheetLayout.Sheet2014).compose(values)
        assertEquals(setOf<SheetField>(SheetText.CharacterName), composed.report.unprintable)
    }

    @Test
    fun writesTheMinusSignOfNegativeNumbers() {
        val values = SheetValues(texts = mapOf(AbilityModifier(Ability.Strength) to "\u22121"))
        val composed = composer(SheetLayout.Sheet2014).compose(values)
        assertEquals("-1", composed.fields.single { it.field == "STRmod" }.value)
        assertEquals(emptySet<SheetField>(), composed.report.unprintable)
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
        val composed = composer(SheetLayout.Sheet2024Book).compose(values)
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
        val composed = composer(SheetLayout.Sheet2014).compose(SheetValues(marks = setOf(SheetMark.Inspiration)))
        assertEquals(MarkTarget.TEXT_MARK, composed.fields.single { it.field == "Inspiration" }.value)
    }

    @Test
    fun placesThePortraitOnlyWhereTheSheetHasABoxForIt() {
        val picture = byteArrayOf(1, 2)
        val values = SheetValues(pictures = mapOf(SheetPicture.Portrait to picture))

        assertEquals(
            listOf("CHARACTER IMAGE" to picture),
            composer(SheetLayout.Sheet2014).compose(values).pictures.map { it.field to it.jpeg },
        )
        assertTrue(composer(SheetLayout.Sheet2024).compose(values).pictures.isEmpty())
        assertTrue(composer(SheetLayout.Sheet2014).compose(SheetValues()).pictures.isEmpty())
    }

    @Test
    fun fitsAPictureInItsBoxWithItsProportions() {
        val box = PdfRect(10f, 20f, 110f, 220f)

        assertEquals(PdfRect(15f, 75f, 105f, 165f), box.fit(640, 640, margin = 5f))
        assertEquals(PdfRect(15f, 97.5f, 105f, 142.5f), box.fit(200, 100, margin = 5f))
        assertEquals(PdfRect(51f, 25f, 69f, 215f).height, box.fit(10, 1000, margin = 5f).height, 0.01f)
    }

    @Test
    fun reportsFieldsMissingFromThePdfAndFillsTheRest() {
        val boxes = Inventory.of(SheetLayout.Sheet2014).map { it.toFormBox() }.filter { it.name != "AC" }
        val values = SheetValues(texts = mapOf(SheetText.ArmorClass to "15", SheetText.Speed to "30"))
        val composed = composer(SheetLayout.Sheet2014, boxes).compose(values)
        assertEquals(setOf("AC"), composed.report.missingFields)
        assertEquals("30", composed.fields.single { it.field == "Speed" }.value)
    }

    @Test
    fun resolvesRenamedFieldsAndOtherOnStates() {
        val boxes =
            Inventory.of(SheetLayout.Sheet2014).map { box ->
                box.toFormBox().let {
                    val states = if (it.onStates.isEmpty()) it.onStates else setOf("On")
                    it.copy(name = it.name.trim(), onStates = states)
                }
            }
        val values =
            SheetValues(texts = mapOf(SheetText.Species to "Elf"), marks = setOf(SkillProficiency(Skill.Arcana)))
        val composed = composer(SheetLayout.Sheet2014, boxes).compose(values)
        assertEquals(emptySet<String>(), composed.report.missingFields)
        assertEquals("Elf", composed.fields.single { it.field == "Race" }.value)
        assertEquals(CheckPaint("Check Box 25", "On", true), composed.checks.single { it.checked })
    }
}
