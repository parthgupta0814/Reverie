package com.parth.reverie.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "rituals")
data class RitualEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val scheduledTimeOfDay: String = "MORNING",
    val durationMinutes: Int = 5,
    val isEnabled: Boolean = true,
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val ritualType: String = "CUSTOM",
    val promptText: String = "",
    val affirmationText: String = "",
    val repetitionsPerSession: Int = 3,
    val sessionsPerDay: Int = 1,
    val sessionNamesCsv: String = "Session 1",
    val sessionRepetitionsCsv: String = "",
    val scheduleDaysMask: Int = 127,
    val reminderEnabled: Boolean = false,
    val reminderTimesCsv: String = "",
    val startDateIso: String = "",
    val endDateIso: String? = null,
)

@Entity(
    tableName = "ritual_sessions",
    foreignKeys = [
        ForeignKey(
            entity = RitualEntity::class,
            parentColumns = ["id"],
            childColumns = ["ritualId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["ritualId"]),
        Index(value = ["dateIso"]),
    ],
)
data class RitualSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ritualId: Long,
    val dateIso: String,
    val status: String = "PENDING",
    val startedAtEpochMs: Long? = null,
    val completedAtEpochMs: Long? = null,
    val durationSeconds: Int = 0,
    val sessionIndex: Int = 0,
    val sessionName: String = "Session 1",
    val targetRepetitions: Int = 1,
    val completedRepetitions: Int = 0,
    val affirmationSnapshot: String = "",
    val draftText: String = "",
    val updatedAtEpochMs: Long = 0L,
)

@Entity(
    tableName = "ritual_entries",
    foreignKeys = [
        ForeignKey(
            entity = RitualSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["sessionId"])],
)
data class RitualEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val promptText: String,
    val responseText: String,
    val moodTag: String? = null,
    val createdAtEpochMs: Long,
    val repetitionNumber: Int = 1,
)

@Entity(tableName = "daily_progress")
data class DailyProgressEntity(
    @PrimaryKey val dateIso: String,
    val completedRitualsCount: Int = 0,
    val totalRitualsCount: Int = 0,
    val intentionText: String = "",
    val mindfulMinutes: Int = 0,
    val updatedAtEpochMs: Long,
)
