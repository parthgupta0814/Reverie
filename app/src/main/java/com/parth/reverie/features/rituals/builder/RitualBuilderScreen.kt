package com.parth.reverie.features.rituals.builder

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.AppDialog
import com.parth.reverie.core.designsystem.components.CustomTextField
import com.parth.reverie.core.designsystem.components.PrimaryButton
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.domain.models.DayOfWeekMask
import java.time.DayOfWeek

@Composable
fun RitualBuilderRoute(
    onBack: () -> Unit,
    viewModel: RitualBuilderViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isSaved, uiState.isDeleted) {
        if (uiState.isSaved || uiState.isDeleted) onBack()
    }

    if (uiState.isLoadingExisting) {
        com.parth.reverie.core.designsystem.components.LoadingState()
        return
    }

    RitualBuilderScreen(
        uiState = uiState,
        onBack = onBack,
        onSave = viewModel::onSave,
        onDelete = viewModel::onDelete,
        onApplyPreset = viewModel::applyQuickPreset,
        onTitleChanged = viewModel::onTitleChanged,
        onDescriptionChanged = viewModel::onDescriptionChanged,
        onPromptChanged = viewModel::onPromptChanged,
        onAffirmationChanged = viewModel::onAffirmationChanged,
        onDefaultRepsChanged = viewModel::onDefaultRepsChanged,
        onSessionsPerDayChanged = viewModel::onSessionsPerDayChanged,
        onSessionNameChanged = viewModel::onSessionNameChanged,
        onSessionRepsChanged = viewModel::onSessionRepsChanged,
        onReminderTimeChanged = viewModel::onReminderTimeChanged,
        onToggleDay = viewModel::onToggleDay,
        onReminderEnabledChanged = viewModel::onReminderEnabledChanged,
        onStartDateChanged = viewModel::onStartDateChanged,
        onEndDateChanged = viewModel::onEndDateChanged,
        onEnabledChanged = viewModel::onEnabledChanged,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RitualBuilderScreen(
    uiState: RitualBuilderUiState,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onApplyPreset: (String, Int, Int, List<String>, List<Int>?) -> Unit,
    onTitleChanged: (String) -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onPromptChanged: (String) -> Unit,
    onAffirmationChanged: (String) -> Unit,
    onDefaultRepsChanged: (String) -> Unit,
    onSessionsPerDayChanged: (String) -> Unit,
    onSessionNameChanged: (Int, String) -> Unit,
    onSessionRepsChanged: (Int, String) -> Unit,
    onReminderTimeChanged: (Int, String) -> Unit,
    onToggleDay: (DayOfWeek) -> Unit,
    onReminderEnabledChanged: (Boolean) -> Unit,
    onStartDateChanged: (String) -> Unit,
    onEndDateChanged: (String) -> Unit,
    onEnabledChanged: (Boolean) -> Unit,
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val extended = ReverieThemeDefaults.colors

    if (confirmDelete) {
        AppDialog(
            title = "Delete ritual?",
            message = "This will permanently remove this ritual and its scheduled reminders from your device.",
            confirmText = "Delete",
            dismissText = "Cancel",
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }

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
                .padding(top = ReverieSpacing.sm, bottom = ReverieSpacing.xxl),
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
                    Text(
                        text = if (uiState.ritualId == null) "Create Ritual" else "Edit Ritual",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                if (uiState.ritualId != null) {
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete ritual",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.md))

            Text(
                text = "Quick templates (fully editable)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.xs))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = false,
                    onClick = { onApplyPreset("55×5 Method", 1, 55, listOf("Daily Writing"), listOf(55)) },
                    label = { Text("55×5") },
                )
                FilterChip(
                    selected = false,
                    onClick = { onApplyPreset("33×3 Method", 1, 33, listOf("Daily Writing"), listOf(33)) },
                    label = { Text("33×3") },
                )
                FilterChip(
                    selected = false,
                    onClick = { onApplyPreset("5×1 Reflection", 1, 5, listOf("Evening Practice"), listOf(5)) },
                    label = { Text("5×1") },
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        onApplyPreset(
                            "369 Scripting",
                            3,
                            3,
                            listOf("Morning Ritual", "Afternoon Ritual", "Night Ritual"),
                            listOf(3, 6, 9),
                        )
                    },
                    label = { Text("369") },
                )
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            AppCard(modifier = Modifier.fillMaxWidth(), containerColor = extended.secondaryBackground, elevation = 0.dp) {
                CustomTextField(
                    value = uiState.title,
                    onValueChange = onTitleChanged,
                    label = "Ritual name",
                    placeholder = "e.g., Morning Clarity",
                )
                Spacer(modifier = Modifier.height(ReverieSpacing.md))
                CustomTextField(
                    value = uiState.description,
                    onValueChange = onDescriptionChanged,
                    label = "Description",
                    placeholder = "Short note about this practice",
                    singleLine = false,
                    minLines = 2,
                )
                Spacer(modifier = Modifier.height(ReverieSpacing.md))
                CustomTextField(
                    value = uiState.affirmationText,
                    onValueChange = onAffirmationChanged,
                    label = "Affirmation",
                    placeholder = "I am grounded and moving forward with purpose.",
                    singleLine = false,
                    minLines = 2,
                )
                Spacer(modifier = Modifier.height(ReverieSpacing.md))
                CustomTextField(
                    value = uiState.promptText,
                    onValueChange = onPromptChanged,
                    label = "Writing prompt (Optional)",
                    placeholder = "Write slowly and visualize the feeling.",
                    singleLine = false,
                )
                Spacer(modifier = Modifier.height(ReverieSpacing.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Enabled",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Switch(
                        checked = uiState.isEnabled,
                        onCheckedChange = onEnabledChanged,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = extended.secondaryBackground,
                            checkedTrackColor = extended.accent,
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            AppCard(modifier = Modifier.fillMaxWidth(), containerColor = extended.secondaryBackground, elevation = 0.dp) {
                Text(
                    text = "Sessions & Repetitions",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(ReverieSpacing.sm)) {
                    CustomTextField(
                        value = uiState.sessionsPerDayText,
                        onValueChange = onSessionsPerDayChanged,
                        label = "Sessions/day",
                        placeholder = "1",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    CustomTextField(
                        value = uiState.repetitionsPerSessionText,
                        onValueChange = onDefaultRepsChanged,
                        label = "Default reps",
                        placeholder = "5",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(ReverieSpacing.md))

                uiState.sessionNames.forEachIndexed { idx, name ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CustomTextField(
                            value = name,
                            onValueChange = { onSessionNameChanged(idx, it) },
                            label = "Session ${idx + 1}",
                            modifier = Modifier.weight(1.6f),
                        )
                        CustomTextField(
                            value = uiState.sessionRepetitionsText.getOrElse(idx) { "5" },
                            onValueChange = { onSessionRepsChanged(idx, it) },
                            label = "Reps",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(0.7f),
                        )
                        CustomTextField(
                            value = uiState.reminderTimes.getOrElse(idx) { "08:00" },
                            onValueChange = { onReminderTimeChanged(idx, it) },
                            label = "Time",
                            placeholder = "08:00",
                            modifier = Modifier.weight(0.9f),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            AppCard(modifier = Modifier.fillMaxWidth(), containerColor = extended.secondaryBackground, elevation = 0.dp) {
                Text(
                    text = "Schedule & Reminders",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val days = listOf(
                        DayOfWeek.MONDAY to "M",
                        DayOfWeek.TUESDAY to "T",
                        DayOfWeek.WEDNESDAY to "W",
                        DayOfWeek.THURSDAY to "T",
                        DayOfWeek.FRIDAY to "F",
                        DayOfWeek.SATURDAY to "S",
                        DayOfWeek.SUNDAY to "S",
                    )
                    days.forEach { (day, label) ->
                        val selected = DayOfWeekMask.isScheduledOnDay(uiState.scheduleDaysMask, day)
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleDay(day) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extended.cardBackground,
                                selectedLabelColor = MaterialTheme.colorScheme.onBackground,
                            ),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(ReverieSpacing.md))
                Row(horizontalArrangement = Arrangement.spacedBy(ReverieSpacing.sm)) {
                    CustomTextField(
                        value = uiState.startDateIso,
                        onValueChange = onStartDateChanged,
                        label = "Start date",
                        placeholder = "YYYY-MM-DD",
                        modifier = Modifier.weight(1f),
                    )
                    CustomTextField(
                        value = uiState.endDateIso,
                        onValueChange = onEndDateChanged,
                        label = "End date (opt)",
                        placeholder = "YYYY-MM-DD",
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(ReverieSpacing.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Schedule reminders",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Uses session times above (24h HH:mm)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = uiState.reminderEnabled,
                        onCheckedChange = onReminderEnabledChanged,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = extended.secondaryBackground,
                            checkedTrackColor = extended.accent,
                        ),
                    )
                }
            }

            uiState.validationError?.let { error ->
                Spacer(modifier = Modifier.height(ReverieSpacing.md))
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))
            PrimaryButton(
                text = if (uiState.ritualId == null) "Save Ritual" else "Save Changes",
                isLoading = uiState.isSaving,
                onClick = onSave,
            )
        }
    }
}
