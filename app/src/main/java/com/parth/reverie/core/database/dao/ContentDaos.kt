package com.parth.reverie.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.parth.reverie.core.database.entity.AffirmationEntity
import com.parth.reverie.core.database.entity.AudioRecordingEntity
import com.parth.reverie.core.database.entity.CapsuleReplyEntity
import com.parth.reverie.core.database.entity.FutureCapsuleEntity
import com.parth.reverie.core.database.entity.JournalEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface JournalEntryDao {
    @Query(
        "SELECT * FROM journal_entries " +
            "WHERE isDraft = 0 " +
            "ORDER BY isPinned DESC, entryDateIso DESC, entryTime24h DESC, createdAtEpochMs DESC",
    )
    fun observeAll(): Flow<List<JournalEntryEntity>>

    @Query(
        "SELECT * FROM journal_entries " +
            "WHERE isDraft = 1 " +
            "ORDER BY updatedAtEpochMs DESC",
    )
    fun observeDrafts(): Flow<List<JournalEntryEntity>>

    @Query(
        "SELECT * FROM journal_entries " +
            "WHERE isDraft = 0 AND category = :category " +
            "ORDER BY isPinned DESC, entryDateIso DESC, entryTime24h DESC, createdAtEpochMs DESC",
    )
    fun observeByCategory(category: String): Flow<List<JournalEntryEntity>>

    @Query(
        "SELECT * FROM journal_entries " +
            "WHERE isDraft = 0 AND entryDateIso = :dateIso " +
            "ORDER BY entryTime24h DESC, createdAtEpochMs DESC",
    )
    fun observeByDate(dateIso: String): Flow<List<JournalEntryEntity>>

    @Query(
        "SELECT * FROM journal_entries " +
            "WHERE isDraft = 0 AND entryDateIso BETWEEN :startDateIso AND :endDateIso " +
            "ORDER BY entryDateIso DESC, entryTime24h DESC, createdAtEpochMs DESC",
    )
    fun observeByDateRange(startDateIso: String, endDateIso: String): Flow<List<JournalEntryEntity>>

    @Query(
        "SELECT * FROM journal_entries " +
            "WHERE isDraft = 0 " +
            "AND (:category IS NULL OR category = :category) " +
            "AND (:dateIso IS NULL OR entryDateIso = :dateIso) " +
            "AND (:emotion IS NULL OR (',' || emotionTagsCsv || ',') LIKE ('%,' || :emotion || ',%')) " +
            "AND (:query = '' OR title LIKE ('%' || :query || '%') " +
            "OR body LIKE ('%' || :query || '%') " +
            "OR notes LIKE ('%' || :query || '%') " +
            "OR wentWellPrompt LIKE ('%' || :query || '%') " +
            "OR tomorrowFocusPrompt LIKE ('%' || :query || '%') " +
            "OR COALESCE(angelNumber, '') LIKE ('%' || :query || '%')) " +
            "ORDER BY " +
            "CASE WHEN :sortNewest = 1 THEN entryDateIso END DESC, " +
            "CASE WHEN :sortNewest = 1 THEN entryTime24h END DESC, " +
            "CASE WHEN :sortNewest = 1 THEN createdAtEpochMs END DESC, " +
            "CASE WHEN :sortNewest = 0 THEN entryDateIso END ASC, " +
            "CASE WHEN :sortNewest = 0 THEN entryTime24h END ASC, " +
            "CASE WHEN :sortNewest = 0 THEN createdAtEpochMs END ASC",
    )
    fun searchFiltered(
        query: String,
        category: String?,
        emotion: String?,
        dateIso: String?,
        sortNewest: Boolean,
    ): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): JournalEntryEntity?

    @Query(
        "SELECT * FROM journal_entries " +
            "WHERE isDraft = 1 AND category = :category AND entryDateIso = :dateIso " +
            "ORDER BY updatedAtEpochMs DESC LIMIT 1",
    )
    suspend fun findDraftForCategoryAndDate(category: String, dateIso: String): JournalEntryEntity?

    @Upsert
    suspend fun upsert(entry: JournalEntryEntity): Long

    @Query("DELETE FROM journal_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Delete
    suspend fun delete(entry: JournalEntryEntity)
}

@Dao
interface FutureCapsuleDao {
    @Query(
        "SELECT * FROM future_capsules " +
            "ORDER BY CASE status " +
            "WHEN 'READY_TO_OPEN' THEN 0 " +
            "WHEN 'SEALED' THEN 1 " +
            "WHEN 'DRAFT' THEN 2 " +
            "ELSE 3 END, " +
            "unlockAtEpochMs ASC, id DESC",
    )
    fun observeAll(): Flow<List<FutureCapsuleEntity>>

    @Query("SELECT * FROM future_capsules WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<FutureCapsuleEntity?>

    @Query("SELECT * FROM future_capsules WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): FutureCapsuleEntity?

    @Query("SELECT * FROM future_capsules ORDER BY unlockAtEpochMs ASC")
    suspend fun getAllSnapshot(): List<FutureCapsuleEntity>

    @Query(
        "UPDATE future_capsules SET status = 'READY_TO_OPEN', updatedAtEpochMs = :nowEpochMs " +
            "WHERE status = 'SEALED' AND unlockAtEpochMs <= :nowEpochMs",
    )
    suspend fun markReadyIfDue(nowEpochMs: Long): Int

    @Query(
        "UPDATE future_capsules SET status = :status, openedAtEpochMs = :openedAtEpochMs, updatedAtEpochMs = :updatedAtEpochMs " +
            "WHERE id = :id",
    )
    suspend fun updateStatus(id: Long, status: String, openedAtEpochMs: Long?, updatedAtEpochMs: Long)

    @Query("UPDATE future_capsules SET notificationScheduled = :scheduled WHERE id = :id")
    suspend fun markNotificationScheduled(id: Long, scheduled: Boolean)

    @Query("UPDATE future_capsules SET notificationSentAtEpochMs = :sentAtEpochMs, notificationScheduled = 0 WHERE id = :id")
    suspend fun markNotificationSent(id: Long, sentAtEpochMs: Long)

    @Query("SELECT COUNT(*) FROM future_capsules WHERE voiceRecordingPath = :path")
    suspend fun countUsingVoicePath(path: String): Int

    @Upsert
    suspend fun upsert(capsule: FutureCapsuleEntity): Long

    @Query("DELETE FROM future_capsules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Delete
    suspend fun delete(capsule: FutureCapsuleEntity)
}

@Dao
interface CapsuleReplyDao {
    @Query("SELECT * FROM capsule_replies WHERE capsuleId = :capsuleId ORDER BY createdAtEpochMs ASC")
    fun observeByCapsule(capsuleId: Long): Flow<List<CapsuleReplyEntity>>

    @Query("SELECT COUNT(*) FROM capsule_replies WHERE capsuleId = :capsuleId")
    suspend fun countByCapsule(capsuleId: Long): Int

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
