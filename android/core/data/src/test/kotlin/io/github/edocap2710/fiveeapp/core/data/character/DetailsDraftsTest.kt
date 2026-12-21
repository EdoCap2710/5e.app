package io.github.edocap2710.fiveeapp.core.data.character

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.TimeUnit

class DetailsDraftsTest {
    @get:Rule
    val folder = TemporaryFolder()
    private var now = System.currentTimeMillis()
    private val directory by lazy { File(folder.root, "drafts") }

    /** What a new process finds. */
    private fun drafts() = FileDetailsDrafts(directory, { now }, Dispatchers.Unconfined)

    private val draft = DetailsDraft(CharacterProfile(backstory = "Nìm\n\"was\" here"), Portrait(byteArrayOf(1, 2)))

    @Test
    fun aDraftIsReadBackByAnotherProcess() =
        runTest {
            drafts().write("a", draft)
            assertEquals(draft, drafts().read("a"))

            drafts().write("a", draft.copy(portrait = null))
            assertEquals(draft.copy(portrait = null), drafts().read("a"))
        }

    @Test
    fun aDeletedOrBrokenDraftIsGone() =
        runTest {
            assertNull(drafts().read("a"))
            drafts().write("a", draft)
            drafts().delete("a")
            assertNull(drafts().read("a"))

            drafts().write("b", draft)
            File(directory, "b.json").writeText("{\"age\":")
            assertNull(drafts().read("b"))
        }

    @Test
    fun forgottenDraftsAreRemovedByTheNextOne() =
        runTest {
            drafts().write("old", draft)
            now += TimeUnit.DAYS.toMillis(10)
            drafts().write("recent", draft)
            assertEquals(draft, drafts().read("old"))

            now += TimeUnit.DAYS.toMillis(25)
            File(directory, "recent.json").setLastModified(now)
            File(directory, "recent.jpg").setLastModified(now)
            drafts().write("new", draft)

            assertNull(drafts().read("old"))
            assertEquals(draft, drafts().read("recent"))
        }
}
