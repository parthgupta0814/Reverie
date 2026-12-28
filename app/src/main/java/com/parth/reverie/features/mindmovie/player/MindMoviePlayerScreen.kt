package com.parth.reverie.features.mindmovie.player

import android.app.Activity
import android.content.pm.ActivityInfo
import android.os.Build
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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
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
import com.parth.reverie.core.designsystem.components.LoadingState
import com.parth.reverie.core.designsystem.theme.ReveriePalette
import com.parth.reverie.core.media.LocalVisionImage
import com.parth.reverie.domain.models.MindMovieOrientation

@Composable
fun MindMoviePlayerRoute(
    onExit: () -> Unit,
    viewModel: MindMoviePlayerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = context as? Activity

    // Remember the app's original orientation so we always restore it when exiting playback
    val previousOrientation = remember {
        activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    // Apply requested orientation ONLY while Mind Movie player is active
    LaunchedEffect(uiState.orientation) {
        activity?.requestedOrientation = when (uiState.orientation) {
            MindMovieOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            MindMovieOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    // Keep screen awake, hide system bars in immersive mode, and restore everything on exit
    DisposableEffect(Unit) {
        val window = activity?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        insetsController?.let { controller ->
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = previousOrientation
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ReveriePalette.DarkFocusBackground),
        ) {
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
            onToggleOrientation = viewModel::toggleOrientation,
            onExit = {
                activity?.requestedOrientation = previousOrientation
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
    onToggleOrientation: () -> Unit,
    onExit: () -> Unit,
) {
    val active = uiState.activeSlide
    val gold = ReveriePalette.DarkGold
    val isLandscape = uiState.orientation == MindMovieOrientation.LANDSCAPE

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
                Text(
                    "No slides to play yet.",
                    color = ReveriePalette.DarkPrimaryText,
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.height(12.dp))
                IconButton(onClick = onExit) {
                    Icon(Icons.Outlined.Close, contentDescription = "Exit", tint = Color.White)
                }
            }
            return@Box
        }

        // Crossfade between slides with:
        // 1) Soft atmospheric ambient backdrop (fills letterbox area elegantly without harsh bars)
        // 2) Crisp ContentScale.Fit foreground inside target 9:16 (Portrait) or 16:9 (Landscape) viewport
        //    so photos are NEVER stretched or aggressively cropped!
        Crossfade(
            targetState = active.slide.id,
            animationSpec = tween(durationMillis = 700),
            label = "mindMovieSlideCrossfade",
        ) { targetSlideId ->
            val slideItem = uiState.slides.firstOrNull { it.slide.id == targetSlideId } ?: active
            val isCurrent = slideItem.slide.id == active.slide.id
            val progress = if (isCurrent) uiState.position.slideProgress else 0f
            val zoom = 1.0f + (0.06f * progress)
            val direction = if (uiState.position.slideIndex % 2 == 0) 1f else -1f
            val panX = direction * 12f * progress

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val targetAspect = if (isLandscape) 16f / 9f else 9f / 16f
                val containerAspect = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else targetAspect
                val frameWidth = if (containerAspect > targetAspect) maxHeight * targetAspect else maxWidth
                val frameHeight = if (containerAspect > targetAspect) maxHeight else maxWidth / targetAspect

                // Soft atmospheric ambient backdrop
                val backdropModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Modifier
                        .fillMaxSize()
                        .blur(28.dp)
                        .graphicsLayer { alpha = 0.40f }
                } else {
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = 0.24f }
                }

                LocalVisionImage(
                    path = slideItem.slide.imagePath ?: slideItem.slide.thumbnailPath,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    maxEdgePx = 480,
                    modifier = backdropModifier,
                )

                // Dark atmospheric veil ensuring serene focus
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.38f)),
                )

                // Aspect-optimized cinema frame preserving original image aspect ratio
                Box(
                    modifier = Modifier
                        .size(width = frameWidth, height = frameHeight)
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(if (isLandscape) 0.dp else 12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    LocalVisionImage(
                        path = slideItem.slide.imagePath ?: slideItem.slide.thumbnailPath,
                        contentDescription = slideItem.slide.affirmationText.ifBlank { "Mind Movie slide" },
                        contentScale = ContentScale.Fit,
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
            }
        }

        // Elegant dark vignette scrims for crisp readability of controls & affirmation
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.48f),
                        0.28f to Color.Transparent,
                        0.62f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.72f),
                    ),
                ),
        )

        // Fade-in present-tense serif affirmation overlay adapted to Portrait vs Landscape
        val affirmationAlpha = (uiState.position.slideProgress * 5f).coerceIn(0f, 1f)
        if (active.slide.affirmationText.isNotBlank()) {
            Text(
                text = active.slide.affirmationText,
                style = if (isLandscape) {
                    MaterialTheme.typography.headlineLarge
                } else {
                    MaterialTheme.typography.displayMedium
                },
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = if (isLandscape) 56.dp else 28.dp)
                    .padding(
                        bottom = when {
                            isLandscape && uiState.controlsVisible -> 96.dp
                            isLandscape -> 36.dp
                            uiState.controlsVisible -> 136.dp
                            else -> 68.dp
                        },
                    )
                    .graphicsLayer { alpha = if (uiState.position.finished) 1f else affirmationAlpha },
            )
        }

        // Top & bottom controls (tap anywhere to show/hide; auto-hides in Landscape during playback)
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
                    .padding(horizontal = if (isLandscape) 24.dp else 18.dp, vertical = if (isLandscape) 10.dp else 14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Top progress segments & bar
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
                    Spacer(modifier = Modifier.height(if (isLandscape) 6.dp else 10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onExit) {
                            Icon(Icons.Outlined.Close, contentDescription = "Exit playback", tint = Color.White)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "${uiState.position.slideIndex + 1} / ${uiState.slides.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.9f),
                            )
                            Text(
                                text = uiState.orientation.aspectLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = gold,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.4f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onToggleOrientation) {
                                Icon(
                                    Icons.Outlined.ScreenRotation,
                                    contentDescription = if (isLandscape) {
                                        "Switch to portrait mode"
                                    } else {
                                        "Switch to landscape mode"
                                    },
                                    tint = Color.White,
                                )
                            }
                            IconButton(onClick = onToggleRepeat) {
                                Icon(
                                    Icons.Outlined.Repeat,
                                    contentDescription = if (uiState.repeatEnabled) "Disable repeat" else "Enable repeat",
                                    tint = if (uiState.repeatEnabled) gold else Color.White.copy(alpha = 0.55f),
                                )
                            }
                        }
                    }
                }

                // Bottom playback transport controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = if (isLandscape) 4.dp else 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onPrevious, enabled = uiState.position.slideIndex > 0) {
                        Icon(
                            Icons.Outlined.SkipPrevious,
                            contentDescription = "Previous slide",
                            tint = Color.White.copy(alpha = if (uiState.position.slideIndex > 0) 1f else 0.4f),
                            modifier = Modifier.size(if (isLandscape) 28.dp else 32.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(if (isLandscape) 52.dp else 64.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable(onClick = onTogglePlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (uiState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                            tint = ReveriePalette.DarkFocusBackground,
                            modifier = Modifier.size(if (isLandscape) 28.dp else 34.dp),
                        )
                    }
                    IconButton(onClick = onNext, enabled = uiState.position.slideIndex < uiState.slides.lastIndex) {
                        Icon(
                            Icons.Outlined.SkipNext,
                            contentDescription = "Next slide",
                            tint = Color.White.copy(alpha = if (uiState.position.slideIndex < uiState.slides.lastIndex) 1f else 0.4f),
                            modifier = Modifier.size(if (isLandscape) 28.dp else 32.dp),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onSkip)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "Skip",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.9f),
                        )
                    }
                    if (!isLandscape) {
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                }
            }
        }
    }
}
