package io.github.edocap2710.fiveeapp.core.sheet

import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.Skill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import kotlin.math.abs

/** Checks each template against the committed field inventory of its blank sheet. */
@RunWith(Parameterized::class)
class SheetTemplateTest(
    private val layout: SheetLayout,
) {
    private val template = SheetTemplates.of(layout)
    private val inventory = Inventory.byName(layout)

    private fun textTargetFields(): List<Pair<SheetField, String>> =
        template.texts.flatMap { (field, targets) ->
            targets.flatMap { target ->
                when (target) {
                    is TextTarget.Box -> listOf(field to target.field)
                    is TextTarget.Flow -> target.fields.map { field to it }
                    is TextTarget.Column -> listOf(field to target.field)
                    is TextTarget.PageText -> emptyList()
                }
            }
        }

    private fun markTargetFields(): List<Pair<SheetField, String>> =
        template.marks.map { (field, target) ->
            field to
                when (target) {
                    is MarkTarget.CheckBox -> target.field
                    is MarkTarget.TextMark -> target.field
                }
        }

    private fun columns() =
        template.texts.values
            .flatten()
            .filterIsInstance<TextTarget.Column>()

    @Test
    fun everyPdfFieldIsMappedOrIgnored() {
        assertEquals(inventory.keys - template.fieldNames, emptySet<String>())
    }

    @Test
    fun everyMappedFieldExistsInThePdf() {
        assertEquals(template.fieldNames - inventory.keys, emptySet<String>())
    }

    @Test
    fun textTargetsAreTextFields() {
        textTargetFields().forEach { (field, name) ->
            assertEquals("$field -> $name", "text", inventory.getValue(name).type)
        }
        template.marks.values.filterIsInstance<MarkTarget.TextMark>().forEach {
            assertEquals(it.field, "text", inventory.getValue(it.field).type)
        }
    }

    @Test
    fun checkBoxTargetsUseTheOnStateOfTheBox() {
        template.marks.values.filterIsInstance<MarkTarget.CheckBox>().forEach { target ->
            val field = inventory.getValue(target.field)
            assertEquals(target.field, "checkbox", field.type)
            assertEquals(target.field, field.onState, target.onState)
        }
    }

    @Test
    fun noPdfFieldServesTwoSemanticFieldsExceptSharedColumns() {
        val columnFields = columns().map { it.field }.toSet()
        val uses = (textTargetFields() + markTargetFields()).groupBy({ it.second }, { it.first })
        uses.filterKeys { it !in columnFields }.forEach { (name, fields) ->
            assertEquals("$name is used by $fields", 1, fields.size)
        }
    }

    @Test
    fun picturesGoInButtons() {
        template.pictures.values.forEach { assertEquals(it, "button", inventory.getValue(it).type) }
    }

    @Test
    fun ignoredFieldsAreNotFillable() {
        template.ignoredFields.keys.forEach { assertEquals(it, "button", inventory.getValue(it).type) }
    }

    @Test
    fun normalizedNamesStayUnique() {
        val normalized = template.fieldNames.map(SheetDetector::normalize)
        assertEquals(normalized.size, normalized.toSet().size)
    }

    @Test
    fun columnsOfASharedFieldDoNotOverlap() {
        columns().groupBy { it.field }.forEach { (_, cols) ->
            cols.sortedBy { it.start }.forEachPair { left, right -> assertTrue(left.end <= right.start) }
        }
    }

    @Test
    fun pageTextLiesOnThePageOutsideEveryField() {
        val (width, height) = Inventory.pageSize(layout)
        template.texts.forEach { (field, targets) ->
            targets.filterIsInstance<TextTarget.PageText>().forEach { target ->
                val r = target.rect
                assertTrue("$field off page", r.x0 >= 0 && r.y0 >= 0 && r.x1 <= width && r.y1 <= height)
                inventory.values.filter { it.page == target.page }.forEach { other ->
                    val o = other.rect
                    val overlaps = r.x0 < o.x1 && o.x0 < r.x1 && r.y0 < o.y1 && o.y0 < r.y1
                    assertTrue("$field overlaps ${other.name}", !overlaps)
                }
            }
        }
    }

    @Test
    fun everyAbilityAndSkillIsMapped() {
        Ability.entries.forEach { ability ->
            listOf(AbilityScore(ability), AbilityModifier(ability), SavingThrowBonus(ability)).forEach {
                assertTrue("$it", template.supports(it))
            }
            assertTrue(template.supports(SavingThrowProficiency(ability)))
        }
        Skill.entries.forEach { skill ->
            assertTrue(template.supports(SkillBonus(skill)))
            assertTrue(template.supports(SkillProficiency(skill)))
        }
    }

    @Test
    fun proficiencyMarksSitOnTheRowOfTheirBonus() {
        val pairs =
            Ability.entries.map { SavingThrowProficiency(it) to SavingThrowBonus(it) } +
                Skill.entries.map { SkillProficiency(it) to SkillBonus(it) }
        pairs.forEach { (mark, bonus) ->
            val box = inventory.getValue((template.marks.getValue(mark) as MarkTarget.CheckBox).field)
            val text = inventory.getValue((template.texts.getValue(bonus).single() as TextTarget.Box).field)
            assertTrue("$mark vs $bonus", abs(box.centerY - text.centerY) < ROW_TOLERANCE)
            assertTrue("$mark left of $bonus", box.rect.x1 <= text.rect.x0 + 1)
        }
    }

    @Test
    fun printedCirclesLieInTheirCheckBox() {
        val circles = template.marks.filterValues { it is MarkTarget.CheckBox && it.circle != null }
        val proficiencies =
            Ability.entries.map { SavingThrowProficiency(it) } + Skill.entries.map { SkillProficiency(it) }
        assertEquals(
            if (layout ==
                SheetLayout.Sheet2024Book
            ) {
                proficiencies.toSet()
            } else {
                emptySet<SheetField>()
            },
            circles.keys,
        )
        circles.forEach { (field, target) ->
            val circle = checkNotNull((target as MarkTarget.CheckBox).circle)
            val rect = inventory.getValue(target.field).toFormBox().rect
            assertTrue("$field", circle.x - circle.radius >= rect.x0 && circle.x + circle.radius <= rect.x1)
            assertTrue("$field", circle.y - circle.radius >= rect.y0 && circle.y + circle.radius <= rect.y1)
        }
    }

    @Test
    fun attackRowsRunTopToBottomWithColumnsLeftToRight() {
        val rows =
            (0 until template.attackRows).map { row ->
                AttackColumn.entries.mapNotNull { column ->
                    AttackCell(row, column).takeIf(template::supports)?.let(::boxOf)
                }
            }
        rows.forEach { cells ->
            cells.forEachPair { a, b ->
                assertTrue(abs(a.centerY - b.centerY) < ROW_TOLERANCE)
                assertTrue(a.rect.x1 <= b.rect.x0 + 1)
            }
        }
        rows.forEachPair { upper, lower -> assertTrue(upper.first().centerY > lower.first().centerY) }
    }

    private fun boxOf(field: SheetField.Text) =
        inventory.getValue((template.texts.getValue(field).single() as TextTarget.Box).field)

    private fun boxOf(field: SheetField.Mark) =
        inventory.getValue((template.marks.getValue(field) as MarkTarget.CheckBox).field)

    @Test
    fun spellRowsRunTopToBottomWithTheirMarksOnTheSameRow() {
        template.spellRowsByLevel.forEach { (level, rows) ->
            val names = (0 until rows).map { boxOf(SpellByLevelName(level, it)) }
            names.forEachPair { upper, lower ->
                assertTrue("level $level", upper.centerY > lower.centerY)
                assertEquals(upper.rect.x0, lower.rect.x0, 1f)
            }
            if (level > 0) {
                names.forEachIndexed { row, name ->
                    val prepared = boxOf(SpellByLevelPrepared(level, row))
                    assertTrue(abs(prepared.centerY - name.centerY) < ROW_TOLERANCE)
                    assertTrue(prepared.rect.x1 <= name.rect.x0)
                }
            }
        }
        val list =
            (0 until template.spellListRows).map { row ->
                val cells = SpellColumn.entries.map { boxOf(SpellListCell(row, it)) }
                val tags = SpellTag.entries.map { boxOf(SpellListTag(row, it)) }
                val ordered = cells.take(4) + tags + cells.last()
                ordered.forEachPair { a, b ->
                    assertTrue("row $row", abs(a.centerY - b.centerY) < ROW_TOLERANCE)
                    assertTrue("row $row: ${a.name} left of ${b.name}", a.rect.x1 <= b.rect.x0 + 1)
                }
                cells.first()
            }
        list.forEachPair { upper, lower -> assertTrue(upper.centerY > lower.centerY) }
    }

    @Test
    fun slotMarksOfALevelShareARow() {
        template.slotMarksByLevel.forEach { (level, count) ->
            val boxes = (0 until count).map { boxOf(SpellSlotExpendedMark(level, it)) }
            boxes.forEachPair { a, b ->
                assertTrue(abs(a.centerY - b.centerY) < ROW_TOLERANCE)
                assertTrue(a.rect.x0 < b.rect.x0)
            }
        }
    }

    @Test
    fun capacitiesMatchThePrintedSheet() {
        when (layout) {
            SheetLayout.Sheet2014 -> {
                assertEquals(3, template.attackRows)
                val rows = mapOf(0 to 8, 1 to 12, 2 to 13, 3 to 13, 4 to 13, 5 to 9, 6 to 9, 7 to 9, 8 to 7, 9 to 7)
                assertEquals(rows, template.spellRowsByLevel)
                assertEquals(0, template.spellListRows)
                assertEquals(emptyMap<Int, Int>(), template.slotMarksByLevel)
            }

            SheetLayout.Sheet2024, SheetLayout.Sheet2024Book -> {
                assertEquals(6, template.attackRows)
                assertEquals(emptyMap<Int, Int>(), template.spellRowsByLevel)
                assertEquals(30, template.spellListRows)
                val slots = mapOf(1 to 4, 2 to 3, 3 to 3, 4 to 3, 5 to 3, 6 to 2, 7 to 2, 8 to 1, 9 to 1)
                assertEquals(slots, template.slotMarksByLevel)
            }
        }
    }

    companion object {
        private const val ROW_TOLERANCE = 4f

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun layouts(): List<SheetLayout> = SheetLayout.entries
    }
}
