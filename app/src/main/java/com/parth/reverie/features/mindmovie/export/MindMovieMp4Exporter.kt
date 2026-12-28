package com.parth.reverie.features.mindmovie.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.Surface
import com.parth.reverie.core.media.BitmapSampleCalculator
import com.parth.reverie.domain.models.MindMovieOrientation
import com.parth.reverie.domain.models.MindMovieSlideItem
import com.parth.reverie.domain.models.VisionBoardDetail
import com.parth.reverie.features.mindmovie.player.MindMovieTimelineCalculator
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Native Android MediaCodec + MediaMuxer Mind Movie exporter.
 *
 * Produces real, playable H.264/AAC MP4 video files saved directly to Movies/Reverie via
 * MediaStore (API 29+) with zero storage permissions required on modern Android.
 *
 * Memory & reliability guarantees:
 * - Decodes at most 2 slide bitmaps simultaneously (current + transitioning next).
 * - Decodes/mixes audio chunks through bounded temporary PCM files (never holds full audio in RAM).
 * - Enforces StatFs free-space check before starting encoding.
 * - Negotiates 1080p first, gracefully falling back to 720p / 540p if encoder rejects 1080p.
 * - Synchronizes video frames and AAC audio timestamps using deterministic microsecond clocks.
 * - Deletes incomplete MediaStore entries and temporary files on cancel or error.
 */
@Singleton
class MindMovieMp4Exporter @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val cancelRequested = AtomicBoolean(false)

    fun requestCancel() {
        cancelRequested.set(true)
    }

    suspend fun export(
        detail: VisionBoardDetail,
        orientation: MindMovieOrientation,
        onProgress: (MindMovieExportState.Exporting) -> Unit,
    ): MindMovieExportState = withContext(Dispatchers.IO) {
        cancelRequested.set(false)
        val slides = detail.slides
        if (slides.isEmpty()) {
            return@withContext MindMovieExportState.Error("Add at least one slide before exporting.")
        }

        val sessionId = UUID.randomUUID().toString().take(8)
        val tempDir = File(context.cacheDir, "mm_export_$sessionId").apply { mkdirs() }
        val localTempMp4 = File(tempDir, "output.mp4")

        val musicPath = detail.board.backgroundMusicPath?.takeIf {
            detail.board.backgroundMusicEnabled && File(it).exists()
        }
        val hasAnyVoiceover = slides.any {
            val path = it.voiceover?.filePath
            !path.isNullOrBlank() && File(path).exists()
        }
        val hasAudio = musicPath != null || hasAnyVoiceover

        val resolution = selectBestEncoderResolution(orientation)
        val totalDurationSec = detail.totalDurationSeconds.coerceAtLeast(1)
        val requiredBytes = ExportResolutionSelector.estimateRequiredBytes(totalDurationSec, resolution)

        if (!hasEnoughStorage(requiredBytes)) {
            tempDir.deleteRecursively()
            return@withContext MindMovieExportState.Error(
                "Not enough free storage to export this video. Free up at least ${ExportFileNameHelper.formatBytes(requiredBytes)} and try again.",
            )
        }

        var mediaStoreUri: Uri? = null
        var legacyOutputFile: File? = null
        var videoEncoder: MediaCodec? = null
        var audioEncoder: MediaCodec? = null
        var inputSurface: Surface? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var currentBitmap: Bitmap? = null
        var nextBitmap: Bitmap? = null
        var currentBitmapIndex = -1
        var nextBitmapIndex = -1

        try {
            onProgress(
                MindMovieExportState.Exporting(
                    progressPercent = 2,
                    phaseLabel = "Preparing export...",
                    resolutionLabel = resolution.label,
                ),
            )
            checkCancelled()

            val windows = MindMovieTimelineCalculator.buildWindows(slides.map { it.slide.durationSeconds })
            val totalDurationMs = windows.last().endMs
            val totalFrames = max(1, ((totalDurationMs / 1000.0) * ExportFrameLayoutCalculator.FPS).roundToInt())

            // Step 1: Prepare mixed 44.1 kHz stereo PCM audio track if audio is configured
            val mixedPcmFile: File? = if (hasAudio) {
                onProgress(
                    MindMovieExportState.Exporting(
                        progressPercent = 5,
                        phaseLabel = "Mixing audio track...",
                        resolutionLabel = resolution.label,
                    ),
                )
                prepareMixedPcmTrack(
                    tempDir = tempDir,
                    musicPath = musicPath,
                    musicVolume = detail.board.backgroundMusicVolume,
                    musicEnabled = detail.board.backgroundMusicEnabled,
                    slides = slides,
                    windows = windows.map { it.startMs to it.durationMs },
                    totalDurationMs = totalDurationMs,
                    onSubProgress = { frac ->
                        val pct = (5 + frac * 10).roundToInt().coerceIn(5, 15)
                        onProgress(
                            MindMovieExportState.Exporting(
                                progressPercent = pct,
                                phaseLabel = "Mixing audio track...",
                                resolutionLabel = resolution.label,
                            ),
                        )
                    },
                )
            } else {
                null
            }
            checkCancelled()

            // Step 2: Configure H.264 video encoder with Surface input
            val videoFormat = MediaFormat.createVideoFormat(
                MediaFormat.MIMETYPE_VIDEO_AVC,
                resolution.width,
                resolution.height,
            ).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, resolution.bitrateBps)
                setInteger(MediaFormat.KEY_FRAME_RATE, ExportFrameLayoutCalculator.FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            }

            videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                inputSurface = createInputSurface()
                start()
            }

            // Step 3: Configure AAC audio encoder if mixed audio exists
            val useAudioTrack = mixedPcmFile != null && mixedPcmFile.exists() && mixedPcmFile.length() > 0L
            if (useAudioTrack) {
                val audioFormat = MediaFormat.createAudioFormat(
                    MediaFormat.MIMETYPE_AUDIO_AAC,
                    ExportPcmAudioMixer.TARGET_SAMPLE_RATE,
                    ExportPcmAudioMixer.TARGET_CHANNELS,
                ).apply {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                    setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
                }
                audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                    configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    start()
                }
            }

            // Step 4: Prepare destination muxer targeting Movies/Reverie
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val displayName = ExportFileNameHelper.buildFileName(detail.board.title, orientation, timestamp)
            val activeMuxer = MediaMuxer(localTempMp4.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = activeMuxer

            val videoInfo = MediaCodec.BufferInfo()
            val audioInfo = MediaCodec.BufferInfo()
            var videoTrackIndex = -1
            var audioTrackIndex = -1
            var videoEos = false
            var audioEos = !useAudioTrack

            val pcmStream = if (useAudioTrack) DataInputStream(BufferedInputStream(FileInputStream(mixedPcmFile!!))) else null
            var audioInputDone = !useAudioTrack
            var audioSamplesSubmitted = 0L
            val audioChunkBytes = ByteArray(4096) // 1024 stereo 16-bit frames

            val renderer = SlideFrameRenderer(resolution.width, resolution.height)
            val frameDurationUs = 1_000_000L / ExportFrameLayoutCalculator.FPS

            try {
                // Step 5: Render and encode frames
                var lastReportedPct = 15
                for (frameIdx in 0 until totalFrames) {
                    checkCancelled()
                    val elapsedMs = (frameIdx * 1000L) / ExportFrameLayoutCalculator.FPS
                    val pos = MindMovieTimelineCalculator.resolvePosition(windows, elapsedMs, repeat = false)
                    val slideIndex = pos.slideIndex.coerceIn(0, slides.lastIndex)
                    val hasNext = slideIndex < slides.lastIndex

                    // Load current slide bitmap lazily (and recycle previous)
                    if (currentBitmapIndex != slideIndex) {
                        if (nextBitmapIndex == slideIndex && nextBitmap != null) {
                            currentBitmap?.recycle()
                            currentBitmap = nextBitmap
                            currentBitmapIndex = slideIndex
                            nextBitmap = null
                            nextBitmapIndex = -1
                        } else {
                            currentBitmap?.recycle()
                            currentBitmap = decodeSlideBitmap(slides[slideIndex].slide.imagePath, resolution.width, resolution.height)
                            currentBitmapIndex = slideIndex
                        }
                    }

                    val visuals = ExportFrameLayoutCalculator.computeSlideVisuals(
                        slideElapsedMs = pos.slideElapsedMs,
                        slideDurationMs = pos.slideDurationMs,
                        hasNextSlide = hasNext,
                        isFirstSlide = slideIndex == 0,
                    )

                    // Only load next slide bitmap during crossfade window
                    if (hasNext && visuals.crossfadeNextAlpha > 0.01f) {
                        if (nextBitmapIndex != slideIndex + 1) {
                            nextBitmap?.recycle()
                            nextBitmap = decodeSlideBitmap(slides[slideIndex + 1].slide.imagePath, resolution.width, resolution.height)
                            nextBitmapIndex = slideIndex + 1
                        }
                    } else if (nextBitmap != null) {
                        nextBitmap?.recycle()
                        nextBitmap = null
                        nextBitmapIndex = -1
                    }

                    val surface = inputSurface ?: error("Video encoder surface unavailable.")
                    val canvas: Canvas = surface.lockCanvas(null)
                    try {
                        renderer.drawFrame(
                            canvas = canvas,
                            currentSlide = slides[slideIndex],
                            currentBitmap = currentBitmap,
                            nextSlide = if (hasNext) slides[slideIndex + 1] else null,
                            nextBitmap = nextBitmap,
                            visuals = visuals,
                        )
                    } finally {
                        surface.unlockCanvasAndPost(canvas)
                    }

                    // Drain pending video packets & keep audio track fed/muxed in lockstep
                    val drainVideo = drainEncoder(
                        encoder = videoEncoder,
                        info = videoInfo,
                        muxer = activeMuxer,
                        trackIndex = videoTrackIndex,
                        muxerStarted = muxerStarted,
                        timeoutUs = 10_000L,
                        onFormatChanged = { format ->
                            videoTrackIndex = activeMuxer.addTrack(format)
                            if (!muxerStarted && videoTrackIndex >= 0 && (!useAudioTrack || audioTrackIndex >= 0)) {
                                activeMuxer.start()
                                muxerStarted = true
                            }
                        },
                    )
                    if (drainVideo) videoEos = true

                    if (useAudioTrack && audioEncoder != null && pcmStream != null) {
                        val targetVideoUs = frameIdx * frameDurationUs
                        var guard = 0
                        while (!audioInputDone && guard < 16) {
                            val currentAudioUs = (audioSamplesSubmitted * 1_000_000L) / ExportPcmAudioMixer.TARGET_SAMPLE_RATE
                            if (currentAudioUs > targetVideoUs + 120_000L) break
                            val submitted = feedAudioEncoder(
                                encoder = audioEncoder,
                                pcmStream = pcmStream,
                                buffer = audioChunkBytes,
                                samplesSubmitted = audioSamplesSubmitted,
                            )
                            if (submitted < 0) {
                                audioInputDone = true
                            } else {
                                audioSamplesSubmitted += submitted
                            }
                            val drainAudio = drainEncoder(
                                encoder = audioEncoder,
                                info = audioInfo,
                                muxer = activeMuxer,
                                trackIndex = audioTrackIndex,
                                muxerStarted = muxerStarted,
                                timeoutUs = 2_000L,
                                onFormatChanged = { format ->
                                    audioTrackIndex = activeMuxer.addTrack(format)
                                    if (!muxerStarted && videoTrackIndex >= 0 && audioTrackIndex >= 0) {
                                        activeMuxer.start()
                                        muxerStarted = true
                                    }
                                },
                            )
                            if (drainAudio) audioEos = true
                            guard++
                        }
                    }

                    val pct = (15 + (frameIdx.toFloat() / totalFrames.toFloat()) * 78f).roundToInt().coerceIn(15, 93)
                    if (pct > lastReportedPct) {
                        lastReportedPct = pct
                        onProgress(
                            MindMovieExportState.Exporting(
                                progressPercent = pct,
                                phaseLabel = "Rendering slide ${slideIndex + 1} of ${slides.size}...",
                                resolutionLabel = resolution.label,
                            ),
                        )
                    }
                }

                // Step 6: Signal end-of-stream and drain remaining frames/samples
                onProgress(
                    MindMovieExportState.Exporting(
                        progressPercent = 95,
                        phaseLabel = "Finalizing video...",
                        resolutionLabel = resolution.label,
                    ),
                )

                videoEncoder.signalEndOfInputStream()

                if (useAudioTrack && audioEncoder != null && pcmStream != null && !audioInputDone) {
                    while (!audioInputDone) {
                        checkCancelled()
                        val submitted = feedAudioEncoder(audioEncoder, pcmStream, audioChunkBytes, audioSamplesSubmitted)
                        if (submitted < 0) {
                            audioInputDone = true
                        } else {
                            audioSamplesSubmitted += submitted
                        }
                        if (drainEncoder(
                                encoder = audioEncoder,
                                info = audioInfo,
                                muxer = activeMuxer,
                                trackIndex = audioTrackIndex,
                                muxerStarted = muxerStarted,
                                timeoutUs = 5_000L,
                                onFormatChanged = { format ->
                                    audioTrackIndex = activeMuxer.addTrack(format)
                                    if (!muxerStarted && videoTrackIndex >= 0 && audioTrackIndex >= 0) {
                                        activeMuxer.start()
                                        muxerStarted = true
                                    }
                                },
                            )
                        ) {
                            audioEos = true
                        }
                    }
                }

                var drainAttempts = 0
                while ((!videoEos || !audioEos) && drainAttempts < 400) {
                    checkCancelled()
                    if (!videoEos) {
                        videoEos = drainEncoder(
                            encoder = videoEncoder,
                            info = videoInfo,
                            muxer = activeMuxer,
                            trackIndex = audioOrVideoTrack(videoTrackIndex),
                            muxerStarted = muxerStarted,
                            timeoutUs = 10_000L,
                            onFormatChanged = { format ->
                                videoTrackIndex = activeMuxer.addTrack(format)
                                if (!muxerStarted && videoTrackIndex >= 0 && (!useAudioTrack || audioTrackIndex >= 0)) {
                                    activeMuxer.start()
                                    muxerStarted = true
                                }
                            },
                        )
                    }
                    if (!audioEos && audioEncoder != null) {
                        audioEos = drainEncoder(
                            encoder = audioEncoder,
                            info = audioInfo,
                            muxer = activeMuxer,
                            trackIndex = audioOrVideoTrack(audioTrackIndex),
                            muxerStarted = muxerStarted,
                            timeoutUs = 10_000L,
                            onFormatChanged = { format ->
                                audioTrackIndex = activeMuxer.addTrack(format)
                                if (!muxerStarted && videoTrackIndex >= 0 && audioTrackIndex >= 0) {
                                    activeMuxer.start()
                                    muxerStarted = true
                                }
                            },
                        )
                    }
                    drainAttempts++
                }
            } finally {
                pcmStream?.close()
            }

            // Release muxer/encoders cleanly before publishing to MediaStore
            if (muxerStarted) {
                runCatching { activeMuxer.stop() }
            }
            activeMuxer.release()
            muxer = null
            muxerStarted = false

            runCatching { videoEncoder.stop() }
            videoEncoder.release()
            videoEncoder = null

            audioEncoder?.let {
                runCatching { it.stop() }
                it.release()
            }
            audioEncoder = null

            inputSurface?.release()
            inputSurface = null

            if (!localTempMp4.exists() || localTempMp4.length() < 1024L) {
                return@withContext MindMovieExportState.Error("Export produced an empty video file. Please try again.")
            }

            // Step 7: Save into user's Movies/Reverie via MediaStore (API 29+) or legacy Movies directory
            onProgress(
                MindMovieExportState.Exporting(
                    progressPercent = 98,
                    phaseLabel = "Saving to Movies/Reverie...",
                    resolutionLabel = resolution.label,
                ),
            )
            val savedResult = saveToMoviesGallery(localTempMp4, displayName)
            mediaStoreUri = savedResult.first
            legacyOutputFile = savedResult.second

            val finalUri = mediaStoreUri ?: return@withContext MindMovieExportState.Error(
                "Could not save exported MP4 to Movies/Reverie.",
            )
            val finalSize = localTempMp4.length()

            MindMovieExportState.Success(
                outputUri = finalUri,
                displayName = displayName,
                savedLocation = "Movies/Reverie",
                resolutionLabel = resolution.label,
                fileSizeBytes = finalSize,
                orientation = orientation,
            )
        } catch (_: CancellationException) {
            deletePartialOutput(mediaStoreUri, legacyOutputFile)
            MindMovieExportState.Cancelled
        } catch (e: Exception) {
            deletePartialOutput(mediaStoreUri, legacyOutputFile)
            val message = when {
                e.message?.contains("ENOSPC", ignoreCase = true) == true ->
                    "Insufficient storage space while exporting video."
                e.message?.contains("codec", ignoreCase = true) == true ->
                    "This device's video encoder could not initialize for ${resolution.label}."
                else -> e.message?.takeIf { it.isNotBlank() } ?: "Could not export Mind Movie video."
            }
            MindMovieExportState.Error(message)
        } finally {
            currentBitmap?.recycle()
            nextBitmap?.recycle()
            if (muxer != null) {
                if (muxerStarted) runCatching { muxer.stop() }
                runCatching { muxer.release() }
            }
            videoEncoder?.let {
                runCatching { it.stop() }
                runCatching { it.release() }
            }
            audioEncoder?.let {
                runCatching { it.stop() }
                runCatching { it.release() }
            }
            inputSurface?.let { runCatching { it.release() } }
            runCatching { tempDir.deleteRecursively() }
        }
    }

    private fun audioOrVideoTrack(index: Int): Int = index

    private suspend fun checkCancelled() {
        coroutineContext.ensureActive()
        if (cancelRequested.get()) throw CancellationException("Export cancelled by user.")
    }

    private fun drainEncoder(
        encoder: MediaCodec,
        info: MediaCodec.BufferInfo,
        muxer: MediaMuxer,
        trackIndex: Int,
        muxerStarted: Boolean,
        timeoutUs: Long,
        onFormatChanged: (MediaFormat) -> Unit,
    ): Boolean {
        while (true) {
            val outIndex = encoder.dequeueOutputBuffer(info, timeoutUs)
            when {
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> return false
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    onFormatChanged(encoder.outputFormat)
                }
                outIndex >= 0 -> {
                    val encodedData = encoder.getOutputBuffer(outIndex)
                    val isConfig = (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                    if (encodedData != null && info.size > 0 && !isConfig && muxerStarted && trackIndex >= 0) {
                        encodedData.position(info.offset)
                        encodedData.limit(info.offset + info.size)
                        muxer.writeSampleData(trackIndex, encodedData, info)
                    }
                    val eos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    encoder.releaseOutputBuffer(outIndex, false)
                    if (eos) return true
                }
                else -> return false
            }
        }
    }

    private fun feedAudioEncoder(
        encoder: MediaCodec,
        pcmStream: DataInputStream,
        buffer: ByteArray,
        samplesSubmitted: Long,
    ): Long {
        val inIndex = encoder.dequeueInputBuffer(5_000L)
        if (inIndex < 0) return 0L
        val inputBuffer = encoder.getInputBuffer(inIndex) ?: return 0L
        inputBuffer.clear()

        val read = pcmStream.read(buffer, 0, min(buffer.size, inputBuffer.remaining()))
        return if (read <= 0) {
            val ptsUs = (samplesSubmitted * 1_000_000L) / ExportPcmAudioMixer.TARGET_SAMPLE_RATE
            encoder.queueInputBuffer(inIndex, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            -1L
        } else {
            val alignedRead = read - (read % 4)
            if (alignedRead <= 0) return 0L
            inputBuffer.put(buffer, 0, alignedRead)
            val ptsUs = (samplesSubmitted * 1_000_000L) / ExportPcmAudioMixer.TARGET_SAMPLE_RATE
            encoder.queueInputBuffer(inIndex, 0, alignedRead, ptsUs, 0)
            (alignedRead / 4).toLong()
        }
    }

    private suspend fun prepareMixedPcmTrack(
        tempDir: File,
        musicPath: String?,
        musicVolume: Float,
        musicEnabled: Boolean,
        slides: List<MindMovieSlideItem>,
        windows: List<Pair<Long, Long>>,
        totalDurationMs: Long,
        onSubProgress: (Float) -> Unit,
    ): File? {
        val maxSamplesCapMs = min(totalDurationMs, 600_000L) // Safety cap: 10 minutes
        val totalFrames = (maxSamplesCapMs * ExportPcmAudioMixer.TARGET_SAMPLE_RATE) / 1000L

        val musicPcmFile: File? = musicPath?.let { path ->
            val target = File(tempDir, "music.pcm")
            if (decodeAudioFileToPcm44100Stereo(path, target, maxDurationMs = 300_000L)) target else null
        }

        val voicePcmFiles = Array<File?>(slides.size) { null }
        slides.forEachIndexed { index, item ->
            checkCancelled()
            val vPath = item.voiceover?.filePath
            if (!vPath.isNullOrBlank() && File(vPath).exists()) {
                val target = File(tempDir, "voice_$index.pcm")
                if (decodeAudioFileToPcm44100Stereo(vPath, target, maxDurationMs = 30_000L)) {
                    voicePcmFiles[index] = target
                }
            }
        }

        if (musicPcmFile == null && voicePcmFiles.all { it == null }) {
            return null
        }

        val mixedFile = File(tempDir, "mixed.pcm")
        val chunkFrames = 4096
        val destShorts = ShortArray(chunkFrames * 2)
        val musicShorts = ShortArray(chunkFrames * 2)
        val voiceShorts = ShortArray(chunkFrames * 2)
        val byteScratch = ByteArray(chunkFrames * 4)

        var musicInput: DataInputStream? = musicPcmFile?.let { DataInputStream(BufferedInputStream(FileInputStream(it))) }
        val voiceInputs = Array<DataInputStream?>(slides.size) { null }
        var duckGain = 1.0f

        try {
            DataOutputStream(BufferedOutputStream(FileOutputStream(mixedFile))).use { out ->
                var framesWritten = 0L
                while (framesWritten < totalFrames) {
                    checkCancelled()
                    val framesThisChunk = min(chunkFrames.toLong(), totalFrames - framesWritten).toInt()
                    val shortsThisChunk = framesThisChunk * 2
                    val bytesThisChunk = framesThisChunk * 4

                    // Read looping background music chunk
                    val hasMusicChunk = if (musicPcmFile != null && musicPcmFile.length() > 0L) {
                        var offset = 0
                        while (offset < bytesThisChunk) {
                            var activeMusic = musicInput
                            if (activeMusic == null) {
                                activeMusic = DataInputStream(BufferedInputStream(FileInputStream(musicPcmFile)))
                                musicInput = activeMusic
                            }
                            val r = activeMusic.read(byteScratch, offset, bytesThisChunk - offset)
                            if (r <= 0) {
                                activeMusic.close()
                                val reopened = DataInputStream(BufferedInputStream(FileInputStream(musicPcmFile)))
                                musicInput = reopened
                                val retry = reopened.read(byteScratch, offset, bytesThisChunk - offset)
                                if (retry <= 0) break
                                offset += retry
                            } else {
                                offset += r
                            }
                        }
                        if (offset < bytesThisChunk) {
                            byteScratch.fill(0, offset, bytesThisChunk)
                        }
                        ByteBuffer.wrap(byteScratch, 0, bytesThisChunk)
                            .order(ByteOrder.LITTLE_ENDIAN)
                            .asShortBuffer()
                            .get(musicShorts, 0, shortsThisChunk)
                        true
                    } else {
                        false
                    }

                    // Determine active slide & optional voiceover
                    val elapsedMs = (framesWritten * 1000L) / ExportPcmAudioMixer.TARGET_SAMPLE_RATE
                    val activeIdx = windows.indexOfFirst { (start, dur) -> elapsedMs >= start && elapsedMs < start + dur }
                        .takeIf { it >= 0 } ?: slides.lastIndex
                    val voiceFile = voicePcmFiles.getOrNull(activeIdx)
                    val hasVoiceChunk = if (voiceFile != null) {
                        val existing = voiceInputs[activeIdx]
                            ?: DataInputStream(BufferedInputStream(FileInputStream(voiceFile))).also { voiceInputs[activeIdx] = it }
                        val read = readExactOrPartial(existing, byteScratch, bytesThisChunk)
                        if (read > 0) {
                            if (read < bytesThisChunk) {
                                byteScratch.fill(0, read, bytesThisChunk)
                            }
                            ByteBuffer.wrap(byteScratch, 0, bytesThisChunk)
                                .order(ByteOrder.LITTLE_ENDIAN)
                                .asShortBuffer()
                                .get(voiceShorts, 0, shortsThisChunk)
                            true
                        } else {
                            false
                        }
                    } else {
                        false
                    }

                    val activeDest = if (shortsThisChunk == destShorts.size) destShorts else ShortArray(shortsThisChunk)
                    duckGain = ExportPcmAudioMixer.mixChunk(
                        dest = activeDest,
                        musicChunk = if (hasMusicChunk) musicShorts else null,
                        musicVolume = musicVolume,
                        voiceChunk = if (hasVoiceChunk) voiceShorts else null,
                        voiceVolume = 1.0f,
                        currentDuckGain = duckGain,
                        musicEnabled = musicEnabled,
                    )

                    ByteBuffer.wrap(byteScratch, 0, bytesThisChunk)
                        .order(ByteOrder.LITTLE_ENDIAN)
                        .asShortBuffer()
                        .put(activeDest, 0, shortsThisChunk)
                    out.write(byteScratch, 0, bytesThisChunk)

                    framesWritten += framesThisChunk
                    onSubProgress(framesWritten.toFloat() / totalFrames.toFloat())
                }
            }
        } finally {
            musicInput?.close()
            voiceInputs.forEach { it?.close() }
        }

        return mixedFile
    }

    private fun readExactOrPartial(stream: DataInputStream, dst: ByteArray, length: Int): Int {
        var total = 0
        while (total < length) {
            val r = stream.read(dst, total, length - total)
            if (r <= 0) break
            total += r
        }
        return total
    }

    /**
     * Decodes any Android-supported audio file (MP3/M4A/AAC/WAV/OGG) into raw 44.1 kHz stereo 16-bit PCM.
     */
    private suspend fun decodeAudioFileToPcm44100Stereo(
        sourcePath: String,
        targetPcmFile: File,
        maxDurationMs: Long,
    ): Boolean {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        return try {
            extractor.setDataSource(sourcePath)
            var audioTrack = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    inputFormat = fmt
                    break
                }
            }
            if (audioTrack < 0 || inputFormat == null) return false
            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return false
            extractor.selectTrack(audioTrack)

            decoder = MediaCodec.createDecoderByType(mime).apply {
                configure(inputFormat, null, null, 0)
                start()
            }

            var sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channelCount = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            val maxFrames = (maxDurationMs * ExportPcmAudioMixer.TARGET_SAMPLE_RATE) / 1000L
            var totalOutFrames = 0L

            DataOutputStream(BufferedOutputStream(FileOutputStream(targetPcmFile))).use { out ->
                while (!outputDone && totalOutFrames < maxFrames) {
                    checkCancelled()
                    if (!inputDone) {
                        val inIdx = decoder.dequeueInputBuffer(5_000L)
                        if (inIdx >= 0) {
                            val inBuf = decoder.getInputBuffer(inIdx)
                            val sampleSize = if (inBuf != null) extractor.readSampleData(inBuf, 0) else -1
                            if (sampleSize < 0) {
                                decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                decoder.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }

                    val outIdx = decoder.dequeueOutputBuffer(info, 5_000L)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val fmt = decoder.outputFormat
                            if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                channelCount = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = decoder.getOutputBuffer(outIdx)
                            if (outBuf != null && info.size > 0) {
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)
                                val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                                val rawShorts = ShortArray(shortBuf.remaining())
                                shortBuf.get(rawShorts)

                                val stereo = ExportPcmAudioMixer.resampleToStereo44100(rawShorts, sampleRate, channelCount)
                                if (stereo.isNotEmpty()) {
                                    val bytes = ByteArray(stereo.size * 2)
                                    ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(stereo)
                                    out.write(bytes)
                                    totalOutFrames += stereo.size / 2
                                }
                            }
                            val eos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            decoder.releaseOutputBuffer(outIdx, false)
                            if (eos) outputDone = true
                        }
                    }
                }
            }
            targetPcmFile.exists() && targetPcmFile.length() > 0L
        } catch (_: CancellationException) {
            throw CancellationException("Audio decode cancelled.")
        } catch (_: Exception) {
            targetPcmFile.delete()
            false
        } finally {
            decoder?.let {
                runCatching { it.stop() }
                runCatching { it.release() }
            }
            runCatching { extractor.release() }
        }
    }

    private fun saveToMoviesGallery(sourceMp4: File, displayName: String): Pair<Uri?, File?> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Reverie")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null to null
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(sourceMp4).use { input -> input.copyTo(out) }
            } ?: run {
                resolver.delete(uri, null, null)
                return null to null
            }
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri to null
        } else {
            @Suppress("DEPRECATION")
            val moviesDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                "Reverie",
            ).apply { mkdirs() }
            val dest = File(moviesDir, displayName)
            FileInputStream(sourceMp4).use { input ->
                FileOutputStream(dest).use { out -> input.copyTo(out) }
            }
            MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf("video/mp4"), null)
            Uri.fromFile(dest) to dest
        }
    }

    private fun deletePartialOutput(mediaStoreUri: Uri?, legacyFile: File?) {
        if (mediaStoreUri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { context.contentResolver.delete(mediaStoreUri, null, null) }
        }
        legacyFile?.let { runCatching { it.delete() } }
    }

    private fun hasEnoughStorage(requiredBytes: Long): Boolean = runCatching {
        val stat = StatFs(context.cacheDir.absolutePath)
        stat.availableBytes >= requiredBytes
    }.getOrDefault(true)

    private fun selectBestEncoderResolution(orientation: MindMovieOrientation): ExportResolution {
        val avcInfo = runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.firstOrNull { info ->
                info.isEncoder && info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) }
            }
        }.getOrNull()

        val videoCaps = avcInfo?.let {
            runCatching { it.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC).videoCapabilities }.getOrNull()
        }

        return ExportResolutionSelector.selectSupported(orientation) { w, h ->
            videoCaps?.isSizeSupported(w, h) ?: true
        }
    }

    private fun decodeSlideBitmap(path: String?, targetW: Int, targetH: Int): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val maxEdge = max(targetW, targetH)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = BitmapSampleCalculator.calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxEdge)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(path, opts)
        }.getOrNull()
    }
}

/**
 * Draws a single cinematic Reverie Mind Movie frame onto the MediaCodec input Surface Canvas.
 */
private class SlideFrameRenderer(
    private val width: Int,
    private val height: Int,
) {
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            intArrayOf(Color.parseColor("#111116"), Color.parseColor("#1E1B24"), Color.parseColor("#2A2220")),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            width * 0.5f, height * 0.42f, max(width, height) * 0.65f,
            intArrayOf(Color.argb(46, 216, 183, 124), Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, height * 0.48f, 0f, height.toFloat(),
            intArrayOf(Color.TRANSPARENT, Color.argb(140, 17, 17, 22), Color.argb(215, 17, 17, 22)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(110, 246, 239, 230) }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = (min(width, height) * 0.0025f).coerceAtLeast(2f)
        color = Color.argb(72, 216, 183, 124)
    }
    private val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(135, 246, 239, 230)
        textSize = (min(width, height) * 0.022f).coerceAtLeast(18f)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        letterSpacing = 0.25f
    }
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFF9F2")
        textSize = (min(width, height) * 0.048f).coerceAtLeast(32f)
        typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        setShadowLayer(12f, 0f, 3f, Color.argb(180, 0, 0, 0))
    }

    private val starCoords: List<Triple<Float, Float, Float>> = List(18) { i ->
        val x = ((i * 73 + 19) % 100) / 100f * width
        val y = ((i * 41 + 11) % 100) / 100f * height
        val r = (min(width, height) * (0.0018f + (i % 3) * 0.001f)).coerceAtLeast(1.5f)
        Triple(x, y, r)
    }

    fun drawFrame(
        canvas: Canvas,
        currentSlide: MindMovieSlideItem,
        currentBitmap: Bitmap?,
        nextSlide: MindMovieSlideItem?,
        nextBitmap: Bitmap?,
        visuals: SlideFrameVisuals,
    ) {
        // 1. Warm dark editorial backdrop
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), glowPaint)

        // 2. Current slide image (aspect-ratio-safe Fit + Ken Burns zoom) or celestial card
        if (currentBitmap != null && !currentBitmap.isRecycled) {
            drawSlideBitmap(canvas, currentBitmap, visuals.kenBurnsScale, visuals.imageAlpha * (1f - visuals.crossfadeNextAlpha))
        } else {
            drawCelestialPlaceholder(canvas, visuals.imageAlpha * (1f - visuals.crossfadeNextAlpha))
        }

        // 3. Crossfading next slide image
        if (nextSlide != null && visuals.crossfadeNextAlpha > 0.01f) {
            if (nextBitmap != null && !nextBitmap.isRecycled) {
                drawSlideBitmap(canvas, nextBitmap, 1.0f, visuals.crossfadeNextAlpha)
            } else {
                drawCelestialPlaceholder(canvas, visuals.crossfadeNextAlpha)
            }
        }

        // 4. Soft legibility scrim
        canvas.drawRect(0f, height * 0.45f, width.toFloat(), height.toFloat(), scrimPaint)

        // 5. Affirmation text overlay (fades in smoothly)
        val affirmation = currentSlide.slide.affirmationText.trim()
        val overlayAlpha = visuals.affirmationAlpha * (1f - visuals.crossfadeNextAlpha)
        if (affirmation.isNotEmpty() && overlayAlpha > 0.02f) {
            textPaint.alpha = (overlayAlpha * 255f).roundToInt().coerceIn(0, 255)
            val horizontalPad = (width * 0.1f).roundToInt()
            val textWidth = (width - horizontalPad * 2).coerceAtLeast(200)
            val layout = StaticLayout.Builder.obtain(affirmation, 0, affirmation.length, textPaint, textWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(0f, 1.22f)
                .setIncludePad(false)
                .build()

            val yPos = if (currentBitmap != null) {
                (height * 0.84f - layout.height).coerceAtLeast(height * 0.16f)
            } else {
                (height - layout.height) / 2f
            }

            canvas.save()
            canvas.translate(horizontalPad.toFloat(), yPos)
            layout.draw(canvas)
            canvas.restore()
        }

        // 6. Subtle watermark branding
        canvas.drawText("REVERIE", width / 2f, height * 0.94f, brandPaint)
    }

    private fun drawSlideBitmap(canvas: Canvas, bitmap: Bitmap, zoom: Float, alpha: Float) {
        val safeAlpha = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()
        if (safeAlpha <= 0) return
        val rect = ExportFrameLayoutCalculator.computeFitRect(
            srcWidth = bitmap.width,
            srcHeight = bitmap.height,
            canvasWidth = width,
            canvasHeight = height,
            zoomScale = zoom,
        )
        imagePaint.alpha = safeAlpha
        val src = Rect(0, 0, bitmap.width, bitmap.height)
        val dst = RectF(rect.left, rect.top, rect.right, rect.bottom)
        canvas.drawBitmap(bitmap, src, dst, imagePaint)
    }

    private fun drawCelestialPlaceholder(canvas: Canvas, alpha: Float) {
        val safeAlpha = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()
        if (safeAlpha <= 0) return
        starPaint.alpha = (safeAlpha * 0.45f).roundToInt()
        starCoords.forEach { (x, y, r) -> canvas.drawCircle(x, y, r, starPaint) }
        val inset = min(width, height) * 0.08f
        borderPaint.alpha = (safeAlpha * 0.35f).roundToInt()
        canvas.drawRoundRect(
            inset, inset, width - inset, height - inset,
            inset * 0.45f, inset * 0.45f,
            borderPaint,
        )
    }
}
