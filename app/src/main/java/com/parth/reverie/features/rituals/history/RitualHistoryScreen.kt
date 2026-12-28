package com.parth.reverie.features.rituals.history

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.EmptyState
import com.parth.reverie.core.designsystem.components.SectionHeader
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.domain.models.DayOfWeekMask
import com.parth.reverie.domain.models.Ritual

@Composable
fun RitualHistoryRoute(
    onBack: () -> Unit,
    onCreateRitual: () -> Unit,
    onEditRitual: (Long) -> Unit,
    viewModel: RitualHistoryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    RitualHistoryScreen(
        uiState = uiState,
        onBack = onBack,
        onCreateRitual = onCreateRitual,
        onEditRitual = onEditRitual,
        onSelectRitual = viewModel::selectRitual,
        onToggleEnabled = viewModel::toggleEnabled,
    )
}

@Composable
fun RitualHistoryScreen(
    uiState: RitualHistoryUiState,
    onBack: () -> Unit,
    onCreateRitual: () -> Unit,
    onEditRitual: (Long) -> Unit,
    onSelectRitual: (Long) -> Unit,
    onToggleEnabled: (Ritual) -> Unit,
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
                .padding(top = ReverieSpacing.sm, bottom = ReverieSpacing.xxl),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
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
                        text = "History & Manage",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                IconButton(onClick = onCreateRitual) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Create new ritual",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.md))

            if (uiState.allRituals.isEmpty()) {
                EmptyState(
                    title = "No rituals created yet",
                    description = "Build a daily ritual to track your writing sessions and completion history.",
                    actionLabel = "Create Ritual",
                    onActionClick = onCreateRitual,
                )
            } else {
                SectionHeader(title = "All Rituals", subtitle = "Tap to inspect history or toggle active state")
                Spacer(modifier = Modifier.height(ReverieSpacing.xs))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.allRituals.forEach { ritual ->
                        val isSelected = ritual.id == uiState.selectedRitual?.id
                        AppCard(
                            onClick = { onSelectRitual(ritual.id) },
                            selected = isSelected,
                            modifier = Modifier.fillMaxWidth(),
                            elevation = 0.dp,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ritual.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Text(
                                        text = "${ritual.sessionsPerDay} session(s) · ${DayOfWeekMask.formatShort(ritual.scheduleDaysMask)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onEditRitual(ritual.id) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Edit ${ritual.title}",
                                        tint = MaterialTheme.colorScheme.onBackground,
                                    )
                                }
                                Switch(
                                    checked = ritual.isEnabled,
                                    onCheckedChange = { onToggleEnabled(ritual) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = extended.secondaryBackground,
                                        checkedTrackColor = extended.accent,
                                    ),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(ReverieSpacing.xl))
                uiState.selectedRitual?.let { selected ->
                    SectionHeader(
                        title = "${selected.title} History",
                        subtitle = "${uiState.sessions.size} session(s) · ${uiState.entries.size} saved repetition(s)",
                    )
                    Spacer(modifier = Modifier.height(ReverieSpacing.xs))

                    if (uiState.sessions.isEmpty()) {
                        AppCard(modifier = Modifier.fillMaxWidth(), containerColor = extended.secondaryBackground, elevation = 0.dp) {
                            Text(
                                text = "No sessions recorded yet for this ritual.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.sessions.forEach { session ->
                                AppCard(modifier = Modifier.fillMaxWidth(), containerColor = extended.secondaryBackground, elevation = 0.dp) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column {
                                            Text(
                                                text = "${session.dateIso} · ${session.sessionName}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onBackground,
                                            )
                                            Text(
                                                text = "${session.completedRepetitions}/${session.targetRepetitions} repetitions · ${session.status.name}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (uiState.entries.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(ReverieSpacing.lg))
                        SectionHeader(title = "Saved Entries")
                        Spacer(modifier = Modifier.height(ReverieSpacing.xs))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.entries.take(30).forEach { entry ->
                                AppCard(modifier = Modifier.fillMaxWidth(), containerColor = extended.cardBackground, elevation = 0.dp) {
                                    Text(
                                        text = "Repetition ${entry.repetitionNumber}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = entry.responseText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
