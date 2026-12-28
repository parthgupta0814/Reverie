package com.parth.reverie.features.mindmovie.player

data class SlideTimingWindow(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val durationMs: Long,
)

data class PlaybackPosition(
    val slideIndex: Int,
    val slideElapsedMs: Long,
    val slideDurationMs: Long,
    val totalElapsedMs: Long,
    val totalDurationMs: Long,
    val finished: Boolean,
) {
    val slideProgress: Float
        get() = if (slideDurationMs <= 0L) 0f else (slideElapsedMs.toFloat() / slideDurationMs).coerceIn(0f, 1f)

    val overallProgress: Float
        get() = if (totalDurationMs <= 0L) 0f else (totalElapsedMs.toFloat() / totalDurationMs).coerceIn(0f, 1f)
}

/**
 * Pure timeline calculator driving Mind Movie slide transitions and scrubbing/skipping
 * without restarting the playback session.
 */
object MindMovieTimelineCalculator {

    fun buildWindows(durationsSeconds: List<Int>): List<SlideTimingWindow> {
        var cursor = 0L
        return durationsSeconds.mapIndexed { index, sec ->
            val durationMs = sec.coerceIn(4, 15) * 1000L
            val window = SlideTimingWindow(
                index = index,
                startMs = cursor,
                endMs = cursor + durationMs,
                durationMs = durationMs,
            )
            cursor += durationMs
            window
        }
    }

    fun resolvePosition(
        windows: List<SlideTimingWindow>,
        elapsedMs: Long,
        repeat: Boolean,
    ): PlaybackPosition {
        if (windows.isEmpty()) {
            return PlaybackPosition(0, 0L, 0L, 0L, 0L, finished = true)
        }
        val totalMs = windows.last().endMs
        val clampedInput = elapsedMs.coerceAtLeast(0L)

        if (!repeat && clampedInput >= totalMs) {
            val last = windows.last()
            return PlaybackPosition(
                slideIndex = last.index,
                slideElapsedMs = last.durationMs,
                slideDurationMs = last.durationMs,
                totalElapsedMs = totalMs,
                totalDurationMs = totalMs,
                finished = true,
            )
        }

        val effectiveMs = if (repeat && totalMs > 0L) clampedInput % totalMs else clampedInput
        val active = windows.firstOrNull { effectiveMs < it.endMs } ?: windows.last()
        return PlaybackPosition(
            slideIndex = active.index,
            slideElapsedMs = (effectiveMs - active.startMs).coerceIn(0L, active.durationMs),
            slideDurationMs = active.durationMs,
            totalElapsedMs = effectiveMs,
            totalDurationMs = totalMs,
            finished = false,
        )
    }

    fun startMsForSlide(windows: List<SlideTimingWindow>, targetIndex: Int): Long {
        if (windows.isEmpty()) return 0L
        val safe = targetIndex.coerceIn(0, windows.lastIndex)
        return windows[safe].startMs
    }
}

/**
 * Native MediaCodec + MediaMuxer H.264/AAC MP4 export capability.
 * Exports synchronized slide images, Ken Burns zoom, crossfade transitions,
 * affirmation overlays, background music, and ducked voiceovers into Movies/Reverie.
 */
object MindMovieExportCapability {
    const val IS_AVAILABLE: Boolean = true
    const val UNAVAILABLE_TITLE: String = "MP4 Export Ready"
    const val UNAVAILABLE_MESSAGE: String =
        "Export your Mind Movie as an H.264/AAC MP4 video saved directly to Movies/Reverie."
}
