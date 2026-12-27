package com.reverie.app.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.reverie.app.core.database.entity.AffirmationEntity
import com.reverie.app.core.database.entity.AudioRecordingEntity
import com.reverie.app.core.database.entity.CapsuleReplyEntity
import com.reverie.app.core.database.entity.FutureCapsuleEntity
import com.reverie.app.core.database.entity.JournalEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface JournalEntryDao {
    @Query("SELECT * FROM journal_entries ORDER BY isPinned DESC, createdAtEpochMs DESC")
    fun observeAll(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries WHERE category = :category ORDER BY createdAtEpochMs DESC")
    fun observeByCategory(category: String): Flow<List<JournalEntryEntity>>

    @Upsert
    suspend fun upsert(entry: JournalEntryEntity): Long

    @Delete
    suspend fun delete(entry: JournalEntryEntity)
}

@Dao
interface FutureCapsuleDao {
    @Query("SELECT * FROM future_capsules ORDER BY unlockAtEpochMs ASC")
    fun observeAll(): Flow<List<FutureCapsuleEntity>>

    @Upsert
    suspend fun upsert(capsule: FutureCapsuleEntity): Long

    @Delete
    suspend fun delete(capsule: FutureCapsuleEntity)
}

@Dao
interface CapsuleReplyDao {
    @Query("SELECT * FROM capsule_replies WHERE capsuleId = :capsuleId ORDER BY createdAtEpochMs ASC")
    fun observeByCapsule(capsuleId: Long): Flow<List<CapsuleReplyEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reply: CapsuleReplyEntity): Long
}

@Dao
interface AffirmationDao {
    @Query("SELECT * FROM affirmations ORDER BY isFavorite DESC, id ASC")
    fun observeAll(): Flow<List<AffirmationEntity>>

    @Query("SELECT * FROM affirmations WHERE category = :category ORDER BY id ASC")
    fun observeByCategory(category: String): Flow<List<AffirmationEntity>>

    @Query("SELECT COUNT(*) FROM affirmations")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(affirmations: List<AffirmationEntity>)

    @Query("UPDATE affirmations SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: Long, isFavorite: Boolean)

    @Query("UPDATE affirmations SET text = :text, category = :category WHERE id = :id AND isCustom = 1")
    suspend fun updateCustom(id: Long, text: String, category: String)

    @Query("DELETE FROM affirmations WHERE id = :id AND isCustom = 1")
    suspend fun deleteCustomById(id: Long)

    @Upsert
    suspend fun upsert(affirmation: AffirmationEntity): Long

    @Delete
    suspend fun delete(affirmation: AffirmationEntity)
}

@Dao
interface AudioRecordingDao {
    @Query(
        "SELECT * FROM audio_recordings " +
            "WHERE linkedEntityType = :entityType AND linkedEntityId = :entityId " +
            "ORDER BY createdAtEpochMs DESC",
    )
    fun observeForEntity(entityType: String, entityId: Long): Flow<List<AudioRecordingEntity>>

    @Query("SELECT * FROM audio_recordings WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AudioRecordingEntity?

    @Query("SELECT * FROM audio_recordings WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<AudioRecordingEntity>

    @Query("SELECT COUNT(*) FROM audio_recordings WHERE filePath = :path")
    suspend fun countUsingFilePath(path: String): Int

    @Query("DELETE FROM audio_recordings WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Upsert
    suspend fun upsert(recording: AudioRecordingEntity): Long

    @Delete
    suspend fun delete(recording: AudioRecordingEntity)
}
