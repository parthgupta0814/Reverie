package com.parth.reverie.features.journal.editor

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.common.DateUtils
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.LoadingState
import com.parth.reverie.core.designsystem.components.PrimaryButton
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.domain.models.AngelNumberCatalog
import com.parth.reverie.domain.models.JournalCategory
import com.parth.reverie.features.journal.components.EmotionTagSelector
import com.parth.reverie.features.journal.components.icon
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun JournalEditorRoute(
    onBack: () -> Unit,
    viewModel: JournalEditorViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(uiState.isSaved, uiState.isDeleted) {
        if (uiState.isSaved || uiState.isDeleted) onBack()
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

    if (uiState.isLoading) {
        LoadingState()
    } else {
        JournalEditorScreen(
            uiState = uiState,
            onBack = {
                viewModel.onLifecyclePause()
                onBack()
            },
            onSelectCategory = viewModel::selectCategory,
            onTitleChanged = viewModel::onTitleChanged,
            onBodyChanged = viewModel::onBodyChanged,
            onWentWellChanged = viewModel::onWentWellChanged,
            onTomorrowFocusChanged = viewModel::onTomorrowFocusChanged,
            onNotesChanged = viewModel::onNotesChanged,
            onSelectQuickAngelNumber = viewModel::selectQuickAngelNumber,
            onCustomAngelNumberChanged = viewModel::onCustomAngelNumberChanged,
            onToggleInterpretation = viewModel::toggleInterpretationVisibility,
            onToggleEmotion = viewModel::toggleEmotion,
            onSelectDate = viewModel::selectDate,
            onSelectTime = viewModel::selectTime,
            onTogglePinned = viewModel::togglePinned,
            onDismissValidation = viewModel::dismissValidationMessage,
            onSave = viewModel::saveEntry,
            onDelete = viewModel::deleteEntry,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalEditorScreen(
    uiState: JournalEditorUiState,
    onBack: () -> Unit,
    onSelectCategory: (JournalCategory) -> Unit,
    onTitleChanged: (String) -> Unit,
    onBodyChanged: (String) -> Unit,
    onWentWellChanged: (String) -> Unit,
    onTomorrowFocusChanged: (String) -> Unit,
    onNotesChanged: (String) -> Unit,
    onSelectQuickAngelNumber: (String) -> Unit,
    onCustomAngelNumberChanged: (String) -> Unit,
    onToggleInterpretation: () -> Unit,
    onToggleEmotion: (String) -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onSelectTime: (Int, Int) -> Unit,
    onTogglePinned: () -> Unit,
    onDismissValidation: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }

    val parsedDate = remember(uiState.entryDateIso) {
        DateUtils.parseIsoDate(uiState.entryDateIso) ?: LocalDate.now()
    }
    val parsedTime = remember(uiState.entryTime24h) {
        DateUtils.parseTime24h(uiState.entryTime24h) ?: (9 to 0)
    }

    if (showDatePicker) {
        val initialMillis = remember(parsedDate) {
            parsedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            onSelectDate(picked)
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Select", color = MaterialTheme.colorScheme.onBackground)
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
            initialHour = parsedTime.first,
            initialMinute = parsedTime.second,
            is24Hour = false,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = extended.secondaryBackground,
            title = {
                Text("Select Time", style = MaterialTheme.typography.headlineSmall)
            },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSelectTime(timePickerState.hour, timePickerState.minute)
                        showTimePicker = false
                    },
                ) {
                    Text("Select", color = MaterialTheme.colorScheme.onBackground)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = extended.secondaryBackground,
            title = {
                Text("Delete Entry?", style = MaterialTheme.typography.headlineSmall)
            },
            text = {
                Text(
                    text = "This entry will be permanently removed from your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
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
            // Top bar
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
                            text = if (uiState.isExistingPublished) "Edit Entry" else uiState.category.title,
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onTogglePinned) {
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = if (uiState.isPinned) "Unpin entry" else "Pin entry",
                            tint = if (uiState.isPinned) extended.accent else MaterialTheme.colorScheme.secondary,
                        )
                    }
                    if (uiState.entryId > 0L) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete entry",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            // Category selector strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                JournalCategory.entries.forEach { category ->
                    val selected = category == uiState.category
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) MaterialTheme.colorScheme.onBackground else extended.secondaryBackground)
                            .border(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.onBackground else extended.subtleBorderStrong,
                                CircleShape,
                            )
                            .clickable { onSelectCategory(category) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = category.icon(),
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = category.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.md))

            // Date & time pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(extended.secondaryBackground)
                        .border(1.dp, extended.subtleBorderStrong, CircleShape)
                        .clickable { showDatePicker = true }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = DateUtils.formatShortDate(parsedDate),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(extended.secondaryBackground)
                        .border(1.dp, extended.subtleBorderStrong, CircleShape)
                        .clickable { showTimePicker = true }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = DateUtils.formatReminderTime(parsedTime.first, parsedTime.second),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            // Validation message
            if (uiState.validationMessage != null) {
                Spacer(modifier = Modifier.height(ReverieSpacing.sm))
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

            // Category-specific: Angel Numbers
            if (uiState.category == JournalCategory.ANGEL_NUMBERS) {
                Spacer(modifier = Modifier.height(ReverieSpacing.lg))
                Text(
                    text = "Number sequence",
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
                    AngelNumberCatalog.QUICK_SELECT_NUMBERS.forEach { num ->
                        val selected = uiState.angelNumber == num
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) MaterialTheme.colorScheme.onBackground else extended.cardBackground)
                                .border(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.onBackground else extended.gold.copy(alpha = 0.6f),
                                    CircleShape,
                                )
                                .clickable { onSelectQuickAngelNumber(num) }
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = num,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                OutlinedTextField(
                    value = uiState.customAngelInput,
                    onValueChange = onCustomAngelNumberChanged,
                    label = { Text("Or enter a custom number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                val interpretation = remember(uiState.angelNumber) {
                    AngelNumberCatalog.interpretationFor(uiState.angelNumber)
                }
                if (interpretation != null) {
                    Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                    AppCard(
                        onClick = onToggleInterpretation,
                        containerColor = extended.cardBackground.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(18.dp),
                        elevation = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = extended.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Traditional belief for ${interpretation.number}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                            Icon(
                                imageVector = if (uiState.showInterpretation) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (uiState.showInterpretation) "Hide note" else "Show note",
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        AnimatedVisibility(visible = uiState.showInterpretation) {
                            Column {
                                Spacer(modifier = Modifier.height(ReverieSpacing.xs))
                                Text(
                                    text = interpretation.traditionalTheme,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = interpretation.reflectionPrompt,
                                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = AngelNumberCatalog.BELIEF_DISCLAIMER,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            OutlinedTextField(
                value = uiState.title,
                onValueChange = onTitleChanged,
                label = {
                    Text(
                        when (uiState.category) {
                            JournalCategory.ANGEL_NUMBERS -> "Title (optional)"
                            JournalCategory.DAILY_REFLECTIONS -> "Day title (optional)"
                            else -> "Title"
                        },
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            // Daily Reflections guided prompts
            if (uiState.category == JournalCategory.DAILY_REFLECTIONS) {
                Spacer(modifier = Modifier.height(ReverieSpacing.md))
                OutlinedTextField(
                    value = uiState.wentWellPrompt,
                    onValueChange = onWentWellChanged,
                    label = { Text("What went well today?") },
                    minLines = 3,
                    shape = RoundedCornerShape(18.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(ReverieSpacing.md))
                OutlinedTextField(
                    value = uiState.tomorrowFocusPrompt,
                    onValueChange = onTomorrowFocusChanged,
                    label = { Text("What is my main focus tomorrow?") },
                    minLines = 2,
                    shape = RoundedCornerShape(18.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.md))
            OutlinedTextField(
                value = uiState.body,
                onValueChange = onBodyChanged,
                label = {
                    Text(
                        when (uiState.category) {
                            JournalCategory.ANGEL_NUMBERS -> "Where were you & what were you thinking?"
                            JournalCategory.COINCIDENCES -> "Describe what happened"
                            JournalCategory.MEANINGFUL_MOMENTS -> "What made this moment meaningful?"
                            JournalCategory.DAILY_REFLECTIONS -> "Free-form reflection"
                        },
                    )
                },
                minLines = 5,
                shape = RoundedCornerShape(18.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(ReverieSpacing.md))
            OutlinedTextField(
                value = uiState.notes,
                onValueChange = onNotesChanged,
                label = { Text("Optional notes") },
                minLines = 2,
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))
            Text(
                text = "Emotions",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.xs))
            EmotionTagSelector(
                selectedEmotionIds = uiState.selectedEmotionIds,
                onToggleEmotion = onToggleEmotion,
            )

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))
            PrimaryButton(
                text = if (uiState.isExistingPublished) "Update Entry" else "Save Entry",
                onClick = onSave,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!uiState.isExistingPublished) {
                Spacer(modifier = Modifier.height(ReverieSpacing.xs))
                Text(
                    text = "Unfinished writing is saved automatically as a local draft.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}
