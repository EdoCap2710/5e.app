package io.github.edocap2710.fiveeapp.core.data.prefs

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import io.github.edocap2710.fiveeapp.core.model.EntryId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RecentEntriesTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun theLastPagesAreKeptOnceEachNewestFirst() =
        runTest {
            val store =
                PreferenceDataStoreFactory.create(scope = backgroundScope) {
                    folder.root.resolve("test.preferences_pb")
                }
            val recent = DataStoreRecentEntriesRepository(store)
            val ids = (0..DataStoreRecentEntriesRepository.LIMIT).map { EntryId("spell:$it|xphb") }

            ids.forEach { recent.opened(it) }
            assertEquals(ids.drop(1).reversed(), recent.recent.first())

            recent.opened(ids[5])
            assertEquals(ids[5], recent.recent.first().first())
            assertEquals(DataStoreRecentEntriesRepository.LIMIT, recent.recent.first().size)

            recent.clear()
            assertEquals(emptyList<EntryId>(), recent.recent.first())
        }
}
