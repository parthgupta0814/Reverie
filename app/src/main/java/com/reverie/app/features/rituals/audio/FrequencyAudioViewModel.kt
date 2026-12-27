package com.reverie.app.features.rituals.audio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reverie.app.core.audio.FrequencyAudioEngine
import com.reverie.app.core.audio.FrequencyAudioUiState
import com.reverie.app.core.audio.FrequencyPreset
import com.reverie.app.domain.repositories.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FrequencyAudioViewModel @Inject constructor(
    private val audioEngine: FrequencyAudioEngine,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    val uiState: StateFlow<FrequencyAudioUiState> = audioEngine.state

    init {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            audioEngine.setVolume(prefs.audioVolume)
        }
    }

    fun selectPreset(preset: FrequencyPreset) = audioEngine.selectPreset(preset)
    fun play() = audioEngine.play()
    fun pause() = audioEngine.pause()
    fun resume() = audioEngine.resume()
    fun stop() = audioEngine.stop()
    fun setDurationMinutes(minutes: Int) = audioEngine.setDurationMinutes(minutes)

    fun setVolume(volume: Float) {
        audioEngine.setVolume(volume)
        viewModelScope.launch {
            val current = preferencesRepository.preferences.first()
            preferencesRepository.setAudioPreferences(
                ambientEnabled = current.audioAmbientEnabled,
                volume = volume,
            )
        }
    }
}
