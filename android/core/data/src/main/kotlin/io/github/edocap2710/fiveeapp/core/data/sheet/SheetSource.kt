package io.github.edocap2710.fiveeapp.core.data.sheet

import io.github.edocap2710.fiveeapp.core.data.db.ContentDatabase
import io.github.edocap2710.fiveeapp.core.data.db.JsonColumnCodec
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.data.rules.RulesSource
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.plainText
import io.github.edocap2710.fiveeapp.core.model.header.Header
import io.github.edocap2710.fiveeapp.core.rules.Ability
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * What the sheet shows of entries beyond their rules data: the facts of spells and weapons and the names
 * of traits. All functions are main-safe; unknown ids are left out.
 */
interface SheetSource {
    /** Spell level of each spell of [ids], 0 for cantrips. */
    suspend fun spellLevels(ids: Collection<EntryId>): Map<EntryId, Int>

    /** The headers (contract §5) of the entries of [ids]. */
    suspend fun headers(ids: Collection<EntryId>): Map<EntryId, Header>

    /** Titles of the top-level sections of the entry's text, such as a species' traits. */
    suspend fun sectionTitles(id: EntryId): List<String>

    /** The cantrips of [ids] that deal damage. */
    suspend fun cantrips(ids: Collection<EntryId>): Map<EntryId, CantripFacts> = emptyMap()

    /** The plain texts of the entries of [ids]: the extra dice of magic weapons are only there. */
    suspend fun texts(ids: Collection<EntryId>): Map<EntryId, String> = emptyMap()

    /** The bodies of the entries of [ids]: how often a feature can be used is only there. */
    suspend fun bodies(ids: Collection<EntryId>): Map<EntryId, List<Block>> = emptyMap()
}

/** [SheetSource] over the Room content database; without a database every result is empty. */
internal class RoomSheetSource(
    private val content: ContentDatabase,
    private val entryRepository: EntryRepository,
    private val rulesSource: RulesSource,
) : SheetSource {
    override suspend fun spellLevels(ids: Collection<EntryId>): Map<EntryId, Int> = entryRepository.levels(ids)

    override suspend fun headers(ids: Collection<EntryId>): Map<EntryId, Header> {
        val database = content.get() ?: return emptyMap()
        val dictionary = database.entryDao().jsonDictionary() ?: return emptyMap()
        val codec = JsonColumnCodec.fromBase64(dictionary)
        val rows =
            ids
                .map { it.value }
                .distinct()
                .chunked(MAX_IDS_PER_QUERY)
                .flatMap { database.lookupDao().headersByIds(it) }
        return withContext(Dispatchers.Default) {
            rows.associate { row ->
                EntryId(row.id) to FiveeJson.decodeFromString(Header.serializer(), codec.decode(row.header))
            }
        }
    }

    override suspend fun sectionTitles(id: EntryId): List<String> = rulesSource.sectionTitles(id)

    override suspend fun cantrips(ids: Collection<EntryId>): Map<EntryId, CantripFacts> =
        ids
            .mapNotNull { entryRepository.getEntry(it) }
            .filter { it.facets.texts("damage").isNotEmpty() }
            .associate { entry ->
                entry.id to
                    CantripFacts(
                        text = entry.body.blocks.plainText(),
                        damageTypes = entry.facets.texts("damage"),
                        spellAttack = entry.facets.texts("attack").isNotEmpty(),
                        save =
                            entry.facets
                                .texts("saves")
                                .firstOrNull()
                                ?.let { save ->
                                    Ability.entries.firstOrNull { it.name.equals(save, ignoreCase = true) }
                                },
                    )
            }

    override suspend fun texts(ids: Collection<EntryId>): Map<EntryId, String> =
        ids
            .mapNotNull { entryRepository.getEntry(it) }
            .associate { it.id to it.body.blocks.plainText() }

    override suspend fun bodies(ids: Collection<EntryId>): Map<EntryId, List<Block>> =
        ids.mapNotNull { entryRepository.getEntry(it) }.associate { it.id to it.body.blocks }

    private companion object {
        /** Below SQLite's oldest limit of 999 bound parameters. */
        const val MAX_IDS_PER_QUERY = 500
    }
}
