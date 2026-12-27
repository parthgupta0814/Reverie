package com.reverie.app.features.journal

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reverie.app.core.designsystem.components.AppCard
import com.reverie.app.core.designsystem.components.AppDialog
import com.reverie.app.core.designsystem.theme.ReverieSpacing
import com.reverie.app.core.designsystem.theme.ReverieThemeDefaults
import com.reverie.app.domain.models.JournalCategory

@Composable
fun JournalRoute(
    viewModel: JournalViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    JournalScreen(uiState = uiState)
}

@Composable
fun JournalScreen(
    uiState: JournalUiState,
) {
    var selectedCategoryTitle by rememberSaveable { mutableStateOf<String?>(null) }
    val extended = ReverieThemeDefaults.colors

    selectedCategoryTitle?.let { categoryName ->
        AppDialog(
            title = categoryName,
            message = "The writing editor, guided prompts, and entry history for $categoryName are planned for a future milestone. Milestone 1 establishes the navigation, theme, and local Room schema.",
            confirmText = "Close",
            onConfirm = { selectedCategoryTitle = null },
            onDismiss = { selectedCategoryTitle = null },
        )
    }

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
                .padding(top = ReverieSpacing.md, bottom = ReverieSpacing.xxl),
        ) {
            Text(
                text = "REFLECT",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.xxs))
            Text(
                text = "Journal",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.xs))
            Text(
                text = "Choose a quiet space to gather thoughts, gratitude, and intentions.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val useSingleColumn = maxWidth < 300.dp
                if (useSingleColumn) {
                    Column(verticalArrangement = Arrangement.spacedBy(ReverieSpacing.sm)) {
                        uiState.categories.forEach { category ->
                            JournalCategoryCard(
                                category = category,
                                count = uiState.entryCountByCategory[category.id] ?: 0,
                                onClick = { selectedCategoryTitle = category.title },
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
                                        onClick = { selectedCategoryTitle = category.title },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = extended.cardBackground,
                elevation = 0.dp,
            ) {
                Text(
                    text = "MILESTONE 1 PREVIEW",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Spacer(modifier = Modifier.height(ReverieSpacing.xxs))
                Text(
                    text = "These four journal spaces are wired to the local Room schema and ready for entry creation in an upcoming milestone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun JournalCategoryCard(
    category: JournalCategory,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = ReverieThemeDefaults.colors

    AppCard(
        onClick = onClick,
        modifier = modifier,
        containerColor = extended.secondaryBackground,
        elevation = 1.dp,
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
        Spacer(modifier = Modifier.height(ReverieSpacing.md))
        Text(
            text = category.title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(ReverieSpacing.xxs))
        Text(
            text = category.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(ReverieSpacing.sm))
        Text(
            text = if (count == 0) "No entries yet" else "$count entries",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}

private fun JournalCategory.icon(): ImageVector = when (this) {
    JournalCategory.GRATITUDE -> Icons.Outlined.FavoriteBorder
    JournalCategory.REFLECTION -> Icons.Outlined.NightsStay
    JournalCategory.MANIFESTATION -> Icons.Outlined.AutoAwesome
    JournalCategory.FREE_WRITE -> Icons.Outlined.EditNote
}
