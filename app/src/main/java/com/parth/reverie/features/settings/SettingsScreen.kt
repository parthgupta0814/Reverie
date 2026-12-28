package com.parth.reverie.features.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.common.DateUtils
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.SecondaryButton
import com.parth.reverie.core.designsystem.components.SectionHeader
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.core.firebase.ProfileAvatar
import com.parth.reverie.domain.models.ThemeMode
import kotlin.math.roundToInt

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onOpenManageAccount: () -> Unit,
    onOpenRitualReminders: () -> Unit,
    onOpenAdminDashboard: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshNotificationStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refreshNotificationStatus()
        if (granted) {
            viewModel.setNotificationsEnabled(true)
        }
    }

    SettingsScreen(
        uiState = uiState,
        onBack = onBack,
        onOpenManageAccount = onOpenManageAccount,
        onOpenRitualReminders = onOpenRitualReminders,
        onOpenAdminDashboard = onOpenAdminDashboard,
        onThemeModeSelected = viewModel::setThemeMode,
        onNotificationsEnabledChanged = { enabled ->
            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !uiState.hasNotificationPermission) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.setNotificationsEnabled(enabled)
            }
        },
        onDailyRemindersChanged = { enabled ->
            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !uiState.hasNotificationPermission) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.setDailyRemindersEnabled(enabled)
            }
        },
        onDailyReminderTimeSelected = viewModel::setDailyReminderTime,
        onOpenSystemNotificationSettings = {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
            runCatching { context.startActivity(intent) }
        },
        onAmbientAudioChanged = viewModel::setAmbientAudioEnabled,
        onAudioVolumeChanged = viewModel::setAudioVolume,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onBack: () -> Unit,
    onOpenManageAccount: () -> Unit,
    onOpenRitualReminders: () -> Unit,
    onOpenAdminDashboard: () -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onNotificationsEnabledChanged: (Boolean) -> Unit,
    onDailyRemindersChanged: (Boolean) -> Unit,
    onDailyReminderTimeSelected: (Int, Int) -> Unit,
    onOpenSystemNotificationSettings: () -> Unit,
    onAmbientAudioChanged: (Boolean) -> Unit,
    onAudioVolumeChanged: (Float) -> Unit,
) {
    val prefs = uiState.preferences
    val account = uiState.accountState
    val extended = ReverieThemeDefaults.colors

    var showTimePickerDialog by rememberSaveable { mutableStateOf(false) }

    if (showTimePickerDialog) {
        val timePickerState = rememberTimePickerState(
            initialHour = prefs.reminderHour,
            initialMinute = prefs.reminderMinute,
            is24Hour = false,
        )
        AlertDialog(
            onDismissRequest = { showTimePickerDialog = false },
            containerColor = extended.secondaryBackground,
            shape = MaterialTheme.shapes.large,
            title = {
                Text(
                    text = "Daily reminder time",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDailyReminderTimeSelected(timePickerState.hour, timePickerState.minute)
                        showTimePickerDialog = false
                    },
                ) {
                    Text("Save", color = MaterialTheme.colorScheme.onBackground)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePickerDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
        )
    }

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
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            // 1. Compact Account entry linking to dedicated Manage Account screen
            SectionHeader(title = "Account")
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = onOpenManageAccount,
                containerColor = extended.secondaryBackground,
                elevation = 1.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProfileAvatar(
                        localPath = prefs.avatarLocalPath.takeIf { it.isNotBlank() },
                        remoteUrl = prefs.avatarUrl.takeIf { it.isNotBlank() },
                        displayName = prefs.userName.ifBlank { account.displayName.orEmpty() },
                        size = 52.dp,
                    )

                    Spacer(modifier = Modifier.width(ReverieSpacing.md))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = prefs.userName.ifBlank { account.displayName.orEmpty() }.ifBlank { "Manage Account" },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = account.email?.takeIf { it.isNotBlank() }
                                ?: "Profile photo, name, goals & sign out",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = "Manage Account",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            // 2. Notifications & Reminders (Moved from Rituals dashboard; real scheduling)
            SectionHeader(
                title = "Notifications & Reminders",
                subtitle = "Choose when Reverie gently checks in with you",
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            val permissionBlocked = !uiState.hasNotificationPermission || !uiState.systemNotificationsEnabled

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = extended.secondaryBackground,
                elevation = 1.dp,
            ) {
                if (permissionBlocked) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(extended.cardBackground)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsOff,
                            contentDescription = null,
                            tint = extended.accent,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Notifications are turned off",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "Enable them to receive daily check-ins and Time Capsule unlocks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(ReverieSpacing.xs))
                    SecondaryButton(
                        text = "Open App Settings",
                        onClick = onOpenSystemNotificationSettings,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = ReverieSpacing.md),
                        color = extended.divider,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = ReverieSpacing.sm)) {
                        Text(
                            text = "Enable Notifications",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Allow gentle check-ins and capsule alerts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = prefs.notificationsEnabled && !permissionBlocked,
                        onCheckedChange = onNotificationsEnabledChanged,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = extended.secondaryBackground,
                            checkedTrackColor = extended.accent,
                        ),
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = ReverieSpacing.md),
                    color = extended.divider,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = ReverieSpacing.sm)) {
                        Text(
                            text = "Daily Reminder",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = if (prefs.dailyRemindersEnabled && prefs.notificationsEnabled && !permissionBlocked) {
                                "Scheduled for ${DateUtils.formatReminderTime(prefs.reminderHour, prefs.reminderMinute)} daily"
                            } else {
                                "Off"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = prefs.dailyRemindersEnabled,
                        onCheckedChange = onDailyRemindersChanged,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = extended.secondaryBackground,
                            checkedTrackColor = extended.accent,
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(ReverieSpacing.sm))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(extended.cardBackground.copy(alpha = 0.65f))
                        .clickable { showTimePickerDialog = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = extended.accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Reminder time",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Text(
                        text = DateUtils.formatReminderTime(prefs.reminderHour, prefs.reminderMinute),
                        style = MaterialTheme.typography.titleSmall,
                        color = extended.accent,
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = ReverieSpacing.md),
                    color = extended.divider,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenRitualReminders)
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ritual Reminders",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Customize schedules and days for individual rituals",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = "Open ritual reminders",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            // 3. Appearance
            SectionHeader(
                title = "Appearance",
                subtitle = "Defaults to the warm ivory palette",
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            Column(verticalArrangement = Arrangement.spacedBy(ReverieSpacing.xs)) {
                ThemeMode.entries.forEach { mode ->
                    AppCard(
                        onClick = { onThemeModeSelected(mode) },
                        selected = prefs.themeMode == mode,
                        modifier = Modifier.fillMaxWidth(),
                        elevation = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = if (prefs.themeMode == mode) "Active" else "",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            // 4. Sound & Audio
            SectionHeader(title = "Sound & Audio")
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = extended.secondaryBackground,
                elevation = 1.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = ReverieSpacing.sm)) {
                        Text(
                            text = "Ambient audio",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Gentle background sound for focus and breathing sessions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = prefs.audioAmbientEnabled,
                        onCheckedChange = onAmbientAudioChanged,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = extended.secondaryBackground,
                            checkedTrackColor = extended.accent,
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                Text(
                    text = "Volume: ${(prefs.audioVolume * 100).roundToInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = prefs.audioVolume,
                    onValueChange = onAudioVolumeChanged,
                    enabled = prefs.audioAmbientEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = extended.accent,
                        activeTrackColor = extended.gold,
                        inactiveTrackColor = extended.progressTrack,
                    ),
                )
            }

            // 5. Admin Dashboard (visible ONLY to verified administrator account)
            if (uiState.isAdmin) {
                Spacer(modifier = Modifier.height(ReverieSpacing.xl))
                SectionHeader(title = "Administration")
                Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                AppCard(
                    onClick = onOpenAdminDashboard,
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = extended.cardBackground,
                    elevation = 1.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Admin Dashboard",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "User growth, active counts & activity lookup",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = "Open Admin Dashboard",
                            tint = extended.accent,
                        )
                    }
                }
            }
        }
    }
}
