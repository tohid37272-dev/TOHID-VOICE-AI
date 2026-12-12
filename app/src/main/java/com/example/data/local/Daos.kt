package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GenerationHistoryDao {
    @Query("SELECT * FROM generation_history ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<GenerationHistoryEntity>>

    @Query("SELECT * FROM generation_history WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): GenerationHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: GenerationHistoryEntity)

    @Query("UPDATE generation_history SET title = :newTitle WHERE id = :id")
    suspend fun rename(id: String, newTitle: String)

    @Query("DELETE FROM generation_history WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM generation_history")
    suspend fun deleteAll()
}

@Dao
interface SavedVoiceDao {
    @Query("SELECT * FROM saved_voices ORDER BY isCloned DESC, createdAt DESC")
    fun observeAll(): Flow<List<SavedVoiceEntity>>

    @Query("SELECT * FROM saved_voices WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SavedVoiceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<SavedVoiceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SavedVoiceEntity)

    @Query("DELETE FROM saved_voices WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM saved_voices WHERE isCloned = 0")
    suspend fun clearNonClonedCatalog()

    @Query("DELETE FROM saved_voices WHERE isCloned = 1")
    suspend fun deleteAllClonedVoices()
}
