package com.parth.reverie.features.rituals.reminders

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.PrimaryButton
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.domain.models.DayOfWeekMask
import com.parth.reverie.domain.models.Ritual
import com.parth.reverie.domain.models.sessionPlans
import java.time.DayOfWeek

@Composable
fun RitualRemindersRoute(
    onBack: () -> Unit,
    onEditRitual: (Long) -> Unit,
    viewModel: RitualRemindersViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refreshPermission()
    }

    RitualRemindersScreen(
        uiState = uiState,
        onBack = onBack,
        onEditRitual = onEditRitual,
        onRequestPermission = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        onToggleReminder = viewModel::toggleRitualReminder,
        onUpdateDaysMask = viewModel::updateDaysMask,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RitualRemindersScreen(
    uiState: RemindersUiState,
    onBack: () -> Unit,
    onEditRitual: (Long) -> Unit,
    onRequestPermission: () -> Unit,
    onToggleReminder: (Ritual, Boolean) -> Unit,
    onUpdateDaysMask: (Ritual, Int) -> Unit,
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = "Ritual Reminders",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.md))

            if (!uiState.hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = extended.cardBackground,
                    elevation = 0.dp,
                ) {
                    Text(
                        text = "Notifications are disabled",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Allow notification permission so scheduled ritual reminders can arrive quietly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                    PrimaryButton(
                        text = "Allow notifications",
                        onClick = onRequestPermission,
                    )
                }
                Spacer(modifier = Modifier.height(ReverieSpacing.lg))
            }

            uiState.statusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Spacer(modifier = Modifier.height(ReverieSpacing.sm))
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                uiState.rituals.forEach { ritual ->
                    val plans = ritual.sessionPlans()
                    AppCard(
                        onClick = { onEditRitual(ritual.id) },
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = extended.secondaryBackground,
                        elevation = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ritual.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = plans.joinToString(" · ") { "${it.name} ${it.reminderTime24h ?: "--:--"}" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = ritual.reminderEnabled,
                                onCheckedChange = { enabled -> onToggleReminder(ritual, enabled) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = extended.secondaryBackground,
                                    checkedTrackColor = extended.accent,
                                ),
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                val selected = DayOfWeekMask.isScheduledOnDay(ritual.scheduleDaysMask, day)
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        val nextMask = DayOfWeekMask.toggle(ritual.scheduleDaysMask, day)
                                        if (nextMask != 0) onUpdateDaysMask(ritual, nextMask)
                                    },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = extended.cardBackground,
                                        selectedLabelColor = MaterialTheme.colorScheme.onBackground,
                                    ),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap card to customize per-session times",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
        }
    }
}
