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

/** One page the app can open (contract §3.2 `entry`). */
@Entity(
    tableName = "entry",
    indices = [
        Index(value = ["id"], unique = true),
        Index(value = ["kind", "name"]),
        Index(value = ["source"]),
        Index(value = ["parent_id"]),
    ],
)
data class EntryEntity(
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
    /** JSON, contract §5. */
    val header: String,
    /** JSON, contract §6. */
    val facets: String,
    /** JSON, contract §4. */
    val body: String,
)

/** Full-text index; `rowid` is `entry.pk` (contract §3.2 `entry_fts`, §3.3). */
@Fts4(tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "entry_fts")
data class EntryFtsEntity(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowid: Long,
    val name: String,
    @ColumnInfo(name = "body_text") val bodyText: String,
)

/** Flattened facet value for filter queries (contract §3.2, §6.1). */
@Entity(
    tableName = "entry_facet",
    primaryKeys = ["entry_pk", "key", "value"],
    indices = [
        Index(value = ["key", "value"]),
        Index(value = ["key", "num"]),
    ],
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

/** Resolved link between two entries, for "referenced by" (contract §4.6). */
@Entity(
    tableName = "link",
    primaryKeys = ["from_pk", "to_pk"],
    indices = [Index(value = ["to_pk"])],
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
