package com.parth.reverie.data.repositories

import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.core.database.dao.AudioRecordingDao
import com.parth.reverie.core.database.dao.VisionBoardDao
import com.parth.reverie.core.database.dao.VisionBoardWithSlideCount
import com.parth.reverie.core.database.dao.VisionSlideDao
import com.parth.reverie.core.database.entity.AudioRecordingEntity
import com.parth.reverie.core.database.entity.VisionBoardEntity
import com.parth.reverie.core.database.entity.VisionSlideEntity
import com.parth.reverie.core.storage.LocalStorageManager
import com.parth.reverie.domain.models.AudioRecording
import com.parth.reverie.domain.models.MindMovieSlideItem
import com.parth.reverie.domain.models.VisionBoard
import com.parth.reverie.domain.models.VisionBoardDetail
import com.parth.reverie.domain.models.VisionSlide
import com.parth.reverie.domain.repositories.VisionBoardRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

fun VisionBoardWithSlideCount.toDomain(): VisionBoard = VisionBoard(
    id = id,
    title = title,
    description = description,
    coverImagePath = coverImagePath,
    slideDurationSeconds = slideDurationSeconds,
    backgroundMusicPath = backgroundMusicPath,
    backgroundMusicTitle = backgroundMusicTitle,
    backgroundMusicEnabled = backgroundMusicEnabled,
    backgroundMusicVolume = backgroundMusicVolume,
    repeatEnabled = repeatEnabled,
    slideCount = slideCount,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
)

fun VisionBoardEntity.toDomain(slideCount: Int = 0): VisionBoard = VisionBoard(
    id = id,
    title = title,
    description = description,
    coverImagePath = coverImagePath,
    slideDurationSeconds = slideDurationSeconds,
    backgroundMusicPath = backgroundMusicPath,
    backgroundMusicTitle = backgroundMusicTitle,
    backgroundMusicEnabled = backgroundMusicEnabled,
    backgroundMusicVolume = backgroundMusicVolume,
    repeatEnabled = repeatEnabled,
    slideCount = slideCount,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
)

fun VisionSlideEntity.toDomain(): VisionSlide = VisionSlide(
    id = id,
    boardId = boardId,
    imagePath = imagePath,
    thumbnailPath = thumbnailPath,
    caption = caption,
    affirmationText = affirmationText,
    sortOrder = sortOrder,
    durationSeconds = durationSeconds,
    voiceoverRecordingId = voiceoverRecordingId,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
)

fun AudioRecordingEntity.toDomain(): AudioRecording = AudioRecording(
    id = id,
    filePath = filePath,
    durationMs = durationMs,
    title = title,
    linkedEntityType = linkedEntityType,
    linkedEntityId = linkedEntityId,
    createdAtEpochMs = createdAtEpochMs,
)

@Singleton
class VisionBoardRepositoryImpl @Inject constructor(
    private val boardDao: VisionBoardDao,
    private val slideDao: VisionSlideDao,
    private val audioRecordingDao: AudioRecordingDao,
    private val storageManager: LocalStorageManager,
    private val timeProvider: TimeProvider,
    private val syncBoundary: com.parth.reverie.data.remote.SyncBoundary,
) : VisionBoardRepository {
    constructor(
        boardDao: VisionBoardDao,
        slideDao: VisionSlideDao,
        audioRecordingDao: AudioRecordingDao,
        storageManager: LocalStorageManager,
        timeProvider: TimeProvider,
    ) : this(
        boardDao,
        slideDao,
        audioRecordingDao,
        storageManager,
        timeProvider,
        com.parth.reverie.data.remote.NoOpSyncBoundary(),
    )

    override fun observeBoards(): Flow<List<VisionBoard>> =
        boardDao.observeAllWithCounts().map { list -> list.map { it.toDomain() } }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeBoardDetail(boardId: Long): Flow<VisionBoardDetail?> =
        combine(
            boardDao.observeById(boardId),
            slideDao.observeByBoard(boardId),
        ) { board, slides ->
            board to slides
        }.flatMapLatest { (board, slides) ->
            if (board == null) {
                flowOf(null)
            } else {
                val recordingIds = slides.mapNotNull { it.voiceoverRecordingId }.distinct()
                val recordings = if (recordingIds.isEmpty()) {
                    emptyMap()
                } else {
                    audioRecordingDao.getByIds(recordingIds).associateBy { it.id }
                }
                val items = slides.map { slide ->
                    MindMovieSlideItem(
                        slide = slide.toDomain(),
                        voiceover = slide.voiceoverRecordingId?.let { recordings[it]?.toDomain() },
                    )
                }
                flowOf(
                    VisionBoardDetail(
                        board = board.toDomain(slideCount = slides.size),
                        slides = items,
                    ),
                )
            }
        }

    override suspend fun getBoardById(boardId: Long): VisionBoard? {
        val entity = boardDao.getById(boardId) ?: return null
        val slides = slideDao.getByBoardOnce(boardId)
        return entity.toDomain(slideCount = slides.size)
    }

    override suspend fun createBoard(title: String, description: String): Long {
        val now = timeProvider.nowEpochMs()
        val id = boardDao.upsert(
            VisionBoardEntity(
                title = title.trim(),
                description = description.trim(),
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            ),
        )
        syncBoundary.notifyDataChanged()
        return id
    }

    override suspend fun updateBoard(board: VisionBoard) {
        val existing = boardDao.getById(board.id) ?: return
        val now = timeProvider.nowEpochMs()
        boardDao.upsert(
            existing.copy(
                title = board.title.trim(),
                description = board.description.trim(),
                coverImagePath = board.coverImagePath,
                slideDurationSeconds = board.slideDurationSeconds,
                repeatEnabled = board.repeatEnabled,
                updatedAtEpochMs = now,
            ),
        )
        syncBoundary.notifyDataChanged()
    }

    override suspend fun duplicateBoard(boardId: Long): Long? {
        val original = boardDao.getById(boardId) ?: return null
        val originalSlides = slideDao.getByBoardOnce(boardId)
        val now = timeProvider.nowEpochMs()

        val newBoardId = boardDao.upsert(
            original.copy(
                id = 0L,
                title = "${original.title} (Copy)",
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            ),
        )

        originalSlides.forEachIndexed { idx, slide ->
            slideDao.upsert(
                slide.copy(
                    id = 0L,
                    boardId = newBoardId,
                    sortOrder = idx,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now,
                ),
            )
        }
        syncBoundary.notifyDataChanged()
        return newBoardId
    }

    override suspend fun deleteBoard(boardId: Long) {
        val board = boardDao.getById(boardId) ?: return
        val slides = slideDao.getByBoardOnce(boardId)
        val imagePaths = (slides.flatMap { listOfNotNull(it.imagePath, it.thumbnailPath) } +
            listOfNotNull(board.coverImagePath)).distinct()
        val musicPath = board.backgroundMusicPath
        val recordingIds = slides.mapNotNull { it.voiceoverRecordingId }.distinct()

        // Delete board first (cascades slides); then clean up only unreferenced media files.
        boardDao.deleteById(boardId)

        imagePaths.forEach { deleteImageIfUnreferenced(it) }
        if (!musicPath.isNullOrBlank()) {
            deleteMusicIfUnreferenced(musicPath)
        }
        recordingIds.forEach { deleteRecordingIfUnreferenced(it) }
        syncBoundary.enqueueDeletion(com.parth.reverie.domain.models.SyncQueueRecord.TYPE_VISION_BOARD, boardId.toString())
    }

    override suspend fun updateBoardMusic(
        boardId: Long,
        musicPath: String?,
        musicTitle: String,
        enabled: Boolean,
        volume: Float,
    ) {
        val existing = boardDao.getById(boardId) ?: return
        val oldPath = existing.backgroundMusicPath
        boardDao.updateBackgroundMusic(
            boardId = boardId,
            musicPath = musicPath,
            musicTitle = musicTitle.trim(),
            enabled = enabled && !musicPath.isNullOrBlank(),
            volume = volume.coerceIn(0f, 1f),
            updatedAt = timeProvider.nowEpochMs(),
        )
        if (!oldPath.isNullOrBlank() && oldPath != musicPath) {
            deleteMusicIfUnreferenced(oldPath)
        }
    }

    override suspend fun updateBoardRepeat(boardId: Long, repeatEnabled: Boolean) {
        boardDao.updateRepeatEnabled(boardId, repeatEnabled, timeProvider.nowEpochMs())
    }

    override suspend fun addSlide(
        boardId: Long,
        imagePath: String?,
        thumbnailPath: String?,
        affirmationText: String,
        durationSeconds: Int,
    ): Long {
        val now = timeProvider.nowEpochMs()
        val sortOrder = slideDao.nextSortOrder(boardId)
        val id = slideDao.upsert(
            VisionSlideEntity(
                boardId = boardId,
                imagePath = imagePath,
                thumbnailPath = thumbnailPath,
                caption = "",
                affirmationText = affirmationText.trim(),
                sortOrder = sortOrder,
                durationSeconds = durationSeconds.coerceIn(4, 15),
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            ),
        )
        val board = boardDao.getById(boardId)
        if (board != null && board.coverImagePath.isNullOrBlank() && !imagePath.isNullOrBlank()) {
            boardDao.updateCoverImage(boardId, thumbnailPath ?: imagePath, now)
        } else {
            boardDao.touchBoard(boardId, now)
        }
        return id
    }

    override suspend fun updateSlide(
        slideId: Long,
        imagePath: String?,
        thumbnailPath: String?,
        affirmationText: String,
        caption: String,
        durationSeconds: Int,
    ) {
        val existing = slideDao.getById(slideId) ?: return
        val oldImage = existing.imagePath
        val oldThumb = existing.thumbnailPath
        val now = timeProvider.nowEpochMs()

        slideDao.upsert(
            existing.copy(
                imagePath = imagePath,
                thumbnailPath = thumbnailPath,
                affirmationText = affirmationText.trim(),
                caption = caption.trim(),
                durationSeconds = durationSeconds.coerceIn(4, 15),
                updatedAtEpochMs = now,
            ),
        )
        refreshBoardCoverIfNeeded(existing.boardId, oldImage, oldThumb, imagePath, thumbnailPath, now)
        boardDao.touchBoard(existing.boardId, now)

        if (!oldImage.isNullOrBlank() && oldImage != imagePath) {
            deleteImageIfUnreferenced(oldImage)
        }
        if (!oldThumb.isNullOrBlank() && oldThumb != thumbnailPath) {
            deleteImageIfUnreferenced(oldThumb)
        }
    }

    override suspend fun reorderSlides(boardId: Long, orderedSlideIds: List<Long>) {
        val now = timeProvider.nowEpochMs()
        slideDao.reorderSlides(orderedSlideIds, now)
        val firstSlide = slideDao.getByBoardOnce(boardId).firstOrNull()
        boardDao.updateCoverImage(boardId, firstSlide?.thumbnailPath ?: firstSlide?.imagePath, now)
    }

    override suspend fun deleteSlide(slideId: Long) {
        val existing = slideDao.getById(slideId) ?: return
        val now = timeProvider.nowEpochMs()
        val oldImage = existing.imagePath
        val oldThumb = existing.thumbnailPath
        val oldRecordingId = existing.voiceoverRecordingId

        slideDao.deleteById(slideId)

        val remaining = slideDao.getByBoardOnce(existing.boardId)
        val board = boardDao.getById(existing.boardId)
        if (board != null && (board.coverImagePath == oldImage || board.coverImagePath == oldThumb)) {
            val nextCover = remaining.firstOrNull()?.let { it.thumbnailPath ?: it.imagePath }
            boardDao.updateCoverImage(existing.boardId, nextCover, now)
        } else {
            boardDao.touchBoard(existing.boardId, now)
        }

        if (!oldImage.isNullOrBlank()) deleteImageIfUnreferenced(oldImage)
        if (!oldThumb.isNullOrBlank()) deleteImageIfUnreferenced(oldThumb)
        if (oldRecordingId != null) deleteRecordingIfUnreferenced(oldRecordingId)
    }

    override suspend fun attachVoiceover(
        slideId: Long,
        filePath: String,
        durationMs: Long,
        title: String,
    ): AudioRecording {
        val slide = slideDao.getById(slideId)
            ?: throw IllegalStateException("Slide $slideId not found")
        val oldRecordingId = slide.voiceoverRecordingId
        val now = timeProvider.nowEpochMs()

        val entity = AudioRecordingEntity(
            filePath = filePath,
            durationMs = durationMs.coerceAtLeast(0L),
            title = title.trim().ifBlank { "Voiceover" },
            linkedEntityType = AudioRecording.LINKED_TYPE_VISION_SLIDE,
            linkedEntityId = slideId,
            createdAtEpochMs = now,
        )
        val newId = audioRecordingDao.upsert(entity)
        slideDao.updateVoiceoverRecordingId(slideId, newId, now)
        boardDao.touchBoard(slide.boardId, now)

        if (oldRecordingId != null && oldRecordingId != newId) {
            deleteRecordingIfUnreferenced(oldRecordingId)
        }
        return entity.copy(id = newId).toDomain()
    }

    override suspend fun deleteVoiceover(slideId: Long) {
        val slide = slideDao.getById(slideId) ?: return
        val oldRecordingId = slide.voiceoverRecordingId ?: return
        val now = timeProvider.nowEpochMs()
        slideDao.updateVoiceoverRecordingId(slideId, null, now)
        boardDao.touchBoard(slide.boardId, now)
        deleteRecordingIfUnreferenced(oldRecordingId)
    }

    override suspend fun getRecordingById(recordingId: Long): AudioRecording? =
        audioRecordingDao.getById(recordingId)?.toDomain()

    private suspend fun refreshBoardCoverIfNeeded(
        boardId: Long,
        oldImage: String?,
        oldThumb: String?,
        newImage: String?,
        newThumb: String?,
        now: Long,
    ) {
        val board = boardDao.getById(boardId) ?: return
        if (board.coverImagePath.isNullOrBlank() ||
            board.coverImagePath == oldImage ||
            board.coverImagePath == oldThumb
        ) {
            boardDao.updateCoverImage(boardId, newThumb ?: newImage, now)
        }
    }

    private suspend fun deleteImageIfUnreferenced(path: String) {
        val slideRefs = slideDao.countSlidesUsingImage(path)
        val boardRefs = boardDao.countBoardsUsingCover(path)
        if (slideRefs == 0 && boardRefs == 0) {
            storageManager.deleteFileIfExists(path)
        }
    }

    private suspend fun deleteMusicIfUnreferenced(path: String) {
        if (boardDao.countBoardsUsingMusic(path) == 0) {
            storageManager.deleteFileIfExists(path)
        }
    }

    private suspend fun deleteRecordingIfUnreferenced(recordingId: Long) {
        if (slideDao.countSlidesUsingRecording(recordingId) > 0) return
        val recording = audioRecordingDao.getById(recordingId) ?: return
        audioRecordingDao.deleteById(recordingId)
        if (audioRecordingDao.countUsingFilePath(recording.filePath) == 0) {
            storageManager.deleteFileIfExists(recording.filePath)
        }
    }
}
