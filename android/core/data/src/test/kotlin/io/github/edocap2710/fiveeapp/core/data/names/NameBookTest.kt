package io.github.edocap2710.fiveeapp.core.data.names

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class NameBookTest {
    private val book: NameBook = File("src/main/assets/${NameBook.ASSET_PATH}").useLines { NameBook.parse(it) }

    @Test
    fun everyListHasAtLeastFiftyNames() {
        val short =
            book.styles.flatMap { style ->
                style.lists.filterValues { it.size < 50 }.map { "${style.name}.${it.key}: ${it.value.size}" }
            }

        assertEquals(emptyList<String>(), short)
    }

    @Test
    fun everyPatternFindsItsLists() {
        book.styles.forEach { style ->
            val slots = (style.short + style.full).flatMap { NameStyle.slot.findAll(it) }.map { it.groupValues[1] }
            slots.forEach { list ->
                val found =
                    list in style.lists ||
                        (list == NameStyle.GIVEN && (style.gendered || NameStyle.NAMES in style.lists))
                assertTrue("${style.name}: {$list}", found)
            }
        }
    }

    @Test
    fun everyStyleGivesNamesWithAndWithoutSurname() {
        book.styles.forEach { style ->
            NameGender.entries.forEach { gender ->
                listOf(true, false).forEach { surname ->
                    val names = style.names(8, gender, surname, Random(7))
                    assertEquals("${style.name} $gender $surname", 8, names.distinct().size)
                    assertTrue(names.none { '{' in it || '@' in it || it.isBlank() })
                }
            }
        }
    }

    @Test
    fun aSpeciesFindsItsStyleAndALineageItsOwn() {
        mapOf(
            "race:elf|xphb" to "Elf",
            "race:elf; drow lineage|xphb" to "Drow",
            "race:elf (sea)|mtf" to "Sea Elf",
            "race:half-elf (variant; drow descent)|scag" to "Half-Elf",
            "race:gnome (deep)|mtf" to "Deep Gnome",
            "race:hobgoblin|mpmm" to "Hobgoblin",
            "race:genasi (fire)|mpmm" to "Fire Genasi",
            "race:warforged|efa" to "Construct",
            "race:custom lineage|tce" to "Human",
            "race:homebrew thing|me" to "Human",
            null to "Human",
        ).forEach { (id, style) -> assertEquals(id, style, book.styleOf(id).name) }
    }

    @Test
    fun aGenderKeepsToItsNames() {
        val human = book.styleOf("race:human|xphb")
        val names = human.names(200, NameGender.Feminine, withSurname = false, random = Random(1))

        assertTrue(human.lists.getValue("feminine").containsAll(names))
    }

    @Test
    fun aNameNeverRepeatsAWord() {
        val style =
            NameStyle(
                "Test",
                listOf("test"),
                listOf("{a}"),
                listOf("{a}{b}"),
                mapOf(
                    "a" to listOf("Oak", "Moss"),
                    "b" to listOf("oak", "song"),
                ),
            )
        val names = style.names(4, random = Random(3))

        assertFalse("Oakoak" in names)
        assertFalse("Mosssong" in names)
    }
}
