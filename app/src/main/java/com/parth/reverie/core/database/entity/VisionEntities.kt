package com.parth.reverie.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "vision_boards")
data class VisionBoardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val coverImagePath: String? = null,
    val slideDurationSeconds: Int = 8,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val backgroundMusicPath: String? = null,
    val backgroundMusicTitle: String = "",
    val backgroundMusicEnabled: Boolean = false,
    val backgroundMusicVolume: Float = 0.6f,
    val repeatEnabled: Boolean = false,
)

@Entity(
    tableName = "vision_slides",
    foreignKeys = [
        ForeignKey(
            entity = VisionBoardEntity::class,
            parentColumns = ["id"],
            childColumns = ["boardId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["boardId"])],
)
data class VisionSlideEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val boardId: Long,
    val imagePath: String? = null,
    val caption: String = "",
    val affirmationText: String = "",
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long,
    val thumbnailPath: String? = null,
    val durationSeconds: Int = 8,
    val voiceoverRecordingId: Long? = null,
    val updatedAtEpochMs: Long = 0L,
)
