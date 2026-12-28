package com.parth.reverie.features.journal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.EmptyState
import com.parth.reverie.core.designsystem.components.LoadingState
import com.parth.reverie.core.designsystem.components.PrimaryButton
import com.parth.reverie.core.designsystem.components.SectionHeader
import com.parth.reverie.core.designsystem.illustrations.CelestialCrescentIllustration
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.domain.models.AngelNumberCatalog
import com.parth.reverie.domain.models.JournalCategory
import com.parth.reverie.features.journal.components.JournalEntryCard
import com.parth.reverie.features.journal.components.JournalHeaderChip
import com.parth.reverie.features.journal.components.icon

@Composable
fun JournalRoute(
    onNewEntry: (categoryId: String, angelNumber: String) -> Unit,
    onEditEntry: (entryId: Long) -> Unit,
    onOpenSearch: (categoryId: String) -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenInsights: () -> Unit,
    viewModel: JournalViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    if (uiState.isLoading) {
        LoadingState()
    } else {
        JournalScreen(
            uiState = uiState,
            onNewEntry = onNewEntry,
            onEditEntry = onEditEntry,
            onOpenSearch = onOpenSearch,
            onOpenCalendar = onOpenCalendar,
            onOpenInsights = onOpenInsights,
        )
    }
}

@Composable
fun JournalScreen(
    uiState: JournalUiState,
    onNewEntry: (categoryId: String, angelNumber: String) -> Unit,
    onEditEntry: (entryId: Long) -> Unit,
    onOpenSearch: (categoryId: String) -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenInsights: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    var showCategoryChooser by rememberSaveable { mutableStateOf(false) }
    var showCustomNumberDialog by rememberSaveable { mutableStateOf(false) }
    var customNumberInput by rememberSaveable { mutableStateOf("") }

    if (showCategoryChooser) {
        AlertDialog(
            onDismissRequest = { showCategoryChooser = false },
            containerColor = extended.secondaryBackground,
            title = {
                Text(
                    text = "New Journal Entry",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    uiState.categories.forEach { category ->
                        AppCard(
                            onClick = {
                                showCategoryChooser = false
                                onNewEntry(category.id, "")
                            },
                            containerColor = extended.cardBackground.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(16.dp),
                            elevation = 0.dp,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                horizontal = 14.dp,
                                vertical = 12.dp,
                            ),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = category.icon(),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = category.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Text(
                                        text = category.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCategoryChooser = false }) {
                    Text("Close", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
        )
    }

    if (showCustomNumberDialog) {
        val normalized = remember(customNumberInput) {
            AngelNumberCatalog.normalizeNumber(customNumberInput)
        }
        AlertDialog(
            onDismissRequest = { showCustomNumberDialog = false },
            containerColor = extended.secondaryBackground,
            title = {
                Text(
                    text = "Custom Angel Number",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter a repeating number sequence you noticed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = customNumberInput,
                        onValueChange = { raw ->
                            customNumberInput = raw.filter { it.isDigit() }.take(10)
                        },
                        singleLine = true,
                        label = { Text("Number (e.g. 1212)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = normalized != null,
                    onClick = {
                        val value = normalized ?: return@TextButton
                        showCustomNumberDialog = false
                        customNumberInput = ""
                        onNewEntry(JournalCategory.ANGEL_NUMBERS.id, value)
                    },
                ) {
                    Text("Continue", color = MaterialTheme.colorScheme.onBackground)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomNumberDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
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
        // Subtle celestial accents in warm gold and champagne
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp),
        ) {
            drawJournalStar(Offset(size.width * 0.87f, 44.dp.toPx()), 5.dp.toPx(), extended.gold.copy(alpha = 0.7f))
            drawJournalStar(Offset(size.width * 0.93f, 66.dp.toPx()), 3.dp.toPx(), extended.accent.copy(alpha = 0.55f))
            drawCircle(extended.gold.copy(alpha = 0.55f), 2.dp.toPx(), Offset(size.width * 0.78f, 36.dp.toPx()))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = ReverieSpacing.MaxContentWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ReverieSpacing.ScreenHorizontal)
                .padding(top = ReverieSpacing.md, bottom = 104.dp),
        ) {
            Text(
                text = "REFLECT",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.xxs))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Journal",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "A calm log for synchronicities, moments, and daily reflection.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.md))

            // Quick navigation pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                JournalHeaderChip(
                    label = "Search",
                    icon = Icons.Outlined.Search,
                    onClick = { onOpenSearch("") },
                )
                JournalHeaderChip(
                    label = "Calendar",
                    icon = Icons.Outlined.CalendarMonth,
                    onClick = onOpenCalendar,
                )
                JournalHeaderChip(
                    label = "Insights",
                    icon = Icons.Outlined.BarChart,
                    onClick = onOpenInsights,
                )
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            PrimaryButton(
                text = "Add Entry",
                onClick = { showCategoryChooser = true },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            SectionHeader(title = "Spaces")
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val useSingleColumn = maxWidth < 300.dp
                if (useSingleColumn) {
                    Column(verticalArrangement = Arrangement.spacedBy(ReverieSpacing.sm)) {
                        uiState.categories.forEach { category ->
                            JournalCategoryCard(
                                category = category,
                                count = uiState.entryCountByCategory[category.id] ?: 0,
                                onClick = { onNewEntry(category.id, "") },
                                onBrowseClick = { onOpenSearch(category.id) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(ReverieSpacing.sm)) {
                        uiState.categories.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(ReverieSpacing.sm),
                            ) {
                                pair.forEach { category ->
                                    JournalCategoryCard(
                                        category = category,
                                        count = uiState.entryCountByCategory[category.id] ?: 0,
                                        onClick = { onNewEntry(category.id, "") },
                                        onBrowseClick = { onOpenSearch(category.id) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            // Quick-select Angel Numbers strip
            SectionHeader(title = "Angel Numbers")
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tap a number to log a moment. Traditional meanings are cultural beliefs, not predictions.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AngelNumberCatalog.QUICK_SELECT_NUMBERS.forEach { number ->
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(extended.cardBackground)
                            .border(1.dp, extended.gold.copy(alpha = 0.55f), CircleShape)
                            .clickable { onNewEntry(JournalCategory.ANGEL_NUMBERS.id, number) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = number,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(extended.secondaryBackground)
                        .border(1.dp, extended.subtleBorderStrong, CircleShape)
                        .clickable { showCustomNumberDialog = true }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Custom",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            if (uiState.drafts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(ReverieSpacing.xl))
                SectionHeader(title = "Continue Drafts")
                Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.drafts.forEach { draft ->
                        AppCard(
                            onClick = { onEditEntry(draft.id) },
                            containerColor = extended.cardBackground.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(18.dp),
                            elevation = 0.dp,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                horizontal = 14.dp,
                                vertical = 12.dp,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.EditNote,
                                    contentDescription = null,
                                    tint = extended.accent,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = draft.displayTitle(),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${draft.resolvedCategory().title} · Unfinished draft",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "Resume",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            SectionHeader(
                title = "Recent Entries",
                actionLabel = if (uiState.totalEntries > 0) "See all" else null,
                onActionClick = if (uiState.totalEntries > 0) ({ onOpenSearch("") }) else null,
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            if (uiState.recentEntries.isEmpty()) {
                EmptyState(
                    title = "Your pages are quiet",
                    description = "Record an angel number, a surprising coincidence, a meaningful moment, or a daily reflection to begin.",
                    illustration = { CelestialCrescentIllustration(size = 96.dp) },
                    actionLabel = "Write first entry",
                    onActionClick = { showCategoryChooser = true },
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(ReverieSpacing.sm)) {
                    uiState.recentEntries.forEach { entry ->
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
private fun JournalCategoryCard(
    category: JournalCategory,
    count: Int,
    onClick: () -> Unit,
    onBrowseClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = ReverieThemeDefaults.colors

    AppCard(
        onClick = onClick,
        modifier = modifier,
        containerColor = extended.secondaryBackground,
        shape = RoundedCornerShape(22.dp),
        elevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(extended.cardBackground),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = category.icon(),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp),
                )
            }
            if (count > 0) {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(extended.cardBackground)
                        .clickable(onClick = onBrowseClick)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(ReverieSpacing.md))
        Text(
            text = category.title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = category.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(ReverieSpacing.sm))
        Text(
            text = if (count == 0) "Tap to begin" else if (count == 1) "1 entry · New" else "$count entries · New",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawJournalStar(
    center: Offset,
    radius: Float,
    color: androidx.compose.ui.graphics.Color,
) {
    val inner = radius * 0.28f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path, color)
}
