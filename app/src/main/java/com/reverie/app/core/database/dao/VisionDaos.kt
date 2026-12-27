package com.reverie.app.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.reverie.app.core.database.entity.VisionBoardEntity
import com.reverie.app.core.database.entity.VisionSlideEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VisionBoardDao {
    @Query("SELECT * FROM vision_boards ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<VisionBoardEntity>>

    @Query("SELECT * FROM vision_boards WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<VisionBoardEntity?>

    @Upsert
    suspend fun upsert(board: VisionBoardEntity): Long

    @Delete
    suspend fun delete(board: VisionBoardEntity)
}

@Dao
interface VisionSlideDao {
    @Query("SELECT * FROM vision_slides WHERE boardId = :boardId ORDER BY sortOrder ASC, id ASC")
    fun observeByBoard(boardId: Long): Flow<List<VisionSlideEntity>>

    @Upsert
    suspend fun upsert(slide: VisionSlideEntity): Long

    @Delete
    suspend fun delete(slide: VisionSlideEntity)
}
