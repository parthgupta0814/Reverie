package com.reverie.app.features.rituals.breathing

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reverie.app.core.common.DateUtils
import com.reverie.app.core.designsystem.components.PrimaryButton
import com.reverie.app.core.designsystem.components.SecondaryButton
import com.reverie.app.core.designsystem.theme.ReverieSpacing
import com.reverie.app.core.designsystem.theme.ReverieThemeDefaults

@Composable
fun BreathingTimerRoute(
    onBack: () -> Unit,
    viewModel: BreathingTimerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.syncFromLifecycle()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BreathingTimerScreen(
        uiState = uiState,
        onBack = {
            viewModel.stop()
            onBack()
        },
        onSelectDuration = viewModel::selectDuration,
        onStartOrResume = viewModel::startOrResume,
        onPause = viewModel::pause,
        onStop = viewModel::stop,
        onToggleAnimations = viewModel::toggleAnimations,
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
                Text(
                    text = "Breathing Timer",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xs))
            Text(
                text = "Inhale 4s · Hold 4s · Exhale 6s",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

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

            Spacer(modifier = Modifier.height(ReverieSpacing.xxl))

            Box(
                modifier = Modifier.size(240.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxRadius = size.minDimension * 0.48f
                    drawCircle(
                        color = extended.subtleBorder,
                        radius = maxRadius,
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                    drawCircle(
                        color = extended.cardBackground,
                        radius = maxRadius * circleScale,
                        center = center,
                    )
                    drawCircle(
                        color = extended.gold.copy(alpha = 0.7f),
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
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))
            Text(
                text = DateUtils.formatCountdown(uiState.remainingSeconds),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "remaining",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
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
