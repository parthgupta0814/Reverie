package com.parth.reverie.features.rituals.focus

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.designsystem.components.LoadingState
import com.parth.reverie.core.designsystem.theme.ReveriePalette
import com.parth.reverie.core.designsystem.theme.ReverieSpacing

@Composable
fun RitualFocusRoute(
    onExit: () -> Unit,
    viewModel: RitualFocusViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(uiState.lastHapticEventId) {
        if (uiState.lastHapticEventId > 0L && uiState.hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    if (uiState.isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ReveriePalette.DarkFocusBackground),
        ) {
            LoadingState(message = "Preparing your quiet space...")
        }
    } else {
        RitualFocusScreen(
            uiState = uiState,
            onDraftChanged = viewModel::onDraftChanged,
            onSubmitRepetition = viewModel::onSubmitRepetition,
            onTogglePause = viewModel::onTogglePause,
            onToggleAudio = viewModel::onToggleAudio,
            onToggleHaptics = viewModel::onToggleHaptics,
            onUpdateAffirmation = viewModel::onUpdateAffirmation,
            onExit = {
                viewModel.flushDraftNow()
                onExit()
            },
        )
    }
}

@Composable
fun RitualFocusScreen(
    uiState: FocusModeUiState,
    onDraftChanged: (String) -> Unit,
    onSubmitRepetition: () -> Unit,
    onTogglePause: () -> Unit,
    onToggleAudio: () -> Unit,
    onToggleHaptics: () -> Unit,
    onUpdateAffirmation: (String) -> Unit,
    onExit: () -> Unit,
) {
    var showEditAffirmation by rememberSaveable { mutableStateOf(false) }
    var affirmationDraft by rememberSaveable { mutableStateOf(uiState.affirmationText) }

    val bg = ReveriePalette.DarkFocusBackground
    val gold = ReveriePalette.DarkGold
    val accent = ReveriePalette.DarkAccent
    val primaryText = ReveriePalette.DarkPrimaryText
    val secondaryText = ReveriePalette.DarkSecondaryText

    if (showEditAffirmation) {
        AlertDialog(
            onDismissRequest = { showEditAffirmation = false },
            containerColor = ReveriePalette.DarkCard,
            titleContentColor = primaryText,
            textContentColor = secondaryText,
            title = { Text("Edit affirmation", style = MaterialTheme.typography.headlineSmall) },
            text = {
                OutlinedTextField(
                    value = affirmationDraft,
                    onValueChange = { affirmationDraft = it.take(220) },
                    minLines = 3,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = primaryText),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = gold,
                        unfocusedBorderColor = ReveriePalette.DarkBorder,
                        cursorColor = gold,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateAffirmation(affirmationDraft)
                        showEditAffirmation = false
                    },
                ) {
                    Text("Save", color = gold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditAffirmation = false }) {
                    Text("Cancel", color = secondaryText)
                }
            },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        // Subtle scattered starfield matching Top-Right collage screen
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stars = listOf(
                Triple(0.14f, 0.16f, 1.5f),
                Triple(0.84f, 0.13f, 1.3f),
                Triple(0.28f, 0.08f, 1.0f),
                Triple(0.72f, 0.22f, 1.6f),
                Triple(0.09f, 0.44f, 1.2f),
                Triple(0.91f, 0.38f, 1.4f),
                Triple(0.19f, 0.72f, 1.1f),
                Triple(0.81f, 0.67f, 1.3f),
            )
            stars.forEach { (fx, fy, r) ->
                drawCircle(
                    color = gold.copy(alpha = 0.28f),
                    radius = r.dp.toPx(),
                    center = Offset(size.width * fx, size.height * fy),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = ReverieSpacing.MaxContentWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ReverieSpacing.ScreenHorizontal, vertical = ReverieSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Minimal dark top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onExit) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Exit focus mode (draft saved)",
                        tint = primaryText,
                    )
                }

                Text(
                    text = uiState.sessionName,
                    style = MaterialTheme.typography.labelLarge,
                    color = secondaryText,
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleHaptics) {
                        Icon(
                            imageVector = Icons.Outlined.Vibration,
                            contentDescription = if (uiState.hapticsEnabled) "Disable haptics" else "Enable haptics",
                            tint = if (uiState.hapticsEnabled) gold else secondaryText.copy(alpha = 0.45f),
                        )
                    }
                    IconButton(onClick = onToggleAudio) {
                        Icon(
                            imageVector = if (uiState.isAudioPlaying) {
                                Icons.AutoMirrored.Outlined.VolumeUp
                            } else {
                                Icons.AutoMirrored.Outlined.VolumeOff
                            },
                            contentDescription = if (uiState.isAudioPlaying) "Pause ambient tone" else "Play ambient tone",
                            tint = if (uiState.isAudioPlaying) gold else primaryText,
                        )
                    }
                }
            }

            if (uiState.errorMessage != null) {
                Spacer(modifier = Modifier.height(64.dp))
                Text(uiState.errorMessage, color = primaryText, style = MaterialTheme.typography.bodyLarge)
                Spacer(modifier = Modifier.height(16.dp))
                TextButton(onClick = onExit) { Text("Go back", color = gold) }
                return@Column
            }

            // Delicate crescent moon matching collage
            Spacer(modifier = Modifier.height(8.dp))
            FocusCrescentMoon(color = gold)
            Spacer(modifier = Modifier.height(18.dp))

            // Repetition counter (3 / 9)
            Text(
                text = "${uiState.completedRepetitions} / ${uiState.targetRepetitions}",
                style = MaterialTheme.typography.titleMedium,
                color = primaryText.copy(alpha = 0.85f),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (uiState.isCompleted) {
                    "All repetitions complete"
                } else {
                    "${uiState.remainingRepetitions} remaining"
                },
                style = MaterialTheme.typography.bodySmall,
                color = secondaryText,
            )

            Spacer(modifier = Modifier.height(26.dp))

            // Centered serif affirmation text
            Text(
                text = uiState.affirmationText.ifBlank { "Write your intention with steady presence." },
                style = MaterialTheme.typography.headlineLarge,
                color = primaryText,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            TextButton(
                onClick = {
                    affirmationDraft = uiState.affirmationText
                    showEditAffirmation = true
                },
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = null,
                    tint = secondaryText,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Edit affirmation",
                    style = MaterialTheme.typography.labelMedium,
                    color = secondaryText,
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Distraction-free lined stationery input
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(128.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val lineCount = 4
                    val spacing = size.height / lineCount
                    for (i in 1..lineCount) {
                        val y = spacing * i
                        drawLine(
                            color = Color.White.copy(alpha = 0.14f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                }
                BasicTextField(
                    value = uiState.draftText,
                    onValueChange = onDraftChanged,
                    enabled = !uiState.isPaused && !uiState.isCompleted,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = primaryText,
                        textAlign = TextAlign.Center,
                    ),
                    cursorBrush = SolidColor(gold),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { onSubmitRepetition() },
                    ),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.TopCenter) {
                            if (uiState.draftText.isEmpty()) {
                                Text(
                                    text = when {
                                        uiState.isCompleted -> "Session finished. Rest in this feeling."
                                        uiState.isPaused -> "Session paused. Resume when ready."
                                        else -> "Type your repetition here..."
                                    },
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = secondaryText.copy(alpha = 0.6f),
                                    textAlign = TextAlign.Center,
                                )
                            }
                            innerTextField()
                        }
                    },
                )
            }

            uiState.validationHint?.let { hint ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = hint, style = MaterialTheme.typography.bodySmall, color = accent)
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Glowing circular progress ring matching collage
            FocusProgressRing(
                progress = uiState.progressFraction,
                percent = uiState.progressPercent,
                gold = gold,
                accent = accent,
                textColor = primaryText,
            )

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = when {
                    uiState.isCompleted -> "Session complete"
                    uiState.isPaused -> "Paused — draft saved"
                    uiState.completedRepetitions == 0 -> "Begin gently..."
                    else -> "Keep going..."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = primaryText.copy(alpha = 0.8f),
            )

            Spacer(modifier = Modifier.height(22.dp))

            if (uiState.isCompleted) {
                Button(
                    onClick = onExit,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = gold,
                        contentColor = bg,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                ) {
                    Text("Finish session", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onTogglePause,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(ReveriePalette.DarkCard),
                    ) {
                        Icon(
                            imageVector = if (uiState.isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                            contentDescription = if (uiState.isPaused) "Resume session" else "Pause session",
                            tint = primaryText,
                        )
                    }
                    Button(
                        onClick = onSubmitRepetition,
                        enabled = !uiState.isPaused,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primaryText,
                            contentColor = bg,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                    ) {
                        Text(
                            text = "Save repetition (${uiState.completedRepetitions + 1}/${uiState.targetRepetitions})",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.GraphicEq,
                    contentDescription = null,
                    tint = if (uiState.isAudioPlaying) gold else secondaryText.copy(alpha = 0.55f),
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (uiState.isAudioPlaying) "Ambient tone active" else "Auto-saved privately",
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryText,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun FocusCrescentMoon(color: Color) {
    Canvas(modifier = Modifier.size(52.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.42f
        val outer = Path().apply { addOval(Rect(center = center, radius = radius)) }
        val inner = Path().apply {
            addOval(
                Rect(
                    center = Offset(center.x + radius * 0.45f, center.y - radius * 0.22f),
                    radius = radius * 0.88f,
                ),
            )
        }
        drawPath(Path.combine(PathOperation.Difference, outer, inner), color = color.copy(alpha = 0.9f))
    }
}

@Composable
private fun FocusProgressRing(
    progress: Float,
    percent: Int,
    gold: Color,
    accent: Color,
    textColor: Color,
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 450),
        label = "focusProgress",
    )

    Box(modifier = Modifier.size(122.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 7.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = Color.White.copy(alpha = 0.12f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            if (animated > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(accent, gold, primaryHighlight(gold))),
                    startAngle = -90f,
                    sweepAngle = animated * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
        Text(
            text = "$percent%",
            style = MaterialTheme.typography.headlineSmall,
            color = textColor,
        )
    }
}

private fun primaryHighlight(gold: Color): Color = gold.copy(alpha = 0.95f)
