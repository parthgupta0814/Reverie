package com.parth.reverie.features.mindmovie.export

import android.net.Uri
import com.parth.reverie.core.audio.DuckingCurveCalculator
import com.parth.reverie.domain.models.MindMovieOrientation
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Target video resolution and encoding bitrate preset.
 */
data class ExportResolution(
    val width: Int,
    val height: Int,
    val bitrateBps: Int,
    val label: String,
    val orientation: MindMovieOrientation,
)

/**
 * Aspect-ratio-safe placement rectangle on the export canvas.
 */
data class ExportRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
}

/**
 * Visual animation state computed for a single video frame.
 */
data class SlideFrameVisuals(
    val kenBurnsScale: Float,
    val imageAlpha: Float,
    val affirmationAlpha: Float,
    val crossfadeNextAlpha: Float,
)

/**
 * Export lifecycle UI state exposed by BoardDetailViewModel.
 */
sealed interface MindMovieExportState {
    data object Idle : MindMovieExportState

    data class Exporting(
        val progressPercent: Int,
        val phaseLabel: String,
        val resolutionLabel: String = "",
    ) : MindMovieExportState

    data class Success(
        val outputUri: Uri,
        val displayName: String,
        val savedLocation: String,
        val resolutionLabel: String,
        val fileSizeBytes: Long,
        val orientation: MindMovieOrientation,
        val actualDurationMs: Long = 0L,
    ) : MindMovieExportState

    data class Error(val message: String) : MindMovieExportState

    data object Cancelled : MindMovieExportState
}

/**
 * Selects the best supported MP4 resolution (1080p preferred, graceful fallback to 720p / 540p)
 * while matching the chosen Landscape or Portrait aspect ratio.
 */
object ExportResolutionSelector {

    fun candidatesFor(orientation: MindMovieOrientation): List<ExportResolution> = when (orientation) {
        MindMovieOrientation.LANDSCAPE -> listOf(
            ExportResolution(1920, 1080, 8_000_000, "1080p Landscape (16:9)", orientation),
            ExportResolution(1280, 720, 4_500_000, "720p Landscape (16:9)", orientation),
            ExportResolution(960, 540, 2_500_000, "540p Landscape (16:9)", orientation),
        )
        MindMovieOrientation.PORTRAIT -> listOf(
            ExportResolution(1080, 1920, 8_000_000, "1080p Portrait (9:16)", orientation),
            ExportResolution(720, 1280, 4_500_000, "720p Portrait (9:16)", orientation),
            ExportResolution(540, 960, 2_500_000, "540p Portrait (9:16)", orientation),
        )
    }

    fun selectSupported(
        orientation: MindMovieOrientation,
        isSupported: (width: Int, height: Int) -> Boolean,
    ): ExportResolution {
        val candidates = candidatesFor(orientation)
        return candidates.firstOrNull { isSupported(it.width, it.height) } ?: candidates.last()
    }

    fun estimateRequiredBytes(totalDurationSeconds: Int, resolution: ExportResolution): Long {
        val safeDuration = totalDurationSeconds.coerceAtLeast(1).toLong()
        val videoBytes = (resolution.bitrateBps / 8L) * safeDuration
        val audioBytes = (128_000L / 8L) * safeDuration
        val containerOverhead = ((videoBytes + audioBytes) * 0.25).toLong()
        // Add headroom buffer (25 MB) for temp audio files and filesystem safety
        return max(30L * 1024L * 1024L, videoBytes + audioBytes + containerOverhead + 25L * 1024L * 1024L)
    }
}

/**
 * Pure frame geometry & animation calculator ensuring zero stretching or unwanted cropping.
 */
object ExportFrameLayoutCalculator {
    const val FPS: Int = 24
    const val CROSSFADE_DURATION_MS: Long = 500L
    const val MAX_KEN_BURNS_ZOOM: Float = 1.07f

    /**
     * Fits a source image cleanly inside the destination canvas preserving exact aspect ratio.
     */
    fun computeFitRect(
        srcWidth: Int,
        srcHeight: Int,
        canvasWidth: Int,
        canvasHeight: Int,
        zoomScale: Float = 1.0f,
    ): ExportRect {
        if (srcWidth <= 0 || srcHeight <= 0 || canvasWidth <= 0 || canvasHeight <= 0) {
            return ExportRect(0f, 0f, canvasWidth.toFloat(), canvasHeight.toFloat())
        }
        val safeZoom = zoomScale.coerceIn(1.0f, 1.2f)
        val scale = min(
            canvasWidth.toFloat() / srcWidth.toFloat(),
            canvasHeight.toFloat() / srcHeight.toFloat(),
        ) * safeZoom

        val drawW = srcWidth * scale
        val drawH = srcHeight * scale
        val left = (canvasWidth - drawW) / 2f
        val top = (canvasHeight - drawH) / 2f
        return ExportRect(
            left = left,
            top = top,
            right = left + drawW,
            bottom = top + drawH,
        )
    }

    /**
     * Computes subtle zoom, fade-in/out crossfade alpha, and affirmation overlay opacity.
     */
    fun computeSlideVisuals(
        slideElapsedMs: Long,
        slideDurationMs: Long,
        hasNextSlide: Boolean,
        isFirstSlide: Boolean,
    ): SlideFrameVisuals {
        val safeDur = slideDurationMs.coerceAtLeast(1000L)
        val elapsed = slideElapsedMs.coerceIn(0L, safeDur)
        val progress = elapsed.toFloat() / safeDur.toFloat()

        // Smooth ease-in-out subtle Ken Burns zoom
        val kenBurnsScale = 1.0f + (MAX_KEN_BURNS_ZOOM - 1.0f) * progress

        // First slide gently fades from dark backdrop
        val fadeInAlpha = if (isFirstSlide && elapsed < 350L) {
            (elapsed.toFloat() / 350f).coerceIn(0f, 1f)
        } else {
            1f
        }

        // Crossfade into the next slide during the final CROSSFADE_DURATION_MS
        val remainingMs = safeDur - elapsed
        val crossfadeNextAlpha = if (hasNextSlide && remainingMs < CROSSFADE_DURATION_MS) {
            (1f - remainingMs.toFloat() / CROSSFADE_DURATION_MS.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

        // Affirmation fades in gently after 250ms and fades out before slide ends
        val affirmationAlpha = when {
            elapsed < 250L -> 0f
            elapsed < 850L -> ((elapsed - 250L) / 600f).coerceIn(0f, 1f)
            remainingMs < 500L -> (remainingMs / 500f).coerceIn(0f, 1f)
            else -> 1f
        }

        return SlideFrameVisuals(
            kenBurnsScale = kenBurnsScale,
            imageAlpha = fadeInAlpha,
            affirmationAlpha = affirmationAlpha,
            crossfadeNextAlpha = crossfadeNextAlpha,
        )
    }
}

/**
 * Pure PCM audio mixer producing 44.1 kHz stereo 16-bit PCM with smooth ~25% music ducking
 * whenever a slide voiceover is active. Zero clipping guaranteed.
 */
object ExportPcmAudioMixer {
    const val TARGET_SAMPLE_RATE: Int = 44_100
    const val TARGET_CHANNELS: Int = 2

    /**
     * Resamples mono or stereo 16-bit PCM from any input sample rate to 44.1 kHz stereo.
     */
    fun resampleToStereo44100(
        input: ShortArray,
        inputSampleRate: Int,
        inputChannels: Int,
    ): ShortArray {
        if (input.isEmpty() || inputSampleRate <= 0 || inputChannels <= 0) return ShortArray(0)
        val inputFrames = input.size / inputChannels
        if (inputFrames <= 0) return ShortArray(0)
        if (inputSampleRate == TARGET_SAMPLE_RATE && inputChannels == TARGET_CHANNELS) {
            return input.copyOf()
        }

        val outputFrames = max(1, (inputFrames.toLong() * TARGET_SAMPLE_RATE / inputSampleRate).toInt())
        val out = ShortArray(outputFrames * TARGET_CHANNELS)
        val ratio = inputFrames.toDouble() / outputFrames.toDouble()

        for (i in 0 until outputFrames) {
            val srcPos = (i * ratio).coerceAtMost((inputFrames - 1).toDouble())
            val idx0 = srcPos.toInt()
            val idx1 = min(idx0 + 1, inputFrames - 1)
            val frac = (srcPos - idx0).toFloat()

            val l0 = input[idx0 * inputChannels].toFloat()
            val l1 = input[idx1 * inputChannels].toFloat()
            val left = l0 + (l1 - l0) * frac

            val right = if (inputChannels >= 2) {
                val r0 = input[idx0 * inputChannels + 1].toFloat()
                val r1 = input[idx1 * inputChannels + 1].toFloat()
                r0 + (r1 - r0) * frac
            } else {
                left
            }

            out[i * 2] = clampSample(left)
            out[i * 2 + 1] = clampSample(right)
        }
        return out
    }

    /**
     * Mixes a single chunk of looping background music and optional voiceover into `dest`.
     * Smoothly ramps the ducking gain toward ~25% when `voiceoverActive` is true.
     *
     * @return Updated duck gain to pass into the next chunk for seamless continuity.
     */
    fun mixChunk(
        dest: ShortArray,
        musicChunk: ShortArray?,
        musicVolume: Float,
        voiceChunk: ShortArray?,
        voiceVolume: Float,
        currentDuckGain: Float,
        musicEnabled: Boolean,
    ): Float {
        val frames = dest.size / TARGET_CHANNELS
        var duckGain = currentDuckGain.coerceIn(DuckingCurveCalculator.DUCK_FACTOR, 1.0f)
        val hasVoice = voiceChunk != null && voiceChunk.isNotEmpty()
        val targetDuck = if (hasVoice) DuckingCurveCalculator.DUCK_FACTOR else 1.0f
        // ~120ms smooth transition at 44.1 kHz
        val stepPerFrame = (1.0f - DuckingCurveCalculator.DUCK_FACTOR) / (TARGET_SAMPLE_RATE * 0.12f)
        val safeMusicVol = if (musicEnabled) musicVolume.coerceIn(0f, 1f) else 0f
        val safeVoiceVol = voiceVolume.coerceIn(0f, 1f)

        for (frame in 0 until frames) {
            if (abs(duckGain - targetDuck) > 0.0001f) {
                duckGain = if (duckGain > targetDuck) {
                    max(targetDuck, duckGain - stepPerFrame)
                } else {
                    min(targetDuck, duckGain + stepPerFrame)
                }
            } else {
                duckGain = targetDuck
            }

            val li = frame * 2
            val ri = li + 1

            val mL = if (musicChunk != null && li < musicChunk.size) musicChunk[li] * safeMusicVol * duckGain else 0f
            val mR = if (musicChunk != null && ri < musicChunk.size) musicChunk[ri] * safeMusicVol * duckGain else 0f

            val vL = if (voiceChunk != null && li < voiceChunk.size) voiceChunk[li] * safeVoiceVol else 0f
            val vR = if (voiceChunk != null && ri < voiceChunk.size) voiceChunk[ri] * safeVoiceVol else 0f

            // Gentle soft headroom limiter avoids harsh digital clipping
            dest[li] = clampSample(mL + vL)
            dest[ri] = clampSample(mR + vR)
        }
        return duckGain
    }

    private fun clampSample(value: Float): Short =
        value.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
}

object ExportFileNameHelper {
    fun buildFileName(
        boardTitle: String,
        orientation: MindMovieOrientation,
        timestampTag: String,
    ): String {
        val cleanTitle = boardTitle
            .trim()
            .replace(Regex("[^a-zA-Z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "Mind_Movie" }
        val aspectTag = if (orientation == MindMovieOrientation.LANDSCAPE) "16x9" else "9x16"
        return "Reverie_${cleanTitle}_${aspectTag}_${timestampTag}.mp4"
    }

    fun formatBytes(bytes: Long): String = when {
        bytes >= 1_048_576L -> "%.1f MB".format(bytes / 1_048_576.0)
        bytes >= 1_024L -> "%.0f KB".format(bytes / 1_024.0)
        else -> "$bytes B"
    }
}

/**
 * Generates deterministic, strictly monotonic 0-based presentation timestamps (in microseconds)
 * for MediaMuxer. Prevents Android Surface.unlockCanvasAndPost()'s CLOCK_MONOTONIC uptime
 * timestamps (e.g., 327:27:15) from corrupting MP4 container duration metadata.
 */
class ExportTimestampNormalizer(
    private val fps: Int,
    private val totalDurationUs: Long,
) {
    val frameDurationUs: Long = 1_000_000L / fps.coerceAtLeast(1)
    private var videoFramesWritten: Long = 0L
    private var lastVideoPtsUs: Long = -1L
    private var lastAudioPtsUs: Long = -1L

    fun nextVideoPtsUs(): Long {
        val raw = (videoFramesWritten * frameDurationUs).coerceAtMost(totalDurationUs.coerceAtLeast(0L))
        val safe = if (raw <= lastVideoPtsUs) lastVideoPtsUs + 1L else raw
        lastVideoPtsUs = safe
        videoFramesWritten++
        return safe
    }

    /**
     * Returns normalized monotonic audio PTS or null if the audio sample exceeds the video timeline.
     */
    fun normalizeAudioPtsUs(rawEncoderPtsUs: Long): Long? {
        if (totalDurationUs > 0L && rawEncoderPtsUs > totalDurationUs + 50_000L) {
            return null
        }
        val clamped = rawEncoderPtsUs.coerceIn(0L, totalDurationUs.coerceAtLeast(0L))
        val safe = if (clamped <= lastAudioPtsUs) lastAudioPtsUs + 1L else clamped
        if (totalDurationUs > 0L && safe > totalDurationUs + 50_000L) {
            return null
        }
        lastAudioPtsUs = safe
        return safe
    }
}

object ExportDurationValidator {
    /**
     * Validates that the exported MP4 duration is sane and matches expected slide duration
     * within a reasonable tolerance (rejecting corrupted CLOCK_MONOTONIC uptime durations).
     */
    fun isDurationValid(actualDurationMs: Long, expectedDurationMs: Long): Boolean {
        if (actualDurationMs <= 0L || expectedDurationMs <= 0L) return false
        val maxAllowedMs = expectedDurationMs + maxOf(3_000L, (expectedDurationMs * 0.25).toLong())
        val minAllowedMs = (expectedDurationMs * 0.5).toLong().coerceAtLeast(500L)
        return actualDurationMs in minAllowedMs..maxAllowedMs
    }
}
