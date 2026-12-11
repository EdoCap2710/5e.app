package io.github.edocap2710.fiveeapp.core.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Fts4
import androidx.room3.FtsOptions
import androidx.room3.Index
import androidx.room3.PrimaryKey

/*
 * Room entities for the prepackaged database. They mirror docs/data-format.md §3.2 exactly: Room
 * validates the prepackaged file against these classes, so a column, index or type change here is
 * a schema change that must be made in the pipeline in the same commit (and bumps schema_version).
 */

/**
 * One page the app can open (contract §3.2 `entry`). [header], [facets] and [body] are JSON compressed
 * with the database's shared dictionary (contract §3.5); decode them with [JsonColumnCodec].
 * Not a data class: byte arrays have no value equality.
 */
@Entity(
    tableName = "entry",
    indices = [
        Index(value = ["id"], unique = true),
        Index(value = ["kind", "name"]),
        Index(value = ["source"]),
        Index(value = ["parent_id"]),
    ],
)
class EntryEntity(
    /** Rowid alias and FTS docid; only stable within one database file. */
    @PrimaryKey val pk: Long,
    val id: String,
    val kind: String,
    val name: String,
    val source: String,
    val page: Int?,
    val edition: String,
    @ColumnInfo(name = "parent_id") val parentId: String?,
    val subtitle: String?,
    val flags: Int,
    /** Compressed JSON, contract §5. */
    val header: ByteArray,
    /** Compressed JSON, contract §6. */
    val facets: ByteArray,
    /** Compressed JSON, contract §4. */
    val body: ByteArray,
)

/**
 * Full-text index (contract §3.2 `entry_fts`, §3.3). An external-content FTS4 table over `entry`: it
 * stores only the index, so only `rowid` and `MATCH` may be used. Its columns hold what the pipeline
 * indexed (names with aliases, plain text of the page), not `entry.name`/`entry.body`, which reading
 * a column would return instead.
 */
@Fts4(
    contentEntity = EntryEntity::class,
    tokenizer = FtsOptions.TOKENIZER_UNICODE61,
    matchInfo = FtsOptions.MatchInfo.FTS3,
)
@Entity(tableName = "entry_fts")
data class EntryFtsEntity(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowid: Long,
    val name: String,
    val body: String,
)

/*
 * WITHOUT ROWID tables carry no secondary index: Room 3.0.3 reads such an index with the primary key
 * columns SQLite appends to it and then rejects the prepackaged file. The primary key order is
 * chosen so the table itself serves every lookup instead (contract §3.2).
 */

/**
 * Flattened facet value for filter queries (contract §3.2, §6.1). The key `(key, entry_pk, value)`
 * serves both "this entry's values of a key" and "every value of a key".
 */
@Entity(
    tableName = "entry_facet",
    primaryKeys = ["key", "entry_pk", "value"],
    withoutRowId = true,
)
data class EntryFacetEntity(
    @ColumnInfo(name = "entry_pk") val entryPk: Long,
    val key: String,
    val value: String,
    val num: Double?,
)

/** Transitive closure of reprints: `old_pk` was reprinted as `new_pk` (contract §2.6). */
@Entity(
    tableName = "reprint",
    primaryKeys = ["old_pk", "new_pk"],
    indices = [Index(value = ["new_pk"])],
)
data class ReprintEntity(
    @ColumnInfo(name = "old_pk") val oldPk: Long,
    @ColumnInfo(name = "new_pk") val newPk: Long,
)

/** Resolved link between two entries, for "referenced by" (contract §4.6); keyed by target first. */
@Entity(
    tableName = "link",
    primaryKeys = ["to_pk", "from_pk"],
    withoutRowId = true,
)
data class LinkEntity(
    @ColumnInfo(name = "from_pk") val fromPk: Long,
    @ColumnInfo(name = "to_pk") val toPk: Long,
)

/** A rules source book (contract §3.2 `source`). */
@Entity(tableName = "source")
data class SourceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val abbreviation: String,
    val edition: String,
    val published: String?,
    @ColumnInfo(name = "group_name") val groupName: String,
    @ColumnInfo(name = "is_adventure") val isAdventure: Int,
    @ColumnInfo(name = "entry_count") val entryCount: Int,
)

/** Key/value build information (contract §3.4). */
@Entity(tableName = "meta")
data class MetaEntity(
    @PrimaryKey val key: String,
    val value: String,
)
