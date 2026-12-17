package com.example.jeffrey.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import com.example.jeffrey.data.EmbeddedLyrics
import com.example.jeffrey.data.model.Song
import com.example.jeffrey.data.model.formatDuration
import com.example.jeffrey.data.settings.ThemeMode
import com.example.jeffrey.data.settings.UserSettings
import com.example.jeffrey.playback.AudioSignalChainInfo
import com.example.jeffrey.playback.PlaybackState
import com.example.jeffrey.playback.RepeatMode
import com.example.jeffrey.playback.VisualizerFrame
import com.example.jeffrey.ui.components.AlbumArtImage
import com.example.jeffrey.ui.components.AudioInfoDialog
import com.example.jeffrey.ui.components.ExpressivePlaybar
import com.example.jeffrey.ui.components.LyricsOverlay
import com.example.jeffrey.ui.components.MorphingPlayPauseButton
import com.example.jeffrey.ui.haptics.LocalHaptics
import com.example.jeffrey.ui.motion.LocalMotionTokens
import com.example.jeffrey.ui.motion.pressScale
import com.example.jeffrey.ui.theme.AlbumArtPalette
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun NowPlayingScreen(
    playbackState: PlaybackState,
    settings: UserSettings,
    albumArtPalette: AlbumArtPalette?,
    signalChainInfo: AudioSignalChainInfo,
    visualizerFrame: VisualizerFrame,
    lyrics: EmbeddedLyrics,
    onDismiss: () -> Unit,
    onToggleFullScreenMode: (Boolean) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSeekToMs: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit,
) {
    val song = playbackState.currentSong
    val haptics = LocalHaptics.current
    val motion = LocalMotionTokens.current
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var showAudioInfo by remember { mutableStateOf(false) }

    BackHandler(enabled = showLyrics || showAudioInfo) {
        when {
            showAudioInfo -> showAudioInfo = false
            showLyrics -> showLyrics = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = settings.nowPlayingFullScreen && song != null,
            transitionSpec = {
                (scaleIn(initialScale = 0.92f, animationSpec = motion.bouncySpring()) + fadeIn(tween(260))) togetherWith
                    (scaleOut(targetScale = 0.95f, animationSpec = motion.standardSpring()) + fadeOut(tween(200)))
            },
            label = "nowPlayingModeSwitch",
        ) { fullScreenMode ->
            if (fullScreenMode && song != null) {
                FullScreenNowPlayingMode(
                    song = song,
                    playbackState = playbackState,
                    settings = settings,
                    albumArtPalette = albumArtPalette,
                    signalChainInfo = signalChainInfo,
                    visualizerFrame = visualizerFrame,
                    onCollapseToNormal = {
                        haptics.firmClick()
                        onToggleFullScreenMode(false)
                    },
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipNext = onSkipNext,
                    onSkipPrevious = onSkipPrevious,
                    onSeekFraction = onSeekFraction,
                    onToggleShuffle = onToggleShuffle,
                    onCycleRepeat = onCycleRepeat,
                    onToggleFavorite = onToggleFavorite,
                    onAddToPlaylist = onAddToPlaylist,
                    onOpenQueue = onOpenQueue,
                    onOpenLyrics = {
                        haptics.softTap()
                        showLyrics = true
                    },
                    onOpenEqualizer = {
                        haptics.softTap()
                        onOpenEqualizer()
                    },
                    onOpenAudioInfo = { showAudioInfo = true },
                )
            } else {
                NormalNowPlayingMode(
                    song = song,
                    playbackState = playbackState,
                    settings = settings,
                    albumArtPalette = albumArtPalette,
                    signalChainInfo = signalChainInfo,
                    visualizerFrame = visualizerFrame,
                    onDismiss = {
                        haptics.softTap()
                        onDismiss()
                    },
                    onSwitchToFullScreen = {
                        haptics.firmClick()
                        onToggleFullScreenMode(true)
                    },
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipNext = onSkipNext,
                    onSkipPrevious = onSkipPrevious,
                    onSeekFraction = onSeekFraction,
                    onToggleShuffle = onToggleShuffle,
                    onCycleRepeat = onCycleRepeat,
                    onToggleFavorite = onToggleFavorite,
                    onAddToPlaylist = onAddToPlaylist,
                    onOpenQueue = onOpenQueue,
                    onOpenEqualizer = onOpenEqualizer,
                    onOpenLyrics = {
                        haptics.softTap()
                        showLyrics = true
                    },
                    onOpenAudioInfo = { showAudioInfo = true },
                )
            }
        }

        AnimatedVisibility(
            visible = showLyrics,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(tween(260)),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(tween(200)),
        ) {
            LyricsOverlay(
                song = song,
                lyrics = lyrics,
                positionMs = playbackState.positionMs,
                onSeekToMs = onSeekToMs,
                onDismiss = { showLyrics = false },
            )
        }

        if (showAudioInfo) {
            AudioInfoDialog(
                info = signalChainInfo,
                onDismiss = { showAudioInfo = false },
                onNavigateToEqualizer = onOpenEqualizer,
            )
        }
    }
}

@Composable
private fun NormalNowPlayingMode(
    song: Song?,
    playbackState: PlaybackState,
    settings: UserSettings,
    albumArtPalette: AlbumArtPalette?,
    signalChainInfo: AudioSignalChainInfo,
    visualizerFrame: VisualizerFrame,
    onDismiss: () -> Unit,
    onSwitchToFullScreen: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenAudioInfo: () -> Unit,
) {
    val motion = LocalMotionTokens.current
    var previewFraction by remember { mutableStateOf<Float?>(null) }

    val artScale by animateFloatAsState(
        targetValue = if (playbackState.isPlaying) {
            1f + (if (motion.animationsEnabled) visualizerFrame.beatImpulse * 0.022f else 0f)
        } else {
            0.93f
        },
        animationSpec = motion.bouncySpring(),
        label = "artScale",
    )

    var rotationAngle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playbackState.isPlaying, settings.circularSpinningArt) {
        if (!settings.circularSpinningArt || !playbackState.isPlaying) return@LaunchedEffect
        var lastNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dtSec = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastNanos = now
            rotationAngle = (rotationAngle + dtSec * 18f) % 360f
        }
    }

    val isAmoled = settings.themeMode == ThemeMode.AMOLED
    val surfaceColor = MaterialTheme.colorScheme.surface
    val primarySeed = albumArtPalette?.primarySeed ?: MaterialTheme.colorScheme.primaryContainer
    val secondarySeed = albumArtPalette?.secondarySeed ?: MaterialTheme.colorScheme.secondaryContainer
    val neutralSeed = albumArtPalette?.neutralSeed ?: surfaceColor

    val topWash = blendColor(primarySeed, Color.White, if (isAmoled) 0.10f else 0.22f)
    val midWash = blendColor(primarySeed, secondarySeed, 0.38f)
    val bottomWash = if (isAmoled) Color.Black else blendColor(surfaceColor, neutralSeed, 0.16f)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = if (isAmoled) Color.Black else surfaceColor,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Lush atmospheric blurred-color wash cross-fading cleanly per track
            Crossfade(
                targetState = song,
                animationSpec = tween(durationMillis = 650),
                label = "atmosphericBackdropCrossfade",
                modifier = Modifier.fillMaxSize(),
            ) { backdropSong ->
                Box(modifier = Modifier.fillMaxSize()) {
                    if (backdropSong != null) {
                        val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Modifier.blur(76.dp)
                        } else {
                            Modifier
                        }
                        AlbumArtImage(
                            artUri = backdropSong.albumArtUri,
                            contentUri = backdropSong.contentUri,
                            fullResolution = true,
                            contentDescription = null,
                            shape = RectangleShape,
                            modifier = Modifier
                                .fillMaxSize()
                                .scale(1.36f)
                                .then(blurModifier)
                                .alpha(if (isAmoled) 0.28f else 0.44f),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = if (isAmoled) {
                                        arrayOf(
                                            0.00f to topWash.copy(alpha = 0.26f),
                                            0.26f to midWash.copy(alpha = 0.20f),
                                            0.52f to Color.Black.copy(alpha = 0.72f),
                                            0.76f to Color.Black.copy(alpha = 0.96f),
                                            1.00f to Color.Black,
                                        )
                                    } else {
                                        arrayOf(
                                            0.00f to topWash.copy(alpha = 0.42f),
                                            0.24f to midWash.copy(alpha = 0.34f),
                                            0.48f to midWash.copy(alpha = 0.22f),
                                            0.68f to bottomWash.copy(alpha = 0.84f),
                                            0.86f to bottomWash.copy(alpha = 0.96f),
                                            1.00f to bottomWash,
                                        )
                                    },
                                ),
                            ),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Minimal Top Bar (collapse chevron left, centered NOW PLAYING/Album, Full-Screen toggle right)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalIconButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.pressScale(0.92f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Collapse Now Playing",
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "NOW PLAYING",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (song != null) {
                            Text(
                                text = song.album,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    FilledTonalIconButton(
                        onClick = onSwitchToFullScreen,
                        enabled = song != null,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.pressScale(0.92f, enabled = song != null),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = "Switch to Full-Screen Mode",
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Sharp Full-Res Album Art Card (zero unwanted drop-shadow glow unless explicitly enabled)
                val artShape = if (settings.circularSpinningArt) {
                    CircleShape
                } else {
                    RoundedCornerShape(settings.albumArtCornerRadiusDp.dp)
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .aspectRatio(1f)
                        .scale(artScale)
                        .pressScale(0.97f, enabled = song != null)
                        .graphicsLayer {
                            if (settings.circularSpinningArt) {
                                rotationZ = rotationAngle
                            }
                        }
                        .clickable(enabled = song != null, onClick = onSwitchToFullScreen),
                    shape = artShape,
                    shadowElevation = if (settings.albumArtGlowEnabled) 18.dp else 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    AlbumArtImage(
                        artUri = song?.albumArtUri,
                        contentUri = song?.contentUri,
                        fullResolution = true,
                        contentDescription = song?.album,
                        shape = artShape,
                        iconSize = 72.dp,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Centered Track Title & Artist
                Text(
                    text = song?.title ?: "Nothing Playing",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = song?.artist ?: "Select a song from your library",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )

                // Compact FLAC / Bit-Perfect pills placed neatly BELOW the Artist name (long-pressable)
                if (song != null && (settings.showAudioFormatBadge || settings.bitPerfectMode)) {
                    Spacer(modifier = Modifier.height(10.dp))
                    AudioFormatBadgeRow(
                        song = song,
                        settings = settings,
                        signalChainInfo = signalChainInfo,
                        darkSurfaceOverlay = false,
                        onOpenAudioInfo = onOpenAudioInfo,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Customizable Playbar / Seekbar (10 styles)
                val shownPosMs = previewFraction?.let { (it * playbackState.durationMs).toLong() }
                    ?: playbackState.positionMs

                ExpressivePlaybar(
                    progress = playbackState.progress,
                    isPlaying = playbackState.isPlaying,
                    style = settings.playbarStyle,
                    wavyEnabled = settings.wavySeekbarEnabled,
                    thicknessDp = settings.playbarThicknessDp,
                    amplitudeScale = settings.waveAmplitude,
                    speedScale = settings.waveSpeed,
                    glowEnabled = settings.playbarGlowEnabled,
                    visualizerFrame = visualizerFrame,
                    peakHoldCaps = settings.visualizerPeakHoldCaps,
                    onSeek = { previewFraction = it },
                    onSeekFinished = {
                        previewFraction = null
                        onSeekFraction(it)
                    },
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatDuration(shownPosMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = formatDuration(playbackState.durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Balanced Centered Transport Row: Shuffle | Prev | Morphing Play/Pause | Next | Repeat
                BalancedTransportRow(
                    playbackState = playbackState,
                    glowEnabled = settings.albumArtGlowEnabled,
                    darkSurfaceOverlay = false,
                    onToggleShuffle = onToggleShuffle,
                    onSkipPrevious = onSkipPrevious,
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipNext = onSkipNext,
                    onCycleRepeat = onCycleRepeat,
                )

                Spacer(modifier = Modifier.weight(1f))

                // Unified Bottom Action Dock (identical to Full-Screen Mode)
                if (song != null) {
                    UnifiedPlayerActionDock(
                        song = song,
                        isFavorite = song.id in settings.favoriteSongIds,
                        bitPerfectActive = settings.bitPerfectMode,
                        isFullScreenMode = false,
                        darkSurfaceOverlay = false,
                        onOpenLyrics = onOpenLyrics,
                        onToggleFavorite = { onToggleFavorite(song.id) },
                        onOpenAudioInfo = onOpenAudioInfo,
                        onOpenQueue = onOpenQueue,
                        onOpenEqualizer = onOpenEqualizer,
                        onAddToPlaylist = { onAddToPlaylist(song) },
                        onToggleMode = onSwitchToFullScreen,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

/**
 * Redesigned Full-Screen Mode:
 * - Sharp full-resolution embedded album cover melting smoothly into a dark cover-tinted surface.
 * - Minimal top-left collapse chevron ONLY (no top-right badge).
 * - Centered Track Title & Artist -> Full-width customizable Playbar -> Balanced centered transport row
 *   (Shuffle | Prev | Morphing Play/Pause | Next | Repeat) -> Centered FLAC / Bit-Perfect pills ->
 *   Unified 5-button Bottom Action Dock.
 */
@Composable
private fun FullScreenNowPlayingMode(
    song: Song,
    playbackState: PlaybackState,
    settings: UserSettings,
    albumArtPalette: AlbumArtPalette?,
    signalChainInfo: AudioSignalChainInfo,
    visualizerFrame: VisualizerFrame,
    onCollapseToNormal: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onOpenQueue: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenAudioInfo: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val motion = LocalMotionTokens.current
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var previewFraction by remember { mutableStateOf<Float?>(null) }

    val animatedOffsetX by animateFloatAsState(
        targetValue = dragOffsetX,
        animationSpec = motion.bouncySpring(),
        label = "fullScreenSwipeX",
    )

    val isAmoled = settings.themeMode == ThemeMode.AMOLED
    val darkTintedBase = if (isAmoled) {
        Color.Black
    } else {
        val neutralSeed = albumArtPalette?.neutralSeed ?: albumArtPalette?.primarySeed ?: Color(0xFF1A1B24)
        blendColor(Color(0xFF101116), neutralSeed, 0.24f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(darkTintedBase),
    ) {
        // 1. Sharp full-res embedded album art across the upper ~64% edge-to-edge
        Crossfade(
            targetState = song,
            animationSpec = tween(450),
            label = "fullScreenCoverCrossfade",
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.66f)
                .align(Alignment.TopCenter)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            dragOffsetX = (dragOffsetX + dragAmount).coerceIn(-220f, 220f)
                        },
                        onDragEnd = {
                            val threshold = 110f
                            when {
                                dragOffsetX <= -threshold -> {
                                    haptics.firmClick()
                                    onSkipNext()
                                }
                                dragOffsetX >= threshold -> {
                                    haptics.firmClick()
                                    onSkipPrevious()
                                }
                            }
                            dragOffsetX = 0f
                        },
                        onDragCancel = { dragOffsetX = 0f },
                    )
                },
        ) { current ->
            AlbumArtImage(
                artUri = current.albumArtUri,
                contentUri = current.contentUri,
                fullResolution = true,
                contentDescription = current.album,
                shape = RectangleShape,
                iconSize = 96.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .offset { IntOffset((animatedOffsetX * 0.35f).roundToInt(), 0) },
            )
        }

        // 2. Seamless multi-stop vertical gradient melting artwork into the bottom dark tinted surface
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Black.copy(alpha = 0.34f),
                            0.14f to Color.Transparent,
                            0.36f to Color.Transparent,
                            0.48f to darkTintedBase.copy(alpha = 0.45f),
                            0.58f to darkTintedBase.copy(alpha = 0.90f),
                            0.65f to darkTintedBase,
                            1.00f to darkTintedBase,
                        ),
                    ),
                ),
        )

        // 3. Minimal Top-Left Collapse Chevron ONLY (no top-right badge)
        Surface(
            onClick = onCollapseToNormal,
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.42f),
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .size(42.dp)
                .pressScale(0.90f),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Switch to Normal Mode",
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        // 4. Bottom Controls sitting cleanly on the dark tinted melt
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Centered Track Title & Artist
            Text(
                text = song.title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = song.artist,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Full-width customizable Playbar directly under Track Title & Artist
            val shownPosMs = previewFraction?.let { (it * playbackState.durationMs).toLong() }
                ?: playbackState.positionMs

            ExpressivePlaybar(
                progress = playbackState.progress,
                isPlaying = playbackState.isPlaying,
                style = settings.playbarStyle,
                wavyEnabled = settings.wavySeekbarEnabled,
                thicknessDp = settings.playbarThicknessDp,
                amplitudeScale = settings.waveAmplitude,
                speedScale = settings.waveSpeed,
                glowEnabled = settings.playbarGlowEnabled,
                visualizerFrame = visualizerFrame,
                peakHoldCaps = settings.visualizerPeakHoldCaps,
                onSeek = { previewFraction = it },
                onSeekFinished = {
                    previewFraction = null
                    onSeekFraction(it)
                },
                activeColor = MaterialTheme.colorScheme.primary,
                secondaryAccentColor = MaterialTheme.colorScheme.tertiary,
                inactiveColor = Color.White.copy(alpha = 0.24f),
                thumbColor = Color.White,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatDuration(shownPosMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f),
                )
                Text(
                    text = formatDuration(playbackState.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Balanced Centered Transport Row: Shuffle | Prev | Large Morphing Play/Pause | Next | Repeat
            BalancedTransportRow(
                playbackState = playbackState,
                glowEnabled = settings.albumArtGlowEnabled,
                darkSurfaceOverlay = true,
                onToggleShuffle = onToggleShuffle,
                onSkipPrevious = onSkipPrevious,
                onTogglePlayPause = onTogglePlayPause,
                onSkipNext = onSkipNext,
                onCycleRepeat = onCycleRepeat,
            )

            // Centered FLAC / Bit-Perfect pills below transport row (long-pressable for Audio Info)
            if (settings.showAudioFormatBadge || settings.bitPerfectMode) {
                Spacer(modifier = Modifier.height(14.dp))
                AudioFormatBadgeRow(
                    song = song,
                    settings = settings,
                    signalChainInfo = signalChainInfo,
                    darkSurfaceOverlay = true,
                    onOpenAudioInfo = onOpenAudioInfo,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Unified Bottom Action Dock (identical to Normal Mode)
            UnifiedPlayerActionDock(
                song = song,
                isFavorite = song.id in settings.favoriteSongIds,
                bitPerfectActive = settings.bitPerfectMode,
                isFullScreenMode = true,
                darkSurfaceOverlay = true,
                onOpenLyrics = onOpenLyrics,
                onToggleFavorite = { onToggleFavorite(song.id) },
                onOpenAudioInfo = onOpenAudioInfo,
                onOpenQueue = onOpenQueue,
                onOpenEqualizer = onOpenEqualizer,
                onAddToPlaylist = { onAddToPlaylist(song) },
                onToggleMode = onCollapseToNormal,
            )
        }
    }
}

@Composable
private fun BalancedTransportRow(
    playbackState: PlaybackState,
    glowEnabled: Boolean,
    darkSurfaceOverlay: Boolean,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val motion = LocalMotionTokens.current
    val scope = rememberCoroutineScope()
    val prevNudge = remember { Animatable(0f) }
    val nextNudge = remember { Animatable(0f) }

    val inactiveIconTint = if (darkSurfaceOverlay) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant
    val tonalBg = if (darkSurfaceOverlay) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.secondaryContainer
    val tonalFg = if (darkSurfaceOverlay) Color.White else MaterialTheme.colorScheme.onSecondaryContainer

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = {
                haptics.softTap()
                onToggleShuffle()
            },
            colors = if (playbackState.shuffleEnabled) {
                IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            } else {
                IconButtonDefaults.iconButtonColors(contentColor = inactiveIconTint)
            },
            modifier = Modifier
                .size(46.dp)
                .pressScale(0.92f),
        ) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = "Shuffle",
            )
        }

        Surface(
            onClick = {
                haptics.firmClick()
                onSkipPrevious()
                scope.launch {
                    prevNudge.snapTo(-10f)
                    prevNudge.animateTo(0f, animationSpec = motion.bouncySpring())
                }
            },
            shape = RoundedCornerShape(22.dp),
            color = tonalBg,
            contentColor = tonalFg,
            modifier = Modifier
                .size(54.dp)
                .pressScale(0.92f),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    modifier = Modifier
                        .size(28.dp)
                        .graphicsLayer { translationX = prevNudge.value },
                )
            }
        }

        MorphingPlayPauseButton(
            isPlaying = playbackState.isPlaying,
            onClick = onTogglePlayPause,
            size = 76.dp,
            iconSize = 36.dp,
            glowEnabled = glowEnabled,
        )

        Surface(
            onClick = {
                haptics.firmClick()
                onSkipNext()
                scope.launch {
                    nextNudge.snapTo(10f)
                    nextNudge.animateTo(0f, animationSpec = motion.bouncySpring())
                }
            },
            shape = RoundedCornerShape(22.dp),
            color = tonalBg,
            contentColor = tonalFg,
            modifier = Modifier
                .size(54.dp)
                .pressScale(0.92f),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    modifier = Modifier
                        .size(28.dp)
                        .graphicsLayer { translationX = nextNudge.value },
                )
            }
        }

        val repeatActive = playbackState.repeatMode != RepeatMode.OFF
        IconButton(
            onClick = {
                haptics.softTap()
                onCycleRepeat()
            },
            colors = if (repeatActive) {
                IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            } else {
                IconButtonDefaults.iconButtonColors(contentColor = inactiveIconTint)
            },
            modifier = Modifier
                .size(46.dp)
                .pressScale(0.92f),
        ) {
            Icon(
                imageVector = if (playbackState.repeatMode == RepeatMode.ONE) {
                    Icons.Rounded.RepeatOne
                } else {
                    Icons.Rounded.Repeat
                },
                contentDescription = "Repeat",
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AudioFormatBadgeRow(
    song: Song,
    settings: UserSettings,
    signalChainInfo: AudioSignalChainInfo,
    darkSurfaceOverlay: Boolean,
    onOpenAudioInfo: () -> Unit,
) {
    val haptics = LocalHaptics.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (settings.showAudioFormatBadge) {
            Surface(
                shape = RoundedCornerShape(50),
                color = if (darkSurfaceOverlay) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.secondaryContainer,
                contentColor = if (darkSurfaceOverlay) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier
                    .pressScale(0.94f)
                    .clip(RoundedCornerShape(50))
                    .combinedClickable(
                        onClick = {
                            haptics.softTap()
                            onOpenAudioInfo()
                        },
                        onLongClick = {
                            haptics.heavyThud()
                            onOpenAudioInfo()
                        },
                    ),
            ) {
                Text(
                    text = song.formatLabel,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
        }
        if (settings.bitPerfectMode || signalChainInfo.isHiRes) {
            Surface(
                shape = RoundedCornerShape(50),
                color = if (settings.bitPerfectMode) {
                    MaterialTheme.colorScheme.primary
                } else if (darkSurfaceOverlay) {
                    Color.White.copy(alpha = 0.18f)
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                contentColor = if (settings.bitPerfectMode) {
                    MaterialTheme.colorScheme.onPrimary
                } else if (darkSurfaceOverlay) {
                    Color.White
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                },
                modifier = Modifier
                    .pressScale(0.94f)
                    .clip(RoundedCornerShape(50))
                    .combinedClickable(
                        onClick = {
                            haptics.softTap()
                            onOpenAudioInfo()
                        },
                        onLongClick = {
                            haptics.heavyThud()
                            onOpenAudioInfo()
                        },
                    ),
            ) {
                Text(
                    text = if (settings.bitPerfectMode) "BIT-PERFECT" else "HI-RES",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
        }
    }
}

/**
 * Unified 5-button Connected Bottom Action Dock used identically across Normal Mode and Full-Screen Mode:
 * Lyrics | Like/Favorite | Audio Info/Output | Queue | More menu.
 */
@Composable
private fun UnifiedPlayerActionDock(
    song: Song,
    isFavorite: Boolean,
    bitPerfectActive: Boolean,
    isFullScreenMode: Boolean,
    darkSurfaceOverlay: Boolean,
    onOpenLyrics: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenAudioInfo: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleMode: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val motion = LocalMotionTokens.current
    val scope = rememberCoroutineScope()
    val heartScale = remember { Animatable(1f) }
    var moreMenuExpanded by remember { mutableStateOf(false) }

    val dockBg = if (darkSurfaceOverlay) {
        Color.White.copy(alpha = 0.09f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = dockBg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DockActionButton(
                icon = Icons.Rounded.Lyrics,
                contentDescription = "Lyrics",
                active = false,
                darkSurfaceOverlay = darkSurfaceOverlay,
                onClick = onOpenLyrics,
            )

            DockActionButton(
                icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isFavorite) "Unlike" else "Like",
                active = isFavorite,
                darkSurfaceOverlay = darkSurfaceOverlay,
                iconScale = heartScale.value,
                onClick = {
                    haptics.softTap()
                    onToggleFavorite()
                    scope.launch {
                        heartScale.snapTo(1.30f)
                        heartScale.animateTo(1f, animationSpec = motion.bouncySpring())
                    }
                },
            )

            DockActionButton(
                icon = Icons.Rounded.GraphicEq,
                contentDescription = "Audio Info",
                active = bitPerfectActive,
                darkSurfaceOverlay = darkSurfaceOverlay,
                onClick = {
                    haptics.softTap()
                    onOpenAudioInfo()
                },
            )

            DockActionButton(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                contentDescription = "Queue",
                active = false,
                darkSurfaceOverlay = darkSurfaceOverlay,
                onClick = {
                    haptics.softTap()
                    onOpenQueue()
                },
            )

            Box {
                DockActionButton(
                    icon = Icons.Rounded.MoreVert,
                    contentDescription = "More options",
                    active = false,
                    darkSurfaceOverlay = darkSurfaceOverlay,
                    onClick = {
                        haptics.softTap()
                        moreMenuExpanded = true
                    },
                )
                DropdownMenu(
                    expanded = moreMenuExpanded,
                    onDismissRequest = { moreMenuExpanded = false },
                    shape = RoundedCornerShape(20.dp),
                ) {
                    DropdownMenuItem(
                        text = { Text("Equalizer & Audio Effects") },
                        leadingIcon = { Icon(Icons.Rounded.Equalizer, contentDescription = null) },
                        onClick = {
                            moreMenuExpanded = false
                            onOpenEqualizer()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Playlist") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null) },
                        onClick = {
                            moreMenuExpanded = false
                            onAddToPlaylist()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(if (isFullScreenMode) "Switch to Normal Mode" else "Switch to Full-Screen Mode")
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isFullScreenMode) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            moreMenuExpanded = false
                            onToggleMode()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DockActionButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    darkSurfaceOverlay: Boolean,
    onClick: () -> Unit,
    iconScale: Float = 1f,
) {
    val inactiveBg = if (darkSurfaceOverlay) {
        Color.White.copy(alpha = 0.08f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f)
    }
    val inactiveFg = if (darkSurfaceOverlay) {
        Color.White.copy(alpha = 0.9f)
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (active) MaterialTheme.colorScheme.primary else inactiveBg,
        contentColor = if (active) MaterialTheme.colorScheme.onPrimary else inactiveFg,
        modifier = Modifier
            .size(46.dp)
            .pressScale(0.90f),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier
                    .size(21.dp)
                    .scale(iconScale),
            )
        }
    }
}

private fun blendColor(base: Color, tint: Color, ratio: Float): Color {
    return Color(ColorUtils.blendARGB(base.toArgb(), tint.toArgb(), ratio.coerceIn(0f, 1f)))
}
