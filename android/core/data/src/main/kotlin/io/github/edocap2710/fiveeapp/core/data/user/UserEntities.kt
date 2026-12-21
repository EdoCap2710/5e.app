package io.github.edocap2710.fiveeapp.core.data.user

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/*
 * Room entities of the user database. Entries are referenced by their stable `entry.id` string
 * (contract §2.3), never by the content database's `pk`, and there is deliberately no foreign key
 * into the content database: it is a different file that is replaced on updates, and an id that no
 * longer exists there must stay in the user's lists (shown as unavailable).
 */

/** An entry the user starred. */
@Entity(tableName = "favorite")
data class FavoriteEntity(
    @PrimaryKey @ColumnInfo(name = "entry_id") val entryId: String,
    /** Epoch milliseconds. */
    @ColumnInfo(name = "added_at") val addedAt: Long,
)

/** A user-named list of entries. */
@Entity(tableName = "collection")
data class CollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Position of the collection in the list of collections, 0-based. */
    val position: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

/** An entry in a collection; one row per entry and collection. */
@Entity(
    tableName = "collection_item",
    primaryKeys = ["collection_id", "entry_id"],
    foreignKeys = [
        ForeignKey(
            entity = CollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collection_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["entry_id"])],
)
data class CollectionItemEntity(
    @ColumnInfo(name = "collection_id") val collectionId: Long,
    @ColumnInfo(name = "entry_id") val entryId: String,
    /** Position of the entry inside its collection, 0-based. */
    val position: Int,
    val note: String?,
    @ColumnInfo(name = "added_at") val addedAt: Long,
)

/**
 * A player character. [document] is the JSON of the character's decision log with the names of the
 * entries it refers to (`CharacterDocument`, versioned); the sheet is always recomputed from it.
 */
@Entity(tableName = "character")
data class CharacterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val document: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

/** The picture of a character, as a JPEG the app made; it goes with the character. */
@Entity(
    tableName = "character_portrait",
    foreignKeys = [
        ForeignKey(
            entity = CharacterEntity::class,
            parentColumns = ["id"],
            childColumns = ["character_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
class CharacterPortraitEntity(
    @PrimaryKey @ColumnInfo(name = "character_id") val characterId: Long,
    val image: ByteArray,
    @ColumnInfo(name = "changed_at") val changedAt: Long,
)

/** Which characters have a portrait, without the pictures. */
data class CharacterPortraitRow(
    @ColumnInfo(name = "character_id") val characterId: Long,
    @ColumnInfo(name = "changed_at") val changedAt: Long,
)

/** A collection with its number of items, for the list of collections. */
data class CollectionRow(
    val id: Long,
    val name: String,
    val position: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val itemCount: Int,
)
