package com.parth.reverie.features.rituals.affirmations

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.EmptyState
import com.parth.reverie.core.designsystem.illustrations.MinimalCelestialEmblem
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.domain.models.Affirmation

@Composable
fun AffirmationsRoute(
    onBack: () -> Unit,
    viewModel: AffirmationsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AffirmationsScreen(
        uiState = uiState,
        onBack = onBack,
        onSelectFilter = viewModel::setFilter,
        onToggleFavorite = viewModel::toggleFavorite,
        onAddCustom = viewModel::addCustom,
        onUpdateCustom = viewModel::updateCustom,
        onDeleteCustom = viewModel::deleteCustom,
    )
}

@Composable
fun AffirmationsScreen(
    uiState: AffirmationsUiState,
    onBack: () -> Unit,
    onSelectFilter: (AffirmationFilter) -> Unit,
    onToggleFavorite: (Affirmation) -> Unit,
    onAddCustom: (String, String) -> Unit,
    onUpdateCustom: (Long, String, String) -> Unit,
    onDeleteCustom: (Long) -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var editingAffirmation by remember { mutableStateOf<Affirmation?>(null) }
    var textDraft by rememberSaveable { mutableStateOf("") }
    var categoryDraft by rememberSaveable { mutableStateOf("Personal") }

    if (showEditor) {
        AlertDialog(
            onDismissRequest = { showEditor = false },
            containerColor = extended.secondaryBackground,
            title = {
                Text(
                    text = if (editingAffirmation == null) "New affirmation" else "Edit affirmation",
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = textDraft,
                        onValueChange = { textDraft = it.take(220) },
                        label = { Text("Affirmation") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = categoryDraft,
                        onValueChange = { categoryDraft = it.take(40) },
                        label = { Text("Category") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val existing = editingAffirmation
                        if (existing == null) {
                            onAddCustom(textDraft, categoryDraft)
                        } else {
                            onUpdateCustom(existing.id, textDraft, categoryDraft)
                        }
                        showEditor = false
                    },
                ) {
                    Text("Save", color = MaterialTheme.colorScheme.onBackground)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditor = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
        )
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
                .verticalScroll(rememberScrollState())
                .padding(top = ReverieSpacing.sm, bottom = ReverieSpacing.xxl),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ReverieSpacing.ScreenHorizontal),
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
                        text = "Affirmations",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                IconButton(
                    onClick = {
                        editingAffirmation = null
                        textDraft = ""
                        categoryDraft = "Personal"
                        showEditor = true
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Add custom affirmation",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            // Daily featured affirmation
            uiState.dailyAffirmation?.let { daily ->
                Spacer(modifier = Modifier.height(ReverieSpacing.md))
                AppCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ReverieSpacing.ScreenHorizontal),
                    containerColor = extended.cardBackground,
                    elevation = 0.dp,
                ) {
                    Text(
                        text = "TODAY'S AFFIRMATION",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "“${daily.text}”",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            // Filter row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ReverieSpacing.ScreenHorizontal),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AffirmationFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = uiState.selectedFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = extended.cardBackground,
                            selectedLabelColor = MaterialTheme.colorScheme.onBackground,
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.md))

            if (uiState.filteredAffirmations.isEmpty()) {
                Box(modifier = Modifier.padding(horizontal = ReverieSpacing.ScreenHorizontal)) {
                    EmptyState(
                        title = "No affirmations here yet",
                        description = if (uiState.selectedFilter == AffirmationFilter.FAVORITES) {
                            "Tap the heart on any card to keep it close."
                        } else {
                            "Create your own quiet affirmation to swipe and reflect on daily."
                        },
                        actionLabel = "Add Affirmation",
                        onActionClick = {
                            editingAffirmation = null
                            textDraft = ""
                            categoryDraft = "Personal"
                            showEditor = true
                        },
                    )
                }
            } else {
                val pagerState = rememberPagerState(
                    pageCount = { uiState.filteredAffirmations.size },
                )
                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = 32.dp),
                    pageSpacing = 14.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) { page ->
                    val affirmation = uiState.filteredAffirmations[page]
                    FlippableAffirmationCard(
                        affirmation = affirmation,
                        onToggleFavorite = { onToggleFavorite(affirmation) },
                        onEdit = if (affirmation.isCustom) {
                            {
                                editingAffirmation = affirmation
                                textDraft = affirmation.text
                                categoryDraft = affirmation.category
                                showEditor = true
                            }
                        } else {
                            null
                        },
                        onDelete = if (affirmation.isCustom) {
                            { onDeleteCustom(affirmation.id) }
                        } else {
                            null
                        },
                    )
                }
                Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                Text(
                    text = "Swipe left or right · Tap card to flip (${pagerState.currentPage + 1}/${uiState.filteredAffirmations.size})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ReverieSpacing.ScreenHorizontal),
                )
            }
        }
    }
}

@Composable
private fun FlippableAffirmationCard(
    affirmation: Affirmation,
    onToggleFavorite: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val extended = ReverieThemeDefaults.colors
    var flipped by remember(affirmation.id) { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = tween(durationMillis = 480),
        label = "cardFlip",
    )
    val density = LocalDensity.current.density

    AppCard(
        containerColor = if (rotation <= 90f) extended.secondaryBackground else extended.cardBackground,
        shape = RoundedCornerShape(28.dp),
        elevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(310.dp)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density
            }
            .clickable { flipped = !flipped },
    ) {
        if (rotation <= 90f) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = affirmation.category.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (affirmation.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (affirmation.isFavorite) "Remove from favorites" else "Save to favorites",
                            tint = if (affirmation.isFavorite) extended.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = affirmation.text,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                Text(
                    text = "Tap to pause & reflect",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationY = 180f },
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(4.dp))
                MinimalCelestialEmblem(size = 64.dp)
                Text(
                    text = "Breathe slowly and repeat this phrase once with quiet attention.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onEdit != null) {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit custom affirmation", modifier = Modifier.size(20.dp))
                        }
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete custom affirmation",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    TextButton(onClick = { flipped = false }) {
                        Text("Flip back", color = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
        }
    }
}
