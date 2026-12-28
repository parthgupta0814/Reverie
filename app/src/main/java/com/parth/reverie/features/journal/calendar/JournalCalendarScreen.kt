package com.parth.reverie.features.journal.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.common.DateUtils
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.EmptyState
import com.parth.reverie.core.designsystem.components.LoadingState
import com.parth.reverie.core.designsystem.components.SectionHeader
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.domain.models.JournalCalendarCalculator
import com.parth.reverie.domain.models.JournalCalendarCell
import com.parth.reverie.features.journal.components.JournalEntryCard
import java.time.LocalDate

@Composable
fun JournalCalendarRoute(
    onBack: () -> Unit,
    onEditEntry: (Long) -> Unit,
    onNewEntryForDate: (dateIso: String) -> Unit,
    viewModel: JournalCalendarViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    if (uiState.isLoading) {
        LoadingState()
    } else {
        JournalCalendarScreen(
            uiState = uiState,
            onBack = onBack,
            onPreviousMonth = viewModel::previousMonth,
            onNextMonth = viewModel::nextMonth,
            onJumpToToday = viewModel::jumpToToday,
            onSelectDate = viewModel::selectDate,
            onEditEntry = onEditEntry,
            onNewEntryForDate = onNewEntryForDate,
        )
    }
}

@Composable
fun JournalCalendarScreen(
    uiState: JournalCalendarUiState,
    onBack: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToToday: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onEditEntry: (Long) -> Unit,
    onNewEntryForDate: (String) -> Unit,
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
                .padding(top = ReverieSpacing.xs, bottom = ReverieSpacing.xxl),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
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
                        text = "Calendar",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = "Today",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(extended.cardBackground)
                        .clickable(onClick = onJumpToToday)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.md))

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = extended.secondaryBackground,
                shape = RoundedCornerShape(24.dp),
                elevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onPreviousMonth) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                            contentDescription = "Previous month",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = DateUtils.formatMonthYear(uiState.visibleMonth),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "${uiState.totalMonthEntries} ${if (uiState.totalMonthEntries == 1) "entry" else "entries"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    IconButton(onClick = onNextMonth) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = "Next month",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(ReverieSpacing.sm))

                Row(modifier = Modifier.fillMaxWidth()) {
                    JournalCalendarCalculator.WEEKDAY_LABELS.forEach { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(ReverieSpacing.xs))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    uiState.cells.chunked(7).forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            week.forEach { cell ->
                                CalendarDayCell(
                                    cell = cell,
                                    onClick = { cell.date?.let(onSelectDate) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            SectionHeader(
                title = DateUtils.formatDisplayDate(uiState.selectedDate),
                actionLabel = "Add",
                onActionClick = { onNewEntryForDate(DateUtils.formatIsoDate(uiState.selectedDate)) },
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            if (uiState.entriesForSelectedDate.isEmpty()) {
                EmptyState(
                    title = "No entries on this date",
                    description = "Tap Add to capture a moment, number, or reflection for this day.",
                    actionLabel = "Add entry",
                    onActionClick = { onNewEntryForDate(DateUtils.formatIsoDate(uiState.selectedDate)) },
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(ReverieSpacing.sm)) {
                    uiState.entriesForSelectedDate.forEach { entry ->
                        JournalEntryCard(
                            entry = entry,
                            onClick = { onEditEntry(entry.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    cell: JournalCalendarCell,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = ReverieThemeDefaults.colors
    val date = cell.date
    if (date == null) {
        Spacer(modifier = modifier.aspectRatio(1f))
        return
    }

    val bg = when {
        cell.isSelected -> MaterialTheme.colorScheme.onBackground
        cell.isToday -> extended.cardBackground
        else -> androidx.compose.ui.graphics.Color.Transparent
    }
    val textColor = when {
        cell.isSelected -> MaterialTheme.colorScheme.background
        else -> MaterialTheme.colorScheme.onBackground
    }
    val borderColor = if (cell.isToday && !cell.isSelected) extended.gold else androidx.compose.ui.graphics.Color.Transparent
    val entryLabel = when (cell.entryCount) {
        0 -> ""
        1 -> ", 1 entry"
        else -> ", ${cell.entryCount} entries"
    }

    Column(
        modifier = modifier
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, borderColor, CircleShape)
            .semantics {
                contentDescription = "${DateUtils.formatShortDate(date)}$entryLabel"
            }
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "${date.dayOfMonth}",
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            val dots = cell.entryCount.coerceAtMost(3)
            if (dots == 0) {
                Spacer(modifier = Modifier.size(4.dp))
            } else {
                repeat(dots) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(if (cell.isSelected) extended.gold else extended.accent),
                    )
                }
            }
        }
    }
}
