package com.parth.reverie.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "sync_queue",
    indices = [
        Index(value = ["entityType", "entityId"], unique = true),
        Index(value = ["status"]),
        Index(value = ["nextRetryAtEpochMs"]),
    ],
)
data class SyncQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val entityType: String,
    val entityId: String,
    val operation: String = "UPSERT",
    val payloadJson: String = "{}",
    val updatedAtEpochMs: Long,
    val version: Int = 1,
    val status: String = "PENDING",
    val retryCount: Int = 0,
    val nextRetryAtEpochMs: Long = 0L,
    val lastError: String? = null,
)
