package com.parth.reverie.core.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import com.parth.reverie.core.storage.LocalStorageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class RecordedVoiceover(
    val filePath: String,
    val durationMs: Long,
)

/**
 * Wraps native Android MediaRecorder for private .m4a (AAC) slide voiceover recording.
 * Handles API 31+ constructors, interruption safety, and orphan-file cleanup on failure.
 */
@Singleton
class VoiceoverRecorder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storageManager: LocalStorageManager,
) {
    private var recorder: MediaRecorder? = null
    private var activeFile: File? = null
    private var startedAtElapsedMs: Long = 0L

    val isRecording: Boolean get() = recorder != null

    fun currentDurationMs(): Long =
        if (isRecording) (SystemClock.elapsedRealtime() - startedAtElapsedMs).coerceAtLeast(0L) else 0L

    fun startRecording(
        maxDurationMs: Long = 120_000L,
        onMaxDurationReached: (() -> Unit)? = null,
    ): Result<File> {
        if (isRecording) return Result.failure(IllegalStateException("Already recording"))

        val outputFile = File(storageManager.getAudioRecordingsDir(), "vo_${UUID.randomUUID()}.m4a")
        return runCatching {
            val instance = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            instance.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(64_000)
                setAudioSamplingRate(44_100)
                if (maxDurationMs > 0L) {
                    setMaxDuration(maxDurationMs.toInt())
                }
                setOnInfoListener { _, what, _ ->
                    if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                        onMaxDurationReached?.invoke()
                    }
                }
                setOutputFile(outputFile.absolutePath)
                prepare()
                start()
            }
            recorder = instance
            activeFile = outputFile
            startedAtElapsedMs = SystemClock.elapsedRealtime()
            outputFile
        }.onFailure {
            outputFile.delete()
            releaseRecorder()
        }
    }

    fun stopRecording(): Result<RecordedVoiceover> {
        val current = recorder ?: return Result.failure(IllegalStateException("Not recording"))
        val file = activeFile ?: return Result.failure(IllegalStateException("Missing recording file"))
        val durationMs = (SystemClock.elapsedRealtime() - startedAtElapsedMs).coerceAtLeast(0L)

        return runCatching {
            current.stop()
            if (!file.exists() || file.length() == 0L) {
                file.delete()
                throw IllegalStateException("Recording produced an empty file.")
            }
            RecordedVoiceover(
                filePath = file.absolutePath,
                durationMs = durationMs,
            )
        }.onFailure {
            file.delete()
        }.also {
            releaseRecorder()
        }
    }

    fun cancelRecording() {
        val file = activeFile
        runCatching { recorder?.stop() }
        releaseRecorder()
        file?.delete()
    }

    private fun releaseRecorder() {
        runCatching {
            recorder?.reset()
            recorder?.release()
        }
        recorder = null
        activeFile = null
        startedAtElapsedMs = 0L
    }
}
