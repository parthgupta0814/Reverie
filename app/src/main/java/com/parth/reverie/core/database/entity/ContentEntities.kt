package com.parth.reverie.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "journal_entries",
    indices = [
        Index(value = ["category"]),
        Index(value = ["createdAtEpochMs"]),
        Index(value = ["entryDateIso"]),
        Index(value = ["isDraft"]),
        Index(value = ["angelNumber"]),
    ],
)
data class JournalEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val category: String,
    val title: String = "",
    val body: String,
    val moodTag: String? = null,
    val angelNumber: String? = null,
    val wentWellPrompt: String = "",
    val tomorrowFocusPrompt: String = "",
    val notes: String = "",
    val entryDateIso: String = "",
    val entryTime24h: String = "09:00",
    val emotionTagsCsv: String = "",
    val isPinned: Boolean = false,
    val isDraft: Boolean = false,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Entity(
    tableName = "future_capsules",
    indices = [
        Index(value = ["unlockAtEpochMs"]),
        Index(value = ["status"]),
    ],
)
data class FutureCapsuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val lifeNowText: String = "",
    val goalsText: String = "",
    val body: String,
    val presetType: String = "DAYS_30",
    val unlockAtEpochMs: Long,
    val status: String = "DRAFT",
    val voiceRecordingPath: String? = null,
    val voiceRecordingDurationMs: Long = 0L,
    val openingZoneId: String = "",
    val sealedAtEpochMs: Long? = null,
    val notificationScheduled: Boolean = false,
    val notificationSentAtEpochMs: Long? = null,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long = 0L,
    val openedAtEpochMs: Long? = null,
)

@Entity(
    tableName = "capsule_replies",
    foreignKeys = [
        ForeignKey(
            entity = FutureCapsuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["capsuleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["capsuleId"])],
)
data class CapsuleReplyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val capsuleId: Long,
    val body: String,
    val createdAtEpochMs: Long,
)

@Entity(
    tableName = "affirmations",
    indices = [
        Index(value = ["category"]),
        Index(value = ["isFavorite"]),
    ],
)
data class AffirmationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val text: String,
    val category: String,
    val isFavorite: Boolean = false,
    val isCustom: Boolean = false,
    val createdAtEpochMs: Long,
)

@Entity(
    tableName = "audio_recordings",
    indices = [Index(value = ["linkedEntityType", "linkedEntityId"])],
)
data class AudioRecordingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val filePath: String,
    val durationMs: Long,
    val title: String = "",
    val linkedEntityType: String,
    val linkedEntityId: Long,
    val createdAtEpochMs: Long,
)
