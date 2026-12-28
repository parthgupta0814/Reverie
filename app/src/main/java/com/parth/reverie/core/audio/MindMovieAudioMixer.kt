package com.parth.reverie.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure ducking calculator ensuring background music smoothly drops to ~25% when a voiceover
 * plays and gently restores when the voiceover ends.
 */
object DuckingCurveCalculator {
    const val DUCK_FACTOR: Float = 0.25f

    fun stepVolume(current: Float, target: Float, stepPerTick: Float): Float {
        val safeTarget = target.coerceIn(0f, 1f)
        val safeStep = stepPerTick.coerceAtLeast(0.01f)
        return when {
            current < safeTarget -> (current + safeStep).coerceAtMost(safeTarget)
            current > safeTarget -> (current - safeStep).coerceAtLeast(safeTarget)
            else -> safeTarget
        }
    }

    fun targetMusicGain(baseVolume: Float, isVoiceoverPlaying: Boolean, isFocusDucked: Boolean): Float {
        val clamped = baseVolume.coerceIn(0f, 1f)
        val voiceMultiplier = if (isVoiceoverPlaying) DUCK_FACTOR else 1.0f
        val focusMultiplier = if (isFocusDucked) 0.35f else 1.0f
        return (clamped * voiceMultiplier * focusMultiplier).coerceIn(0f, 1f)
    }
}

/**
 * Coordinates looping local background music and single-stream slide voiceovers during
 * Mind Movie playback (plus editor previews). Guarantees zero overlapping voiceovers,
 * smooth gradual ducking to ~25%, AudioFocus handling, and full resource cleanup.
 */
@Singleton
class MindMovieAudioMixer @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var musicPlayer: MediaPlayer? = null
    private var voiceoverPlayer: MediaPlayer? = null
    private var fadeJob: Job? = null
    private var focusRequest: AudioFocusRequest? = null

    private var baseMusicVolume: Float = 0.6f
    private var currentMusicVolume: Float = 0.6f
    private var isVoiceoverActive: Boolean = false
    private var isFocusDucked: Boolean = false
    private var onFocusLostCallback: (() -> Unit)? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                isFocusDucked = false
                animateMusicVolume()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                isFocusDucked = true
                animateMusicVolume()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS,
            -> {
                pauseAll()
                onFocusLostCallback?.invoke()
            }
        }
    }

    fun setOnFocusLostListener(listener: (() -> Unit)?) {
        onFocusLostCallback = listener
    }

    fun prepareAndStartBackgroundMusic(filePath: String?, volume: Float, enabled: Boolean) {
        stopBackgroundMusic()
        baseMusicVolume = volume.coerceIn(0f, 1f)
        if (!enabled || filePath.isNullOrBlank()) return
        val file = File(filePath)
        if (!file.exists()) return
        if (!requestAudioFocus()) return

        runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                setDataSource(file.absolutePath)
                isLooping = true
                prepare()
                val startGain = DuckingCurveCalculator.targetMusicGain(
                    baseVolume = baseMusicVolume,
                    isVoiceoverPlaying = isVoiceoverActive,
                    isFocusDucked = isFocusDucked,
                )
                currentMusicVolume = startGain
                setVolume(startGain, startGain)
                start()
            }
            musicPlayer = player
        }
    }

    fun setBackgroundMusicVolume(volume: Float) {
        baseMusicVolume = volume.coerceIn(0f, 1f)
        animateMusicVolume()
    }

    fun playVoiceover(filePath: String?, onComplete: (() -> Unit)? = null) {
        // Guarantee zero overlapping voiceovers
        stopVoiceover()
        if (filePath.isNullOrBlank()) return
        val file = File(filePath)
        if (!file.exists()) return
        if (!requestAudioFocus()) return

        isVoiceoverActive = true
        animateMusicVolume()

        runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    stopVoiceover()
                    onComplete?.invoke()
                }
                setOnErrorListener { _, _, _ ->
                    stopVoiceover()
                    onComplete?.invoke()
                    true
                }
                start()
            }
            voiceoverPlayer = player
        }.onFailure {
            isVoiceoverActive = false
            animateMusicVolume()
            onComplete?.invoke()
        }
    }

    fun pauseAll() {
        runCatching { if (musicPlayer?.isPlaying == true) musicPlayer?.pause() }
        runCatching { if (voiceoverPlayer?.isPlaying == true) voiceoverPlayer?.pause() }
    }

    fun resumeMusicIfPrepared() {
        if (!requestAudioFocus()) return
        runCatching {
            if (musicPlayer != null && musicPlayer?.isPlaying == false) {
                musicPlayer?.start()
            }
        }
    }

    fun resumeVoiceoverIfPrepared() {
        runCatching {
            if (voiceoverPlayer != null && voiceoverPlayer?.isPlaying == false) {
                voiceoverPlayer?.start()
            }
        }
    }

    fun stopVoiceover() {
        voiceoverPlayer?.let { player ->
            runCatching {
                player.setOnCompletionListener(null)
                player.setOnErrorListener(null)
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
        voiceoverPlayer = null
        if (isVoiceoverActive) {
            isVoiceoverActive = false
            animateMusicVolume()
        }
    }

    fun stopBackgroundMusic() {
        fadeJob?.cancel()
        musicPlayer?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
        musicPlayer = null
    }

    fun releaseAll() {
        stopVoiceover()
        stopBackgroundMusic()
        abandonAudioFocus()
        onFocusLostCallback = null
    }

    private fun animateMusicVolume() {
        val player = musicPlayer ?: return
        val target = DuckingCurveCalculator.targetMusicGain(
            baseVolume = baseMusicVolume,
            isVoiceoverPlaying = isVoiceoverActive,
            isFocusDucked = isFocusDucked,
        )
        fadeJob?.cancel()
        fadeJob = scope.launch {
            while (kotlin.math.abs(currentMusicVolume - target) > 0.005f) {
                currentMusicVolume = DuckingCurveCalculator.stepVolume(currentMusicVolume, target, 0.05f)
                runCatching { player.setVolume(currentMusicVolume, currentMusicVolume) }
                delay(30L)
            }
            currentMusicVolume = target
            runCatching { player.setVolume(target, target) }
        }
    }

    private fun requestAudioFocus(): Boolean {
        if (focusRequest != null) return true
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setOnAudioFocusChangeListener(focusListener)
            .build()
        focusRequest = req
        return audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonAudioFocus() {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }
}
