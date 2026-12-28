package com.parth.reverie.features.rituals.audio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.audio.AudioPlaybackState
import com.parth.reverie.core.audio.FrequencyAudioUiState
import com.parth.reverie.core.audio.FrequencyPreset
import com.parth.reverie.core.common.DateUtils
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.PrimaryButton
import com.parth.reverie.core.designsystem.components.SecondaryButton
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import kotlin.math.roundToInt

@Composable
fun FrequencyAudioRoute(
    onBack: () -> Unit,
    viewModel: FrequencyAudioViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    FrequencyAudioScreen(
        uiState = uiState,
        onBack = onBack,
        onSelectPreset = viewModel::selectPreset,
        onPlay = viewModel::play,
        onPause = viewModel::pause,
        onResume = viewModel::resume,
        onStop = viewModel::stop,
        onVolumeChanged = viewModel::setVolume,
        onDurationSelected = viewModel::setDurationMinutes,
    )
}

@Composable
fun FrequencyAudioScreen(
    uiState: FrequencyAudioUiState,
    onBack: () -> Unit,
    onSelectPreset: (FrequencyPreset) -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onVolumeChanged: (Float) -> Unit,
    onDurationSelected: (Int) -> Unit,
) {
    val extended = ReverieThemeDefaults.colors

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = ReverieSpacing.MaxContentWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ReverieSpacing.ScreenHorizontal)
                .padding(top = ReverieSpacing.sm, bottom = ReverieSpacing.xxl),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = "Sound Studio",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xs))
            Text(
                text = "Ambient tones synthesized locally for quiet listening and focus.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            // Preset selector cards
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FrequencyPreset.entries.forEach { preset ->
                    val isSelected = uiState.selectedPreset == preset
                    AppCard(
                        onClick = { onSelectPreset(preset) },
                        selected = isSelected,
                        modifier = Modifier.fillMaxWidth(),
                        elevation = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = preset.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (preset.requiresHeadphones) {
                                Icon(
                                    imageVector = Icons.Outlined.Headphones,
                                    contentDescription = "Best experienced with stereo headphones",
                                    tint = extended.accent,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.GraphicEq,
                                    contentDescription = null,
                                    tint = if (isSelected) extended.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            // Player control card
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = extended.secondaryBackground,
                elevation = 1.dp,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = when (uiState.playbackState) {
                            AudioPlaybackState.PLAYING -> if (uiState.ducked) "PLAYING (LOWERED)" else "PLAYING"
                            AudioPlaybackState.PAUSED -> "PAUSED"
                            AudioPlaybackState.PAUSED_BY_AUDIO_FOCUS -> "PAUSED FOR OTHER AUDIO"
                            AudioPlaybackState.STOPPED -> "READY"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = DateUtils.formatCountdown(uiState.remainingSeconds),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(ReverieSpacing.md))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { mins ->
                            FilterChip(
                                selected = uiState.selectedDurationMinutes == mins,
                                onClick = { onDurationSelected(mins) },
                                label = { Text("${mins}m") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = extended.cardBackground,
                                    selectedLabelColor = MaterialTheme.colorScheme.onBackground,
                                ),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(ReverieSpacing.md))
                    Text(
                        text = "Volume: ${(uiState.volume * 100).roundToInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = uiState.volume,
                        onValueChange = onVolumeChanged,
                        colors = SliderDefaults.colors(
                            thumbColor = extended.accent,
                            activeTrackColor = extended.gold,
                            inactiveTrackColor = extended.progressTrack,
                        ),
                    )

                    Spacer(modifier = Modifier.height(ReverieSpacing.md))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        when (uiState.playbackState) {
                            AudioPlaybackState.PLAYING -> {
                                PrimaryButton(text = "Pause", onClick = onPause, modifier = Modifier.weight(1f))
                            }
                            AudioPlaybackState.PAUSED, AudioPlaybackState.PAUSED_BY_AUDIO_FOCUS -> {
                                PrimaryButton(text = "Resume", onClick = onResume, modifier = Modifier.weight(1f))
                            }
                            AudioPlaybackState.STOPPED -> {
                                PrimaryButton(text = "Play", onClick = onPlay, modifier = Modifier.weight(1f))
                            }
                        }
                        if (uiState.playbackState != AudioPlaybackState.STOPPED) {
                            SecondaryButton(text = "Stop", onClick = onStop, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.md))
            Text(
                text = "These tones are offered purely as calming sound experiences for reflection and relaxation, not as medical or therapeutic treatments. Stereo headphones are recommended for the 6 Hz binaural beat.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
