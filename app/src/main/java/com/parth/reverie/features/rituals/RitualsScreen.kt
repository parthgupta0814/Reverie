package com.parth.reverie.features.rituals

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.CustomTextField
import com.parth.reverie.core.designsystem.components.EmptyState
import com.parth.reverie.core.designsystem.components.GoalsMultiSelectGrid
import com.parth.reverie.core.designsystem.components.LoadingState
import com.parth.reverie.core.designsystem.components.PrimaryButton
import com.parth.reverie.core.designsystem.components.ProgressRing
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.core.firebase.ProfileAvatar
import com.parth.reverie.domain.models.GoalSelectionCodec
import com.parth.reverie.domain.models.RitualType
import com.parth.reverie.domain.models.SessionStatus
import com.parth.reverie.domain.models.TodayRitualItem

@Composable
fun RitualsRoute(
    onOpenSettings: () -> Unit,
    onOpenManageAccount: () -> Unit,
    onOpenFocusSession: (ritualId: Long, sessionIndex: Int) -> Unit,
    onOpenRitualBuilder: (ritualId: Long?) -> Unit,
    onOpenRitualHistory: (ritualId: Long) -> Unit,
    onOpenAffirmations: () -> Unit,
    onOpenBreathingTimer: () -> Unit,
    onOpenAudioPlayer: () -> Unit,
    viewModel: RitualsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    if (uiState.isLoading) {
        LoadingState()
    } else {
        RitualsScreen(
            uiState = uiState,
            onOpenSettings = onOpenSettings,
            onOpenManageAccount = onOpenManageAccount,
            onSaveDailyIntention = viewModel::saveDailyIntention,
            onClearIntentionError = viewModel::clearIntentionError,
            onOpenFocusSession = onOpenFocusSession,
            onOpenRitualBuilder = onOpenRitualBuilder,
            onOpenRitualHistory = onOpenRitualHistory,
            onOpenAffirmations = onOpenAffirmations,
            onOpenBreathingTimer = onOpenBreathingTimer,
            onOpenAudioPlayer = onOpenAudioPlayer,
        )
    }
}

@Composable
fun RitualsScreen(
    uiState: RitualsUiState,
    onOpenSettings: () -> Unit,
    onOpenManageAccount: () -> Unit = onOpenSettings,
    onSaveDailyIntention: (selectedGoalIds: List<String>, customIntention: String) -> Unit = { _, _ -> },
    onClearIntentionError: () -> Unit = {},
    onOpenFocusSession: (ritualId: Long, sessionIndex: Int) -> Unit = { _, _ -> },
    onOpenRitualBuilder: (ritualId: Long?) -> Unit = {},
    onOpenRitualHistory: (ritualId: Long) -> Unit = {},
    onOpenAffirmations: () -> Unit = {},
    onOpenBreathingTimer: () -> Unit = {},
    onOpenAudioPlayer: () -> Unit = {},
) {
    val extended = ReverieThemeDefaults.colors
    var showProfileMenu by rememberSaveable { mutableStateOf(false) }
    var showDailyIntentionSheet by rememberSaveable { mutableStateOf(false) }

    if (showProfileMenu) {
        ProfileMenuBottomSheet(
            displayName = uiState.displayName,
            email = uiState.email,
            avatarLocalPath = uiState.avatarLocalPath.takeIf { it.isNotBlank() },
            avatarUrl = uiState.avatarUrl.takeIf { it.isNotBlank() },
            onDismiss = { showProfileMenu = false },
            onManageAccount = {
                showProfileMenu = false
                onOpenManageAccount()
            },
            onOpenSettings = {
                showProfileMenu = false
                onOpenSettings()
            },
        )
    }

    if (showDailyIntentionSheet) {
        DailyIntentionBottomSheet(
            initialGoalIds = uiState.selectedGoalIds,
            initialCustomIntention = uiState.customIntention,
            isSaving = uiState.isSavingIntention,
            savedTick = uiState.intentionSavedTick,
            errorMessage = uiState.intentionErrorMessage,
            onClearError = onClearIntentionError,
            onSave = onSaveDailyIntention,
            onDismiss = {
                onClearIntentionError()
                showDailyIntentionSheet = false
            },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        // Subtle editorial four-point stars near the top-right header (matching reference collage)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
        ) {
            drawFourPointTinyStar(Offset(size.width * 0.87f, 68.dp.toPx()), 4.dp.toPx(), extended.subtleBorderStrong)
            drawFourPointTinyStar(Offset(size.width * 0.93f, 84.dp.toPx()), 6.dp.toPx(), extended.accent.copy(alpha = 0.55f))
            drawFourPointTinyStar(Offset(size.width * 0.79f, 78.dp.toPx()), 2.5.dp.toPx(), extended.gold.copy(alpha = 0.6f))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = ReverieSpacing.MaxContentWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ReverieSpacing.ScreenHorizontal)
                .padding(top = ReverieSpacing.sm, bottom = ReverieSpacing.xxl),
        ) {
            // Top greeting header with profile avatar menu trigger
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = ReverieSpacing.sm)) {
                    Text(
                        text = uiState.formattedDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = uiState.greeting,
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = uiState.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, extended.accent.copy(alpha = 0.45f), CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "Open account and settings menu",
                            onClick = { showProfileMenu = true },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    ProfileAvatar(
                        localPath = uiState.avatarLocalPath.takeIf { it.isNotBlank() },
                        remoteUrl = uiState.avatarUrl.takeIf { it.isNotBlank() },
                        displayName = uiState.displayName,
                        size = 42.dp,
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            // Daily Intention peach card — opens dedicated Daily Intention editor bottom sheet
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onClearIntentionError()
                    showDailyIntentionSheet = true
                },
                containerColor = extended.cardBackground,
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                elevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(extended.secondaryBackground.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = extended.accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Daily Intention",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = uiState.intentionText.ifBlank {
                                "Tap to set a quiet intention for today."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            // Side-by-side Progress Ring + Streak row (matching collage)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProgressRing(
                    progress = uiState.progressFraction,
                    size = 128.dp,
                    strokeWidth = 9.dp,
                    trackColor = extended.progressTrack,
                    indicatorColor = if (uiState.progressFraction >= 1f) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        extended.accent
                    },
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${uiState.completedRitualsCount}/${uiState.totalRitualsCount}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Rituals",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(extended.cardBackground),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocalFireDepartment,
                            contentDescription = "Daily streak",
                            tint = if (uiState.streakDays > 0) extended.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (uiState.streakDays == 1) "1 day" else "${uiState.streakDays} days",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = if (uiState.longestStreakDays > 0) "Streak · Best ${uiState.longestStreakDays}d" else "Streak",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            // Today's Rituals header with + New custom ritual trigger
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Today's Rituals",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                TextButton(
                    onClick = { onOpenRitualBuilder(null) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "New",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xs))

            if (uiState.todayItems.isEmpty()) {
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = extended.secondaryBackground,
                    elevation = 0.dp,
                ) {
                    EmptyState(
                        title = "No rituals scheduled today",
                        description = "Create a custom practice like 369, 55×5, 33×3, or your own daily rhythm.",
                        actionLabel = "Create Ritual",
                        onActionClick = { onOpenRitualBuilder(null) },
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    uiState.todayItems.forEach { item ->
                        RitualSessionRowCard(
                            item = item,
                            onClick = {
                                onOpenFocusSession(item.ritual.id, item.sessionPlan.index)
                            },
                            onLongOrHistoryClick = {
                                onOpenRitualHistory(item.ritual.id)
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            // Breathing Timer card matching the collage bottom card
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = onOpenBreathingTimer,
                containerColor = extended.cardBackground,
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                elevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(extended.secondaryBackground.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Air,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Breathing Timer",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Inhale. Exhale. Be present.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PlayArrow,
                            contentDescription = "Start breathing timer",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            // Secondary Ritual tools row: Affirmations & Sound Studio
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ReverieSpacing.sm),
            ) {
                AppCard(
                    modifier = Modifier.weight(1f),
                    onClick = onOpenAffirmations,
                    containerColor = extended.secondaryBackground,
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(14.dp),
                    elevation = 0.dp,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Style,
                        contentDescription = null,
                        tint = extended.accent,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Affirmations",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Swipe & flip cards",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                AppCard(
                    modifier = Modifier.weight(1f),
                    onClick = onOpenAudioPlayer,
                    containerColor = extended.secondaryBackground,
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(14.dp),
                    elevation = 0.dp,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.GraphicEq,
                        contentDescription = null,
                        tint = extended.accent,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Sound Studio",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "432 · 528 · 6 Hz",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            // Manage & History row (Reminders moved to Settings)
            val firstRitualId = uiState.allRituals.firstOrNull()?.id
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (firstRitualId != null) {
                        onOpenRitualHistory(firstRitualId)
                    } else {
                        onOpenRitualBuilder(null)
                    }
                },
                containerColor = extended.secondaryBackground,
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                elevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "History & Manage Rituals",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RitualSessionRowCard(
    item: TodayRitualItem,
    onClick: () -> Unit,
    onLongOrHistoryClick: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    val icon = when {
        item.sessionPlan.name.contains("morning", ignoreCase = true) || item.sessionPlan.index == 0 ->
            Icons.Outlined.WbSunny
        item.sessionPlan.name.contains("night", ignoreCase = true) ||
            item.sessionPlan.name.contains("evening", ignoreCase = true) ||
            (item.ritual.sessionsPerDay >= 3 && item.sessionPlan.index >= 2) ->
            Icons.Outlined.NightsStay
        else -> Icons.Outlined.LightMode
    }
    val iconBg = when {
        item.sessionPlan.name.contains("night", ignoreCase = true) ||
            item.sessionPlan.name.contains("evening", ignoreCase = true) ->
            extended.cardBackground
        else -> Color(0xFFF6E3CE)
    }
    val typeLabel = if (item.ritual.ritualType == RitualType.SCRIPTING_369) {
        "369 Scripting"
    } else {
        item.ritual.title
    }
    val subtitle = if (item.completedRepetitions > 0 && !item.isCompleted) {
        "$typeLabel · ${item.completedRepetitions}/${item.targetRepetitions}×"
    } else {
        "$typeLabel · ${item.targetRepetitions}×"
    }

    AppCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        containerColor = extended.secondaryBackground,
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        elevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (extended.isDark) extended.cardBackground else iconBg)
                    .clickable(onClick = onLongOrHistoryClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = "View ritual history",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (item.ritual.ritualType == RitualType.SCRIPTING_369) {
                        item.sessionPlan.name
                    } else if (item.ritual.sessionsPerDay > 1) {
                        "${item.ritual.title} · ${item.sessionPlan.name}"
                    } else {
                        item.ritual.title
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            when (item.status) {
                SessionStatus.COMPLETED -> {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF8EA388)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Completed",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                SessionStatus.IN_PROGRESS, SessionStatus.PAUSED -> {
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = "Resume session",
                        tint = extended.accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
                SessionStatus.PENDING -> {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, extended.subtleBorderStrong, CircleShape),
                    )
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFourPointTinyStar(
    center: Offset,
    radius: Float,
    color: Color,
) {
    val inner = radius * 0.25f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x + inner, center.y - inner, center.x + radius, center.y)
        quadraticTo(center.x + inner, center.y + inner, center.x, center.y + radius)
        quadraticTo(center.x - inner, center.y + inner, center.x - radius, center.y)
        quadraticTo(center.x - inner, center.y - inner, center.x, center.y - radius)
        close()
    }
    drawPath(path = path, color = color)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileMenuBottomSheet(
    displayName: String,
    email: String,
    avatarLocalPath: String?,
    avatarUrl: String?,
    onDismiss: () -> Unit,
    onManageAccount: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extended.secondaryBackground,
        contentColor = MaterialTheme.colorScheme.onBackground,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ReverieSpacing.ScreenHorizontal)
                .padding(bottom = ReverieSpacing.xl),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProfileAvatar(
                    localPath = avatarLocalPath,
                    remoteUrl = avatarUrl,
                    displayName = displayName,
                    size = 52.dp,
                )
                Spacer(modifier = Modifier.width(ReverieSpacing.md))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName.ifBlank { "Your Account" },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (email.isNotBlank()) {
                        Text(
                            text = email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.md))
            HorizontalDivider(color = extended.divider)
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            ProfileMenuRow(
                icon = Icons.Outlined.ManageAccounts,
                title = "Manage Account",
                subtitle = "Profile photo, name, goals & account",
                onClick = onManageAccount,
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.xs))
            ProfileMenuRow(
                icon = Icons.Outlined.Settings,
                title = "Settings",
                subtitle = "Theme, reminders, audio & preferences",
                onClick = onOpenSettings,
            )
        }
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(extended.cardBackground),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = extended.accent,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DailyIntentionBottomSheet(
    initialGoalIds: List<String>,
    initialCustomIntention: String,
    isSaving: Boolean,
    savedTick: Int,
    errorMessage: String?,
    onClearError: () -> Unit,
    onSave: (selectedGoalIds: List<String>, customIntention: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedGoalIds by rememberSaveable { mutableStateOf(initialGoalIds) }
    var customIntention by rememberSaveable { mutableStateOf(initialCustomIntention) }
    val openingTick = remember { savedTick }

    LaunchedEffect(savedTick) {
        if (savedTick > openingTick) {
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extended.secondaryBackground,
        contentColor = MaterialTheme.colorScheme.onBackground,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ReverieSpacing.ScreenHorizontal)
                .padding(bottom = ReverieSpacing.xl),
        ) {
            Text(
                text = "Daily Intention",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Set your focus and update the goals guiding today.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            CustomTextField(
                value = customIntention,
                onValueChange = {
                    customIntention = it.take(120)
                    onClearError()
                },
                label = "Your daily intention",
                placeholder = "Write your quiet focus for today",
                singleLine = false,
                minLines = 2,
                maxLines = 4,
            )

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            Text(
                text = "Selected goals",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Choose all goals that feel meaningful right now.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            GoalsMultiSelectGrid(
                selectedGoalIds = selectedGoalIds,
                onToggleGoal = { goal ->
                    selectedGoalIds = GoalSelectionCodec.toggle(selectedGoalIds, goal.id)
                    onClearError()
                },
            )

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            PrimaryButton(
                text = "Save Changes",
                isLoading = isSaving,
                enabled = !isSaving,
                onClick = { onSave(selectedGoalIds, customIntention) },
            )
        }
    }
}
