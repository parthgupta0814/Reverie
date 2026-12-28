package com.parth.reverie.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

enum class AudioPlaybackState {
    STOPPED,
    PLAYING,
    PAUSED,
    PAUSED_BY_AUDIO_FOCUS,
}

data class FrequencyAudioUiState(
    val selectedPreset: FrequencyPreset = FrequencyPreset.HZ_432,
    val playbackState: AudioPlaybackState = AudioPlaybackState.STOPPED,
    val volume: Float = 0.7f,
    val selectedDurationMinutes: Int = 10,
    val remainingSeconds: Long = 10 * 60L,
    val ducked: Boolean = false,
)

/**
 * Android AudioTrack frequency tone & stereo binaural beat engine.
 * Handles AudioFocus loss/ducking, smooth fade envelopes, duration countdown, and safe cleanup.
 * Note: Tones are presented strictly as calming ambient audio experiences, not medical treatments.
 */
@Singleton
class FrequencyAudioEngine @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val sampleGenerator = AudioSampleGenerator(sampleRate = SAMPLE_RATE)

    private val _state = MutableStateFlow(FrequencyAudioUiState())
    val state: StateFlow<FrequencyAudioUiState> = _state.asStateFlow()

    @Volatile private var activePreset: FrequencyPreset = FrequencyPreset.HZ_432
    @Volatile private var targetVolume: Float = 0.7f
    @Volatile private var duckMultiplier: Float = 1.0f
    @Volatile private var wantFadeOut: Boolean = false
    @Volatile private var sessionEndElapsedMs: Long = 0L
    @Volatile private var pausedRemainingMs: Long = 10 * 60_000L
    private val isRunning = AtomicBoolean(false)

    private var workerThread: Thread? = null
    private var audioTrack: AudioTrack? = null
    private var focusRequest: AudioFocusRequest? = null

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        handleAudioFocusChange(focusChange)
    }

    internal fun handleAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                duckMultiplier = 1.0f
                _state.update { it.copy(ducked = false) }
                if (_state.value.playbackState == AudioPlaybackState.PAUSED_BY_AUDIO_FOCUS) {
                    resume()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                duckMultiplier = 0.35f
                _state.update { it.copy(ducked = true) }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (_state.value.playbackState == AudioPlaybackState.PLAYING) {
                    pauseInternal(AudioPlaybackState.PAUSED_BY_AUDIO_FOCUS)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                stop()
            }
        }
    }

    fun selectPreset(preset: FrequencyPreset) {
        activePreset = preset
        _state.update { it.copy(selectedPreset = preset) }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        targetVolume = clamped
        _state.update { it.copy(volume = clamped) }
    }

    fun setDurationMinutes(minutes: Int) {
        val safeMinutes = minutes.coerceIn(1, 120)
        val totalMs = safeMinutes * 60_000L
        if (_state.value.playbackState == AudioPlaybackState.PLAYING) {
            sessionEndElapsedMs = SystemClock.elapsedRealtime() + totalMs
        } else {
            pausedRemainingMs = totalMs
        }
        _state.update {
            it.copy(
                selectedDurationMinutes = safeMinutes,
                remainingSeconds = safeMinutes * 60L,
            )
        }
    }

    fun play() {
        val current = _state.value
        if (current.playbackState == AudioPlaybackState.PLAYING) return

        val remainingMs = if (
            current.playbackState == AudioPlaybackState.PAUSED ||
            current.playbackState == AudioPlaybackState.PAUSED_BY_AUDIO_FOCUS
        ) {
            pausedRemainingMs.coerceAtLeast(1_000L)
        } else {
            current.selectedDurationMinutes * 60_000L
        }
        pausedRemainingMs = remainingMs
        sessionEndElapsedMs = SystemClock.elapsedRealtime() + remainingMs
        activePreset = current.selectedPreset
        targetVolume = current.volume

        if (!requestAudioFocus()) {
            return
        }

        startWorker()
        _state.update {
            it.copy(
                playbackState = AudioPlaybackState.PLAYING,
                remainingSeconds = (remainingMs + 999L) / 1000L,
            )
        }
    }

    fun pause() {
        if (_state.value.playbackState != AudioPlaybackState.PLAYING) return
        pauseInternal(AudioPlaybackState.PAUSED)
    }

    private fun pauseInternal(targetState: AudioPlaybackState) {
        pausedRemainingMs = (sessionEndElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        stopWorkerWithFade()
        if (targetState == AudioPlaybackState.PAUSED) {
            abandonAudioFocus()
        }
        _state.update {
            it.copy(
                playbackState = targetState,
                remainingSeconds = (pausedRemainingMs + 999L) / 1000L,
            )
        }
    }

    fun resume() {
        val state = _state.value.playbackState
        if (state == AudioPlaybackState.PAUSED || state == AudioPlaybackState.PAUSED_BY_AUDIO_FOCUS) {
            play()
        }
    }

    fun stop() {
        stopWorkerWithFade()
        abandonAudioFocus()
        duckMultiplier = 1.0f
        val resetMs = _state.value.selectedDurationMinutes * 60_000L
        pausedRemainingMs = resetMs
        _state.update {
            it.copy(
                playbackState = AudioPlaybackState.STOPPED,
                remainingSeconds = resetMs / 1000L,
                ducked = false,
            )
        }
    }

    fun release() {
        stop()
    }

    private fun requestAudioFocus(): Boolean {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
            .setAcceptsDelayedFocusGain(true)
            .setOnAudioFocusChangeListener(focusChangeListener)
            .build()
        focusRequest = request
        val result = audioManager.requestAudioFocus(request)
        return result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonAudioFocus() {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    private fun startWorker() {
        stopWorkerWithFade()
        wantFadeOut = false
        isRunning.set(true)
        sampleGenerator.reset()

        val minBufBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(BUFFER_FRAMES * 4)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build(),
            )
            .setBufferSizeInBytes(minBufBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack = track
        track.play()

        val thread = Thread({
            val pcm = ShortArray(BUFFER_FRAMES * 2)
            var lastPostedSec = -1L
            try {
                while (isRunning.get()) {
                    val remainingMs = sessionEndElapsedMs - SystemClock.elapsedRealtime()
                    if (remainingMs <= 0L) {
                        wantFadeOut = true
                    }

                    val preset = activePreset
                    val gain = (targetVolume * duckMultiplier).toDouble()
                    val fadeIn = !wantFadeOut
                    val env = sampleGenerator.fillStereoPcm16(
                        output = pcm,
                        leftHz = preset.leftHz,
                        rightHz = preset.rightHz,
                        targetGain = gain,
                        fadeIn = fadeIn,
                    )

                    track.write(pcm, 0, pcm.size)

                    val sec = ((remainingMs.coerceAtLeast(0L)) + 999L) / 1000L
                    if (sec != lastPostedSec) {
                        lastPostedSec = sec
                        _state.update { it.copy(remainingSeconds = sec) }
                    }

                    if (wantFadeOut && env <= 0.0005) {
                        if (remainingMs <= 0L) {
                            isRunning.set(false)
                            abandonAudioFocus()
                            val resetSec = _state.value.selectedDurationMinutes * 60L
                            pausedRemainingMs = resetSec * 1000L
                            _state.update {
                                it.copy(
                                    playbackState = AudioPlaybackState.STOPPED,
                                    remainingSeconds = resetSec,
                                    ducked = false,
                                )
                            }
                        }
                        break
                    }
                }
            } finally {
                runCatching {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.pause()
                    }
                    track.flush()
                    track.release()
                }
                if (audioTrack === track) {
                    audioTrack = null
                }
            }
        }, "ReverieFrequencyAudio")
        thread.isDaemon = true
        workerThread = thread
        thread.start()
    }

    private fun stopWorkerWithFade() {
        val thread = workerThread ?: return
        wantFadeOut = true
        isRunning.set(true) // Let current iteration fade out briefly
        runCatching { thread.join(250L) }
        isRunning.set(false)
        runCatching { thread.join(250L) }
        workerThread = null
        audioTrack?.let { track ->
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                }
                track.flush()
                track.release()
            }
            audioTrack = null
        }
    }

    companion object {
        private const val SAMPLE_RATE = 44_100
        private const val BUFFER_FRAMES = 2_048
    }
}
