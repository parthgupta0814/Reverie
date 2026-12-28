package com.parth.reverie.features.timecapsule.editor

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.LoadingState
import com.parth.reverie.core.designsystem.components.PrimaryButton
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.domain.models.CapsuleDateCalculator
import com.parth.reverie.domain.models.CapsuleDurationPreset
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@Composable
fun CapsuleEditorRoute(
    onBack: () -> Unit,
    onSealed: (Long) -> Unit,
    onRedirectLocked: (Long) -> Unit,
    viewModel: CapsuleEditorViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(uiState.lockedRedirectId) {
        uiState.lockedRedirectId?.let(onRedirectLocked)
    }
    LaunchedEffect(uiState.sealedCapsuleId) {
        uiState.sealedCapsuleId?.let(onSealed)
    }
    LaunchedEffect(uiState.isDeleted) {
        if (uiState.isDeleted) onBack()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                viewModel.onLifecyclePause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.startVoiceRecording() else viewModel.onMicPermissionDenied()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        // Seal whether or not notifications were granted (local capsule remains saved & sealed)
        viewModel.sealCapsule()
    }

    if (uiState.isLoading) {
        LoadingState()
    } else {
        CapsuleEditorScreen(
            uiState = uiState,
            onBack = {
                viewModel.onLifecyclePause()
                onBack()
            },
            onTitleChanged = viewModel::onTitleChanged,
            onLifeNowChanged = viewModel::onLifeNowChanged,
            onGoalsChanged = viewModel::onGoalsChanged,
            onBodyChanged = viewModel::onBodyChanged,
            onSelectPreset = viewModel::selectPreset,
            onSetCustomDateTime = viewModel::setCustomDateTime,
            onMicClick = {
                if (uiState.isRecording) {
                    viewModel.stopVoiceRecording()
                } else {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) viewModel.startVoiceRecording() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onTogglePreview = viewModel::togglePreviewPlayback,
            onDeleteVoice = viewModel::deleteVoiceRecording,
            onDismissValidation = viewModel::dismissValidation,
            onSealClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        viewModel.sealCapsule()
                    } else {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                } else {
                    viewModel.sealCapsule()
                }
            },
            onDeleteDraft = viewModel::deleteDraft,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CapsuleEditorScreen(
    uiState: CapsuleEditorUiState,
    onBack: () -> Unit,
    onTitleChanged: (String) -> Unit,
    onLifeNowChanged: (String) -> Unit,
    onGoalsChanged: (String) -> Unit,
    onBodyChanged: (String) -> Unit,
    onSelectPreset: (CapsuleDurationPreset) -> Unit,
    onSetCustomDateTime: (LocalDate, Int, Int) -> Unit,
    onMicClick: () -> Unit,
    onTogglePreview: () -> Unit,
    onDeleteVoice: () -> Unit,
    onDismissValidation: () -> Unit,
    onSealClick: () -> Unit,
    onDeleteDraft: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var pendingPickedDate by remember { mutableStateOf<LocalDate?>(null) }
    var showSealConfirm by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }

    val currentOpenDate = remember(uiState.unlockAtEpochMs) {
        if (uiState.unlockAtEpochMs > 0L) {
            Instant.ofEpochMilli(uiState.unlockAtEpochMs).atZone(ZoneId.systemDefault()).toLocalDate()
        } else {
            LocalDate.now().plusDays(30)
        }
    }
    val currentOpenTime = remember(uiState.unlockAtEpochMs) {
        if (uiState.unlockAtEpochMs > 0L) {
            Instant.ofEpochMilli(uiState.unlockAtEpochMs).atZone(ZoneId.systemDefault()).toLocalTime()
        } else {
            java.time.LocalTime.of(9, 0)
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(currentOpenDate) {
            currentOpenDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            pendingPickedDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            showDatePicker = false
                            showTimePicker = true
                        }
                    },
                ) {
                    Text("Next", color = MaterialTheme.colorScheme.onBackground)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = currentOpenTime.hour,
            initialMinute = currentOpenTime.minute,
            is24Hour = false,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = extended.secondaryBackground,
            title = { Text("Opening Time", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val date = pendingPickedDate ?: currentOpenDate
                        showTimePicker = false
                        onSetCustomDateTime(date, timePickerState.hour, timePickerState.minute)
                    },
                ) {
                    Text("Set Date", color = MaterialTheme.colorScheme.onBackground)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
        )
    }

    if (showSealConfirm) {
        AlertDialog(
            onDismissRequest = { showSealConfirm = false },
            containerColor = extended.secondaryBackground,
            title = { Text("Seal this letter?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = "Once sealed, your letter cannot be edited until it opens on ${
                        CapsuleDateCalculator.formatOpeningDateTime(uiState.unlockAtEpochMs)
                    }.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSealConfirm = false
                        onSealClick()
                    },
                ) {
                    Text("Seal Letter", color = MaterialTheme.colorScheme.onBackground)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSealConfirm = false }) {
                    Text("Keep editing", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = extended.secondaryBackground,
            title = { Text("Delete draft?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = "This draft and any attached voice note will be removed from your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteDraft()
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
        )
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = extended.secondaryBackground,
        unfocusedContainerColor = extended.secondaryBackground,
        focusedBorderColor = extended.accent,
        unfocusedBorderColor = extended.subtleBorderStrong,
        cursorColor = MaterialTheme.colorScheme.onBackground,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = ReverieSpacing.MaxContentWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ReverieSpacing.ScreenHorizontal)
                .padding(top = ReverieSpacing.xs, bottom = ReverieSpacing.xxl),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Column {
                        Text(
                            text = "Write Capsule",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (uiState.draftStatusLabel.isNotEmpty()) {
                            Text(
                                text = uiState.draftStatusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = extended.accent,
                            )
                        }
                    }
                }
                if (uiState.capsuleId > 0L) {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete draft",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            if (uiState.validationMessage != null) {
                Spacer(modifier = Modifier.height(ReverieSpacing.xs))
                AppCard(
                    onClick = onDismissValidation,
                    containerColor = extended.cardBackground,
                    shape = RoundedCornerShape(14.dp),
                    elevation = 0.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = uiState.validationMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.md))

            OutlinedTextField(
                value = uiState.title,
                onValueChange = onTitleChanged,
                label = { Text("Capsule title") },
                placeholder = { Text("e.g. A note to my future self") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            Text(
                text = "Opening Date",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.xs))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CapsuleDurationPreset.entries.forEach { preset ->
                    val selected = uiState.preset == preset
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) MaterialTheme.colorScheme.onBackground else extended.secondaryBackground)
                            .border(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.onBackground else extended.subtleBorderStrong,
                                CircleShape,
                            )
                            .clickable {
                                if (preset == CapsuleDurationPreset.CUSTOM) {
                                    showDatePicker = true
                                } else {
                                    onSelectPreset(preset)
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
            if (uiState.unlockAtEpochMs > 0L) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { showDatePicker = true },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = extended.accent,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Opens ${CapsuleDateCalculator.formatOpeningDateTime(uiState.unlockAtEpochMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            // PART 1
            Text(
                text = "PART 1",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = uiState.lifeNowText,
                onValueChange = onLifeNowChanged,
                label = { Text("What is happening in your life right now?") },
                minLines = 3,
                shape = RoundedCornerShape(18.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(ReverieSpacing.md))

            // PART 2
            Text(
                text = "PART 2",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = uiState.goalsText,
                onValueChange = onGoalsChanged,
                label = { Text("What do you hope to achieve by the selected date?") },
                minLines = 3,
                shape = RoundedCornerShape(18.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(ReverieSpacing.md))

            // PART 3
            Text(
                text = "PART 3",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = uiState.body,
                onValueChange = onBodyChanged,
                label = { Text("A letter to my future self.") },
                minLines = 5,
                shape = RoundedCornerShape(18.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            // Optional 2-minute (120s) Voice Recording card
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = extended.secondaryBackground,
                shape = RoundedCornerShape(20.dp),
                elevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Voice note (optional)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = when {
                                uiState.isRecording -> {
                                    val elapsed = uiState.recordingElapsedMs.coerceIn(0L, CapsuleDateCalculator.MAX_VOICE_RECORDING_MS)
                                    val remaining = (CapsuleDateCalculator.MAX_VOICE_RECORDING_MS - elapsed).coerceAtLeast(0L)
                                    "Recording ${CapsuleDateCalculator.formatVoiceDurationMmSs(elapsed)} · ${CapsuleDateCalculator.formatVoiceDurationMmSs(remaining)} left"
                                }
                                uiState.voiceRecordingPath != null -> {
                                    val dur = uiState.voiceRecordingDurationMs.coerceAtLeast(1_000L)
                                    "Recorded (${CapsuleDateCalculator.formatVoiceDurationMmSs(dur)})"
                                }
                                else -> "Up to 2 minutes (120s) saved & synced"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (uiState.isRecording) extended.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (uiState.voiceRecordingPath != null && !uiState.isRecording) {
                            IconButton(onClick = onTogglePreview) {
                                Icon(
                                    imageVector = if (uiState.isPreviewPlaying) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                                    contentDescription = if (uiState.isPreviewPlaying) "Stop preview" else "Play preview",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                            IconButton(onClick = onDeleteVoice) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete voice note",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (uiState.isRecording) extended.accent else MaterialTheme.colorScheme.onBackground)
                                .clickable(onClick = onMicClick),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (uiState.isRecording) Icons.Outlined.Stop else Icons.Outlined.Mic,
                                contentDescription = if (uiState.isRecording) "Stop recording" else if (uiState.voiceRecordingPath != null) "Replace recording" else "Record voice note",
                                tint = MaterialTheme.colorScheme.background,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                if (uiState.isRecording) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = {
                            (uiState.recordingElapsedMs.toFloat() / CapsuleDateCalculator.MAX_VOICE_RECORDING_MS)
                                .coerceIn(0f, 1f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape),
                        color = extended.accent,
                        trackColor = extended.cardBackground,
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            PrimaryButton(
                text = "SEAL LETTER",
                onClick = { showSealConfirm = true },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Unfinished drafts auto-save locally until you seal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
    }
}
