package com.reverie.app.features.mindmovie.editor

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reverie.app.core.common.DateUtils
import com.reverie.app.core.designsystem.components.AppDialog
import com.reverie.app.core.designsystem.components.LoadingState
import com.reverie.app.core.designsystem.theme.ReverieSpacing
import com.reverie.app.core.designsystem.theme.ReverieThemeDefaults
import com.reverie.app.core.media.LocalVisionImage
import com.reverie.app.domain.models.MindMovieOrientation
import com.reverie.app.domain.models.SLIDE_DURATION_OPTIONS
import com.reverie.app.features.mindmovie.player.MindMovieExportCapability
import com.reverie.app.features.mindmovie.player.PlaybackOrientationPickerDialog
import kotlin.math.sin

@Composable
fun SlideEditorRoute(
    onBack: () -> Unit,
    onPreviewFullscreen: (boardId: Long, startIndex: Int, orientation: MindMovieOrientation) -> Unit,
    viewModel: SlideEditorViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showOrientationPicker by rememberSaveable { mutableStateOf(false) }

    if (showOrientationPicker) {
        PlaybackOrientationPickerDialog(
            onSelectOrientation = { orientation ->
                showOrientationPicker = false
                onPreviewFullscreen(uiState.boardId, uiState.activeSlideIndex, orientation)
            },
            onDismiss = { showOrientationPicker = false },
        )
    }

    LaunchedEffect(uiState.isSaved, uiState.isDeleted) {
        if (uiState.isSaved || uiState.isDeleted) onBack()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                viewModel.onLifecyclePause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.startRecording() else viewModel.onPermissionDenied()
    }

    val replacePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.replaceImage(uri)
    }

    val addPhotosPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10),
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.addSlidesFromPicker(uris)
    }

    if (uiState.isLoading) {
        LoadingState()
    } else {
        SlideEditorScreen(
            uiState = uiState,
            onBack = onBack,
            onAffirmationChanged = viewModel::onAffirmationChanged,
            onDurationSelected = viewModel::onDurationSelected,
            onReplaceImage = {
                replacePhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onAddPhotos = {
                addPhotosPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onSelectSlide = viewModel::selectSlide,
            onPreviewFullscreen = {
                showOrientationPicker = true
            },
            onMicClick = {
                if (uiState.isRecording) {
                    viewModel.stopRecordingAndAttach()
                } else {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        viewModel.startRecording()
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            },
            onToggleVoiceoverPreview = viewModel::toggleVoiceoverPreview,
            onDeleteVoiceover = viewModel::deleteVoiceover,
            onDeleteSlide = viewModel::deleteCurrentSlide,
            onSaveSlide = viewModel::saveAndClose,
        )
    }
}

@Composable
fun SlideEditorScreen(
    uiState: SlideEditorUiState,
    onBack: () -> Unit,
    onAffirmationChanged: (String) -> Unit,
    onDurationSelected: (Int) -> Unit,
    onReplaceImage: () -> Unit,
    onAddPhotos: () -> Unit,
    onSelectSlide: (Long) -> Unit,
    onPreviewFullscreen: () -> Unit,
    onMicClick: () -> Unit,
    onToggleVoiceoverPreview: () -> Unit,
    onDeleteVoiceover: () -> Unit,
    onDeleteSlide: () -> Unit,
    onSaveSlide: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    var menuExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var showExportInfo by rememberSaveable { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AppDialog(
            title = "Delete this slide?",
            message = "This slide will be removed from the board.",
            confirmText = "Delete",
            dismissText = "Cancel",
            onConfirm = {
                showDeleteConfirm = false
                onDeleteSlide()
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }

    if (showExportInfo) {
        AppDialog(
            title = MindMovieExportCapability.UNAVAILABLE_TITLE,
            message = MindMovieExportCapability.UNAVAILABLE_MESSAGE,
            confirmText = "Got it",
            onConfirm = { showExportInfo = false },
            onDismiss = { showExportInfo = false },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = ReverieSpacing.MaxContentWidth)
                .padding(horizontal = ReverieSpacing.ScreenHorizontal),
        ) {
            // Minimal top bar matching Bottom-2nd collage screen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "Slide options")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Replace image") },
                            leadingIcon = { Icon(Icons.Outlined.PhotoLibrary, null) },
                            onClick = {
                                menuExpanded = false
                                onReplaceImage()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Add slides") },
                            leadingIcon = { Icon(Icons.Outlined.Add, null) },
                            onClick = {
                                menuExpanded = false
                                onAddPhotos()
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
                            text = { Text("Delete slide", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                showDeleteConfirm = true
                            },
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                // Large rounded image preview with fullscreen button + affirmation overlay
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(onClick = onReplaceImage),
                ) {
                    LocalVisionImage(
                        path = uiState.imagePath,
                        contentDescription = "Slide preview image, tap to replace",
                        contentScale = ContentScale.Crop,
                        maxEdgePx = 1024,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (uiState.affirmationText.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.56f)),
                                    ),
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            Text(
                                text = uiState.affirmationText,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    IconButton(
                        onClick = onPreviewFullscreen,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.42f)),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Fullscreen,
                            contentDescription = "Preview slide fullscreen",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Affirmation input matching collage
                Text(
                    text = "Affirmation for this slide",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = uiState.affirmationText,
                    onValueChange = onAffirmationChanged,
                    placeholder = { Text("I am studying at my dream university.") },
                    shape = RoundedCornerShape(16.dp),
                    singleLine = false,
                    minLines = 1,
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = extended.secondaryBackground,
                        unfocusedContainerColor = extended.secondaryBackground,
                        focusedBorderColor = extended.accent,
                        unfocusedBorderColor = extended.subtleBorder,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Voiceover section with centered black circular microphone button & subtle waveform lines
                Text(
                    text = "Voiceover (optional)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    SubtleWaveform(
                        isAnimating = uiState.isRecording || uiState.isPreviewingVoiceover,
                        color = if (uiState.isRecording) extended.accent else extended.subtleBorderStrong,
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(
                                if (uiState.isRecording) Color(0xFF9E4A3E) else MaterialTheme.colorScheme.primary,
                            )
                            .clickable(onClick = onMicClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (uiState.isRecording) Icons.Outlined.Stop else Icons.Outlined.Mic,
                            contentDescription = if (uiState.isRecording) "Stop recording" else "Record voiceover",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    SubtleWaveform(
                        isAnimating = uiState.isRecording || uiState.isPreviewingVoiceover,
                        color = if (uiState.isRecording) extended.accent else extended.subtleBorderStrong,
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp),
                    )
                }

                if (uiState.isRecording) {
                    Text(
                        text = "Recording ${DateUtils.formatCountdown(uiState.recordingElapsedMs / 1000L)} · tap stop to save",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF9E4A3E),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                    )
                } else if (uiState.voiceover != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = onToggleVoiceoverPreview) {
                            Icon(
                                imageVector = if (uiState.isPreviewingVoiceover) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${if (uiState.isPreviewingVoiceover) "Stop" else "Preview"} (${DateUtils.formatCountdown(uiState.voiceover.durationMs / 1000L)})",
                            )
                        }
                        TextButton(onClick = onDeleteVoiceover) {
                            Text("Remove", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                uiState.statusMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Slide Duration pill chips matching collage (4s, 6s, 8s, 12s, 15s)
                Text(
                    text = "Slide Duration",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SLIDE_DURATION_OPTIONS.forEach { seconds ->
                        val selected = uiState.durationSeconds == seconds
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(CircleShape)
                                .clickable { onDurationSelected(seconds) },
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primary else extended.secondaryBackground,
                            border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, extended.subtleBorder),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${seconds}s",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Horizontal thumbnail filmstrip matching collage bottom strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    uiState.slides.forEach { item ->
                        val isCurrent = item.slide.id == uiState.slideId
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (isCurrent) 2.dp else 1.dp,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else extended.subtleBorder,
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .clickable { onSelectSlide(item.slide.id) },
                        ) {
                            LocalVisionImage(
                                path = item.slide.thumbnailPath ?: item.slide.imagePath,
                                contentDescription = "Switch to slide",
                                contentScale = ContentScale.Crop,
                                maxEdgePx = 180,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(extended.cardBackground)
                            .clickable(onClick = onAddPhotos),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Add more slides",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Bottom full-width black pill SAVE SLIDE button matching collage
            Button(
                onClick = onSaveSlide,
                enabled = !uiState.isSaving,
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
                Text(
                    text = if (uiState.isSaving) "SAVING..." else "SAVE SLIDE",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun SubtleWaveform(
    isAnimating: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.2831855f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )

    Canvas(modifier = modifier) {
        val midY = size.height / 2f
        val amp = if (isAnimating) size.height * 0.36f else size.height * 0.14f
        val path = Path()
        val steps = 40
        for (i in 0..steps) {
            val x = (size.width / steps) * i
            val t = i.toFloat() / steps
            val env = sin(t * Math.PI).toFloat()
            val y = midY + sin(t * 14f + if (isAnimating) phase else 0f) * amp * env
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color = color, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))
    }
}
