package com.parth.reverie.features.journal.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.common.DateUtils
import com.parth.reverie.core.designsystem.components.EmptyState
import com.parth.reverie.core.designsystem.components.LoadingState
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.domain.models.JournalCategory
import com.parth.reverie.domain.models.JournalEmotion
import com.parth.reverie.features.journal.components.JournalEntryCard
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun JournalSearchRoute(
    onBack: () -> Unit,
    onEditEntry: (Long) -> Unit,
    viewModel: JournalSearchViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    JournalSearchScreen(
        uiState = uiState,
        onBack = onBack,
        onQueryChanged = viewModel::onQueryChanged,
        onToggleCategory = viewModel::toggleCategory,
        onToggleEmotion = viewModel::toggleEmotion,
        onSelectDate = viewModel::selectDate,
        onToggleSort = viewModel::toggleSortOrder,
        onClearFilters = viewModel::clearFilters,
        onEditEntry = onEditEntry,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalSearchScreen(
    uiState: JournalSearchUiState,
    onBack: () -> Unit,
    onQueryChanged: (String) -> Unit,
    onToggleCategory: (String?) -> Unit,
    onToggleEmotion: (String?) -> Unit,
    onSelectDate: (LocalDate?) -> Unit,
    onToggleSort: () -> Unit,
    onClearFilters: () -> Unit,
    onEditEntry: (Long) -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    val selectedDate = DateUtils.parseIsoDate(uiState.filter.dateIso)

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            onSelectDate(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Filter", color = MaterialTheme.colorScheme.onBackground)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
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
                .padding(horizontal = ReverieSpacing.ScreenHorizontal),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = ReverieSpacing.xs),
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
                        text = "Search & Filter",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(extended.secondaryBackground)
                        .border(1.dp, extended.subtleBorderStrong, CircleShape)
                        .clickable(onClick = onToggleSort)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SwapVert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = uiState.filter.sortOrder.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xs))

            OutlinedTextField(
                value = uiState.filter.query,
                onValueChange = onQueryChanged,
                singleLine = true,
                placeholder = { Text("Search title, notes, or number...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (uiState.filter.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChanged("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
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

            // Category chips + Date filter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterPill(
                    label = "All",
                    selected = uiState.filter.categoryId == null,
                    onClick = { onToggleCategory(null) },
                )
                JournalCategory.entries.forEach { category ->
                    FilterPill(
                        label = category.title,
                        selected = uiState.filter.categoryId == category.id,
                        onClick = { onToggleCategory(category.id) },
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selectedDate != null) MaterialTheme.colorScheme.onBackground else extended.secondaryBackground)
                        .border(
                            1.dp,
                            if (selectedDate != null) MaterialTheme.colorScheme.onBackground else extended.subtleBorderStrong,
                            CircleShape,
                        )
                        .clickable { showDatePicker = true }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = if (selectedDate != null) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = selectedDate?.let { DateUtils.formatShortMonthDay(it) } ?: "Date",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selectedDate != null) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground,
                    )
                    if (selectedDate != null) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Clear date filter",
                            tint = MaterialTheme.colorScheme.background,
                            modifier = Modifier
                                .size(14.dp)
                                .clickable { onSelectDate(null) },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Emotion filter strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                JournalEmotion.entries.forEach { emotion ->
                    FilterPill(
                        label = emotion.label,
                        selected = uiState.filter.emotionId == emotion.id,
                        onClick = { onToggleEmotion(emotion.id) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${uiState.results.size} ${if (uiState.results.size == 1) "entry" else "entries"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                if (uiState.filter.hasActiveFilters) {
                    Text(
                        text = "Clear filters",
                        style = MaterialTheme.typography.labelMedium,
                        color = extended.accent,
                        modifier = Modifier.clickable(onClick = onClearFilters),
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xs))

            if (uiState.isLoading) {
                LoadingState()
            } else if (uiState.results.isEmpty()) {
                EmptyState(
                    title = "No matching entries",
                    description = if (uiState.filter.hasActiveFilters) {
                        "Try adjusting your search query, category, emotion, or date filter."
                    } else {
                        "Your saved journal entries will appear here."
                    },
                    actionLabel = if (uiState.filter.hasActiveFilters) "Clear filters" else null,
                    onActionClick = if (uiState.filter.hasActiveFilters) onClearFilters else null,
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(ReverieSpacing.sm),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(uiState.results, key = { it.id }) { entry ->
                        JournalEntryCard(
                            entry = entry,
                            onClick = { onEditEntry(entry.id) },
                        )
                    }
                    item { Spacer(modifier = Modifier.height(ReverieSpacing.xl)) }
                }
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.onBackground else extended.secondaryBackground)
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.onBackground else extended.subtleBorderStrong,
                CircleShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground,
        )
    }
}
