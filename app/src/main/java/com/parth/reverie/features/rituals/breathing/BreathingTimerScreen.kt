package com.parth.reverie.features.rituals.breathing

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.common.DateUtils
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.PrimaryButton
import com.parth.reverie.core.designsystem.components.SecondaryButton
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import kotlin.math.roundToInt

@Composable
fun BreathingTimerRoute(
    onBack: () -> Unit,
    viewModel: BreathingTimerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.onLifecyclePause()
                Lifecycle.Event.ON_RESUME -> viewModel.syncFromLifecycle()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.releaseAudioResources()
        }
    }

    BreathingTimerScreen(
        uiState = uiState,
        onBack = {
            viewModel.releaseAudioResources()
            onBack()
        },
        onSelectDuration = viewModel::selectDuration,
        onStartOrResume = viewModel::startOrResume,
        onPause = { viewModel.pause(fromAudioFocusLoss = false) },
        onStop = { viewModel.stop(gentleFade = true) },
        onToggleAnimations = viewModel::toggleAnimations,
        onMusicEnabledChanged = viewModel::setMusicEnabled,
        onMusicVolumeChanged = viewModel::setMusicVolume,
        onVoiceEnabledChanged = viewModel::setVoiceEnabled,
        onVoiceVolumeChanged = viewModel::setVoiceVolume,
    )
}

@Composable
fun BreathingTimerScreen(
    uiState: BreathingTimerUiState,
    onBack: () -> Unit,
    onSelectDuration: (Int) -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onToggleAnimations: () -> Unit,
    onMusicEnabledChanged: (Boolean) -> Unit,
    onMusicVolumeChanged: (Float) -> Unit,
    onVoiceEnabledChanged: (Boolean) -> Unit,
    onVoiceVolumeChanged: (Float) -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    val circleScale = if (uiState.animationsEnabled) uiState.phaseSnapshot.scaleFraction else 0.78f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        // Delicate celestial accent stars matching Reverie's warm editorial identity
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
        ) {
            drawTinyStar(Offset(size.width * 0.85f, 64.dp.toPx()), 4.5.dp.toPx(), extended.gold.copy(alpha = 0.6f))
            drawTinyStar(Offset(size.width * 0.91f, 84.dp.toPx()), 3.dp.toPx(), extended.accent.copy(alpha = 0.55f))
            drawTinyStar(Offset(size.width * 0.12f, 96.dp.toPx()), 3.dp.toPx(), extended.subtleBorderStrong)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = ReverieSpacing.MaxContentWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ReverieSpacing.ScreenHorizontal)
                .padding(top = ReverieSpacing.sm, bottom = ReverieSpacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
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
                Column {
                    Text(
                        text = "Guided Breathing",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Inhale ${BreathingCycleCalculator.INHALE_SEC}s · Hold ${BreathingCycleCalculator.HOLD_SEC}s · Exhale ${BreathingCycleCalculator.EXHALE_SEC}s",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.md))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(5, 10, 15).forEach { minutes ->
                    FilterChip(
                        selected = uiState.selectedDurationMinutes == minutes,
                        enabled = uiState.status != BreathingStatus.RUNNING,
                        onClick = { onSelectDuration(minutes) },
                        label = { Text("$minutes min") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = extended.cardBackground,
                            selectedLabelColor = MaterialTheme.colorScheme.onBackground,
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            // Serene concentric breathing circle
            Box(
                modifier = Modifier.size(236.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxRadius = size.minDimension * 0.48f
                    drawCircle(
                        color = extended.subtleBorder,
                        radius = maxRadius,
                        center = center,
                        style = Stroke(width = 1.2.dp.toPx()),
                    )
                    // Soft ambient outer breath halo
                    drawCircle(
                        color = extended.cardBackground.copy(alpha = 0.48f),
                        radius = (maxRadius * (circleScale + 0.08f)).coerceAtMost(maxRadius),
                        center = center,
                    )
                    // Inner warm peach circle
                    drawCircle(
                        color = extended.cardBackground,
                        radius = maxRadius * circleScale,
                        center = center,
                    )
                    // Gold rim ring
                    drawCircle(
                        color = extended.gold.copy(alpha = 0.8f),
                        radius = maxRadius * circleScale,
                        center = center,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = when (uiState.status) {
                            BreathingStatus.IDLE -> "Ready"
                            BreathingStatus.COMPLETED -> "Complete"
                            else -> uiState.phaseSnapshot.phase.label
                        },
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (uiState.status == BreathingStatus.RUNNING || uiState.status == BreathingStatus.PAUSED) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${uiState.phaseSnapshot.phaseRemainingSeconds}s",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    } else if (uiState.status == BreathingStatus.COMPLETED) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Well done",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))
            Text(
                text = DateUtils.formatCountdown(uiState.remainingSeconds),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = if (uiState.status == BreathingStatus.RUNNING || uiState.status == BreathingStatus.PAUSED) {
                    "Cycle ${uiState.phaseSnapshot.cycleNumber} · remaining"
                } else {
                    "remaining"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (uiState.interruptedByAudioFocus) {
                Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                Text(
                    text = "Paused because another audio session started. Tap Resume when ready.",
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.accent,
                )
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (uiState.status == BreathingStatus.RUNNING) {
                    PrimaryButton(text = "Pause", onClick = onPause, modifier = Modifier.weight(1f))
                } else {
                    PrimaryButton(
                        text = if (uiState.status == BreathingStatus.PAUSED) "Resume" else "Start",
                        onClick = onStartOrResume,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (uiState.status != BreathingStatus.IDLE) {
                    SecondaryButton(text = "Stop", onClick = onStop, modifier = Modifier.weight(1f))
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            // Clean, minimal Sound & Guidance card
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = extended.secondaryBackground,
                shape = RoundedCornerShape(22.dp),
                elevation = 0.dp,
            ) {
                Text(
                    text = "Sound & Guidance",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(ReverieSpacing.sm))

                // Background music control
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Outlined.MusicNote,
                            contentDescription = null,
                            tint = extended.accent,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Background music",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "Warm ambient pad · smooth fade in/out",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = uiState.musicEnabled,
                        onCheckedChange = onMusicEnabledChanged,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = extended.secondaryBackground,
                            checkedTrackColor = extended.accent,
                        ),
                    )
                }
                if (uiState.musicEnabled) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Music volume: ${(uiState.musicVolume * 100).roundToInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = uiState.musicVolume,
                        onValueChange = onMusicVolumeChanged,
                        colors = SliderDefaults.colors(
                            thumbColor = extended.accent,
                            activeTrackColor = extended.gold,
                            inactiveTrackColor = extended.progressTrack,
                        ),
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = ReverieSpacing.sm),
                    color = extended.divider,
                )

                // Guided voice control
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Outlined.RecordVoiceOver,
                            contentDescription = null,
                            tint = extended.accent,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Guided voice",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = if (uiState.voiceAvailable) {
                                    "“Inhale...”, “Hold...”, “Exhale slowly...”"
                                } else {
                                    "Speech voice unavailable on this device"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = uiState.voiceEnabled,
                        onCheckedChange = onVoiceEnabledChanged,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = extended.secondaryBackground,
                            checkedTrackColor = extended.accent,
                        ),
                    )
                }
                if (uiState.voiceEnabled && uiState.voiceAvailable) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Voice volume: ${(uiState.voiceVolume * 100).roundToInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = uiState.voiceVolume,
                        onValueChange = onVoiceVolumeChanged,
                        colors = SliderDefaults.colors(
                            thumbColor = extended.accent,
                            activeTrackColor = extended.gold,
                            inactiveTrackColor = extended.progressTrack,
                        ),
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = ReverieSpacing.sm),
                    color = extended.divider,
                )

                // Reduced motion toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Breathing animation",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Disable for reduced motion",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = uiState.animationsEnabled,
                        onCheckedChange = { onToggleAnimations() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = extended.secondaryBackground,
                            checkedTrackColor = extended.accent,
                        ),
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawTinyStar(
    center: Offset,
    radius: Float,
    color: androidx.compose.ui.graphics.Color,
) {
    val inner = radius * 0.25f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x + inner, center.y - inner, center.x + radius, center.y)
        quadraticTo(center.x + inner, center.y + inner, center.x, center.y + radius)
        quadraticTo(center.x - inner, center.y + inner, center.x - radius, center.y)
        quadraticTo(center.x - inner, center.y - inner, center.x, center.y - radius)
        close()
    }
    drawPath(path = path, color = color)
}
