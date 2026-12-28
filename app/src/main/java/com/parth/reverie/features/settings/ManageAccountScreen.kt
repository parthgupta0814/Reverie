package com.parth.reverie.features.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.AppDialog
import com.parth.reverie.core.designsystem.components.CustomTextField
import com.parth.reverie.core.designsystem.components.GoalsMultiSelectGrid
import com.parth.reverie.core.designsystem.components.PrimaryButton
import com.parth.reverie.core.designsystem.components.SectionHeader
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.core.firebase.GoogleCredentialHelper
import com.parth.reverie.core.firebase.GoogleSignInCancelledException
import com.parth.reverie.core.firebase.ProfileAvatar
import com.parth.reverie.domain.models.GoalSelectionCodec
import kotlinx.coroutines.launch

@Composable
fun ManageAccountRoute(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.onAvatarSelected(uri)
        }
    }

    ManageAccountScreen(
        uiState = uiState,
        onBack = onBack,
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
        onSignOut = viewModel::signOut,
        onDeleteAccount = viewModel::deleteAccount,
        onReauthWithEmail = viewModel::reauthAndDeleteWithEmail,
        onReauthWithGoogle = {
            scope.launch {
                val tokenResult = GoogleCredentialHelper.requestGoogleIdToken(context)
                tokenResult.fold(
                    onSuccess = { idToken -> viewModel.reauthAndDeleteWithGoogleIdToken(idToken) },
                    onFailure = { error ->
                        if (error !is GoogleSignInCancelledException) {
                            viewModel.onGoogleReauthError(
                                error.message ?: "Google verification could not be completed.",
                            )
                        }
                    },
                )
            }
        },
        onDismissReauth = viewModel::dismissReauthDialog,
        onClearStatus = viewModel::clearStatusMessage,
    )
}

@Composable
fun ManageAccountScreen(
    uiState: SettingsUiState,
    onBack: () -> Unit,
    onPickAvatar: () -> Unit,
    onSaveAvatarPreview: (zoom: Float, offsetXFrac: Float, offsetYFrac: Float) -> Unit,
    onDiscardAvatarPreview: () -> Unit,
    onRemoveAvatar: () -> Unit,
    onSaveProfile: (String, List<String>, String) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onReauthWithEmail: (String) -> Unit,
    onReauthWithGoogle: () -> Unit,
    onDismissReauth: () -> Unit,
    onClearStatus: () -> Unit,
) {
    val prefs = uiState.preferences
    val account = uiState.accountState
    val extended = ReverieThemeDefaults.colors

    var nameInput by rememberSaveable { mutableStateOf(prefs.userName) }
    var customIntention by rememberSaveable { mutableStateOf(prefs.customIntention) }
    var selectedGoalIds by rememberSaveable { mutableStateOf(prefs.effectiveGoalIds) }
    var initializedFromPrefs by rememberSaveable { mutableStateOf(false) }

    var showSignOutDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteAccountDialog by rememberSaveable { mutableStateOf(false) }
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

    if (showFullAvatarViewer) {
        FullAvatarViewerDialog(
            displayName = prefs.userName.ifBlank { account.displayName.orEmpty() },
            localPath = prefs.avatarLocalPath,
            remoteUrl = prefs.avatarUrl,
            onDismiss = { showFullAvatarViewer = false },
            onChangePhoto = onPickAvatar,
        )
    }

    if (!uiState.avatarPreviewPath.isNullOrBlank()) {
        AvatarCropPreviewDialog(
            previewPath = uiState.avatarPreviewPath,
            isSaving = uiState.isSavingProfile,
            onSave = onSaveAvatarPreview,
            onCancel = onDiscardAvatarPreview,
        )
    }

    if (showSignOutDialog) {
        AppDialog(
            title = "Sign out of Reverie?",
            message = "Your journal, rituals, Mind Movies, goals, and time capsules stay safely saved to your account for when you return.",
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
        DeleteAccountConfirmDialog(
            onConfirm = {
                showDeleteAccountDialog = false
                onDeleteAccount()
            },
            onDismiss = { showDeleteAccountDialog = false },
        )
    }

    if (uiState.showReauthDialog) {
        ReauthenticateForDeletionDialog(
            email = account.email,
            hasPasswordProvider = uiState.hasPasswordProvider,
            hasGoogleProvider = uiState.hasGoogleProvider,
            isRunning = uiState.isAccountActionRunning,
            errorMessage = uiState.reauthErrorMessage,
            onReauthWithEmail = onReauthWithEmail,
            onReauthWithGoogle = onReauthWithGoogle,
            onDismiss = onDismissReauth,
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
                    text = "Manage Account",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            // Profile Header Card
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = extended.secondaryBackground,
                elevation = 1.dp,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier.size(96.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ProfileAvatar(
                            localPath = prefs.avatarLocalPath.takeIf { it.isNotBlank() },
                            remoteUrl = prefs.avatarUrl.takeIf { it.isNotBlank() },
                            displayName = prefs.userName.ifBlank { account.displayName.orEmpty() },
                            size = 90.dp,
                            modifier = Modifier.clickable(
                                enabled = !uiState.isPreparingAvatar,
                                onClick = { showFullAvatarViewer = true },
                            ),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onBackground)
                                .clickable(enabled = !uiState.isPreparingAvatar, onClick = onPickAvatar),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (uiState.isPreparingAvatar) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 1.5.dp,
                                    color = extended.secondaryBackground,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.CameraAlt,
                                    contentDescription = "Change profile photo",
                                    tint = extended.secondaryBackground,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(ReverieSpacing.sm))

                    Text(
                        text = prefs.userName.ifBlank { account.displayName.orEmpty() }.ifBlank { "Your Account" },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (!account.email.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = account.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = onPickAvatar,
                            enabled = !uiState.isPreparingAvatar && !uiState.isSavingProfile,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = if (prefs.avatarLocalPath.isNotBlank() || prefs.avatarUrl.isNotBlank()) "Change photo" else "Add photo",
                                style = MaterialTheme.typography.labelLarge,
                                color = extended.accent,
                            )
                        }
                        if (prefs.avatarLocalPath.isNotBlank() || prefs.avatarUrl.isNotBlank()) {
                            TextButton(
                                onClick = onRemoveAvatar,
                                enabled = !uiState.isPreparingAvatar && !uiState.isSavingProfile,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "Remove",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            // Profile Details & Goals Editor
            SectionHeader(title = "Profile & Goals")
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
                    placeholder = "Enter your name",
                )

                Spacer(modifier = Modifier.height(ReverieSpacing.lg))

                Text(
                    text = "Selected goals",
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

                Spacer(modifier = Modifier.height(ReverieSpacing.lg))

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

                Spacer(modifier = Modifier.height(ReverieSpacing.lg))

                PrimaryButton(
                    text = "Save Changes",
                    isLoading = uiState.isSavingProfile,
                    enabled = !uiState.isSavingProfile && !uiState.isAccountActionRunning,
                    onClick = { onSaveProfile(nameInput, selectedGoalIds, customIntention) },
                )
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            // Account Actions (Sign Out & Delete Account)
            SectionHeader(title = "Account Access")
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = extended.secondaryBackground,
                elevation = 1.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !uiState.isAccountActionRunning) { showSignOutDialog = true }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sign Out",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Your cloud progress stays safe for when you return",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = ReverieSpacing.sm),
                    color = extended.divider,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !uiState.isAccountActionRunning) { showDeleteAccountDialog = true }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Delete Account",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = "Permanently remove your account and all cloud data",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
