package com.parth.reverie.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.parth.reverie.core.database.entity.DailyProgressEntity
import com.parth.reverie.core.database.entity.RitualEntity
import com.parth.reverie.core.database.entity.RitualEntryEntity
import com.parth.reverie.core.database.entity.RitualSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RitualDao {
    @Query("SELECT * FROM rituals ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<RitualEntity>>

    @Query("SELECT * FROM rituals WHERE isEnabled = 1 ORDER BY sortOrder ASC, id ASC")
    fun observeEnabled(): Flow<List<RitualEntity>>

    @Query("SELECT * FROM rituals WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<RitualEntity?>

    @Query("SELECT * FROM rituals WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): RitualEntity?

    @Query("SELECT * FROM rituals WHERE isEnabled = 1")
    suspend fun getEnabledOnce(): List<RitualEntity>

    @Query("SELECT COUNT(*) FROM rituals WHERE ritualType = :ritualType")
    suspend fun countByType(ritualType: String): Int

    @Query("SELECT COUNT(*) FROM rituals")
    suspend fun countAll(): Int

    @Upsert
    suspend fun upsert(ritual: RitualEntity): Long

    @Query("UPDATE rituals SET isEnabled = :enabled, updatedAtEpochMs = :updatedAt WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean, updatedAt: Long)

    @Query("UPDATE rituals SET affirmationText = :affirmation, updatedAtEpochMs = :updatedAt WHERE id = :id")
    suspend fun updateAffirmation(id: Long, affirmation: String, updatedAt: Long)

    @Query(
        "UPDATE rituals SET reminderEnabled = :enabled, reminderTimesCsv = :reminderTimesCsv, " +
            "scheduleDaysMask = :daysMask, updatedAtEpochMs = :updatedAt WHERE id = :id",
    )
    suspend fun updateReminderConfig(
        id: Long,
        enabled: Boolean,
        reminderTimesCsv: String,
        daysMask: Int,
        updatedAt: Long,
    )

    @Query("DELETE FROM rituals WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Delete
    suspend fun delete(ritual: RitualEntity)
}

@Dao
interface RitualSessionDao {
    @Query("SELECT * FROM ritual_sessions WHERE dateIso = :dateIso ORDER BY ritualId ASC, sessionIndex ASC, id ASC")
    fun observeByDate(dateIso: String): Flow<List<RitualSessionEntity>>

    @Query("SELECT * FROM ritual_sessions WHERE ritualId = :ritualId ORDER BY dateIso DESC, sessionIndex ASC, id DESC")
    fun observeByRitual(ritualId: Long): Flow<List<RitualSessionEntity>>

    @Query(
        "SELECT * FROM ritual_sessions " +
            "WHERE ritualId = :ritualId AND dateIso = :dateIso AND sessionIndex = :sessionIndex LIMIT 1",
    )
    fun observeSession(ritualId: Long, dateIso: String, sessionIndex: Int): Flow<RitualSessionEntity?>

    @Query(
        "SELECT * FROM ritual_sessions " +
            "WHERE ritualId = :ritualId AND dateIso = :dateIso AND sessionIndex = :sessionIndex LIMIT 1",
    )
    suspend fun getSession(ritualId: Long, dateIso: String, sessionIndex: Int): RitualSessionEntity?

    @Query("SELECT * FROM ritual_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getById(sessionId: Long): RitualSessionEntity?

    @Query("SELECT * FROM ritual_sessions ORDER BY dateIso DESC, id DESC")
    suspend fun getAllOnce(): List<RitualSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: RitualSessionEntity): Long

    @Upsert
    suspend fun upsert(session: RitualSessionEntity): Long

    @Query("UPDATE ritual_sessions SET draftText = :draftText, updatedAtEpochMs = :updatedAt WHERE id = :sessionId")
    suspend fun updateDraft(sessionId: Long, draftText: String, updatedAt: Long)

    @Query("UPDATE ritual_sessions SET status = :status, updatedAtEpochMs = :updatedAt WHERE id = :sessionId")
    suspend fun updateStatus(sessionId: Long, status: String, updatedAt: Long)

    @Query(
        "UPDATE ritual_sessions SET affirmationSnapshot = :affirmation, updatedAtEpochMs = :updatedAt " +
            "WHERE id = :sessionId",
    )
    suspend fun updateAffirmationSnapshot(sessionId: Long, affirmation: String, updatedAt: Long)

    @Transaction
    suspend fun recordRepetitionAndMaybeComplete(
        sessionId: Long,
        entryDao: RitualEntryDao,
        promptText: String,
        responseText: String,
        nowEpochMs: Long,
    ): RitualSessionEntity? {
        val current = getById(sessionId) ?: return null
        val nextRepNumber = (current.completedRepetitions + 1).coerceAtMost(current.targetRepetitions)
        entryDao.insert(
            RitualEntryEntity(
                sessionId = sessionId,
                promptText = promptText,
                responseText = responseText,
                repetitionNumber = nextRepNumber,
                createdAtEpochMs = nowEpochMs,
            ),
        )
        val isComplete = nextRepNumber >= current.targetRepetitions
        val updated = current.copy(
            completedRepetitions = nextRepNumber,
            status = if (isComplete) "COMPLETED" else "IN_PROGRESS",
            draftText = "",
            startedAtEpochMs = current.startedAtEpochMs ?: nowEpochMs,
            completedAtEpochMs = if (isComplete) nowEpochMs else current.completedAtEpochMs,
            updatedAtEpochMs = nowEpochMs,
        )
        upsert(updated)
        return updated
    }
}

@Dao
interface RitualEntryDao {
    @Query("SELECT * FROM ritual_entries WHERE sessionId = :sessionId ORDER BY repetitionNumber ASC, createdAtEpochMs ASC")
    fun observeBySession(sessionId: Long): Flow<List<RitualEntryEntity>>

    @Query("SELECT * FROM ritual_entries ORDER BY createdAtEpochMs ASC")
    suspend fun getAllOnce(): List<RitualEntryEntity>

    @Query(
        "SELECT e.* FROM ritual_entries e " +
            "INNER JOIN ritual_sessions s ON e.sessionId = s.id " +
            "WHERE s.ritualId = :ritualId " +
            "ORDER BY s.dateIso DESC, s.sessionIndex ASC, e.repetitionNumber ASC",
    )
    fun observeByRitual(ritualId: Long): Flow<List<RitualEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: RitualEntryEntity): Long
}

@Dao
interface DailyProgressDao {
    @Query("SELECT * FROM daily_progress WHERE dateIso = :dateIso LIMIT 1")
    fun observeByDate(dateIso: String): Flow<DailyProgressEntity?>

    @Query("SELECT * FROM daily_progress ORDER BY dateIso DESC")
    fun observeAll(): Flow<List<DailyProgressEntity>>

    @Query("SELECT * FROM daily_progress WHERE dateIso = :dateIso LIMIT 1")
    suspend fun getByDate(dateIso: String): DailyProgressEntity?

    @Upsert
    suspend fun upsert(progress: DailyProgressEntity)
}
