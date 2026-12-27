package com.reverie.app.features.mindmovie.board

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reverie.app.core.common.DateUtils
import com.reverie.app.core.designsystem.components.AppCard
import com.reverie.app.core.designsystem.components.AppDialog
import com.reverie.app.core.designsystem.components.EmptyState
import com.reverie.app.core.designsystem.components.LoadingState
import com.reverie.app.core.designsystem.components.PrimaryButton
import com.reverie.app.core.designsystem.components.SecondaryButton
import com.reverie.app.core.designsystem.components.SectionHeader
import com.reverie.app.core.designsystem.theme.ReverieSpacing
import com.reverie.app.core.designsystem.theme.ReverieThemeDefaults
import com.reverie.app.core.media.LocalVisionImage
import com.reverie.app.domain.models.MindMovieSlideItem
import com.reverie.app.domain.models.MindMovieOrientation
import com.reverie.app.features.mindmovie.player.MindMovieExportCapability
import com.reverie.app.features.mindmovie.player.PlaybackOrientationPickerDialog
import kotlin.math.roundToInt

@Composable
fun BoardDetailRoute(
    onBack: () -> Unit,
    onOpenSlideEditor: (boardId: Long, slideId: Long) -> Unit,
    onPlayBoard: (boardId: Long, orientation: MindMovieOrientation) -> Unit,
    viewModel: BoardDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showOrientationPicker by rememberSaveable { mutableStateOf(false) }

    if (showOrientationPicker) {
        PlaybackOrientationPickerDialog(
            onSelectOrientation = { orientation ->
                showOrientationPicker = false
                viewModel.stopMusicPreview()
                val boardId = uiState.detail?.board?.id ?: return@PlaybackOrientationPickerDialog
                onPlayBoard(boardId, orientation)
            },
            onDismiss = { showOrientationPicker = false },
        )
    }

    LaunchedEffect(uiState.isDeleted) {
        if (uiState.isDeleted) onBack()
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.stopMusicPreview() }
    }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 15),
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importImages(uris)
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importBackgroundMusic(uri)
    }

    if (uiState.isLoading) {
        LoadingState()
    } else {
        BoardDetailScreen(
            uiState = uiState,
            onBack = onBack,
            onAddPhotos = {
                multiPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onAddBlankSlide = viewModel::addBlankSlide,
            onOpenSlide = { slideId ->
                val boardId = uiState.detail?.board?.id ?: return@BoardDetailScreen
                onOpenSlideEditor(boardId, slideId)
            },
            onPlayBoard = {
                showOrientationPicker = true
            },
            onMoveSlide = viewModel::moveSlide,
            onDeleteSlide = viewModel::deleteSlide,
            onRenameBoard = viewModel::renameBoard,
            onDuplicateBoard = viewModel::duplicateBoard,
            onDeleteBoard = viewModel::deleteBoard,
            onPickMusic = { audioPicker.launch(arrayOf("audio/*")) },
            onToggleMusicEnabled = viewModel::toggleMusicEnabled,
            onMusicVolumeChanged = viewModel::setMusicVolume,
            onRemoveMusic = viewModel::removeBackgroundMusic,
            onToggleMusicPreview = viewModel::toggleMusicPreview,
            onToggleRepeat = viewModel::toggleRepeat,
        )
    }
}

@Composable
fun BoardDetailScreen(
    uiState: BoardDetailUiState,
    onBack: () -> Unit,
    onAddPhotos: () -> Unit,
    onAddBlankSlide: () -> Unit,
    onOpenSlide: (Long) -> Unit,
    onPlayBoard: () -> Unit,
    onMoveSlide: (Int, Int) -> Unit,
    onDeleteSlide: (Long) -> Unit,
    onRenameBoard: (String, String) -> Unit,
    onDuplicateBoard: () -> Unit,
    onDeleteBoard: () -> Unit,
    onPickMusic: () -> Unit,
    onToggleMusicEnabled: (Boolean) -> Unit,
    onMusicVolumeChanged: (Float) -> Unit,
    onRemoveMusic: () -> Unit,
    onToggleMusicPreview: () -> Unit,
    onToggleRepeat: (Boolean) -> Unit,
) {
    val detail = uiState.detail
    val extended = ReverieThemeDefaults.colors

    var menuExpanded by remember { mutableStateOf(false) }
    var showRenameDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var showExportInfo by rememberSaveable { mutableStateOf(false) }
    var titleDraft by rememberSaveable { mutableStateOf("") }
    var descDraft by rememberSaveable { mutableStateOf("") }

    if (detail == null) {
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
            Text("Board not found", style = MaterialTheme.typography.bodyLarge)
        }
        return
    }

    val board = detail.board

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = extended.secondaryBackground,
            title = { Text("Edit Board", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it.take(50) },
                        label = { Text("Board name") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = descDraft,
                        onValueChange = { descDraft = it.take(160) },
                        label = { Text("Description") },
                        minLines = 2,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameBoard(titleDraft, descDraft)
                        showRenameDialog = false
                    },
                ) { Text("Save", color = MaterialTheme.colorScheme.onBackground) }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showDeleteConfirm) {
        AppDialog(
            title = "Delete \"${board.title}\"?",
            message = "This removes the board and cleans up unreferenced private media files.",
            confirmText = "Delete",
            dismissText = "Cancel",
            onConfirm = {
                showDeleteConfirm = false
                onDeleteBoard()
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }

    if (showExportInfo) {
        AppDialog(
            title = MindMovieExportCapability.UNAVAILABLE_TITLE,
            message = MindMovieExportCapability.UNAVAILABLE_MESSAGE,
            confirmText = "Understood",
            onConfirm = { showExportInfo = false },
            onDismiss = { showExportInfo = false },
        )
    }

    val density = LocalDensity.current
    val dragThresholdPx = with(density) { 84.dp.toPx() }
    var draggedIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text(
                            text = board.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${detail.slides.size} slide(s) · ${DateUtils.formatCountdown(detail.totalDurationSeconds.toLong())}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "Board options")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Edit details") },
                            leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                            onClick = {
                                menuExpanded = false
                                titleDraft = board.title
                                descDraft = board.description
                                showRenameDialog = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicate board") },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                            onClick = {
                                menuExpanded = false
                                onDuplicateBoard()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("MP4 export status") },
                            leadingIcon = { Icon(Icons.Outlined.Info, null) },
                            onClick = {
                                menuExpanded = false
                                showExportInfo = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete board", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                showDeleteConfirm = true
                            },
                        )
                    }
                }
            }

            if (board.description.isNotBlank()) {
                Text(
                    text = board.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.md))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(
                    text = "Play Mind Movie",
                    enabled = detail.slides.isNotEmpty(),
                    onClick = onPlayBoard,
                    modifier = Modifier.weight(1.3f),
                )
                SecondaryButton(
                    text = "Add Photos",
                    isLoadingSafe = uiState.isImportingMedia,
                    onClick = onAddPhotos,
                    modifier = Modifier.weight(1f),
                )
            }

            uiState.statusMessage?.let { msg ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            // Background Music Card
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = extended.secondaryBackground,
                elevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = extended.accent)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Background Music", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = board.backgroundMusicTitle.ifBlank { "Optional local audio file" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (!board.backgroundMusicPath.isNullOrBlank()) {
                        IconButton(onClick = onToggleMusicPreview) {
                            Icon(
                                imageVector = if (uiState.isPreviewingMusic) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                                contentDescription = if (uiState.isPreviewingMusic) "Stop music preview" else "Preview music",
                            )
                        }
                        Switch(
                            checked = board.backgroundMusicEnabled,
                            onCheckedChange = onToggleMusicEnabled,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = extended.secondaryBackground,
                                checkedTrackColor = extended.accent,
                            ),
                        )
                    } else {
                        TextButton(onClick = onPickMusic) { Text("Select") }
                    }
                }
                if (!board.backgroundMusicPath.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Volume: ${(board.backgroundMusicVolume * 100).roundToInt()}% (ducks to ~25% during voiceover)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = board.backgroundMusicVolume,
                        onValueChange = onMusicVolumeChanged,
                        colors = SliderDefaults.colors(
                            thumbColor = extended.accent,
                            activeTrackColor = extended.gold,
                            inactiveTrackColor = extended.progressTrack,
                        ),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onPickMusic) { Text("Replace audio") }
                        TextButton(onClick = onRemoveMusic) {
                            Text("Remove", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Repeat playback", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = board.repeatEnabled,
                        onCheckedChange = onToggleRepeat,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = extended.secondaryBackground,
                            checkedTrackColor = extended.accent,
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            SectionHeader(
                title = "Slides",
                subtitle = "Long-press & drag handle or use arrows to reorder",
                actionLabel = "Add text slide",
                onActionClick = onAddBlankSlide,
            )

            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            if (detail.slides.isEmpty()) {
                AppCard(modifier = Modifier.fillMaxWidth(), containerColor = extended.secondaryBackground, elevation = 0.dp) {
                    EmptyState(
                        title = "Add your first slides",
                        description = "Choose one or multiple photos from your gallery to begin shaping this Mind Movie.",
                        actionLabel = "Select Photos",
                        onActionClick = onAddPhotos,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    detail.slides.forEachIndexed { index, item ->
                        val isDragged = draggedIndex == index
                        SlideListRow(
                            item = item,
                            index = index,
                            totalCount = detail.slides.size,
                            onClick = { onOpenSlide(item.slide.id) },
                            onMoveUp = { onMoveSlide(index, index - 1) },
                            onMoveDown = { onMoveSlide(index, index + 1) },
                            onDelete = { onDeleteSlide(item.slide.id) },
                            modifier = Modifier
                                .zIndex(if (isDragged) 2f else 0f)
                                .offset { IntOffset(0, if (isDragged) dragOffsetY.roundToInt() else 0) }
                                .pointerInput(detail.slides.size, index) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            draggedIndex = index
                                            dragOffsetY = 0f
                                        },
                                        onDragEnd = {
                                            draggedIndex = -1
                                            dragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            draggedIndex = -1
                                            dragOffsetY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetY += dragAmount.y
                                            if (dragOffsetY > dragThresholdPx && draggedIndex < detail.slides.lastIndex) {
                                                val target = draggedIndex + 1
                                                onMoveSlide(draggedIndex, target)
                                                draggedIndex = target
                                                dragOffsetY = 0f
                                            } else if (dragOffsetY < -dragThresholdPx && draggedIndex > 0) {
                                                val target = draggedIndex - 1
                                                onMoveSlide(draggedIndex, target)
                                                draggedIndex = target
                                                dragOffsetY = 0f
                                            }
                                        },
                                    )
                                },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SecondaryButton(
    text: String,
    isLoadingSafe: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    com.reverie.app.core.designsystem.components.SecondaryButton(
        text = if (isLoadingSafe) "Adding..." else text,
        enabled = !isLoadingSafe,
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
private fun SlideListRow(
    item: MindMovieSlideItem,
    index: Int,
    totalCount: Int,
    onClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = ReverieThemeDefaults.colors

    AppCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        containerColor = extended.secondaryBackground,
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(10.dp),
        elevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.DragHandle,
                contentDescription = "Drag to reorder slide ${index + 1}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 6.dp),
            )
            LocalVisionImage(
                path = item.slide.thumbnailPath ?: item.slide.imagePath,
                contentDescription = "Slide ${index + 1} thumbnail",
                contentScale = ContentScale.Crop,
                maxEdgePx = 240,
                modifier = Modifier
                    .size(62.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.slide.affirmationText.ifBlank { "Slide ${index + 1} · tap to add affirmation" },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${item.slide.durationSeconds}s",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    if (item.voiceover != null) {
                        Icon(
                            imageVector = Icons.Outlined.Mic,
                            contentDescription = "Has voiceover",
                            tint = extended.accent,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
            Column {
                IconButton(onClick = onMoveUp, enabled = index > 0, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onMoveDown, enabled = index < totalCount - 1, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete slide",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
