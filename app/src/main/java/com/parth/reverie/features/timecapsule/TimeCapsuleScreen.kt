package com.parth.reverie.features.timecapsule

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Drafts
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.LoadingState
import com.parth.reverie.core.designsystem.components.PrimaryButton
import com.parth.reverie.core.designsystem.components.SectionHeader
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.domain.models.CapsuleDateCalculator
import com.parth.reverie.domain.models.CapsuleStatus
import com.parth.reverie.domain.models.FutureCapsule
import com.parth.reverie.features.timecapsule.components.SealedEnvelopeIllustration

@Composable
fun TimeCapsuleRoute(
    onCreateCapsule: () -> Unit,
    onEditDraft: (Long) -> Unit,
    onOpenDetail: (Long) -> Unit,
    viewModel: TimeCapsuleViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    if (uiState.isLoading) {
        LoadingState()
    } else {
        TimeCapsuleScreen(
            uiState = uiState,
            onCreateCapsule = onCreateCapsule,
            onCapsuleClick = { capsule ->
                if (capsule.effectiveStatus(uiState.nowEpochMs) == CapsuleStatus.DRAFT) {
                    onEditDraft(capsule.id)
                } else {
                    onOpenDetail(capsule.id)
                }
            },
        )
    }
}

@Composable
fun TimeCapsuleScreen(
    uiState: TimeCapsuleUiState,
    onCreateCapsule: () -> Unit,
    onCapsuleClick: (FutureCapsule) -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    val featured = uiState.featuredCapsule

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = ReverieSpacing.MaxContentWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ReverieSpacing.ScreenHorizontal)
                .padding(top = ReverieSpacing.xs, bottom = 104.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Minimal editorial top header matching reference screen
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "TIME CAPSULE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                IconButton(onClick = onCreateCapsule) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Create Capsule",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            // Centered delicate 4-point star emblem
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

            // Signature italic serif headline matching the attached screen
            Text(
                text = featured?.displayTitle() ?: "A note to my\nfuture self",
                style = MaterialTheme.typography.headlineLarge.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )

            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            // Signature wax-sealed envelope art
            val featuredStatus = featured?.effectiveStatus(uiState.nowEpochMs)
            SealedEnvelopeIllustration(
                height = 224.dp,
                openProgress = if (featuredStatus == CapsuleStatus.OPENED) 0.92f else 0f,
                glowReady = featuredStatus == CapsuleStatus.READY_TO_OPEN,
            )

            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            if (featured == null) {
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
                            text = "No capsules sealed yet",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Write a three-part letter, add an optional voice note, and choose when it unlocks.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(ReverieSpacing.md))
                PrimaryButton(
                    text = "CREATE CAPSULE",
                    onClick = onCreateCapsule,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                val status = featured.effectiveStatus(uiState.nowEpochMs)
                val countdown = featured.countdown(uiState.nowEpochMs)
                val openDateText = CapsuleDateCalculator.formatOpeningDateTime(featured.unlockAtEpochMs)

                // Exact countdown card matching the attached reference image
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
                            text = when (status) {
                                CapsuleStatus.DRAFT -> "Draft letter"
                                CapsuleStatus.SEALED -> "Opens in"
                                CapsuleStatus.READY_TO_OPEN -> "The moment arrived"
                                CapsuleStatus.OPENED -> "Opened on"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = when (status) {
                                CapsuleStatus.DRAFT -> "Unsealed"
                                CapsuleStatus.SEALED -> countdown.primaryDisplay()
                                CapsuleStatus.READY_TO_OPEN -> "Ready to open"
                                CapsuleStatus.OPENED -> CapsuleDateCalculator.formatDateOnly(
                                    featured.openedAtEpochMs ?: featured.unlockAtEpochMs,
                                )
                            },
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (status == CapsuleStatus.SEALED && countdown.days >= 1L) {
                            Text(
                                text = countdown.detailLine(),
                                style = MaterialTheme.typography.labelMedium,
                                color = extended.accent,
                            )
                        }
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
                                text = openDateText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(ReverieSpacing.md))

                PrimaryButton(
                    text = when (status) {
                        CapsuleStatus.DRAFT -> "CONTINUE DRAFT"
                        CapsuleStatus.SEALED -> "VIEW CAPSULE"
                        CapsuleStatus.READY_TO_OPEN -> "OPEN CAPSULE"
                        CapsuleStatus.OPENED -> "READ LETTER"
                    },
                    onClick = { onCapsuleClick(featured) },
                    modifier = Modifier.fillMaxWidth(),
                )

                // Simultaneous capsules list
                if (uiState.capsules.size > 1) {
                    Spacer(modifier = Modifier.height(ReverieSpacing.xl))
                    SectionHeader(
                        title = "All Capsules (${uiState.capsules.size})",
                        actionLabel = "New",
                        onActionClick = onCreateCapsule,
                    )
                    Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                    Column(verticalArrangement = Arrangement.spacedBy(ReverieSpacing.sm)) {
                        uiState.capsules.forEach { capsule ->
                            CapsuleListCard(
                                capsule = capsule,
                                nowEpochMs = uiState.nowEpochMs,
                                onClick = { onCapsuleClick(capsule) },
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(ReverieSpacing.md))
                    Text(
                        text = "Write another letter to a different date anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun CapsuleListCard(
    capsule: FutureCapsule,
    nowEpochMs: Long,
    onClick: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    val status = capsule.effectiveStatus(nowEpochMs)
    val countdown = capsule.countdown(nowEpochMs)
    val createdText = CapsuleDateCalculator.formatDateOnly(capsule.createdAtEpochMs)
    val openText = CapsuleDateCalculator.formatOpeningDateTime(capsule.unlockAtEpochMs)

    val statusIcon = when (status) {
        CapsuleStatus.DRAFT -> Icons.Outlined.Drafts
        CapsuleStatus.SEALED -> Icons.Outlined.Lock
        CapsuleStatus.READY_TO_OPEN -> Icons.Outlined.LockOpen
        CapsuleStatus.OPENED -> Icons.Outlined.MarkEmailRead
    }

    AppCard(
        onClick = onClick,
        containerColor = extended.secondaryBackground,
        shape = RoundedCornerShape(20.dp),
        elevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (status == CapsuleStatus.READY_TO_OPEN) extended.gold.copy(alpha = 0.25f) else extended.cardBackground,
                    )
                    .border(
                        1.dp,
                        if (status == CapsuleStatus.READY_TO_OPEN) extended.gold else extended.subtleBorderStrong,
                        CircleShape,
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = status.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            if (capsule.hasVoiceNote) {
                Icon(
                    imageVector = Icons.Outlined.Mic,
                    contentDescription = "Includes voice note",
                    tint = extended.accent,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(ReverieSpacing.xs))
        Text(
            text = capsule.displayTitle(),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Created $createdText · Opens $openText",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (status == CapsuleStatus.SEALED) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${countdown.days}d ${countdown.hours}h ${countdown.minutes}m remaining",
                style = MaterialTheme.typography.labelMedium,
                color = extended.accent,
            )
        }
    }
}
