package com.reverie.app.features.timecapsule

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
fun TimeCapsuleRoute(
    viewModel: TimeCapsuleViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    TimeCapsuleScreen(uiState = uiState)
}

@Composable
fun TimeCapsuleScreen(
    uiState: TimeCapsuleUiState,
) {
    var showComingSoonDialog by rememberSaveable { mutableStateOf(false) }
    val extended = ReverieThemeDefaults.colors

    if (showComingSoonDialog) {
        AppDialog(
            title = "Planned for a future milestone",
            message = "Writing sealed letters to your future self, scheduling unlock dates, and replying after opening will be implemented in a future milestone. Database tables for capsules and replies are ready.",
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
                text = "GROW",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.xxs))
            Text(
                text = "Time Capsule",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.xs))
            Text(
                text = "Seal letters, hopes, and voice notes for the person you are becoming.",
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
                    title = "No capsules sealed yet",
                    description = "Send a thoughtful letter ahead in time and return to it when the moment arrives.",
                    footnote = if (uiState.capsules.isEmpty()) {
                        "Sealed capsules arriving in an upcoming milestone"
                    } else {
                        "${uiState.capsules.size} capsules stored locally"
                    },
                    actionLabel = "Create Capsule",
                    onActionClick = { showComingSoonDialog = true },
                    illustration = { CelestialCrescentIllustration(size = 132.dp) },
                )
            }
        }
    }
}
