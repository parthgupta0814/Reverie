package com.parth.reverie.features.settings

import android.graphics.BitmapFactory
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.common.DateUtils
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.AppDialog
import com.parth.reverie.core.designsystem.components.CustomTextField
import com.parth.reverie.core.designsystem.components.GoalsMultiSelectGrid
import com.parth.reverie.core.designsystem.components.PrimaryButton
import com.parth.reverie.core.designsystem.components.SecondaryButton
import com.parth.reverie.core.designsystem.components.SectionHeader
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.core.firebase.ProfileAvatar
import com.parth.reverie.domain.models.GoalSelectionCodec
import com.parth.reverie.domain.models.MainIntention
import com.parth.reverie.domain.models.ThemeMode
import kotlin.math.roundToInt

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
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

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.onAvatarSelected(uri)
        }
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
        onOpenRitualReminders = onOpenRitualReminders,
        onOpenAdminDashboard = onOpenAdminDashboard,
        onPickAvatar = {
            photoPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        },
        onSaveAvatarPreview = { zoom, offX, offY ->
            viewModel.saveAvatarPreview(zoom = zoom, offsetXFrac = offX, offsetYFrac = offY)
        },
        onDiscardAvatarPreview = viewModel::discardAvatarPreview,
        onRemoveAvatar = viewModel::removeAvatar,
        onSaveProfile = viewModel::saveProfile,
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
        onSignOut = viewModel::signOut,
        onDeleteAccount = viewModel::deleteAccount,
        onClearStatus = viewModel::clearStatusMessage,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onBack: () -> Unit,
    onOpenRitualReminders: () -> Unit,
    onOpenAdminDashboard: () -> Unit,
    onPickAvatar: () -> Unit,
    onSaveAvatarPreview: (zoom: Float, offsetXFrac: Float, offsetYFrac: Float) -> Unit,
    onDiscardAvatarPreview: () -> Unit,
    onRemoveAvatar: () -> Unit,
    onSaveProfile: (String, List<String>, String) -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onNotificationsEnabledChanged: (Boolean) -> Unit,
    onDailyRemindersChanged: (Boolean) -> Unit,
    onDailyReminderTimeSelected: (Int, Int) -> Unit,
    onOpenSystemNotificationSettings: () -> Unit,
    onAmbientAudioChanged: (Boolean) -> Unit,
    onAudioVolumeChanged: (Float) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onClearStatus: () -> Unit,
) {
    val prefs = uiState.preferences
    val account = uiState.accountState
    val extended = ReverieThemeDefaults.colors

    var nameInput by rememberSaveable { mutableStateOf(prefs.userName) }
    var customIntention by rememberSaveable { mutableStateOf(prefs.customIntention) }
    var selectedGoalIds by rememberSaveable { mutableStateOf(prefs.effectiveGoalIds) }
    var initializedFromPrefs by rememberSaveable { mutableStateOf(false) }

    var showProfileEditor by rememberSaveable { mutableStateOf(false) }
    var showSignOutDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteAccountDialog by rememberSaveable { mutableStateOf(false) }
    var showTimePickerDialog by rememberSaveable { mutableStateOf(false) }
    var showFullAvatarViewer by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(prefs.userName, prefs.selectedGoalIds, prefs.primaryIntentionId, prefs.customIntention) {
        if (!initializedFromPrefs && (
                prefs.userName.isNotEmpty() ||
                    prefs.effectiveGoalIds.isNotEmpty() ||
                    prefs.customIntention.isNotEmpty()
                )
        ) {
            nameInput = prefs.userName
            selectedGoalIds = prefs.effectiveGoalIds
            customIntention = prefs.customIntention
            initializedFromPrefs = true
        }
    }

    // Dedicated full-screen viewer when user taps their profile picture (does NOT open gallery)
    if (showFullAvatarViewer) {
        Dialog(
            onDismissRequest = { showFullAvatarViewer = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF111116))
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { showFullAvatarViewer = false }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close profile photo",
                            tint = Color(0xFFFFF9F2),
                        )
                    }
                    Text(
                        text = prefs.userName.ifBlank { account.displayName.orEmpty() }.ifBlank { "Profile Photo" },
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFFFF9F2),
                    )
                    TextButton(
                        onClick = {
                            showFullAvatarViewer = false
                            onPickAvatar()
                        },
                    ) {
                        Text(
                            text = if (prefs.avatarLocalPath.isNotBlank() || prefs.avatarUrl.isNotBlank()) "Change Photo" else "Add Photo",
                            color = extended.gold,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 96.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val hasPhoto = prefs.avatarLocalPath.isNotBlank() || prefs.avatarUrl.isNotBlank()
                    val fullLocalBitmap = remember(prefs.avatarLocalPath) {
                        if (prefs.avatarLocalPath.isNotBlank()) {
                            runCatching { BitmapFactory.decodeFile(prefs.avatarLocalPath) }.getOrNull()
                        } else {
                            null
                        }
                    }
                    if (fullLocalBitmap != null) {
                        Image(
                            bitmap = fullLocalBitmap.asImageBitmap(),
                            contentDescription = "Full profile photo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(16.dp)),
                        )
                    } else if (hasPhoto) {
                        ProfileAvatar(
                            localPath = prefs.avatarLocalPath.takeIf { it.isNotBlank() },
                            remoteUrl = prefs.avatarUrl.takeIf { it.isNotBlank() },
                            displayName = prefs.userName.ifBlank { account.displayName.orEmpty() },
                            size = 260.dp,
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            ProfileAvatar(
                                localPath = null,
                                remoteUrl = null,
                                displayName = prefs.userName.ifBlank { account.displayName.orEmpty() },
                                size = 180.dp,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "No profile photo added yet",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFB3A99E),
                            )
                        }
                    }
                }
            }
        }
    }

    // Interactive circular Crop & Preview dialog after selecting a new photo
    if (!uiState.avatarPreviewPath.isNullOrBlank()) {
        val previewPath = uiState.avatarPreviewPath
        val previewBitmap = remember(previewPath) {
            runCatching { BitmapFactory.decodeFile(previewPath) }.getOrNull()
        }
        var cropZoom by remember(previewPath) { mutableFloatStateOf(1f) }
        var cropOffsetX by remember(previewPath) { mutableFloatStateOf(0f) }
        var cropOffsetY by remember(previewPath) { mutableFloatStateOf(0f) }

        AlertDialog(
            onDismissRequest = onDiscardAvatarPreview,
            containerColor = extended.secondaryBackground,
            shape = MaterialTheme.shapes.large,
            title = {
                Text(
                    text = "Crop & preview photo",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(200.dp)
                            .clip(CircleShape)
                            .background(extended.cardBackground)
                            .border(2.dp, extended.accent, CircleShape)
                            .pointerInput(previewPath) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val sensitivity = 1f / 160f
                                    cropOffsetX = (cropOffsetX + dragAmount.x * sensitivity).coerceIn(-1f, 1f)
                                    cropOffsetY = (cropOffsetY + dragAmount.y * sensitivity).coerceIn(-1f, 1f)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (previewBitmap != null) {
                            Image(
                                bitmap = previewBitmap.asImageBitmap(),
                                contentDescription = "Crop profile photo preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        scaleX = cropZoom,
                                        scaleY = cropZoom,
                                        translationX = cropOffsetX * 80f,
                                        translationY = cropOffsetY * 80f,
                                    ),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                    Text(
                        text = "Drag to reposition · Zoom ${"%.1f".format(cropZoom)}×",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = cropZoom,
                        onValueChange = { cropZoom = it },
                        valueRange = 1f..2.5f,
                        colors = SliderDefaults.colors(
                            thumbColor = extended.accent,
                            activeTrackColor = extended.gold,
                            inactiveTrackColor = extended.progressTrack,
                        ),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onSaveAvatarPreview(cropZoom, cropOffsetX, cropOffsetY) },
                    enabled = !uiState.isSavingProfile,
                ) {
                    Text("Save photo", color = MaterialTheme.colorScheme.onBackground)
                }
            },
            dismissButton = {
                TextButton(onClick = onDiscardAvatarPreview) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
        )
    }

    if (showSignOutDialog) {
        AppDialog(
            title = "Sign out of Reverie?",
            message = "Your journal, rituals, goals, and time capsules stay safely saved to your account for when you return.",
            confirmText = "Sign Out",
            dismissText = "Cancel",
            onConfirm = {
                showSignOutDialog = false
                onSignOut()
            },
            onDismiss = { showSignOutDialog = false },
        )
    }

    if (showDeleteAccountDialog) {
        AppDialog(
            title = "Delete your account?",
            message = "This permanently deletes your Reverie account and all associated data. This action cannot be undone.",
            confirmText = "Delete Account",
            dismissText = "Cancel",
            onConfirm = {
                showDeleteAccountDialog = false
                onDeleteAccount()
            },
            onDismiss = { showDeleteAccountDialog = false },
        )
    }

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

            // 1. Clean Account Section (No Guest, No FREE badge, No manual sync UI)
            SectionHeader(title = "Account")
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = extended.secondaryBackground,
                elevation = 1.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(68.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ProfileAvatar(
                            localPath = prefs.avatarLocalPath.takeIf { it.isNotBlank() },
                            remoteUrl = prefs.avatarUrl.takeIf { it.isNotBlank() },
                            displayName = prefs.userName.ifBlank { account.displayName.orEmpty() },
                            size = 64.dp,
                            modifier = Modifier.clickable(
                                enabled = !uiState.isPreparingAvatar,
                                onClick = { showFullAvatarViewer = true },
                            ),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onBackground)
                                .clickable(enabled = !uiState.isPreparingAvatar, onClick = onPickAvatar),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (uiState.isPreparingAvatar) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 1.5.dp,
                                    color = extended.secondaryBackground,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.CameraAlt,
                                    contentDescription = "Change profile photo",
                                    tint = extended.secondaryBackground,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(ReverieSpacing.md))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = prefs.userName.ifBlank { account.displayName.orEmpty() }.ifBlank { "Your Account" },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (!account.email.isNullOrBlank()) {
                            Text(
                                text = account.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = onPickAvatar,
                                enabled = !uiState.isPreparingAvatar,
                                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = if (prefs.avatarLocalPath.isNotBlank() || prefs.avatarUrl.isNotBlank()) "Change photo" else "Add photo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extended.accent,
                                )
                            }
                            if (prefs.avatarLocalPath.isNotBlank() || prefs.avatarUrl.isNotBlank()) {
                                TextButton(
                                    onClick = onRemoveAvatar,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "Remove",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(ReverieSpacing.md))

                SecondaryButton(
                    text = if (showProfileEditor) "Hide Profile & Goals" else "Manage Profile & Goals",
                    onClick = { showProfileEditor = !showProfileEditor },
                )

                AnimatedVisibility(visible = showProfileEditor) {
                    Column(modifier = Modifier.padding(top = ReverieSpacing.lg)) {
                        HorizontalDivider(color = extended.divider)
                        Spacer(modifier = Modifier.height(ReverieSpacing.md))

                        CustomTextField(
                            value = nameInput,
                            onValueChange = {
                                nameInput = it.take(60)
                                onClearStatus()
                            },
                            label = "Display name",
                            placeholder = "Enter your name",
                        )

                        Spacer(modifier = Modifier.height(ReverieSpacing.md))

                        Text(
                            text = "Your goals",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Select all that feel meaningful right now.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(ReverieSpacing.sm))

                        GoalsMultiSelectGrid(
                            selectedGoalIds = selectedGoalIds,
                            onToggleGoal = { goal ->
                                selectedGoalIds = GoalSelectionCodec.toggle(selectedGoalIds, goal.id)
                                onClearStatus()
                            },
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

                        Spacer(modifier = Modifier.height(ReverieSpacing.lg))

                        PrimaryButton(
                            text = "Save Changes",
                            isLoading = uiState.isSavingProfile,
                            onClick = {
                                onSaveProfile(nameInput, selectedGoalIds, customIntention)
                            },
                        )
                    }
                }

                uiState.statusMessage?.let { message ->
                    Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.accent,
                    )
                }

                uiState.errorMessage?.let { message ->
                    Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                HorizontalDivider(color = extended.divider)
                Spacer(modifier = Modifier.height(ReverieSpacing.xs))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { showSignOutDialog = true },
                        enabled = !uiState.isAccountActionRunning,
                    ) {
                        Text(
                            text = "Sign Out",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    TextButton(
                        onClick = { showDeleteAccountDialog = true },
                        enabled = !uiState.isAccountActionRunning,
                    ) {
                        Text(
                            text = "Delete Account",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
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
