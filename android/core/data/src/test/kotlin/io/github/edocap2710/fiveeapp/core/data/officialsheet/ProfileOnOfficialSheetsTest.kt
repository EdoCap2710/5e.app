package io.github.edocap2710.fiveeapp.core.data.officialsheet

import io.github.edocap2710.fiveeapp.core.data.character.CharacterProfile
import io.github.edocap2710.fiveeapp.core.data.character.Portrait
import io.github.edocap2710.fiveeapp.core.data.character.ProfileField
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetFixture
import io.github.edocap2710.fiveeapp.core.sheet.SheetField
import io.github.edocap2710.fiveeapp.core.sheet.SheetLayout
import io.github.edocap2710.fiveeapp.core.sheet.SheetPicture
import io.github.edocap2710.fiveeapp.core.sheet.SheetTemplates
import io.github.edocap2710.fiveeapp.core.sheet.SheetText
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where the profile and the portrait go on the three official sheets. */
class ProfileOnOfficialSheetsTest {
    private val fixture = SheetFixture()

    /** Every field holds its own name, so it is found wherever it is printed. */
    private val full = ProfileField.entries.fold(CharacterProfile()) { all, field -> all.with(field, "<$field>") }
    private val portrait = Portrait(byteArrayOf(1, 2, 3))

    private suspend fun map(
        layout: SheetLayout,
        profile: CharacterProfile,
        portrait: Portrait? = null,
    ): MappedSheet {
        val character = if (layout == SheetLayout.Sheet2014) "cleric-2014" else "wizard-cleric"
        val model = fixture.load(fixture.log(character)).model.copy(profile = profile)
        return OfficialSheetMapper(SheetTemplates.of(layout)).map(model, portrait)
    }

    private operator fun MappedSheet.get(field: SheetField.Text) = values.text(field)

    /** What is on the paper: values for boxes the sheet does not have are not printed. */
    private fun MappedSheet.printed(layout: SheetLayout) =
        SheetTemplates
            .of(layout)
            .texts.keys
            .mapNotNull(values::text)

    @Test
    fun everyFieldIsPrintedOnceOnEverySheet() =
        runTest {
            SheetLayout.entries.forEach { layout ->
                val printed = map(layout, full).printed(layout).joinToString("\n")
                ProfileField.entries.forEach { field ->
                    assertEquals("$field on $layout", 2, printed.split("<$field>").size)
                }
            }
        }

    @Test
    fun the2014SheetHasABoxForNearlyEverything() =
        runTest {
            val sheet = map(SheetLayout.Sheet2014, full)

            val boxes =
                mapOf(
                    SheetText.Alignment to ProfileField.Alignment,
                    SheetText.PlayerName to ProfileField.PlayerName,
                    SheetText.ExperiencePoints to ProfileField.ExperiencePoints,
                    SheetText.PersonalityTraits to ProfileField.PersonalityTraits,
                    SheetText.Ideals to ProfileField.Ideals,
                    SheetText.Bonds to ProfileField.Bonds,
                    SheetText.Flaws to ProfileField.Flaws,
                    SheetText.Age to ProfileField.Age,
                    SheetText.Height to ProfileField.Height,
                    SheetText.Weight to ProfileField.Weight,
                    SheetText.Eyes to ProfileField.Eyes,
                    SheetText.Skin to ProfileField.Skin,
                    SheetText.Hair to ProfileField.Hair,
                    SheetText.AlliesAndOrganizations to ProfileField.Allies,
                    SheetText.FactionName to ProfileField.FactionName,
                    SheetText.Treasure to ProfileField.Treasure,
                )
            boxes.forEach { (box, field) -> assertEquals("<$field>", sheet[box]) }
            assertEquals("<Backstory>\nAppearance: <Appearance>", sheet[SheetText.Backstory])
            assertTrue(sheet[SheetText.FeaturesAndTraits].orEmpty().endsWith("NOTES\n<Notes>"))
        }

    @Test
    fun the2024SheetsGatherTheDetailsInTheirTwoBoxes() =
        runTest {
            listOf(SheetLayout.Sheet2024, SheetLayout.Sheet2024Book).forEach { layout ->
                val sheet = map(layout, full)

                assertEquals("<Alignment>", sheet[SheetText.Alignment])
                assertEquals("<ExperiencePoints>", sheet[SheetText.ExperiencePoints])
                assertEquals(
                    "Age: <Age>, Height: <Height>, Weight: <Weight>, Eyes: <Eyes>, Skin: <Skin>, Hair: <Hair>\n" +
                        "<Appearance>",
                    sheet[SheetText.Appearance],
                )
                assertEquals(
                    listOf(
                        "Personality traits: <PersonalityTraits>",
                        "Ideals: <Ideals>",
                        "Bonds: <Bonds>",
                        "Flaws: <Flaws>",
                        "Backstory: <Backstory>",
                        "Faction: <FactionName>",
                        "Allies: <Allies>",
                    ),
                    sheet[SheetText.Backstory]?.lines(),
                )
                assertTrue(sheet[SheetText.Equipment].orEmpty().endsWith("\nTreasure: <Treasure>"))
                assertTrue(sheet[SheetText.ClassFeatures].orEmpty().endsWith("Player: <PlayerName>\nNOTES\n<Notes>"))
            }
        }

    @Test
    fun aBackstoryAloneNeedsNoName() =
        runTest {
            val sheet = map(SheetLayout.Sheet2024, CharacterProfile(backstory = "Born in a tavern."))
            assertEquals("Born in a tavern.", sheet[SheetText.Backstory])
        }

    @Test
    fun anEmptyProfileLeavesTheSheetAsItWas() =
        runTest {
            SheetLayout.entries.forEach { layout ->
                val sheet = map(layout, CharacterProfile())

                listOf(SheetText.Backstory, SheetText.Appearance, SheetText.Alignment, SheetText.Treasure).forEach {
                    assertNull("$it on $layout", sheet[it])
                }
                assertFalse(
                    sheet
                        .printed(layout)
                        .any { "NOTES" in it || "Treasure" in it || "Player" in it },
                )
                assertTrue(sheet.values.pictures.isEmpty())
            }
        }

    @Test
    fun thePortraitGoesInThePictureBox() =
        runTest {
            val pictures = map(SheetLayout.Sheet2014, full, portrait).values.pictures

            assertArrayEquals(portrait.jpeg, pictures.getValue(SheetPicture.Portrait))
            assertFalse(SheetTemplates.of(SheetLayout.Sheet2024).supports(SheetPicture.Portrait))
            assertFalse(SheetTemplates.of(SheetLayout.Sheet2024Book).supports(SheetPicture.Portrait))
        }

    @Test
    fun whatIsCutFromADetailIsReportedAsRoleplay() {
        listOf(SheetText.Backstory, SheetText.Appearance, SheetText.Flaws, SheetText.AlliesAndOrganizations).forEach {
            assertEquals(SheetSection.Roleplay, it.section)
        }
    }
}
