package io.github.edocap2710.fiveeapp.core.data.character

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.TimeUnit

class CharacterDraftsTest {
    @get:Rule
    val folder = TemporaryFolder()
    private var now = System.currentTimeMillis()
    private val directory by lazy { File(folder.root, "characters") }
    private val detailsDirectory by lazy { File(folder.root, "details") }

    private fun details() =
        FileDetailsDrafts(detailsDirectory, { now }, Dispatchers.Unconfined) { key ->
            FileCharacterDrafts.fileOf(directory, key).exists()
        }

    /** What a new process finds. */
    private fun drafts() = FileCharacterDrafts(directory, details(), { now }, Dispatchers.Unconfined)

    private fun draft(
        key: String,
        name: String = "",
    ) = CharacterDraft(
        key,
        name,
        CharacterDocument.of(
            CharacterLog(RulesEdition.Edition2024, listOf(Decision.GainClassLevel("class:bard|xphb"))),
            mapOf(EntryId("class:bard|xphb") to "Bard"),
        ),
        "Species",
    )

    @Test
    fun aDraftIsReadBackByAnotherProcess() =
        runTest {
            drafts().write(draft("a", "Nìm"))

            assertEquals(draft("a", "Nìm"), drafts().read("a"))
            assertEquals(listOf(draft("a", "Nìm")), drafts().drafts().first())
        }

    @Test
    fun theLastChangedDraftComesFirst() =
        runTest {
            val drafts = drafts()
            drafts.write(draft("a"))
            now += 1
            drafts.write(draft("b"))
            assertEquals(listOf("b", "a"), drafts.drafts().first().map { it.key })

            now += 1
            drafts.write(draft("a", "Nim"))
            assertEquals(listOf("a", "b"), drafts.drafts().first().map { it.key })
        }

    @Test
    fun aDeletedDraftGoesWithItsDetails() =
        runTest {
            details().write("a", DetailsDraft(CharacterProfile(age = "30")))
            val drafts = drafts()
            drafts.write(draft("a"))
            drafts.delete("a")

            assertEquals(emptyList<CharacterDraft>(), drafts.drafts().first())
            assertNull(drafts().read("a"))
            assertNull(details().read("a"))
        }

    @Test
    fun aBrokenDraftDoesNotHideTheOthers() =
        runTest {
            drafts().write(draft("a"))
            File(directory, "b.json").writeText("{")
            val newer = draft("c").let { it.copy(document = it.document.copy(version = Int.MAX_VALUE)) }
            drafts().write(newer)

            assertEquals(listOf("a"), drafts().drafts().first().map { it.key })
        }

    @Test
    fun theDetailsOfADraftAreNeverForgotten() =
        runTest {
            val written = DetailsDraft(CharacterProfile(age = "30"))
            drafts().write(draft("a"))
            details().write("a", written)
            details().write("left", written)

            now += TimeUnit.DAYS.toMillis(60)
            details().write("new", written)

            assertEquals(written, details().read("a"))
            assertNull(details().read("left"))
        }
}
