package com.parth.reverie.features.onboarding

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.CustomTextField
import com.parth.reverie.core.designsystem.components.GoalsMultiSelectGrid
import com.parth.reverie.core.designsystem.components.PrimaryButton
import com.parth.reverie.core.designsystem.illustrations.CelestialCrescentIllustration
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.core.firebase.ProfileAvatar
import com.parth.reverie.domain.models.MainIntention

@Composable
fun OnboardingRoute(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.onAvatarSelected(uri)
        }
    }

    LaunchedEffect(uiState.isCompleted) {
        if (uiState.isCompleted) {
            onFinished()
        }
    }

    BackHandler(enabled = uiState.currentStep != OnboardingStep.WELCOME) {
        viewModel.onPreviousStep()
    }

    OnboardingScreen(
        uiState = uiState,
        onNameChanged = viewModel::onNameChanged,
        onPickAvatar = {
            photoPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        },
        onRemoveAvatar = viewModel::onRemoveAvatar,
        onToggleGoal = viewModel::onGoalToggled,
        onCustomIntentionChanged = viewModel::onCustomIntentionChanged,
        onNext = viewModel::onNextStep,
        onSkip = viewModel::onSkipCurrentStep,
        onBack = { viewModel.onPreviousStep() },
        onComplete = viewModel::onCompleteOnboarding,
    )
}

@Composable
fun OnboardingScreen(
    uiState: OnboardingUiState,
    onNameChanged: (String) -> Unit,
    onPickAvatar: () -> Unit,
    onRemoveAvatar: () -> Unit,
    onToggleGoal: (MainIntention) -> Unit,
    onCustomIntentionChanged: (String) -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    onBack: () -> Unit,
    onComplete: () -> Unit,
) {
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
                .padding(horizontal = ReverieSpacing.ScreenHorizontal),
        ) {
            OnboardingTopBar(
                currentStep = uiState.currentStep,
                totalSteps = uiState.totalSteps,
                onBack = onBack,
                onSkip = if (uiState.currentStep != OnboardingStep.READY) onSkip else null,
            )

            AnimatedContent(
                targetState = uiState.currentStep,
                transitionSpec = {
                    val forward = targetState.index >= initialState.index
                    val slideOffset = { fullWidth: Int -> if (forward) fullWidth / 4 else -fullWidth / 4 }
                    (fadeIn(tween(260)) + slideInHorizontally(tween(260), slideOffset)) togetherWith
                        (fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { fullWidth ->
                            if (forward) -fullWidth / 6 else fullWidth / 6
                        })
                },
                modifier = Modifier.weight(1f),
                label = "onboardingStepTransition",
            ) { step ->
                when (step) {
                    OnboardingStep.WELCOME -> WelcomeStep(
                        nameInput = uiState.nameInput,
                        avatarPreviewPath = uiState.avatarPreviewPath,
                        isPreparingAvatar = uiState.isPreparingAvatar,
                        onNameChanged = onNameChanged,
                        onPickAvatar = onPickAvatar,
                        onRemoveAvatar = onRemoveAvatar,
                        onContinue = onNext,
                    )

                    OnboardingStep.INTENTION -> GoalsStep(
                        selectedGoalIds = uiState.selectedGoalIds,
                        customIntentionInput = uiState.customIntentionInput,
                        onToggleGoal = onToggleGoal,
                        onCustomIntentionChanged = onCustomIntentionChanged,
                        onContinue = onNext,
                    )

                    OnboardingStep.READY -> ReadyStep(
                        name = uiState.nameInput.trim(),
                        avatarPreviewPath = uiState.avatarPreviewPath,
                        intentionLabel = uiState.resolvedIntentionLabel,
                        isSaving = uiState.isSaving,
                        errorMessage = uiState.errorMessage,
                        onComplete = onComplete,
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingTopBar(
    currentStep: OnboardingStep,
    totalSteps: Int,
    onBack: () -> Unit,
    onSkip: (() -> Unit)?,
) {
    val extended = ReverieThemeDefaults.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = ReverieSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (currentStep.index > 0) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Go back",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
        } else {
            Spacer(modifier = Modifier.size(48.dp))
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(totalSteps) { index ->
                val isCurrent = index == currentStep.index
                Box(
                    modifier = Modifier
                        .height(6.dp)
                        .width(if (isCurrent) 24.dp else 6.dp)
                        .clip(CircleShape)
                        .background(
                            if (isCurrent) extended.gold else extended.subtleBorderStrong,
                        ),
                )
            }
        }

        if (onSkip != null) {
            TextButton(onClick = onSkip) {
                Text(
                    text = "Skip",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Spacer(modifier = Modifier.size(48.dp))
        }
    }
}

@Composable
private fun WelcomeStep(
    nameInput: String,
    avatarPreviewPath: String?,
    isPreparingAvatar: Boolean,
    onNameChanged: (String) -> Unit,
    onPickAvatar: () -> Unit,
    onRemoveAvatar: () -> Unit,
    onContinue: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val extended = ReverieThemeDefaults.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = ReverieSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(ReverieSpacing.lg))
        Text(
            text = "Make space for what matters.",
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(ReverieSpacing.xs))
        Text(
            text = "Personalize your profile to begin.",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(ReverieSpacing.xl))

        // Circular avatar preview with gallery picker badge
        Box(
            modifier = Modifier
                .size(104.dp)
                .clickable(enabled = !isPreparingAvatar, onClick = onPickAvatar),
            contentAlignment = Alignment.Center,
        ) {
            ProfileAvatar(
                localPath = avatarPreviewPath,
                remoteUrl = null,
                displayName = nameInput,
                size = 96.dp,
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onBackground),
                contentAlignment = Alignment.Center,
            ) {
                if (isPreparingAvatar) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = extended.secondaryBackground,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.CameraAlt,
                        contentDescription = "Choose profile picture",
                        tint = extended.secondaryBackground,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onPickAvatar) {
                Text(
                    text = if (avatarPreviewPath != null) "Change photo" else "Add photo",
                    style = MaterialTheme.typography.labelMedium,
                    color = extended.accent,
                )
            }
            if (avatarPreviewPath != null) {
                TextButton(onClick = onRemoveAvatar) {
                    Text(
                        text = "Remove",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(ReverieSpacing.lg))
        CustomTextField(
            value = nameInput,
            onValueChange = onNameChanged,
            label = "What should we call you?",
            placeholder = "Enter your first name",
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    onContinue()
                },
            ),
        )
        Spacer(modifier = Modifier.weight(1f, fill = true))
        Spacer(modifier = Modifier.height(ReverieSpacing.xl))
        PrimaryButton(
            text = "Continue",
            onClick = {
                focusManager.clearFocus()
                onContinue()
            },
        )
    }
}

@Composable
private fun GoalsStep(
    selectedGoalIds: List<String>,
    customIntentionInput: String,
    onToggleGoal: (MainIntention) -> Unit,
    onCustomIntentionChanged: (String) -> Unit,
    onContinue: () -> Unit,
) {
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = ReverieSpacing.xl),
    ) {
        Spacer(modifier = Modifier.height(ReverieSpacing.md))
        Text(
            text = "What are you working towards?",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(ReverieSpacing.xs))
        Text(
            text = "Select as many goals as resonate with you right now.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(ReverieSpacing.xl))

        GoalsMultiSelectGrid(
            selectedGoalIds = selectedGoalIds,
            onToggleGoal = onToggleGoal,
        )

        Spacer(modifier = Modifier.height(ReverieSpacing.xl))
        CustomTextField(
            value = customIntentionInput,
            onValueChange = onCustomIntentionChanged,
            label = "Write a personal intention (Optional)",
            placeholder = "e.g., Cultivate quiet confidence each morning",
            singleLine = false,
            minLines = 2,
            maxLines = 3,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onDone = { focusManager.clearFocus() },
            ),
        )

        Spacer(modifier = Modifier.weight(1f, fill = true))
        Spacer(modifier = Modifier.height(ReverieSpacing.xl))
        PrimaryButton(
            text = "Continue",
            onClick = {
                focusManager.clearFocus()
                onContinue()
            },
        )
    }
}

@Composable
private fun ReadyStep(
    name: String,
    avatarPreviewPath: String?,
    intentionLabel: String,
    isSaving: Boolean,
    errorMessage: String?,
    onComplete: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = ReverieSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(ReverieSpacing.xl))
        if (!avatarPreviewPath.isNullOrBlank()) {
            ProfileAvatar(
                localPath = avatarPreviewPath,
                remoteUrl = null,
                displayName = name,
                size = 112.dp,
            )
        } else {
            CelestialCrescentIllustration(size = 152.dp)
        }
        Spacer(modifier = Modifier.height(ReverieSpacing.xl))
        Text(
            text = if (name.isNotEmpty()) "Your space is ready, $name." else "Your space is ready.",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(ReverieSpacing.sm))
        Text(
            text = "Your rituals, reflections, and goals will stay with your account wherever you sign in.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 320.dp),
        )

        if (intentionLabel.isNotBlank()) {
            Spacer(modifier = Modifier.height(ReverieSpacing.xl))
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = extended.cardBackground,
                elevation = 0.dp,
            ) {
                Text(
                    text = "YOUR GOALS & INTENTION",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Spacer(modifier = Modifier.height(ReverieSpacing.xs))
                Text(
                    text = intentionLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(ReverieSpacing.md))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(modifier = Modifier.weight(1f, fill = true))
        Spacer(modifier = Modifier.height(ReverieSpacing.xxl))
        PrimaryButton(
            text = "Enter Reverie",
            onClick = onComplete,
            isLoading = isSaving,
        )
    }
}
