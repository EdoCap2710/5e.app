package io.github.edocap2710.fiveeapp.core.data.user

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

/** Queries of the characters in the user database. */
@Dao
interface CharacterDao {
    /** Most recently changed first. */
    @Query("SELECT * FROM character ORDER BY updated_at DESC, id DESC")
    fun observeAll(): Flow<List<CharacterEntity>>

    @Query("SELECT * FROM character WHERE id = :id")
    fun observe(id: Long): Flow<CharacterEntity?>

    @Query("SELECT * FROM character WHERE id = :id")
    suspend fun get(id: Long): CharacterEntity?

    /** Inserts a new character, or puts back a deleted one with its id. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(character: CharacterEntity): Long

    @Query("UPDATE character SET name = :name, document = :document, updated_at = :now WHERE id = :id")
    suspend fun update(
        id: Long,
        name: String,
        document: String,
        now: Long,
    )

    @Query("UPDATE character SET name = :name, updated_at = :now WHERE id = :id")
    suspend fun rename(
        id: Long,
        name: String,
        now: Long,
    )

    @Query("DELETE FROM character WHERE id = :id")
    suspend fun delete(id: Long)
}
