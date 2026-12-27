package com.reverie.app.features.mindmovie.player

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reverie.app.core.designsystem.components.LoadingState
import com.reverie.app.core.designsystem.theme.ReveriePalette
import com.reverie.app.core.media.LocalVisionImage

@Composable
fun MindMoviePlayerRoute(
    onExit: () -> Unit,
    viewModel: MindMoviePlayerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Keep screen awake & hide system bars in immersive fullscreen mode
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        insetsController?.let { controller ->
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
            viewModel.stopAndRelease()
        }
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

    if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize().background(ReveriePalette.DarkFocusBackground)) {
            LoadingState(message = "Loading Mind Movie...")
        }
    } else {
        MindMoviePlayerScreen(
            uiState = uiState,
            onToggleControls = viewModel::toggleControlsVisibility,
            onTogglePlayPause = viewModel::togglePlayPause,
            onPrevious = viewModel::previousSlide,
            onNext = viewModel::nextSlide,
            onSkip = viewModel::skipToEndOrNext,
            onToggleRepeat = viewModel::toggleRepeat,
            onExit = {
                viewModel.stopAndRelease()
                onExit()
            },
        )
    }
}

@Composable
fun MindMoviePlayerScreen(
    uiState: MindMoviePlayerUiState,
    onToggleControls: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    onToggleRepeat: () -> Unit,
    onExit: () -> Unit,
) {
    val active = uiState.activeSlide
    val gold = ReveriePalette.DarkGold

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ReveriePalette.DarkFocusBackground)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggleControls,
            ),
    ) {
        if (active == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("No slides to play yet.", color = ReveriePalette.DarkPrimaryText, style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(12.dp))
                IconButton(onClick = onExit) {
                    Icon(Icons.Outlined.Close, contentDescription = "Exit", tint = Color.White)
                }
            }
            return@Box
        }

        // Smooth crossfade + subtle slow Ken Burns zoom
        Crossfade(
            targetState = active.slide.id,
            animationSpec = tween(durationMillis = 750),
            label = "mindMovieSlideCrossfade",
        ) { targetSlideId ->
            val slideItem = uiState.slides.firstOrNull { it.slide.id == targetSlideId } ?: active
            val isCurrent = slideItem.slide.id == active.slide.id
            val progress = if (isCurrent) uiState.position.slideProgress else 0f
            val zoom = 1.0f + (0.09f * progress)
            val direction = if (uiState.position.slideIndex % 2 == 0) 1f else -1f
            val panX = direction * 18f * progress

            LocalVisionImage(
                path = slideItem.slide.imagePath ?: slideItem.slide.thumbnailPath,
                contentDescription = slideItem.slide.affirmationText.ifBlank { "Mind Movie slide" },
                contentScale = ContentScale.Crop,
                maxEdgePx = 1600,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        translationX = panX
                    },
            )
        }

        // Elegant dark vignette scrims for crisp readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.48f),
                        0.30f to Color.Transparent,
                        0.60f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.72f),
                    ),
                ),
        )

        // Fade-in present-tense serif affirmation overlay
        val affirmationAlpha = (uiState.position.slideProgress * 5f).coerceIn(0f, 1f)
        if (active.slide.affirmationText.isNotBlank()) {
            Text(
                text = active.slide.affirmationText,
                style = MaterialTheme.typography.displayMedium,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 32.dp)
                    .padding(bottom = if (uiState.controlsVisible) 136.dp else 72.dp)
                    .graphicsLayer { alpha = if (uiState.position.finished) 1f else affirmationAlpha },
            )
        }

        // Top & bottom controls (tap anywhere to toggle visibility)
        AnimatedVisibility(
            visible = uiState.controlsVisible || uiState.position.finished,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(220)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Top progress segments & exit bar
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        uiState.slides.forEachIndexed { idx, _ ->
                            val fill = when {
                                idx < uiState.position.slideIndex -> 1f
                                idx == uiState.position.slideIndex -> uiState.position.slideProgress
                                else -> 0f
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.28f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fill)
                                        .height(3.dp)
                                        .background(gold),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onExit) {
                            Icon(Icons.Outlined.Close, contentDescription = "Exit playback", tint = Color.White)
                        }
                        Text(
                            text = "${uiState.position.slideIndex + 1} / ${uiState.slides.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.9f),
                        )
                        IconButton(onClick = onToggleRepeat) {
                            Icon(
                                Icons.Outlined.Repeat,
                                contentDescription = if (uiState.repeatEnabled) "Disable repeat" else "Enable repeat",
                                tint = if (uiState.repeatEnabled) gold else Color.White.copy(alpha = 0.55f),
                            )
                        }
                    }
                }

                // Bottom playback transport controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onPrevious, enabled = uiState.position.slideIndex > 0) {
                        Icon(
                            Icons.Outlined.SkipPrevious,
                            contentDescription = "Previous slide",
                            tint = Color.White.copy(alpha = if (uiState.position.slideIndex > 0) 1f else 0.4f),
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable(onClick = onTogglePlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (uiState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                            tint = ReveriePalette.DarkFocusBackground,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    IconButton(onClick = onNext, enabled = uiState.position.slideIndex < uiState.slides.lastIndex) {
                        Icon(
                            Icons.Outlined.SkipNext,
                            contentDescription = "Next slide",
                            tint = Color.White.copy(alpha = if (uiState.position.slideIndex < uiState.slides.lastIndex) 1f else 0.4f),
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onSkip)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}
