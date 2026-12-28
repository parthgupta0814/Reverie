package com.parth.reverie.features.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.LoadingState
import com.parth.reverie.core.designsystem.components.SectionHeader
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.core.firebase.ProfileAvatar
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun AdminUserDetailRoute(
    onBack: () -> Unit,
    viewModel: AdminUserDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isCheckingAuth, uiState.isAuthorized) {
        if (!uiState.isCheckingAuth && !uiState.isAuthorized) {
            onBack()
        }
    }

    if (uiState.isCheckingAuth || uiState.isLoading) {
        LoadingState()
        return
    }
    if (!uiState.isAuthorized) return

    AdminUserDetailScreen(
        uiState = uiState,
        onBack = onBack,
        onPrevMonth = viewModel::previousMonth,
        onNextMonth = viewModel::nextMonth,
        onSelectDate = viewModel::selectDate,
    )
}

@Composable
fun AdminUserDetailScreen(
    uiState: AdminUserDetailUiState,
    onBack: () -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (String) -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    val user = uiState.user
    val summary = uiState.summary
    val monthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())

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
                    text = "Activity History",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.md))

            uiState.errorMessage?.let { msg ->
                AppCard(modifier = Modifier.fillMaxWidth(), containerColor = extended.cardBackground, elevation = 0.dp) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Spacer(modifier = Modifier.height(ReverieSpacing.md))
            }

            if (user != null) {
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = extended.secondaryBackground,
                    elevation = 1.dp,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProfileAvatar(
                            localPath = null,
                            remoteUrl = user.photoUrl,
                            displayName = user.displayName.ifBlank { user.email },
                            size = 64.dp,
                        )
                        Spacer(modifier = Modifier.width(ReverieSpacing.md))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user.displayName.ifBlank { "Reverie Member" },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = user.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Joined: ${formatEpochDateTime(user.createdAtEpochMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "Last active: ${formatEpochDateTime(user.lastActiveEpochMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = extended.accent,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            SectionHeader(title = "Activity Summary")
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = extended.secondaryBackground,
                elevation = 1.dp,
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SummaryStat("Total Days", summary.totalActiveDays.toString(), Modifier.weight(1f))
                    SummaryStat("Last 7 Days", summary.activeDaysLast7.toString(), Modifier.weight(1f))
                    SummaryStat("Last 30 Days", summary.activeDaysLast30.toString(), Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                HorizontalDivider(color = extended.divider)
                Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = "First active: ${summary.firstActiveDateIso ?: "—"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Latest: ${summary.lastActiveDateIso ?: "—"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.accent,
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            SectionHeader(
                title = "Activity Calendar",
                subtitle = "Tap any date to inspect session details",
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = extended.secondaryBackground,
                elevation = 1.dp,
                contentPadding = PaddingValues(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = onPrevMonth) {
                        Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous month")
                    }
                    Text(
                        text = uiState.visibleMonth.format(monthFormatter),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    IconButton(onClick = onNextMonth) {
                        Icon(Icons.Outlined.ChevronRight, contentDescription = "Next month")
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEach { day ->
                        Text(
                            text = day,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                val weeks = uiState.calendarCells.chunked(7)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    weeks.forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            week.forEach { cell ->
                                val isSelected = cell.dateIso == uiState.selectedDateIso
                                val cellBg = when {
                                    cell.isActive && cell.sessionCount >= 3 -> extended.accent
                                    cell.isActive -> extended.gold.copy(alpha = 0.65f)
                                    cell.isCurrentMonth -> extended.cardBackground.copy(alpha = 0.55f)
                                    else -> Color.Transparent
                                }
                                val textColor = when {
                                    cell.isActive && cell.sessionCount >= 3 -> extended.secondaryBackground
                                    cell.isCurrentMonth -> MaterialTheme.colorScheme.onBackground
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(cellBg)
                                        .border(
                                            width = if (isSelected || cell.isToday) 1.5.dp else 0.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.onBackground else if (cell.isToday) extended.accent else Color.Transparent,
                                            shape = RoundedCornerShape(10.dp),
                                        )
                                        .clickable { onSelectDate(cell.dateIso) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = cell.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (cell.isActive) FontWeight.SemiBold else FontWeight.Normal,
                                        color = textColor,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(ReverieSpacing.md))
                HorizontalDivider(color = extended.divider)
                Spacer(modifier = Modifier.height(ReverieSpacing.sm))

                val selectedIso = uiState.selectedDateIso
                val dayRecord = selectedIso?.let { summary.activeDatesMap[it] }
                if (selectedIso != null) {
                    Text(
                        text = selectedIso,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    if (dayRecord != null) {
                        Text(
                            text = "Active · ${dayRecord.sessionCount} session(s) · Last event: ${dayRecord.lastEventType}",
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.accent,
                        )
                        if (dayRecord.firstSeenEpochMs > 0L) {
                            Text(
                                text = "First seen: ${formatEpochDateTime(dayRecord.firstSeenEpochMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (dayRecord.lastSeenEpochMs > 0L) {
                            Text(
                                text = "Last seen: ${formatEpochDateTime(dayRecord.lastSeenEpochMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (dayRecord.timezoneId.isNotBlank()) {
                            Text(
                                text = "Timezone: ${dayRecord.timezoneId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Text(
                            text = "No activity recorded on this date.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.md))
            Text(
                text = "Privacy protection: Only account metadata and visit dates are available here. Journal entries, affirmations, Mind Movies, and Time Capsules remain strictly private.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
