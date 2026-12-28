package com.parth.reverie.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.parth.reverie.core.database.entity.SyncQueueEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncQueueDao {
    @Query("SELECT COUNT(*) FROM sync_queue WHERE status = 'PENDING' OR status = 'FAILED'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM sync_queue WHERE (status = 'PENDING' OR status = 'FAILED') AND nextRetryAtEpochMs <= :nowEpochMs ORDER BY updatedAtEpochMs ASC LIMIT :limit")
    suspend fun getDueItems(nowEpochMs: Long, limit: Int = 50): List<SyncQueueEntity>

    @Query("SELECT * FROM sync_queue ORDER BY updatedAtEpochMs ASC")
    suspend fun getAll(): List<SyncQueueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: SyncQueueEntity): Long

    @Query("DELETE FROM sync_queue WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM sync_queue WHERE entityType = :entityType AND entityId = :entityId")
    suspend fun deleteByKey(entityType: String, entityId: String)

    @Query(
        "UPDATE sync_queue SET status = 'FAILED', retryCount = :retryCount, nextRetryAtEpochMs = :nextRetryAtEpochMs, lastError = :error " +
            "WHERE id = :id",
    )
    suspend fun markFailed(id: Long, retryCount: Int, nextRetryAtEpochMs: Long, error: String?)

    @Query("DELETE FROM sync_queue")
    suspend fun clearAll()
}
