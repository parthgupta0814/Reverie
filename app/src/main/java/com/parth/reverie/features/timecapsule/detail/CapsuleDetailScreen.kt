package com.parth.reverie.features.timecapsule.detail

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.EmptyState
import com.parth.reverie.core.designsystem.components.LoadingState
import com.parth.reverie.core.designsystem.components.PrimaryButton
import com.parth.reverie.core.designsystem.components.SectionHeader
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.domain.models.CapsuleDateCalculator
import com.parth.reverie.domain.models.CapsuleStatus
import com.parth.reverie.features.timecapsule.components.SealedEnvelopeIllustration
import kotlinx.coroutines.delay

@Composable
fun CapsuleDetailRoute(
    onBack: () -> Unit,
    viewModel: CapsuleDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isDeleted) {
        if (uiState.isDeleted) onBack()
    }

    if (uiState.isLoading) {
        LoadingState()
    } else {
        CapsuleDetailScreen(
            uiState = uiState,
            onBack = {
                viewModel.stopVoicePlayback()
                onBack()
            },
            onOpenCapsule = viewModel::openCapsule,
            onToggleVoicePlayback = viewModel::toggleVoicePlayback,
            onReplyDraftChanged = viewModel::onReplyDraftChanged,
            onSubmitReply = viewModel::submitReply,
            onDeleteCapsule = viewModel::deleteCapsule,
            onDismissError = viewModel::dismissError,
        )
    }
}

@Composable
fun CapsuleDetailScreen(
    uiState: CapsuleDetailUiState,
    onBack: () -> Unit,
    onOpenCapsule: () -> Unit,
    onToggleVoicePlayback: () -> Unit,
    onReplyDraftChanged: (String) -> Unit,
    onSubmitReply: () -> Unit,
    onDeleteCapsule: () -> Unit,
    onDismissError: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    val capsule = uiState.capsule
    var menuExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var sealStampScale by remember { mutableFloatStateOf(if (uiState.justSealed) 1.28f else 1f) }

    LaunchedEffect(uiState.justSealed) {
        if (uiState.justSealed) {
            delay(80L)
            sealStampScale = 1f
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = extended.secondaryBackground,
            title = { Text("Delete Capsule?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = "This letter and any replies will be permanently deleted from your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteCapsule()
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (capsule == null) {
            EmptyState(
                title = "Capsule not found",
                description = "This time capsule may have been deleted.",
                actionLabel = "Go back",
                onActionClick = onBack,
            )
            return@Box
        }

        val status = capsule.effectiveStatus(uiState.nowEpochMs)
        val countdown = capsule.countdown(uiState.nowEpochMs)
        val createdText = CapsuleDateCalculator.formatDateOnly(capsule.createdAtEpochMs)
        val openText = CapsuleDateCalculator.formatOpeningDateTime(capsule.unlockAtEpochMs)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = ReverieSpacing.MaxContentWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ReverieSpacing.ScreenHorizontal)
                .padding(top = ReverieSpacing.xs, bottom = ReverieSpacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Exact top bar matching attached reference (< on left, ... on right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Outlined.MoreHoriz,
                            contentDescription = "More options",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Delete Capsule") },
                            leadingIcon = {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                showDeleteConfirm = true
                            },
                        )
                    }
                }
            }

            // Centered delicate 4-point star above italic serif title
            val starColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f)
            Canvas(modifier = Modifier.size(22.dp)) {
                val r = size.minDimension * 0.48f
                val inner = r * 0.24f
                val cx = size.width / 2f
                val cy = size.height / 2f
                val path = Path().apply {
                    moveTo(cx, cy - r)
                    lineTo(cx + inner, cy - inner)
                    lineTo(cx + r, cy)
                    lineTo(cx + inner, cy + inner)
                    lineTo(cx, cy + r)
                    lineTo(cx - inner, cy + inner)
                    lineTo(cx - r, cy)
                    lineTo(cx - inner, cy - inner)
                    close()
                }
                drawPath(path, starColor)
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = capsule.displayTitle(),
                style = MaterialTheme.typography.headlineLarge.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            var replayOpenedReveal by remember(capsule.id) { mutableStateOf(false) }
            LaunchedEffect(capsule.id, status) {
                if (status == CapsuleStatus.OPENED) {
                    delay(60L)
                    replayOpenedReveal = true
                } else {
                    replayOpenedReveal = false
                }
            }

            val openProgress = when {
                uiState.isUnlockAnimating -> 1f
                status == CapsuleStatus.OPENED && replayOpenedReveal -> 1f
                else -> 0f
            }
            val envelopeHeight by androidx.compose.animation.core.animateDpAsState(
                targetValue = if (status == CapsuleStatus.OPENED) 216.dp else 238.dp,
                animationSpec = androidx.compose.animation.core.tween(durationMillis = 480),
                label = "envelopeContainerHeight",
            )
            SealedEnvelopeIllustration(
                height = envelopeHeight,
                openProgress = openProgress,
                sealStampScale = sealStampScale,
                glowReady = status == CapsuleStatus.READY_TO_OPEN,
            )

            if (uiState.errorMessage != null) {
                Spacer(modifier = Modifier.height(ReverieSpacing.xs))
                AppCard(
                    onClick = onDismissError,
                    containerColor = extended.cardBackground,
                    shape = RoundedCornerShape(14.dp),
                    elevation = 0.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = uiState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            when (status) {
                CapsuleStatus.SEALED, CapsuleStatus.DRAFT -> {
                    AppCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = extended.secondaryBackground,
                        shape = RoundedCornerShape(22.dp),
                        elevation = 0.dp,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Opens in",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = countdown.primaryDisplay(),
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "${countdown.days}d · ${countdown.hours}h · ${countdown.minutes}m remaining",
                                style = MaterialTheme.typography.labelMedium,
                                color = extended.accent,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarToday,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = openText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(ReverieSpacing.md))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.justSealed) {
                                "Sealed on $createdText · Editing locked until opening"
                            } else {
                                "Written $createdText · Safely sealed until opening"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                CapsuleStatus.READY_TO_OPEN -> {
                    AppCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = extended.secondaryBackground,
                        shape = RoundedCornerShape(22.dp),
                        elevation = 0.dp,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Your past self left you a letter.",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Sealed on $createdText · Ready since $openText",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(ReverieSpacing.md))
                    PrimaryButton(
                        text = if (uiState.isUnlockAnimating) "OPENING..." else "OPEN CAPSULE",
                        onClick = onOpenCapsule,
                        enabled = !uiState.isUnlockAnimating,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                CapsuleStatus.OPENED -> {
                    // Metadata strip
                    Text(
                        text = "Written $createdText · Opened ${
                            CapsuleDateCalculator.formatDateOnly(capsule.openedAtEpochMs ?: capsule.unlockAtEpochMs)
                        }",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(ReverieSpacing.md))

                    // Original immutable 3-part letter
                    AppCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = extended.secondaryBackground,
                        shape = RoundedCornerShape(22.dp),
                        elevation = 0.dp,
                    ) {
                        if (capsule.lifeNowText.isNotBlank()) {
                            LetterSectionBlock(
                                label = "PART 1 · LIFE THEN",
                                prompt = "What was happening in your life",
                                body = capsule.lifeNowText,
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = ReverieSpacing.md),
                                color = extended.subtleBorder,
                            )
                        }
                        if (capsule.goalsText.isNotBlank()) {
                            LetterSectionBlock(
                                label = "PART 2 · HOPES & INTENTIONS",
                                prompt = "What you hoped to achieve",
                                body = capsule.goalsText,
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = ReverieSpacing.md),
                                color = extended.subtleBorder,
                            )
                        }
                        LetterSectionBlock(
                            label = "PART 3 · LETTER TO MY FUTURE SELF",
                            prompt = "Original sealed words",
                            body = capsule.body,
                        )
                    }

                    // Optional voice recording playback
                    if (capsule.hasVoiceNote) {
                        Spacer(modifier = Modifier.height(ReverieSpacing.md))
                        AppCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = extended.cardBackground.copy(alpha = 0.8f),
                            shape = RoundedCornerShape(20.dp),
                            elevation = 0.dp,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.Mic,
                                        contentDescription = null,
                                        tint = extended.accent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "Voice note from your past self",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onBackground,
                                        )
                                        val dur = capsule.voiceRecordingDurationMs.coerceAtLeast(1_000L)
                                        Text(
                                            text = "${com.parth.reverie.domain.models.CapsuleDateCalculator.formatVoiceDurationMmSs(dur)} recording",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.onBackground)
                                        .clickable(onClick = onToggleVoicePlayback),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (uiState.isVoicePlaying) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                                        contentDescription = if (uiState.isVoicePlaying) "Stop voice note" else "Play voice note",
                                        tint = MaterialTheme.colorScheme.background,
                                    )
                                }
                            }
                        }
                    }

                    // Reply to Your Past Self (stored permanently alongside original letter)
                    Spacer(modifier = Modifier.height(ReverieSpacing.xl))
                    SectionHeader(title = "Reply to Your Past Self")
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Your original sealed letter always remains unchanged.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(ReverieSpacing.sm))

                    if (uiState.replies.isNotEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(ReverieSpacing.sm),
                        ) {
                            uiState.replies.forEach { reply ->
                                AppCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    containerColor = extended.cardBackground.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(18.dp),
                                    elevation = 0.dp,
                                ) {
                                    Text(
                                        text = CapsuleDateCalculator.formatOpeningDateTime(reply.createdAtEpochMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = reply.body,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(ReverieSpacing.md))
                    }

                    OutlinedTextField(
                        value = uiState.replyDraft,
                        onValueChange = onReplyDraftChanged,
                        label = { Text("Write a reply to your past self...") },
                        minLines = 3,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = extended.secondaryBackground,
                            unfocusedContainerColor = extended.secondaryBackground,
                            focusedBorderColor = extended.accent,
                            unfocusedBorderColor = extended.subtleBorderStrong,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                    PrimaryButton(
                        text = "SAVE REPLY",
                        enabled = uiState.replyDraft.isNotBlank(),
                        onClick = onSubmitReply,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun LetterSectionBlock(
    label: String,
    prompt: String,
    body: String,
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.secondary,
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
        text = prompt,
        style = MaterialTheme.typography.titleSmall.copy(fontStyle = FontStyle.Italic),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = body,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onBackground,
    )
}
