package io.github.edocap2710.fiveeapp.core.data.explain

import io.github.edocap2710.fiveeapp.core.data.db.ContentDatabase
import io.github.edocap2710.fiveeapp.core.data.db.JsonColumnCodec
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.body.Body
import io.github.edocap2710.fiveeapp.core.model.header.Header
import io.github.edocap2710.fiveeapp.core.model.rules.RulesHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject

/**
 * What entries do, for the places that offer or give them: a digest per row of a list and the whole text on
 * request. All functions are main-safe; parts that do not exist are left out.
 */
interface ExplanationSource {
    suspend fun digests(parts: Collection<EntryPart>): Map<EntryPart, EntryDigest>

    suspend fun text(part: EntryPart): EntryText?

    /** Explains nothing. */
    object None : ExplanationSource {
        override suspend fun digests(parts: Collection<EntryPart>): Map<EntryPart, EntryDigest> = emptyMap()

        override suspend fun text(part: EntryPart): EntryText? = null
    }
}

/** [ExplanationSource] over the Room content database; without a database every result is empty. */
internal class RoomExplanationSource(
    private val content: ContentDatabase,
) : ExplanationSource {
    private class Decoded(
        val kind: Kind,
        val header: String,
        val body: Body,
    ) {
        val rules: JsonObject? by lazy { FiveeJson.decodeFromString(RulesHeader.serializer(), header).rules }
    }

    override suspend fun digests(parts: Collection<EntryPart>): Map<EntryPart, EntryDigest> {
        val entries = read(parts.map { it.id })
        val referenced =
            withContext(Dispatchers.Default) { entries.values.flatMap { DigestWriter.referenced(it.kind, it.rules) } }
        val names =
            referenced
                .distinct()
                .chunked(MAX_IDS_PER_QUERY)
                .flatMap { ids -> content.lookupDao()?.summariesByIds(ids.map { it.value }).orEmpty() }
                .associate { EntryId(it.id) to it.name }
        return withContext(Dispatchers.Default) {
            parts
                .mapNotNull { part ->
                    val entry = entries[part.id] ?: return@mapNotNull null
                    val title = part.title
                    if (title == null && entry.kind == Kind.Monster) {
                        val header = FiveeJson.decodeFromString(Header.serializer(), entry.header)
                        part to DigestWriter.creature(header)
                    } else if (title == null) {
                        part to DigestWriter.write(entry.kind, entry.body.blocks, entry.rules, names)
                    } else {
                        // An option of a feature reads like an optional feature: it says what it does at once.
                        DigestWriter.section(entry.body.blocks, title)?.let {
                            part to DigestWriter.write(Kind.OptFeature, it, rules = null)
                        }
                    }
                }.toMap()
        }
    }

    override suspend fun text(part: EntryPart): EntryText? {
        val entry = read(listOf(part.id))[part.id] ?: return null
        return withContext(Dispatchers.Default) {
            val title = part.title
            if (title == null) {
                val header = FiveeJson.decodeFromString(Header.serializer(), entry.header)
                EntryText(entry.kind, header, entry.body.blocks)
            } else {
                DigestWriter.section(entry.body.blocks, title)?.let { EntryText(entry.kind, Header.Empty, it) }
            }
        }
    }

    private suspend fun read(ids: Collection<EntryId>): Map<EntryId, Decoded> {
        if (ids.isEmpty()) return emptyMap()
        val database = content.get() ?: return emptyMap()
        val codec = JsonColumnCodec.fromBase64(database.entryDao().jsonDictionary() ?: return emptyMap())
        val rows =
            ids
                .map { it.value }
                .distinct()
                .chunked(MAX_IDS_PER_QUERY)
                .flatMap { database.lookupDao().textsByIds(it) }
        return withContext(Dispatchers.Default) {
            rows.associate { row ->
                val body = FiveeJson.decodeFromString(Body.serializer(), codec.decode(row.body))
                EntryId(row.id) to Decoded(Kind.fromId(row.kind), codec.decode(row.header), body)
            }
        }
    }

    private companion object {
        /** Below SQLite's oldest limit of 999 bound parameters. */
        const val MAX_IDS_PER_QUERY = 500
    }
}
