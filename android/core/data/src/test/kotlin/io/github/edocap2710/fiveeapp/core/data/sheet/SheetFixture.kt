package io.github.edocap2710.fiveeapp.core.data.sheet

import io.github.edocap2710.fiveeapp.core.data.character.CharacterDocument
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRulesLoader
import io.github.edocap2710.fiveeapp.core.data.rules.RulesEntry
import io.github.edocap2710.fiveeapp.core.data.rules.RulesSource
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.header.Header
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.Evaluation
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * Whole characters (`sheet/<name>.json`, stored documents written by hand) with the entries they refer to
 * (`sheet/entries.json`, as the pipeline built them at v2.42.0). Pools answer with every entry of their
 * kind in the fixture: which options a choice offers is tested with the rules loader.
 */
internal class SheetFixture :
    RulesSource,
    SheetSource {
    @Serializable
    private data class Entries(
        val entries: List<FixtureEntry>,
    )

    @Serializable
    private data class FixtureEntry(
        val id: String,
        val kind: String,
        val name: String,
        val source: String,
        val edition: String,
        val parentId: String? = null,
        val rules: JsonObject? = null,
        val header: Header? = null,
        val level: Int? = null,
        val sections: List<String> = emptyList(),
    )

    private val byId =
        FiveeJson
            .decodeFromString(Entries.serializer(), resource("entries.json"))
            .entries
            .associateBy { EntryId(it.id) }

    private fun resource(name: String): String =
        checkNotNull(javaClass.getResourceAsStream("/sheet/$name")) { "missing fixture $name" }
            .bufferedReader()
            .use { it.readText() }

    fun log(name: String): CharacterLog = checkNotNull(CharacterDocument.decode(resource("$name.json"))).toLog()

    class Loaded(
        val evaluation: Evaluation,
        val model: CharacterSheetModel,
    )

    suspend fun load(
        log: CharacterLog,
        names: Map<EntryId, String> = emptyMap(),
    ): Loaded {
        val edition = if (log.edition == RulesEdition.Edition2014) Edition.Classic else Edition.Modern
        val rules = CharacterRulesLoader(this).load(log, ContentVisibility(edition))
        val evaluation = rules.evaluate(log)
        return Loaded(
            evaluation,
            CharacterSheetLoader(this).load("Test", log, rules, evaluation.sheet, names),
        )
    }

    override suspend fun entries(ids: Collection<EntryId>): Map<EntryId, RulesEntry> =
        ids
            .mapNotNull { id ->
                byId[id]?.let {
                    val edition = Edition.fromId(it.edition)
                    id to
                        RulesEntry(
                            id,
                            Kind.fromId(it.kind),
                            it.name,
                            it.source,
                            edition,
                            it.parentId?.let(::EntryId),
                            it.rules,
                        )
                }
            }.toMap()

    override suspend fun members(
        kind: Kind,
        filter: EntryFilter,
        visibility: ContentVisibility,
    ): List<EntrySummary> =
        byId.values.filter { it.kind == kind.id }.map { EntrySummary(EntryId(it.id), kind, it.name, it.source, null) }

    override suspend fun parents(
        kind: Kind,
        visibility: ContentVisibility,
    ): Set<EntryId> = emptySet()

    override suspend fun sectionTitles(id: EntryId): List<String> = byId[id]?.sections.orEmpty()

    override suspend fun spellLevels(ids: Collection<EntryId>): Map<EntryId, Int> =
        ids.mapNotNull { id -> byId[id]?.level?.let { id to it } }.toMap()

    override suspend fun headers(ids: Collection<EntryId>): Map<EntryId, Header> =
        ids.mapNotNull { id -> byId[id]?.header?.let { id to it } }.toMap()
}
