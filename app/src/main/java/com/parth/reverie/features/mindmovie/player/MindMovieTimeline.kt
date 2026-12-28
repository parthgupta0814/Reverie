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
 * Honest MP4 export capability boundary (no fake export button).
 * Documented limitation: native MediaCodec + MediaMuxer H.264/AAC export with Canvas affirmation
 * overlays, variable slide durations, and ducked audio tracks requires device/encoder matrix testing
 * not available in this headless build environment.
 */
object MindMovieExportCapability {
    const val IS_AVAILABLE: Boolean = false
    const val UNAVAILABLE_TITLE: String = "MP4 Export Unavailable"
    const val UNAVAILABLE_MESSAGE: String =
        "Synchronized MP4 rendering (H.264 images, affirmation overlays, ducked voiceovers, and background music via MediaCodec/MediaMuxer) requires hardware encoder verification on real devices and is intentionally disabled in this build rather than simulated. Use fullscreen Mind Movie playback for the full cinematic experience."
}
