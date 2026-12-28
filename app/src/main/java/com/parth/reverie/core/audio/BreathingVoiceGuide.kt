package com.parth.reverie.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Guided spoken cue engine backed by native Android TextToSpeech.
 * Uses calm speech pacing, QUEUE_FLUSH to prevent overlapping cues,
 * UtteranceProgressListener callbacks so background music smoothly ducks during speech,
 * and graceful fallback if a TTS engine is unavailable on the device.
 */
@Singleton
class BreathingVoiceGuide @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private var tts: TextToSpeech? = null
    private var isInitializing: Boolean = false
    private var pendingUtterance: Pair<String, Float>? = null
    private var onSpeakingChanged: ((Boolean) -> Unit)? = null

    private val _isAvailable = MutableStateFlow(true)
    val isAvailable: StateFlow<Boolean> = _isAvailable.asStateFlow()

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    fun setOnSpeakingChangedListener(listener: ((Boolean) -> Unit)?) {
        onSpeakingChanged = listener
    }

    fun warmUp() {
        if (tts != null || isInitializing) return
        isInitializing = true
        runCatching {
            tts = TextToSpeech(context) { status ->
                isInitializing = false
                if (status == TextToSpeech.SUCCESS) {
                    configureEngine()
                    _isInitialized.value = true
                    _isAvailable.value = true
                    pendingUtterance?.let { (text, vol) ->
                        pendingUtterance = null
                        speakCue(text, vol)
                    }
                } else {
                    _isInitialized.value = false
                    _isAvailable.value = false
                    pendingUtterance = null
                    onSpeakingChanged?.invoke(false)
                }
            }
        }.onFailure {
            isInitializing = false
            _isInitialized.value = false
            _isAvailable.value = false
            pendingUtterance = null
            onSpeakingChanged?.invoke(false)
        }
    }

    private fun configureEngine() {
        val engine = tts ?: return
        runCatching {
            val preferred = Locale.getDefault()
            val langResult = engine.setLanguage(preferred)
            if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                langResult == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                val fallbackResult = engine.setLanguage(Locale.US)
                if (fallbackResult == TextToSpeech.LANG_MISSING_DATA ||
                    fallbackResult == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    _isAvailable.value = false
                }
            }

            // Calm, gentle guided pacing
            engine.setSpeechRate(0.85f)
            engine.setPitch(0.95f)
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            engine.setOnUtteranceProgressListener(
                object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        onSpeakingChanged?.invoke(true)
                    }

                    override fun onDone(utteranceId: String?) {
                        onSpeakingChanged?.invoke(false)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        onSpeakingChanged?.invoke(false)
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        onSpeakingChanged?.invoke(false)
                    }

                    override fun onStop(utteranceId: String?, interrupted: Boolean) {
                        onSpeakingChanged?.invoke(false)
                    }
                },
            )
        }
    }

    /**
     * Speaks a single guided instruction immediately, flushing any previous cue so
     * instructions never queue up or overlap.
     */
    fun speakCue(text: String, volume: Float) {
        val clampedVolume = volume.coerceIn(0f, 1f)
        if (clampedVolume <= 0.001f || text.isBlank()) return

        if (tts == null || !_isInitialized.value) {
            pendingUtterance = text to clampedVolume
            warmUp()
            return
        }
        if (!_isAvailable.value) return

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, clampedVolume)
        }
        val utteranceId = "breath_${UUID.randomUUID()}"
        runCatching {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        }.onFailure {
            onSpeakingChanged?.invoke(false)
        }
    }

    fun stop() {
        pendingUtterance = null
        runCatching { tts?.stop() }
        onSpeakingChanged?.invoke(false)
    }

    fun release() {
        stop()
        onSpeakingChanged = null
        runCatching { tts?.shutdown() }
        tts = null
        _isInitialized.value = false
    }
}
