package com.reverie.app.features.mindmovie

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reverie.app.core.designsystem.components.AppDialog
import com.reverie.app.core.designsystem.components.EmptyState
import com.reverie.app.core.designsystem.components.LoadingState
import com.reverie.app.core.designsystem.illustrations.CelestialCrescentIllustration
import com.reverie.app.core.designsystem.theme.ReverieSpacing
import com.reverie.app.core.designsystem.theme.ReverieThemeDefaults
import com.reverie.app.core.media.LocalVisionImage
import com.reverie.app.domain.models.MindMovieOrientation
import com.reverie.app.domain.models.VisionBoard
import com.reverie.app.features.mindmovie.player.PlaybackOrientationPickerDialog

@Composable
fun MindMovieRoute(
    onOpenBoard: (Long) -> Unit,
    onPlayBoard: (Long, MindMovieOrientation) -> Unit,
    viewModel: MindMovieViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingPlayBoardId by rememberSaveable { mutableStateOf<Long?>(null) }

    pendingPlayBoardId?.let { targetBoardId ->
        PlaybackOrientationPickerDialog(
            onSelectOrientation = { orientation ->
                pendingPlayBoardId = null
                onPlayBoard(targetBoardId, orientation)
            },
            onDismiss = { pendingPlayBoardId = null },
        )
    }

    LaunchedEffect(uiState.lastCreatedBoardId) {
        val created = uiState.lastCreatedBoardId ?: return@LaunchedEffect
        viewModel.consumeCreatedBoardId()
        onOpenBoard(created)
    }

    if (uiState.isLoading) {
        LoadingState()
    } else {
        MindMovieScreen(
            uiState = uiState,
            onOpenBoard = onOpenBoard,
            onPlayBoard = { boardId -> pendingPlayBoardId = boardId },
            onCreateBoard = viewModel::createBoard,
            onRenameBoard = viewModel::renameBoard,
            onDuplicateBoard = viewModel::duplicateBoard,
            onDeleteBoard = viewModel::deleteBoard,
        )
    }
}

@Composable
fun MindMovieScreen(
    uiState: MindMovieUiState,
    onOpenBoard: (Long) -> Unit,
    onPlayBoard: (Long) -> Unit,
    onCreateBoard: (String, String) -> Unit,
    onRenameBoard: (VisionBoard, String, String) -> Unit,
    onDuplicateBoard: (Long) -> Unit,
    onDeleteBoard: (Long) -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var boardToEdit by remember { mutableStateOf<VisionBoard?>(null) }
    var boardToDelete by remember { mutableStateOf<VisionBoard?>(null) }
    var titleInput by rememberSaveable { mutableStateOf("") }
    var descInput by rememberSaveable { mutableStateOf("") }

    if (showCreateDialog) {
        BoardEditorDialog(
            dialogTitle = "Create Vision Board",
            title = titleInput,
            description = descInput,
            confirmLabel = "Create",
            onTitleChange = { titleInput = it.take(50) },
            onDescriptionChange = { descInput = it.take(160) },
            onConfirm = {
                if (titleInput.isNotBlank()) {
                    onCreateBoard(titleInput, descInput)
                    showCreateDialog = false
                }
            },
            onDismiss = { showCreateDialog = false },
        )
    }

    boardToEdit?.let { board ->
        BoardEditorDialog(
            dialogTitle = "Edit Board",
            title = titleInput,
            description = descInput,
            confirmLabel = "Save",
            onTitleChange = { titleInput = it.take(50) },
            onDescriptionChange = { descInput = it.take(160) },
            onConfirm = {
                if (titleInput.isNotBlank()) {
                    onRenameBoard(board, titleInput, descInput)
                    boardToEdit = null
                }
            },
            onDismiss = { boardToEdit = null },
        )
    }

    boardToDelete?.let { board ->
        AppDialog(
            title = "Delete \"${board.title}\"?",
            message = "All slides in this board will be removed. Stored media files still used by duplicated boards will be kept safely.",
            confirmText = "Delete",
            dismissText = "Cancel",
            onConfirm = {
                onDeleteBoard(board.id)
                boardToDelete = null
            },
            onDismiss = { boardToDelete = null },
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
                .padding(horizontal = ReverieSpacing.ScreenHorizontal),
        ) {
            // Editorial header matching Bottom-Left collage
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = ReverieSpacing.sm, bottom = ReverieSpacing.md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mind Movie",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Visualize your dream life",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = {
                        titleInput = ""
                        descInput = ""
                        showCreateDialog = true
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Create vision board",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (uiState.boards.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = extended.secondaryBackground,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        EmptyState(
                            title = "No vision boards yet",
                            description = "Create boards like Career & Study, Dream Lifestyle, Travel, or Wellbeing to curate your Mind Movie.",
                            illustration = { CelestialCrescentIllustration(size = 132.dp) },
                        )
                    }
                } else {
                    // Editorial asymmetric layout matching collage: 2-col pair then wide featured card
                    uiState.boards.chunked(3).forEach { group ->
                        val topPair = group.take(2)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            topPair.forEach { board ->
                                VisionBoardCard(
                                    board = board,
                                    imageHeight = 148.dp,
                                    onOpen = { onOpenBoard(board.id) },
                                    onPlay = { onPlayBoard(board.id) },
                                    onEdit = {
                                        titleInput = board.title
                                        descInput = board.description
                                        boardToEdit = board
                                    },
                                    onDuplicate = { onDuplicateBoard(board.id) },
                                    onDelete = { boardToDelete = board },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (topPair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                        group.getOrNull(2)?.let { featured ->
                            VisionBoardCard(
                                board = featured,
                                imageHeight = 168.dp,
                                onOpen = { onOpenBoard(featured.id) },
                                onPlay = { onPlayBoard(featured.id) },
                                onEdit = {
                                    titleInput = featured.title
                                    descInput = featured.description
                                    boardToEdit = featured
                                },
                                onDuplicate = { onDuplicateBoard(featured.id) },
                                onDelete = { boardToDelete = featured },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Bottom full-width black pill button matching collage (+ CREATE BOARD)
            Button(
                onClick = {
                    titleInput = ""
                    descInput = ""
                    showCreateDialog = true
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
                    .height(52.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "CREATE BOARD",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun VisionBoardCard(
    board: VisionBoard,
    imageHeight: Dp,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = ReverieThemeDefaults.colors
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(20.dp),
        color = extended.secondaryBackground,
        shadowElevation = 1.dp,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(imageHeight),
            ) {
                LocalVisionImage(
                    path = board.coverImagePath,
                    contentDescription = "${board.title} cover image",
                    contentScale = ContentScale.Crop,
                    maxEdgePx = 640,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                ) {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.36f)),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "Board options for ${board.title}",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        if (board.slideCount > 0) {
                            DropdownMenuItem(
                                text = { Text("Play Mind Movie") },
                                leadingIcon = { Icon(Icons.Outlined.PlayArrow, null) },
                                onClick = {
                                    menuExpanded = false
                                    onPlay()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Edit board") },
                            leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicate") },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                            onClick = {
                                menuExpanded = false
                                onDuplicate()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = board.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (board.slideCount == 1) "1 slide" else "${board.slideCount} slides",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun BoardEditorDialog(
    dialogTitle: String,
    title: String,
    description: String,
    confirmLabel: String,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extended.secondaryBackground,
        shape = MaterialTheme.shapes.large,
        title = { Text(dialogTitle, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    label = { Text("Board name") },
                    placeholder = { Text("e.g., Career & Study") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = onDescriptionChange,
                    label = { Text("Description (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = title.isNotBlank()) {
                Text(confirmLabel, color = MaterialTheme.colorScheme.onBackground)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}
