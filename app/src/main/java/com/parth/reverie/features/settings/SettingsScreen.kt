package com.parth.reverie.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.common.DateUtils
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.AppDialog
import com.parth.reverie.core.designsystem.components.CustomTextField
import com.parth.reverie.core.designsystem.components.PrimaryButton
import com.parth.reverie.core.designsystem.components.SecondaryButton
import com.parth.reverie.core.designsystem.components.SectionHeader
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.domain.models.MainIntention
import com.parth.reverie.domain.models.SyncStatus
import com.parth.reverie.domain.models.ThemeMode
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onOpenAuth: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    SettingsScreen(
        uiState = uiState,
        onBack = onBack,
        onOpenAuth = onOpenAuth,
        onSaveProfile = viewModel::saveProfile,
        onThemeModeSelected = viewModel::setThemeMode,
        onDailyRemindersChanged = viewModel::setDailyRemindersEnabled,
        onAmbientAudioChanged = viewModel::setAmbientAudioEnabled,
        onAudioVolumeChanged = viewModel::setAudioVolume,
        onCloudAutoSyncChanged = viewModel::setCloudAutoSyncEnabled,
        onBackupSyncNow = viewModel::backupAndSyncNow,
        onSignOut = viewModel::signOut,
        onDeleteAccount = viewModel::deleteAccountAndCloudData,
        onClearStatus = viewModel::clearStatusMessage,
    )
}

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onBack: () -> Unit,
    onOpenAuth: () -> Unit,
    onSaveProfile: (String, MainIntention?, String) -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onDailyRemindersChanged: (Boolean) -> Unit,
    onAmbientAudioChanged: (Boolean) -> Unit,
    onAudioVolumeChanged: (Float) -> Unit,
    onCloudAutoSyncChanged: (Boolean) -> Unit,
    onBackupSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onClearStatus: () -> Unit,
) {
    val prefs = uiState.preferences
    val extended = ReverieThemeDefaults.colors

    var nameInput by rememberSaveable { mutableStateOf(prefs.userName) }
    var customIntention by rememberSaveable { mutableStateOf(prefs.customIntention) }
    var selectedIntentionId by rememberSaveable { mutableStateOf(prefs.primaryIntentionId) }
    var initializedFromPrefs by rememberSaveable { mutableStateOf(false) }
    var showDeleteAccountDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(prefs.userName, prefs.primaryIntentionId, prefs.customIntention) {
        if (!initializedFromPrefs && (prefs.userName.isNotEmpty() || prefs.primaryIntentionId.isNotEmpty() || prefs.customIntention.isNotEmpty())) {
            nameInput = prefs.userName
            selectedIntentionId = prefs.primaryIntentionId
            customIntention = prefs.customIntention
            initializedFromPrefs = true
        }
    }

    if (showDeleteAccountDialog) {
        AppDialog(
            title = "Delete account & cloud backup?",
            message = "This permanently removes your Firebase account and cloud backup. Your local data on this device will remain intact.",
            confirmText = "Delete",
            dismissText = "Cancel",
            onConfirm = {
                showDeleteAccountDialog = false
                onDeleteAccount()
            },
            onDismiss = { showDeleteAccountDialog = false },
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
                    text = "Preferences",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            SectionHeader(
                title = "Account & Cloud Sync",
                subtitle = "Offline-first backup powered by Firebase · Room stays primary",
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            AccountAndCloudCard(
                uiState = uiState,
                onOpenAuth = onOpenAuth,
                onCloudAutoSyncChanged = onCloudAutoSyncChanged,
                onBackupSyncNow = onBackupSyncNow,
                onSignOut = onSignOut,
                onRequestDeleteAccount = { showDeleteAccountDialog = true },
            )

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            SectionHeader(
                title = "Profile",
                subtitle = "Stored locally on this device · synced when signed in",
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = extended.secondaryBackground,
                elevation = 1.dp,
            ) {
                CustomTextField(
                    value = nameInput,
                    onValueChange = {
                        nameInput = it.take(60)
                        onClearStatus()
                    },
                    label = "Display name",
                    placeholder = "Optional",
                )
                Spacer(modifier = Modifier.height(ReverieSpacing.md))
                CustomTextField(
                    value = customIntention,
                    onValueChange = {
                        customIntention = it.take(120)
                        onClearStatus()
                    },
                    label = "Daily intention",
                    placeholder = "Write your quiet focus",
                    singleLine = false,
                    minLines = 2,
                    maxLines = 3,
                )
                Spacer(modifier = Modifier.height(ReverieSpacing.md))
                Text(
                    text = "Goal area",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(ReverieSpacing.xs))
                Column(verticalArrangement = Arrangement.spacedBy(ReverieSpacing.xs)) {
                    MainIntention.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(ReverieSpacing.xs),
                        ) {
                            pair.forEach { intention ->
                                val isSelected = selectedIntentionId == intention.id
                                AppCard(
                                    onClick = {
                                        selectedIntentionId = intention.id
                                        onClearStatus()
                                    },
                                    selected = isSelected,
                                    shape = MaterialTheme.shapes.medium,
                                    elevation = 0.dp,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        text = intention.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(ReverieSpacing.lg))
                PrimaryButton(
                    text = "Save profile",
                    isLoading = uiState.isSavingProfile,
                    onClick = {
                        onSaveProfile(
                            nameInput,
                            MainIntention.fromId(selectedIntentionId),
                            customIntention,
                        )
                    },
                )
                uiState.statusMessage?.let { message ->
                    Spacer(modifier = Modifier.height(ReverieSpacing.xs))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            SectionHeader(
                title = "Appearance",
                subtitle = "Defaults to the warm editorial palette",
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

            SectionHeader(
                title = "Reminders & Audio",
                subtitle = "Preferences saved via DataStore",
            )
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
                            text = "Daily reminder preference",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Preferred time: ${DateUtils.formatReminderTime(prefs.reminderHour, prefs.reminderMinute)} · scheduling arrives later",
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
                            text = "Ambient audio",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Saved for future focus and Mind Movie playback",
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
        }
    }
}

@Composable
private fun AccountAndCloudCard(
    uiState: SettingsUiState,
    onOpenAuth: () -> Unit,
    onCloudAutoSyncChanged: (Boolean) -> Unit,
    onBackupSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onRequestDeleteAccount: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    val account = uiState.accountState
    val sync = uiState.syncSummary
    val prefs = uiState.preferences
    val isSyncing = sync.status == SyncStatus.SYNCING || uiState.isAccountActionRunning

    val lastSyncedLabel = if (sync.lastSyncedAtEpochMs > 0L) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(sync.lastSyncedAtEpochMs))
    } else {
        "Not synced yet"
    }

    val statusIcon = when (sync.status) {
        SyncStatus.SUCCESS -> Icons.Outlined.CloudDone
        SyncStatus.SYNCING -> Icons.Outlined.CloudSync
        SyncStatus.OFFLINE -> Icons.Outlined.CloudOff
        SyncStatus.ERROR -> Icons.Outlined.ErrorOutline
        SyncStatus.IDLE -> Icons.Outlined.CloudQueue
    }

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
                    text = account.statusLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = when {
                        !account.email.isNullOrBlank() -> account.email
                        !account.uid.isNullOrBlank() -> "Anonymous ID · ${account.uid.take(8)}…"
                        else -> "Using local device storage only"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (uiState.proEntitlement.isPro) extended.gold.copy(alpha = 0.25f)
                        else extended.cardBackground,
                    )
                    .border(1.dp, extended.subtleBorderStrong, RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (uiState.proEntitlement.isPro) "PRO" else "FREE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        Spacer(modifier = Modifier.height(ReverieSpacing.md))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isSyncing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = extended.accent,
                )
            } else {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = "Cloud sync status",
                    tint = if (sync.status == SyncStatus.ERROR) {
                        MaterialTheme.colorScheme.error
                    } else {
                        extended.accent
                    },
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Last synced: $lastSyncedLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (uiState.pendingSyncCount > 0) {
                    Text(
                        text = "${uiState.pendingSyncCount} pending change(s) queued",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        val errorText = uiState.accountErrorMessage ?: sync.lastError
        if (!errorText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(ReverieSpacing.xs))
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        uiState.accountStatusMessage?.let { message ->
            Spacer(modifier = Modifier.height(ReverieSpacing.xs))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = extended.accent,
            )
        }

        Spacer(modifier = Modifier.height(ReverieSpacing.md))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = ReverieSpacing.sm)) {
                Text(
                    text = "Auto-sync when online",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Mind Movie media stays local on device for fast playback",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = prefs.cloudAutoSyncEnabled,
                onCheckedChange = onCloudAutoSyncChanged,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = extended.secondaryBackground,
                    checkedTrackColor = extended.accent,
                ),
            )
        }

        Spacer(modifier = Modifier.height(ReverieSpacing.md))

        PrimaryButton(
            text = if (isSyncing) "Syncing…" else "Backup & Sync Now",
            isLoading = isSyncing,
            enabled = !isSyncing,
            onClick = onBackupSyncNow,
        )

        Spacer(modifier = Modifier.height(ReverieSpacing.xs))

        if (account.isGuest) {
            SecondaryButton(
                text = if (account.isAuthenticated) "Upgrade Guest Account" else "Sign In / Create Account",
                enabled = !isSyncing,
                onClick = onOpenAuth,
            )
        } else {
            SecondaryButton(
                text = "Sign Out",
                enabled = !isSyncing,
                onClick = onSignOut,
            )
        }

        if (account.isAuthenticated) {
            Spacer(modifier = Modifier.height(ReverieSpacing.xs))
            TextButton(
                onClick = onRequestDeleteAccount,
                enabled = !isSyncing,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(
                    text = "Delete account & cloud backup",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

