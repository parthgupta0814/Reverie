package com.reverie.app.core.database.entity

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
    val slideDurationSeconds: Int = 5,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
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
)
