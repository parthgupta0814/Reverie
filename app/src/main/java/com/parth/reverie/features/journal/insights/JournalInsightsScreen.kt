package com.parth.reverie.features.journal.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.common.DateUtils
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.EmptyState
import com.parth.reverie.core.designsystem.components.LoadingState
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.domain.models.JournalCategory
import com.parth.reverie.features.journal.components.icon

@Composable
fun JournalInsightsRoute(
    onBack: () -> Unit,
    onWriteEntry: () -> Unit,
    viewModel: JournalInsightsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    if (uiState.isLoading || uiState.insights == null) {
        LoadingState()
    } else {
        JournalInsightsScreen(
            uiState = uiState,
            onBack = onBack,
            onPreviousMonth = viewModel::previousMonth,
            onNextMonth = viewModel::nextMonth,
            onWriteEntry = onWriteEntry,
        )
    }
}

@Composable
fun JournalInsightsScreen(
    uiState: JournalInsightsUiState,
    onBack: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onWriteEntry: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    val insights = uiState.insights ?: return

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
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = "Monthly Insights",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            // Month switcher
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = extended.secondaryBackground,
                shape = RoundedCornerShape(20.dp),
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
                    Text(
                        text = DateUtils.formatMonthYear(uiState.visibleMonth),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    IconButton(onClick = onNextMonth) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = "Next month",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            if (insights.totalEntries == 0) {
                EmptyState(
                    title = "No entries for ${DateUtils.formatMonthYear(uiState.visibleMonth)}",
                    description = "Insights are calculated strictly from your saved entries — nothing is estimated or invented.",
                    actionLabel = "Write an entry",
                    onActionClick = onWriteEntry,
                )
            } else {
                // Summary KPI grid (2x2)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ReverieSpacing.sm),
                ) {
                    InsightMetricCard(
                        label = "Total entries",
                        value = "${insights.totalEntries}",
                        caption = "This month",
                        modifier = Modifier.weight(1f),
                    )
                    InsightMetricCard(
                        label = "Top number",
                        value = insights.mostFrequentAngelNumber?.first ?: "—",
                        caption = insights.mostFrequentAngelNumber?.let { "${it.second}× logged" } ?: "None logged",
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ReverieSpacing.sm),
                ) {
                    InsightMetricCard(
                        label = "Top emotion",
                        value = insights.mostCommonEmotion?.first?.label ?: "—",
                        caption = insights.mostCommonEmotion?.let { "${it.second}× tagged" } ?: "None tagged",
                        modifier = Modifier.weight(1f),
                    )
                    InsightMetricCard(
                        label = "Most active day",
                        value = insights.mostActiveDay?.let { DateUtils.formatShortMonthDay(it.first) } ?: "—",
                        caption = insights.mostActiveDay?.let {
                            if (it.second == 1) "1 entry" else "${it.second} entries"
                        } ?: "—",
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(ReverieSpacing.lg))

                // Weekly activity bar chart
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = extended.secondaryBackground,
                    shape = RoundedCornerShape(22.dp),
                    elevation = 0.dp,
                ) {
                    Text(
                        text = "Weekly Activity",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Entries logged across each week of the month",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(ReverieSpacing.md))

                    val maxWeekCount = (insights.weeklyCounts.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        insights.weeklyCounts.forEach { bucket ->
                            val heightFraction = (bucket.count.toFloat() / maxWeekCount).coerceIn(0.06f, 1f)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = "${bucket.count}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (bucket.count > 0) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.secondary,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .width(26.dp)
                                        .height(84.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(extended.cardBackground),
                                    contentAlignment = Alignment.BottomCenter,
                                ) {
                                    if (bucket.count > 0) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight(heightFraction)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(extended.accent),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = bucket.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(ReverieSpacing.md))

                // Category distribution bars
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = extended.secondaryBackground,
                    shape = RoundedCornerShape(22.dp),
                    elevation = 0.dp,
                ) {
                    Text(
                        text = "Category Distribution",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(ReverieSpacing.md))
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        JournalCategory.entries.forEach { category ->
                            val count = insights.categoryCounts[category] ?: 0
                            val fraction = (count.toFloat() / insights.totalEntries).coerceIn(0f, 1f)
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = category.icon(),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = category.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                        )
                                    }
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape)
                                        .background(extended.cardBackground),
                                ) {
                                    if (fraction > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(fraction)
                                                .fillMaxHeight()
                                                .clip(CircleShape)
                                                .background(extended.gold),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (insights.emotionCounts.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(ReverieSpacing.md))
                    AppCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = extended.secondaryBackground,
                        shape = RoundedCornerShape(22.dp),
                        elevation = 0.dp,
                    ) {
                        Text(
                            text = "Emotions Tagged",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            insights.emotionCounts.entries
                                .sortedByDescending { it.value }
                                .forEach { (emotion, count) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = emotion.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                        )
                                        Text(
                                            text = "$count×",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = extended.accent,
                                        )
                                    }
                                }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(ReverieSpacing.lg))
                Text(
                    text = "These counts summarize only the entries stored on this device and do not suggest causal links between events and emotions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
    }
}

@Composable
private fun InsightMetricCard(
    label: String,
    value: String,
    caption: String,
    modifier: Modifier = Modifier,
) {
    val extended = ReverieThemeDefaults.colors
    AppCard(
        modifier = modifier,
        containerColor = extended.cardBackground.copy(alpha = 0.85f),
        shape = RoundedCornerShape(20.dp),
        elevation = 0.dp,
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = caption,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
