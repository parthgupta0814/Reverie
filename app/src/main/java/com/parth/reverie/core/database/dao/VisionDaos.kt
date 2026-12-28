package com.parth.reverie.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.parth.reverie.core.database.entity.VisionBoardEntity
import com.parth.reverie.core.database.entity.VisionSlideEntity
import kotlinx.coroutines.flow.Flow

data class VisionBoardWithSlideCount(
    val id: Long,
    val title: String,
    val description: String,
    val coverImagePath: String?,
    val slideDurationSeconds: Int,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val backgroundMusicPath: String?,
    val backgroundMusicTitle: String,
    val backgroundMusicEnabled: Boolean,
    val backgroundMusicVolume: Float,
    val repeatEnabled: Boolean,
    val slideCount: Int,
)

@Dao
interface VisionBoardDao {
    @Query("SELECT * FROM vision_boards ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<VisionBoardEntity>>

    @Query(
        "SELECT b.*, " +
            "(SELECT COUNT(*) FROM vision_slides s WHERE s.boardId = b.id) AS slideCount " +
            "FROM vision_boards b ORDER BY b.updatedAtEpochMs DESC",
    )
    fun observeAllWithCounts(): Flow<List<VisionBoardWithSlideCount>>

    @Query("SELECT * FROM vision_boards WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<VisionBoardEntity?>

    @Query("SELECT * FROM vision_boards WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): VisionBoardEntity?

    @Query("SELECT COUNT(*) FROM vision_boards WHERE coverImagePath = :path")
    suspend fun countBoardsUsingCover(path: String): Int

    @Query("SELECT COUNT(*) FROM vision_boards WHERE backgroundMusicPath = :path")
    suspend fun countBoardsUsingMusic(path: String): Int

    @Query("UPDATE vision_boards SET coverImagePath = :coverPath, updatedAtEpochMs = :updatedAt WHERE id = :boardId")
    suspend fun updateCoverImage(boardId: Long, coverPath: String?, updatedAt: Long)

    @Query(
        "UPDATE vision_boards SET backgroundMusicPath = :musicPath, backgroundMusicTitle = :musicTitle, " +
            "backgroundMusicEnabled = :enabled, backgroundMusicVolume = :volume, updatedAtEpochMs = :updatedAt " +
            "WHERE id = :boardId",
    )
    suspend fun updateBackgroundMusic(
        boardId: Long,
        musicPath: String?,
        musicTitle: String,
        enabled: Boolean,
        volume: Float,
        updatedAt: Long,
    )

    @Query("UPDATE vision_boards SET repeatEnabled = :repeatEnabled, updatedAtEpochMs = :updatedAt WHERE id = :boardId")
    suspend fun updateRepeatEnabled(boardId: Long, repeatEnabled: Boolean, updatedAt: Long)

    @Query("UPDATE vision_boards SET updatedAtEpochMs = :updatedAt WHERE id = :boardId")
    suspend fun touchBoard(boardId: Long, updatedAt: Long)

    @Query("DELETE FROM vision_boards WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Upsert
    suspend fun upsert(board: VisionBoardEntity): Long

    @Delete
    suspend fun delete(board: VisionBoardEntity)
}

@Dao
interface VisionSlideDao {
    @Query("SELECT * FROM vision_slides WHERE boardId = :boardId ORDER BY sortOrder ASC, id ASC")
    fun observeByBoard(boardId: Long): Flow<List<VisionSlideEntity>>

    @Query("SELECT * FROM vision_slides WHERE boardId = :boardId ORDER BY sortOrder ASC, id ASC")
    suspend fun getByBoardOnce(boardId: Long): List<VisionSlideEntity>

    @Query("SELECT * FROM vision_slides WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<VisionSlideEntity?>

    @Query("SELECT * FROM vision_slides WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): VisionSlideEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM vision_slides WHERE boardId = :boardId")
    suspend fun nextSortOrder(boardId: Long): Int

    @Query("SELECT COUNT(*) FROM vision_slides WHERE imagePath = :path OR thumbnailPath = :path")
    suspend fun countSlidesUsingImage(path: String): Int

    @Query("SELECT COUNT(*) FROM vision_slides WHERE voiceoverRecordingId = :recordingId")
    suspend fun countSlidesUsingRecording(recordingId: Long): Int

    @Query("UPDATE vision_slides SET sortOrder = :sortOrder, updatedAtEpochMs = :updatedAt WHERE id = :slideId")
    suspend fun updateSortOrder(slideId: Long, sortOrder: Int, updatedAt: Long)

    @Query("UPDATE vision_slides SET voiceoverRecordingId = :recordingId, updatedAtEpochMs = :updatedAt WHERE id = :slideId")
    suspend fun updateVoiceoverRecordingId(slideId: Long, recordingId: Long?, updatedAt: Long)

    @Transaction
    suspend fun reorderSlides(orderedSlideIds: List<Long>, updatedAt: Long) {
        orderedSlideIds.forEachIndexed { index, id ->
            updateSortOrder(id, index, updatedAt)
        }
    }

    @Query("DELETE FROM vision_slides WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Upsert
    suspend fun upsert(slide: VisionSlideEntity): Long

    @Delete
    suspend fun delete(slide: VisionSlideEntity)
}
