package io.github.edocap2710.fiveeapp.feature.browse

import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferences
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.Entry
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakePreferences : UserPreferencesRepository {
    override val preferences = MutableStateFlow(UserPreferences())

    override suspend fun setEdition(edition: Edition) {
        preferences.value = UserPreferences(edition = edition)
    }
}

/** Serves [entries] (already sorted) per edition, in pages, like the keyset queries do. */
internal class FakeEntryRepository(
    private val entries: Map<Edition, List<EntrySummary>> = emptyMap(),
    private val counts: Map<Edition, Map<Kind, Int>> = emptyMap(),
    private val available: Boolean = true,
) : EntryRepository {
    val pageRequests = mutableListOf<Pair<Edition, EntryId?>>()

    override suspend fun isContentAvailable(): Boolean = available

    override suspend fun search(
        query: String,
        edition: Edition,
        limit: Int,
    ): List<EntrySummary> = emptyList()

    override suspend fun getEntry(id: EntryId): Entry? = null

    override suspend fun resolveLink(
        id: EntryId,
        edition: Edition,
    ): EntryId = id

    override suspend fun referencedBy(
        id: EntryId,
        edition: Edition,
        limit: Int,
    ): List<EntrySummary> = emptyList()

    override suspend fun listByKind(
        kind: Kind,
        edition: Edition,
        after: EntrySummary?,
        limit: Int,
    ): List<EntrySummary> {
        pageRequests += edition to after?.id
        val all = entries[edition].orEmpty().filter { it.kind == kind }
        val start = if (after == null) 0 else all.indexOf(after) + 1
        return all.drop(start).take(limit)
    }

    override suspend fun countByKind(edition: Edition): Map<Kind, Int> = counts[edition].orEmpty()
}

internal fun spell(
    name: String,
    source: String = "XPHB",
) = EntrySummary(EntryId("spell:${name.lowercase()}|${source.lowercase()}"), Kind.Spell, name, source, null)
