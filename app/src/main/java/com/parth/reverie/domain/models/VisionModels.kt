package com.parth.reverie.domain.models

val SLIDE_DURATION_OPTIONS: List<Int> = listOf(4, 6, 8, 12, 15)

enum class MindMovieOrientation(
    val storageValue: String,
    val label: String,
    val aspectLabel: String,
    val description: String,
) {
    PORTRAIT(
        storageValue = "PORTRAIT",
        label = "Portrait Mode",
        aspectLabel = "9:16",
        description = "Vertical viewing with accessible controls",
    ),
    LANDSCAPE(
        storageValue = "LANDSCAPE",
        label = "Landscape Mode",
        aspectLabel = "16:9",
        description = "Immersive widescreen fullscreen playback",
    ),
    ;

    val toggled: MindMovieOrientation
        get() = if (this == PORTRAIT) LANDSCAPE else PORTRAIT

    companion object {
        fun fromStorage(value: String?): MindMovieOrientation =
            entries.firstOrNull { it.storageValue.equals(value, ignoreCase = true) } ?: LANDSCAPE
    }
}

data class VisionSlide(
    val id: Long,
    val boardId: Long,
    val imagePath: String?,
    val thumbnailPath: String?,
    val caption: String,
    val affirmationText: String,
    val sortOrder: Int,
    val durationSeconds: Int = 8,
    val voiceoverRecordingId: Long? = null,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
)

data class AudioRecording(
    val id: Long,
    val filePath: String,
    val durationMs: Long,
    val title: String,
    val linkedEntityType: String,
    val linkedEntityId: Long,
    val createdAtEpochMs: Long,
) {
    companion object {
        const val LINKED_TYPE_VISION_SLIDE = "VISION_SLIDE"
    }
}

data class MindMovieSlideItem(
    val slide: VisionSlide,
    val voiceover: AudioRecording? = null,
)

data class VisionBoardDetail(
    val board: VisionBoard,
    val slides: List<MindMovieSlideItem>,
) {
    val totalDurationSeconds: Int get() = slides.sumOf { it.slide.durationSeconds.coerceAtLeast(1) }
}
