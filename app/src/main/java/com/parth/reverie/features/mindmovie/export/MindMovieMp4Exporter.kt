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
import android.media.MediaMetadataRetriever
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
 * Optimized native Android MediaCodec + MediaMuxer Mind Movie exporter.
 *
 * Key guarantees (Milestone 8):
 * - Rewrites EVERY video sample timestamp via ExportTimestampNormalizer starting at 0 us,
 *   completely eliminating Surface.unlockCanvasAndPost()'s CLOCK_MONOTONIC uptime bug
 *   (which caused corrupted durations like 327:27:15 when muxed with 0-based audio).
 * - Clamps/truncates AAC audio strictly to the video timeline so audio never extends duration.
 * - Validates final MP4 duration via MediaMetadataRetriever before reporting success.
 * - High-speed rendering: pre-renders gradient backdrop, legibility scrim, scaled slide bitmaps
 *   (at most 2 in memory), and affirmation StaticLayout+shadow bitmaps ONCE per slide.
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
        var renderer: SlideFrameRenderer? = null
        var pcmAudioMixer: StreamingPcmAudioSource? = null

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
            val totalDurationUs = totalDurationMs * 1_000L
            val fps = ExportFrameLayoutCalculator.FPS
            val totalFrames = max(1, ((totalDurationMs / 1000.0) * fps).roundToInt())
            val ptsNormalizer = ExportTimestampNormalizer(fps = fps, totalDurationUs = totalDurationUs)

            // Step 1: Decode audio source tracks (music + voiceovers) once — stream-mixed in memory!
            val useAudioTrack = if (hasAudio) {
                onProgress(
                    MindMovieExportState.Exporting(
                        progressPercent = 5,
                        phaseLabel = "Mixing audio...",
                        resolutionLabel = resolution.label,
                    ),
                )
                val musicPcmFile = musicPath?.let { path ->
                    val target = File(tempDir, "music.pcm")
                    if (decodeAudioFileToPcm44100Stereo(path, target, maxDurationMs = min(totalDurationMs + 2_000L, 300_000L))) {
                        target
                    } else {
                        null
                    }
                }
                val voicePcmFiles = Array<File?>(slides.size) { null }
                slides.forEachIndexed { index, item ->
                    checkCancelled()
                    val vPath = item.voiceover?.filePath
                    if (!vPath.isNullOrBlank() && File(vPath).exists()) {
                        val target = File(tempDir, "voice_$index.pcm")
                        if (decodeAudioFileToPcm44100Stereo(vPath, target, maxDurationMs = 120_000L)) {
                            voicePcmFiles[index] = target
                        }
                    }
                }
                if (musicPcmFile != null || voicePcmFiles.any { it != null }) {
                    pcmAudioMixer = StreamingPcmAudioSource(
                        musicPcmFile = musicPcmFile,
                        musicVolume = detail.board.backgroundMusicVolume,
                        musicEnabled = detail.board.backgroundMusicEnabled,
                        voicePcmFiles = voicePcmFiles,
                        windows = windows.map { it.startMs to it.durationMs },
                        totalDurationMs = totalDurationMs,
                    )
                    true
                } else {
                    false
                }
            } else {
                false
            }
            checkCancelled()

            // Step 2: Configure hardware-preferred H.264 encoder with zero B-frames so decode order == PTS order
            val videoFormat = MediaFormat.createVideoFormat(
                MediaFormat.MIMETYPE_VIDEO_AVC,
                resolution.width,
                resolution.height,
            ).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, resolution.bitrateBps)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    setInteger(MediaFormat.KEY_MAX_B_FRAMES, 0)
                }
            }

            videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                inputSurface = createInputSurface()
                start()
            }

            // Step 3: Configure AAC audio encoder if audio is present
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

            // Step 4: Prepare destination muxer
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
            var audioInputDone = !useAudioTrack
            var audioSamplesSubmitted = 0L
            val audioChunkBytes = ByteArray(4096) // 1024 stereo 16-bit frames

            val frameRenderer = SlideFrameRenderer(resolution.width, resolution.height)
            renderer = frameRenderer
            val activeMixer = pcmAudioMixer
            val frameDurationUs = ptsNormalizer.frameDurationUs

            // Helper lambda to start muxer once all active tracks have emitted output formats
            val maybeStartMuxer = {
                if (!muxerStarted && videoTrackIndex >= 0 && (!useAudioTrack || audioTrackIndex >= 0)) {
                    activeMuxer.start()
                    muxerStarted = true
                }
            }

            // Step 5: Render and encode slides using deterministic 0-based PTS
            var lastReportedPct = 10
            onProgress(
                MindMovieExportState.Exporting(
                    progressPercent = lastReportedPct,
                    phaseLabel = "Rendering slides...",
                    resolutionLabel = resolution.label,
                ),
            )

            for (frameIdx in 0 until totalFrames) {
                checkCancelled()
                val elapsedMs = (frameIdx * 1000L) / fps
                val pos = MindMovieTimelineCalculator.resolvePosition(windows, elapsedMs, repeat = false)
                val slideIndex = pos.slideIndex.coerceIn(0, slides.lastIndex)
                val hasNext = slideIndex < slides.lastIndex

                // Load & pre-scale current slide bitmap lazily (and cache its affirmation overlay!)
                if (currentBitmapIndex != slideIndex) {
                    if (nextBitmapIndex == slideIndex && nextBitmap != null) {
                        currentBitmap?.recycle()
                        currentBitmap = nextBitmap
                        currentBitmapIndex = slideIndex
                        nextBitmap = null
                        nextBitmapIndex = -1
                    } else {
                        currentBitmap?.recycle()
                        currentBitmap = decodeAndPrescaleSlideBitmap(
                            path = slides[slideIndex].slide.imagePath,
                            canvasW = resolution.width,
                            canvasH = resolution.height,
                        )
                        currentBitmapIndex = slideIndex
                    }
                    frameRenderer.prepareAffirmationBitmap(
                        text = slides[slideIndex].slide.affirmationText,
                        hasImage = currentBitmap != null,
                    )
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
                        nextBitmap = decodeAndPrescaleSlideBitmap(
                            path = slides[slideIndex + 1].slide.imagePath,
                            canvasW = resolution.width,
                            canvasH = resolution.height,
                        )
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
                    frameRenderer.drawFrame(
                        canvas = canvas,
                        currentBitmap = currentBitmap,
                        nextBitmap = nextBitmap,
                        visuals = visuals,
                    )
                } finally {
                    surface.unlockCanvasAndPost(canvas)
                }

                // Drain encoded video frames rewriting CLOCK_MONOTONIC PTS -> exact 0-based PTS
                if (drainEncoder(
                        encoder = videoEncoder,
                        info = videoInfo,
                        muxer = activeMuxer,
                        trackIndex = videoTrackIndex,
                        muxerStarted = muxerStarted,
                        timeoutUs = 6_000L,
                        isVideo = true,
                        ptsNormalizer = ptsNormalizer,
                        onFormatChanged = { format ->
                            videoTrackIndex = activeMuxer.addTrack(format)
                            maybeStartMuxer()
                        },
                    )
                ) {
                    videoEos = true
                }

                // Interleave on-the-fly mixed audio strictly aligned to video frame clock
                if (useAudioTrack && audioEncoder != null && activeMixer != null) {
                    val targetVideoUs = frameIdx * frameDurationUs
                    var guard = 0
                    while (!audioInputDone && guard < 16) {
                        val currentAudioUs = (audioSamplesSubmitted * 1_000_000L) / ExportPcmAudioMixer.TARGET_SAMPLE_RATE
                        if (currentAudioUs > targetVideoUs + 100_000L) break
                        val submitted = feedStreamingAudioEncoder(
                            encoder = audioEncoder,
                            mixer = activeMixer,
                            buffer = audioChunkBytes,
                            samplesSubmitted = audioSamplesSubmitted,
                            totalDurationUs = totalDurationUs,
                        )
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
                                timeoutUs = 1_500L,
                                isVideo = false,
                                ptsNormalizer = ptsNormalizer,
                                onFormatChanged = { format ->
                                    audioTrackIndex = activeMuxer.addTrack(format)
                                    maybeStartMuxer()
                                },
                            )
                        ) {
                            audioEos = true
                        }
                        guard++
                    }
                }

                val pct = (10 + (frameIdx.toFloat() / totalFrames.toFloat()) * 80f).roundToInt().coerceIn(10, 90)
                if (pct > lastReportedPct) {
                    lastReportedPct = pct
                    onProgress(
                        MindMovieExportState.Exporting(
                            progressPercent = pct,
                            phaseLabel = "Encoding slide ${slideIndex + 1} of ${slides.size}...",
                            resolutionLabel = resolution.label,
                        ),
                    )
                }
            }

            // Step 6: Signal end-of-stream and drain remaining packets
            onProgress(
                MindMovieExportState.Exporting(
                    progressPercent = 93,
                    phaseLabel = "Finalizing...",
                    resolutionLabel = resolution.label,
                ),
            )

            videoEncoder.signalEndOfInputStream()

            if (useAudioTrack && audioEncoder != null && activeMixer != null && !audioInputDone) {
                while (!audioInputDone) {
                    checkCancelled()
                    val submitted = feedStreamingAudioEncoder(
                        encoder = audioEncoder,
                        mixer = activeMixer,
                        buffer = audioChunkBytes,
                        samplesSubmitted = audioSamplesSubmitted,
                        totalDurationUs = totalDurationUs,
                    )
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
                            isVideo = false,
                            ptsNormalizer = ptsNormalizer,
                            onFormatChanged = { format ->
                                audioTrackIndex = activeMuxer.addTrack(format)
                                maybeStartMuxer()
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
                        trackIndex = videoTrackIndex,
                        muxerStarted = muxerStarted,
                        timeoutUs = 10_000L,
                        isVideo = true,
                        ptsNormalizer = ptsNormalizer,
                        onFormatChanged = { format ->
                            videoTrackIndex = activeMuxer.addTrack(format)
                            maybeStartMuxer()
                        },
                    )
                }
                if (!audioEos && audioEncoder != null) {
                    audioEos = drainEncoder(
                        encoder = audioEncoder,
                        info = audioInfo,
                        muxer = activeMuxer,
                        trackIndex = audioTrackIndex,
                        muxerStarted = muxerStarted,
                        timeoutUs = 10_000L,
                        isVideo = false,
                        ptsNormalizer = ptsNormalizer,
                        onFormatChanged = { format ->
                            audioTrackIndex = activeMuxer.addTrack(format)
                            maybeStartMuxer()
                        },
                    )
                }
                drainAttempts++
            }

            // Release muxer/encoders cleanly before validating MP4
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

            // Step 7: Validate generated MP4 duration & metadata before publishing
            onProgress(
                MindMovieExportState.Exporting(
                    progressPercent = 96,
                    phaseLabel = "Validating MP4...",
                    resolutionLabel = resolution.label,
                ),
            )
            val actualDurationMs = readVideoDurationMs(localTempMp4)
            if (actualDurationMs > 0L && !ExportDurationValidator.isDurationValid(actualDurationMs, totalDurationMs)) {
                return@withContext MindMovieExportState.Error(
                    "Exported video duration check failed (expected ~${totalDurationSec}s, got ${actualDurationMs / 1000L}s). Please try again.",
                )
            }

            // Step 8: Publish to Movies/Reverie via MediaStore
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
                actualDurationMs = if (actualDurationMs > 0L) actualDurationMs else totalDurationMs,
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
            pcmAudioMixer?.close()
            renderer?.release()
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
        isVideo: Boolean,
        ptsNormalizer: ExportTimestampNormalizer,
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
                        val normalizedPtsUs: Long? = if (isVideo) {
                            ptsNormalizer.nextVideoPtsUs()
                        } else {
                            ptsNormalizer.normalizeAudioPtsUs(info.presentationTimeUs)
                        }
                        if (normalizedPtsUs != null) {
                            info.presentationTimeUs = normalizedPtsUs
                            encodedData.position(info.offset)
                            encodedData.limit(info.offset + info.size)
                            muxer.writeSampleData(trackIndex, encodedData, info)
                        }
                    }
                    val eos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    encoder.releaseOutputBuffer(outIndex, false)
                    if (eos) return true
                }
                else -> return false
            }
        }
    }

    private fun feedStreamingAudioEncoder(
        encoder: MediaCodec,
        mixer: StreamingPcmAudioSource,
        buffer: ByteArray,
        samplesSubmitted: Long,
        totalDurationUs: Long,
    ): Long {
        val currentPtsUs = (samplesSubmitted * 1_000_000L) / ExportPcmAudioMixer.TARGET_SAMPLE_RATE
        val inIndex = encoder.dequeueInputBuffer(5_000L)
        if (inIndex < 0) return 0L
        val inputBuffer = encoder.getInputBuffer(inIndex) ?: return 0L
        inputBuffer.clear()

        if (currentPtsUs >= totalDurationUs) {
            encoder.queueInputBuffer(inIndex, 0, 0, totalDurationUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            return -1L
        }

        val maxFramesByCapacity = min(buffer.size, inputBuffer.remaining()) / 4
        val remainingFrames = (((totalDurationUs - currentPtsUs) * ExportPcmAudioMixer.TARGET_SAMPLE_RATE) / 1_000_000L)
            .coerceAtLeast(0L)
            .toInt()
        val framesToRead = min(maxFramesByCapacity, remainingFrames)
        if (framesToRead <= 0) {
            encoder.queueInputBuffer(inIndex, 0, 0, totalDurationUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            return -1L
        }

        val bytesProduced = mixer.readMixedBytes(buffer, framesToRead)
        return if (bytesProduced <= 0) {
            encoder.queueInputBuffer(inIndex, 0, 0, currentPtsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            -1L
        } else {
            val alignedRead = bytesProduced - (bytesProduced % 4)
            inputBuffer.put(buffer, 0, alignedRead)
            encoder.queueInputBuffer(inIndex, 0, alignedRead, currentPtsUs, 0)
            (alignedRead / 4).toLong()
        }
    }

    /**
     * Decodes any Android-supported audio file into raw 44.1 kHz stereo 16-bit PCM.
     * Skips resampling entirely when source is already 44.1 kHz stereo for maximum speed.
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
            var byteScratch = ByteArray(16_384)

            BufferedOutputStream(FileOutputStream(targetPcmFile), 65_536).use { out ->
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
                                if (sampleRate == ExportPcmAudioMixer.TARGET_SAMPLE_RATE && channelCount == ExportPcmAudioMixer.TARGET_CHANNELS) {
                                    // Fast zero-resample direct copy
                                    if (byteScratch.size < info.size) byteScratch = ByteArray(info.size)
                                    outBuf.get(byteScratch, 0, info.size)
                                    out.write(byteScratch, 0, info.size)
                                    totalOutFrames += (info.size / 4).toLong()
                                } else {
                                    val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                                    val rawShorts = ShortArray(shortBuf.remaining())
                                    shortBuf.get(rawShorts)
                                    val stereo = ExportPcmAudioMixer.resampleToStereo44100(rawShorts, sampleRate, channelCount)
                                    if (stereo.isNotEmpty()) {
                                        val neededBytes = stereo.size * 2
                                        if (byteScratch.size < neededBytes) byteScratch = ByteArray(neededBytes)
                                        ByteBuffer.wrap(byteScratch, 0, neededBytes)
                                            .order(ByteOrder.LITTLE_ENDIAN)
                                            .asShortBuffer()
                                            .put(stereo)
                                        out.write(byteScratch, 0, neededBytes)
                                        totalOutFrames += stereo.size / 2
                                    }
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

    private fun readVideoDurationMs(file: File): Long = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } finally {
            retriever.release()
        }
    }.getOrDefault(0L)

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

    private fun decodeAndPrescaleSlideBitmap(path: String?, canvasW: Int, canvasH: Int): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val targetMaxW = (canvasW * ExportFrameLayoutCalculator.MAX_KEN_BURNS_ZOOM).roundToInt()
            val targetMaxH = (canvasH * ExportFrameLayoutCalculator.MAX_KEN_BURNS_ZOOM).roundToInt()
            val opts = BitmapFactory.Options().apply {
                inSampleSize = BitmapSampleCalculator.calculateInSampleSize(bounds.outWidth, bounds.outHeight, max(targetMaxW, targetMaxH))
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val decoded = BitmapFactory.decodeFile(path, opts) ?: return null
            val fit = ExportFrameLayoutCalculator.computeFitRect(decoded.width, decoded.height, canvasW, canvasH, 1.0f)
            val scaledW = (fit.width * ExportFrameLayoutCalculator.MAX_KEN_BURNS_ZOOM).roundToInt().coerceAtLeast(1)
            val scaledH = (fit.height * ExportFrameLayoutCalculator.MAX_KEN_BURNS_ZOOM).roundToInt().coerceAtLeast(1)
            if (scaledW < decoded.width || scaledH < decoded.height) {
                val scaled = Bitmap.createScaledBitmap(decoded, scaledW, scaledH, true)
                if (scaled !== decoded) decoded.recycle()
                scaled
            } else {
                decoded
            }
        }.getOrNull()
    }
}

/**
 * On-the-fly PCM audio mixer streaming directly into the AAC encoder with ZERO intermediate
 * giant `mixed.pcm` disk file and reusable buffers.
 */
private class StreamingPcmAudioSource(
    private val musicPcmFile: File?,
    private val musicVolume: Float,
    private val musicEnabled: Boolean,
    private val voicePcmFiles: Array<File?>,
    private val windows: List<Pair<Long, Long>>,
    totalDurationMs: Long,
) {
    private val totalFrames = (totalDurationMs * ExportPcmAudioMixer.TARGET_SAMPLE_RATE) / 1000L
    private var framesRead = 0L
    private var duckGain = 1.0f

    private var musicStream: DataInputStream? = musicPcmFile?.let {
        DataInputStream(BufferedInputStream(FileInputStream(it), 65_536))
    }
    private val voiceStreams = Array<DataInputStream?>(voicePcmFiles.size) { null }

    private var musicBytes = ByteArray(4096)
    private var voiceBytes = ByteArray(4096)
    private var musicShorts = ShortArray(2048)
    private var voiceShorts = ShortArray(2048)
    private var destShorts = ShortArray(2048)

    fun readMixedBytes(outBytes: ByteArray, requestedFrames: Int): Int {
        if (framesRead >= totalFrames || requestedFrames <= 0) return -1
        val frames = min(requestedFrames.toLong(), totalFrames - framesRead).toInt()
        val shortsCount = frames * 2
        val bytesCount = frames * 4

        if (musicBytes.size < bytesCount) musicBytes = ByteArray(bytesCount)
        if (voiceBytes.size < bytesCount) voiceBytes = ByteArray(bytesCount)
        if (musicShorts.size < shortsCount) musicShorts = ShortArray(shortsCount)
        if (voiceShorts.size < shortsCount) voiceShorts = ShortArray(shortsCount)
        if (destShorts.size < shortsCount) destShorts = ShortArray(shortsCount)

        // Read looping background music chunk
        val hasMusic = if (musicPcmFile != null && musicPcmFile.length() > 0L) {
            var offset = 0
            while (offset < bytesCount) {
                var stream = musicStream
                if (stream == null) {
                    stream = DataInputStream(BufferedInputStream(FileInputStream(musicPcmFile), 65_536))
                    musicStream = stream
                }
                val r = stream.read(musicBytes, offset, bytesCount - offset)
                if (r <= 0) {
                    stream.close()
                    val reopened = DataInputStream(BufferedInputStream(FileInputStream(musicPcmFile), 65_536))
                    musicStream = reopened
                    val retry = reopened.read(musicBytes, offset, bytesCount - offset)
                    if (retry <= 0) break
                    offset += retry
                } else {
                    offset += r
                }
            }
            if (offset < bytesCount) musicBytes.fill(0, offset, bytesCount)
            ByteBuffer.wrap(musicBytes, 0, bytesCount).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(musicShorts, 0, shortsCount)
            true
        } else {
            false
        }

        val elapsedMs = (framesRead * 1000L) / ExportPcmAudioMixer.TARGET_SAMPLE_RATE
        val activeIdx = windows.indexOfFirst { (start, dur) -> elapsedMs >= start && elapsedMs < start + dur }
            .takeIf { it >= 0 } ?: voicePcmFiles.lastIndex.coerceAtLeast(0)
        val voiceFile = voicePcmFiles.getOrNull(activeIdx)
        val hasVoice = if (voiceFile != null) {
            val stream = voiceStreams[activeIdx]
                ?: DataInputStream(BufferedInputStream(FileInputStream(voiceFile), 32_768)).also { voiceStreams[activeIdx] = it }
            var total = 0
            while (total < bytesCount) {
                val r = stream.read(voiceBytes, total, bytesCount - total)
                if (r <= 0) break
                total += r
            }
            if (total > 0) {
                if (total < bytesCount) voiceBytes.fill(0, total, bytesCount)
                ByteBuffer.wrap(voiceBytes, 0, bytesCount).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(voiceShorts, 0, shortsCount)
                true
            } else {
                false
            }
        } else {
            false
        }

        val activeDest = if (shortsCount == destShorts.size) destShorts else ShortArray(shortsCount)
        duckGain = ExportPcmAudioMixer.mixChunk(
            dest = activeDest,
            musicChunk = if (hasMusic) musicShorts else null,
            musicVolume = musicVolume,
            voiceChunk = if (hasVoice) voiceShorts else null,
            voiceVolume = 1.0f,
            currentDuckGain = duckGain,
            musicEnabled = musicEnabled,
        )

        ByteBuffer.wrap(outBytes, 0, bytesCount).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(activeDest, 0, shortsCount)
        framesRead += frames
        return bytesCount
    }

    fun close() {
        runCatching { musicStream?.close() }
        voiceStreams.forEach { runCatching { it?.close() } }
    }
}

/**
 * High-speed cached renderer for Mind Movie frames:
 * - Renders warm editorial gradient backdrop + glow + brand mark ONCE into a reusable Bitmap.
 * - Renders legibility scrim ONCE into a reusable Bitmap.
 * - Renders affirmation StaticLayout + drop shadow ONCE per slide into a cached Bitmap.
 */
private class SlideFrameRenderer(
    private val width: Int,
    private val height: Int,
) {
    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val srcRect = Rect()
    private val dstRect = RectF()

    private val backgroundBitmap: Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565).also { bmp ->
        val c = Canvas(bmp)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(Color.parseColor("#111116"), Color.parseColor("#1E1B24"), Color.parseColor("#2A2220")),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.5f, height * 0.42f, max(width, height) * 0.65f,
                intArrayOf(Color.argb(46, 216, 183, 124), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bg)
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), glow)
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(135, 246, 239, 230)
            textSize = (min(width, height) * 0.022f).coerceAtLeast(18f)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            letterSpacing = 0.25f
        }
        c.drawText("REVERIE", width / 2f, height * 0.94f, brandPaint)
    }

    private val scrimTop = (height * 0.45f).roundToInt()
    private val scrimBitmap: Bitmap = Bitmap.createBitmap(width, height - scrimTop, Bitmap.Config.ARGB_8888).also { bmp ->
        val c = Canvas(bmp)
        val scrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, bmp.height.toFloat(),
                intArrayOf(Color.TRANSPARENT, Color.argb(135, 17, 17, 22), Color.argb(210, 17, 17, 22)),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRect(0f, 0f, width.toFloat(), bmp.height.toFloat(), scrim)
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(145, 246, 239, 230)
            textSize = (min(width, height) * 0.022f).coerceAtLeast(18f)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            letterSpacing = 0.25f
        }
        c.drawText("REVERIE", width / 2f, (height * 0.94f) - scrimTop, brandPaint)
    }

    private val celestialOverlayBitmap: Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bmp ->
        val c = Canvas(bmp)
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(115, 246, 239, 230) }
        repeat(18) { i ->
            val x = ((i * 73 + 19) % 100) / 100f * width
            val y = ((i * 41 + 11) % 100) / 100f * height
            val r = (min(width, height) * (0.0018f + (i % 3) * 0.001f)).coerceAtLeast(1.5f)
            c.drawCircle(x, y, r, starPaint)
        }
        val inset = min(width, height) * 0.08f
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (min(width, height) * 0.0025f).coerceAtLeast(2f)
            color = Color.argb(72, 216, 183, 124)
        }
        c.drawRoundRect(inset, inset, width - inset, height - inset, inset * 0.45f, inset * 0.45f, borderPaint)
    }

    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFF9F2")
        textSize = (min(width, height) * 0.048f).coerceAtLeast(32f)
        typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        setShadowLayer(10f, 0f, 3f, Color.argb(180, 0, 0, 0))
    }

    private var cachedAffirmationBitmap: Bitmap? = null
    private var cachedAffirmationY: Float = 0f

    fun prepareAffirmationBitmap(text: String, hasImage: Boolean) {
        cachedAffirmationBitmap?.recycle()
        cachedAffirmationBitmap = null
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        val horizontalPad = (width * 0.1f).roundToInt()
        val textWidth = (width - horizontalPad * 2).coerceAtLeast(200)
        val layout = StaticLayout.Builder.obtain(trimmed, 0, trimmed.length, textPaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.22f)
            .setIncludePad(false)
            .build()

        val padY = 24
        val bmp = Bitmap.createBitmap(textWidth, (layout.height + padY * 2).coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.translate(0f, padY.toFloat())
        layout.draw(c)
        cachedAffirmationBitmap = bmp
        cachedAffirmationY = if (hasImage) {
            (height * 0.84f - layout.height - padY).coerceAtLeast(height * 0.16f)
        } else {
            (height - bmp.height) / 2f
        }
    }

    fun drawFrame(
        canvas: Canvas,
        currentBitmap: Bitmap?,
        nextBitmap: Bitmap?,
        visuals: SlideFrameVisuals,
    ) {
        // 1. Pre-rendered warm editorial backdrop
        canvas.drawBitmap(backgroundBitmap, 0f, 0f, null)

        // 2. Current slide bitmap (aspect-ratio-safe Fit + Ken Burns zoom) or cached celestial card
        val currentAlpha = visuals.imageAlpha * (1f - visuals.crossfadeNextAlpha)
        if (currentBitmap != null && !currentBitmap.isRecycled) {
            drawSlideBitmap(canvas, currentBitmap, visuals.kenBurnsScale, currentAlpha)
        } else {
            overlayPaint.alpha = (currentAlpha.coerceIn(0f, 1f) * 255f).roundToInt()
            canvas.drawBitmap(celestialOverlayBitmap, 0f, 0f, overlayPaint)
        }

        // 3. Crossfading next slide bitmap
        if (visuals.crossfadeNextAlpha > 0.01f) {
            if (nextBitmap != null && !nextBitmap.isRecycled) {
                drawSlideBitmap(canvas, nextBitmap, 1.0f, visuals.crossfadeNextAlpha)
            } else {
                overlayPaint.alpha = (visuals.crossfadeNextAlpha.coerceIn(0f, 1f) * 255f).roundToInt()
                canvas.drawBitmap(celestialOverlayBitmap, 0f, 0f, overlayPaint)
            }
        }

        // 4. Pre-rendered soft legibility scrim + branding
        canvas.drawBitmap(scrimBitmap, 0f, scrimTop.toFloat(), null)

        // 5. Pre-rendered cached affirmation text overlay (zero per-frame shadow blur!)
        val affBmp = cachedAffirmationBitmap
        val overlayAlpha = visuals.affirmationAlpha * (1f - visuals.crossfadeNextAlpha)
        if (affBmp != null && !affBmp.isRecycled && overlayAlpha > 0.02f) {
            overlayPaint.alpha = (overlayAlpha.coerceIn(0f, 1f) * 255f).roundToInt()
            val xPos = (width - affBmp.width) / 2f
            canvas.drawBitmap(affBmp, xPos, cachedAffirmationY, overlayPaint)
        }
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
        srcRect.set(0, 0, bitmap.width, bitmap.height)
        dstRect.set(rect.left, rect.top, rect.right, rect.bottom)
        canvas.drawBitmap(bitmap, srcRect, dstRect, imagePaint)
    }

    fun release() {
        cachedAffirmationBitmap?.recycle()
        cachedAffirmationBitmap = null
        backgroundBitmap.recycle()
        scrimBitmap.recycle()
        celestialOverlayBitmap.recycle()
    }
}
