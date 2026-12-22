package io.github.edocap2710.fiveeapp.feature.detail

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.body.TableCell
import io.github.edocap2710.fiveeapp.core.model.body.TableColumn
import io.github.edocap2710.fiveeapp.core.model.body.plainText
import io.github.edocap2710.fiveeapp.feature.detail.ClassPageSamples.classFeatures
import io.github.edocap2710.fiveeapp.feature.detail.ClassPageSamples.featureLevels
import io.github.edocap2710.fiveeapp.feature.detail.ClassPageSamples.sacredWeapon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ClassProgressionTest {
    private val classTable =
        table(listOf("Level", "Features"), listOf("2nd", "—"), listOf("3rd", "Subclass"), listOf("4th", "—"))
    private val dice = table(listOf("Level", "Dice"), listOf("2nd", "—"), listOf("3rd", "4"))
    private val feature =
        Block.Section(
            title = listOf(Inline.Link("subclassfeature", sacredWeapon, listOf(Inline.Text("Level 3: Sacred Weapon")))),
            level = 1,
        )

    @Test
    fun theSubclassJoinsTheTableAndItsOwnIsNotRepeated() {
        val items =
            ClassLayout.build(
                listOf(classTable, classFeatures),
                featureLevels,
                setOf(3),
                chosen = mapOf(3 to listOf(dice, feature)),
                chosenName = "Devotion",
            )

        assertEquals(ClassPageItem.SubclassSelector(aboveTable = true), items[0])
        val merged = (items[1] as ClassPageItem.Body).block as Block.Table
        assertEquals(listOf("Level", "Features", "Dice"), merged.cols.map { it.label.plainText() })
        assertEquals(
            listOf(
                listOf("", "Devotion"),
                listOf("2nd", "—", "—"),
                listOf("3rd", "Subclass, Sacred Weapon", "4"),
                listOf("4th", "—", "—"),
            ),
            merged.texts(),
        )
        assertEquals(listOf(2, 1), merged.rows.first().map { it.span })
        assertEquals(
            listOf(ClassPageItem.SubclassFeatures(3, listOf(feature))),
            items.filterIsInstance<ClassPageItem.SubclassFeatures>(),
        )
    }

    @Test
    fun withoutAChoiceTheTableIsAsWritten() {
        val items = ClassLayout.build(listOf(classTable, classFeatures), featureLevels, setOf(3), chosen = null)

        assertEquals(ClassPageItem.Body(classTable), items[1])
    }

    @Test
    fun aSubclassWithoutATableOnlyAddsItsFeatures() {
        val link = Inline.Link("subclassfeature", EntryId("a"), listOf(Inline.Text("Aura")))
        val merged = ClassProgression.merge(classTable, SubclassProgression("Devotion", null, mapOf(4 to listOf(link))))

        assertEquals(classTable.cols, merged.cols)
        assertEquals(listOf("4th", "Aura"), merged.texts().last())
        assertEquals(classTable.rows.size, merged.rows.size)
    }

    @Test
    fun titlesOfBothTablesShareARow() {
        val slots = { title: String -> TableCell(listOf(Inline.Text(title))) }
        val titled = classTable.copy(rows = listOf(listOf(TableCell(emptyList()), slots("Class"))) + classTable.rows)
        val spells =
            table(listOf("Level", "Known", "1"), listOf("3rd", "3", "2")).let {
                it.copy(rows = listOf(listOf(TableCell(emptyList()), TableCell(emptyList()), slots("Slots"))) + it.rows)
            }

        val merged = ClassProgression.merge(titled, SubclassProgression("Trickster", spells, emptyMap()))

        assertEquals(listOf("", "Class", "Trickster", "Slots"), merged.texts().first())
        assertEquals(listOf("3rd", "Subclass", "3", "2"), merged.texts()[2])
    }

    @Test
    fun onlyATableByLevelIsAProgression() {
        assertFalse(ClassProgression.isProgression(table(listOf("1d6", "Effect"))))
        assertFalse(ClassProgression.isProgression(null))
    }

    private fun Block.Table.texts() = rows.map { row -> row.map { it.content.orEmpty().plainText() } }

    private fun table(
        labels: List<String>,
        vararg rows: List<String>,
    ) = Block.Table(
        cols = labels.map { TableColumn(listOf(Inline.Text(it))) },
        rows = rows.map { row -> row.map { TableCell(listOf(Inline.Text(it))) } },
    )
}
