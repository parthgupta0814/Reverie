package com.reverie.app.features.mindmovie

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reverie.app.core.designsystem.components.AppCard
import com.reverie.app.core.designsystem.components.AppDialog
import com.reverie.app.core.designsystem.components.EmptyState
import com.reverie.app.core.designsystem.illustrations.CelestialCrescentIllustration
import com.reverie.app.core.designsystem.theme.ReverieSpacing
import com.reverie.app.core.designsystem.theme.ReverieThemeDefaults

@Composable
fun MindMovieRoute(
    viewModel: MindMovieViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    MindMovieScreen(uiState = uiState)
}

@Composable
fun MindMovieScreen(
    uiState: MindMovieUiState,
) {
    var showComingSoonDialog by rememberSaveable { mutableStateOf(false) }
    val extended = ReverieThemeDefaults.colors

    if (showComingSoonDialog) {
        AppDialog(
            title = "Planned for a future milestone",
            message = "Vision board creation, slide sequencing, and fullscreen Mind Movie playback are not yet implemented in Milestone 1. Your local database tables are ready for this feature.",
            confirmText = "Got it",
            onConfirm = { showComingSoonDialog = false },
            onDismiss = { showComingSoonDialog = false },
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
                text = "VISUALIZE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.xxs))
            Text(
                text = "Mind Movie",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.xs))
            Text(
                text = "Curate quiet visual boards and affirmations to bring your intentions into focus.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = extended.secondaryBackground,
                elevation = 1.dp,
            ) {
                EmptyState(
                    title = "No vision boards yet",
                    description = "Assemble meaningful imagery, captions, and gentle pacing into a personal Mind Movie.",
                    footnote = if (uiState.boards.isEmpty()) {
                        "Board editor arriving in an upcoming milestone"
                    } else {
                        "${uiState.boards.size} boards stored locally"
                    },
                    actionLabel = "Create Board",
                    onActionClick = { showComingSoonDialog = true },
                    illustration = { CelestialCrescentIllustration(size = 132.dp) },
                )
            }
        }
    }
}
