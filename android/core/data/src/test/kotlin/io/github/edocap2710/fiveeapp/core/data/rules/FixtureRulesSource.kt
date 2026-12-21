package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.rules.Pool
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** Loads a fixture from `src/test/resources/rules`. */
internal fun rulesFixture(name: String): String =
    checkNotNull(object {}.javaClass.getResourceAsStream("/rules/$name")) { "missing fixture $name" }
        .bufferedReader()
        .use { it.readText() }

/**
 * A [RulesSource] over real data: `rules/catalog.json` holds entries and the members of every pool the
 * test characters use, as the pipeline built them at v2.42.0 (2024 pools list XPHB entries, 2014 pools
 * PHB entries). `rules/levels.json` adds the classes, subclasses, feats and optional features the level-up
 * tests need, and an index of every PHB and XPHB spell, feat, optional feature, language, tool and weapon
 * with the facets pools filter on; a pool that the first file does not list is filtered from it. `rules/choices.json`
 * adds in the same way what the choices of Tasha, plans, beast forms and weapons need (2024 beasts, magic items). A pool of
 * another kind or facet fails the test, so new ones are noticed.
 */
internal class FixtureRulesSource : RulesSource {
    @Serializable
    private data class Fixture(
        val entries: List<FixtureEntry>,
        val pools: List<FixturePool>,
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
        val sectionTitles: List<String> = emptyList(),
    )

    @Serializable
    private data class FixturePool(
        val edition: String,
        val pool: Pool,
        val members: List<Member>,
    )

    @Serializable
    private data class Levels(
        val entries: List<FixtureEntry>,
        val index: List<Indexed>,
    )

    @Serializable
    private data class Indexed(
        val id: String,
        val name: String,
        val source: String,
        val edition: String,
        val facets: Map<String, List<String>>,
    ) {
        val kind: String get() = id.substringBefore(':')
    }

    @Serializable
    private data class Member(
        val id: String,
        val name: String,
        val source: String,
    )

    private val fixture = FiveeJson.decodeFromString(Fixture.serializer(), rulesFixture("catalog.json"))
    private val levels = FiveeJson.decodeFromString(Levels.serializer(), rulesFixture("levels.json"))
    private val choices = FiveeJson.decodeFromString(Levels.serializer(), rulesFixture("choices.json"))
    private val index = levels.index + choices.index
    private val byId =
        index
            .map { FixtureEntry(it.id, it.kind, it.name, it.source, it.edition) }
            .plus(levels.entries)
            .plus(fixture.entries)
            .plus(choices.entries)
            .associateBy { EntryId(it.id) }
    private val facetsByKind =
        index.groupBy({ it.kind }, { it.facets.keys }).mapValues { (_, keys) -> keys.flatten().toSet() }

    /** Entry ids read through [entries], to check that loading stays lazy. */
    val requested = mutableListOf<EntryId>()

    override suspend fun entries(ids: Collection<EntryId>): Map<EntryId, RulesEntry> {
        requested += ids
        return ids
            .mapNotNull { id ->
                byId[id]?.let {
                    id to
                        RulesEntry(
                            id,
                            Kind.fromId(it.kind),
                            it.name,
                            it.source,
                            Edition.fromId(it.edition),
                            it.parentId?.let(::EntryId),
                            it.rules,
                        )
                }
            }.toMap()
    }

    override suspend fun members(
        kind: Kind,
        filter: EntryFilter,
        visibility: ContentVisibility,
    ): List<EntrySummary> {
        val pool =
            fixture.pools.firstOrNull { candidate ->
                candidate.edition == visibility.edition.id &&
                    candidate.pool.pool == kind.id &&
                    candidate.pool.filters.mapValues { it.value.toSet() } == filter.values
            }
        if (pool == null) return indexed(kind, filter, visibility)
        return pool.members.map { EntrySummary(EntryId(it.id), kind, it.name, it.source, null) }
    }

    private fun indexed(
        kind: Kind,
        filter: EntryFilter,
        visibility: ContentVisibility,
    ): List<EntrySummary> {
        check(facetsByKind[kind.id].orEmpty().containsAll(filter.values.keys)) {
            "Pool not in the fixture: $kind $filter ${visibility.edition}"
        }
        return index
            .filter { it.kind == kind.id && it.edition == visibility.edition.id }
            .filter { entry ->
                filter.values.all { (key, values) ->
                    // `false` is the absence of the facet (contract §11.2).
                    val facet = entry.facets[key] ?: listOf("false")
                    facet.any { it in values }
                }
            }.map { EntrySummary(EntryId(it.id), kind, it.name, it.source, null) }
            .sortedBy { it.name }
    }

    override suspend fun parents(
        kind: Kind,
        visibility: ContentVisibility,
    ): Set<EntryId> =
        fixture.entries
            .mapNotNull { it.parentId }
            .map(::EntryId)
            .toSet()

    override suspend fun sectionTitles(id: EntryId): List<String> = byId[id]?.sectionTitles.orEmpty()
}
