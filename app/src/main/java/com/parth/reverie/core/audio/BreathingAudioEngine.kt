package com.parth.reverie.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Computes effective ambient music gain accounting for user volume, mute toggle,
 * guided-voice ducking, and transient AudioFocus ducking.
 */
object BreathingAudioMixCalculator {
    const val VOICE_DUCK_FACTOR: Float = 0.45f
    const val FOCUS_DUCK_FACTOR: Float = 0.35f

    fun effectiveMusicGain(
        musicEnabled: Boolean,
        userMusicVolume: Float,
        isVoiceSpeaking: Boolean,
        isFocusDucked: Boolean,
    ): Float {
        if (!musicEnabled) return 0f
        val base = userMusicVolume.coerceIn(0f, 1f)
        val voiceMult = if (isVoiceSpeaking) VOICE_DUCK_FACTOR else 1.0f
        val focusMult = if (isFocusDucked) FOCUS_DUCK_FACTOR else 1.0f
        return (base * voiceMult * focusMult).coerceIn(0f, 1f)
    }
}

/**
 * Continuous AudioTrack playback engine for the breathing ambient soundscape.
 * Features smooth 2.5s fade-in/out, voice ducking, AudioFocus handling (calls, notifications),
 * pause/resume, and deterministic thread/resource cleanup.
 */
@Singleton
class BreathingAudioEngine @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val generator = AmbientSoundscapeGenerator(sampleRate = SAMPLE_RATE)

    @Volatile private var musicEnabled: Boolean = true
    @Volatile private var userVolume: Float = 0.65f
    @Volatile private var isVoiceSpeaking: Boolean = false
    @Volatile private var isFocusDucked: Boolean = false
    @Volatile private var wantFadeOut: Boolean = false
    @Volatile private var activeFadeDurationMs: Double = AmbientSoundscapeGenerator.DEFAULT_FADE_DURATION_MS
    private val isRunning = AtomicBoolean(false)

    private var workerThread: Thread? = null
    private var audioTrack: AudioTrack? = null
    private var focusRequest: AudioFocusRequest? = null
    private var onFocusLostCallback: (() -> Unit)? = null

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        handleAudioFocusChange(change)
    }

    internal fun handleAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                isFocusDucked = false
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                isFocusDucked = true
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS,
            -> {
                // Incoming phone call or another media app claimed audio focus
                onFocusLostCallback?.invoke()
            }
        }
    }

    fun setOnFocusLostListener(listener: (() -> Unit)?) {
        onFocusLostCallback = listener
    }

    fun configure(enabled: Boolean, volume: Float) {
        musicEnabled = enabled
        userVolume = volume.coerceIn(0f, 1f)
    }

    fun setVoiceSpeaking(speaking: Boolean) {
        isVoiceSpeaking = speaking
    }

    fun requestSessionFocus(): Boolean {
        if (focusRequest != null) return true
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAcceptsDelayedFocusGain(false)
            .setOnAudioFocusChangeListener(focusChangeListener)
            .build()
        focusRequest = req
        val granted = audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (!granted) focusRequest = null
        return granted
    }

    fun start(fadeInDurationMs: Double = AmbientSoundscapeGenerator.DEFAULT_FADE_DURATION_MS) {
        if (isRunning.get()) {
            wantFadeOut = false
            activeFadeDurationMs = fadeInDurationMs
            return
        }
        wantFadeOut = false
        activeFadeDurationMs = fadeInDurationMs
        isFocusDucked = false
        generator.reset()

        if (!requestSessionFocus()) return
        isRunning.set(true)

        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(BUFFER_FRAMES * 4)

        val track = runCatching {
            AudioTrack.Builder()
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
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: run {
            isRunning.set(false)
            return
        }

        audioTrack = track
        runCatching { track.play() }

        val thread = Thread({
            val pcm = ShortArray(BUFFER_FRAMES * 2)
            try {
                while (isRunning.get()) {
                    val target = BreathingAudioMixCalculator.effectiveMusicGain(
                        musicEnabled = musicEnabled,
                        userMusicVolume = userVolume,
                        isVoiceSpeaking = isVoiceSpeaking,
                        isFocusDucked = isFocusDucked,
                    )
                    val env = generator.fillStereoPcm16(
                        output = pcm,
                        targetGain = target,
                        fadeIn = !wantFadeOut,
                        fadeDurationMs = activeFadeDurationMs,
                    )
                    track.write(pcm, 0, pcm.size)
                    if (wantFadeOut && env <= 0.001) {
                        break
                    }
                }
            } finally {
                isRunning.set(false)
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
        }, "ReverieBreathingAmbient")
        thread.isDaemon = true
        workerThread = thread
        thread.start()
    }

    /**
     * Smoothly fades out the ambient soundscape and releases the AudioTrack.
     * Pass [gentle] = true for natural session end (~2.5s fade), false for pause/stop (~220ms fade).
     */
    fun stop(gentle: Boolean = false, releaseFocus: Boolean = true) {
        activeFadeDurationMs = if (gentle) {
            AmbientSoundscapeGenerator.DEFAULT_FADE_DURATION_MS
        } else {
            FAST_FADE_OUT_MS
        }
        wantFadeOut = true

        val thread = workerThread
        workerThread = null
        if (thread != null) {
            if (gentle) {
                // Allow gentle fade-out in the background without blocking UI thread
                Thread({
                    runCatching { thread.join(3_000L) }
                    isRunning.set(false)
                    if (releaseFocus) abandonFocus()
                }, "ReverieBreathingFadeOut").apply {
                    isDaemon = true
                    start()
                }
                return
            } else {
                runCatching { thread.join(350L) }
                isRunning.set(false)
            }
        } else {
            isRunning.set(false)
        }

        audioTrack?.let { track ->
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.pause()
                track.flush()
                track.release()
            }
            audioTrack = null
        }
        if (releaseFocus) abandonFocus()
    }

    fun abandonFocus() {
        focusRequest?.let { runCatching { audioManager.abandonAudioFocusRequest(it) } }
        focusRequest = null
    }

    fun release() {
        onFocusLostCallback = null
        stop(gentle = false, releaseFocus = true)
    }

    companion object {
        private const val SAMPLE_RATE = 44_100
        private const val BUFFER_FRAMES = 2_048
        private const val FAST_FADE_OUT_MS = 220.0
    }
}
