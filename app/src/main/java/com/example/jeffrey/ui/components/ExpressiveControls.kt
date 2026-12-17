package com.example.jeffrey.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.example.jeffrey.data.SongArtRequest
import com.example.jeffrey.ui.haptics.LocalHaptics
import com.example.jeffrey.ui.motion.LocalMotionTokens

/**
 * Material 3 Expressive morphing Play/Pause button:
 * Rounded square (squircle) when playing, full circle when paused, with springy physics + firm haptic click.
 */
@Composable
fun MorphingPlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    iconSize: Dp = 36.dp,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    glowEnabled: Boolean = false,
) {
    val haptics = LocalHaptics.current
    val motion = LocalMotionTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val cornerRadius by animateDpAsState(
        targetValue = if (isPlaying) size * 0.28f else size * 0.5f,
        animationSpec = motion.bouncySpring(),
        label = "playPauseCorner",
    )

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.91f else 1f,
        animationSpec = motion.pressSpring(),
        label = "playPauseScale",
    )

    Surface(
        onClick = {
            haptics.firmClick()
            onClick()
        },
        modifier = modifier
            .size(size)
            .scale(scale),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        contentColor = contentColor,
        shadowElevation = if (glowEnabled) 8.dp else 0.dp,
        interactionSource = interactionSource,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * Loads full-resolution embedded artwork via [SongArtRequest] (MediaMetadataRetriever.getEmbeddedPicture),
 * falling back to [artUri] only when no embedded picture exists.
 * Pass [fullResolution] = true for Now Playing / Full-Screen hero covers (uses Coil Size.ORIGINAL).
 */
@Composable
fun AlbumArtImage(
    artUri: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentUri: String? = null,
    fullResolution: Boolean = false,
    shape: Shape = RoundedCornerShape(16.dp),
    iconSize: Dp = 26.dp,
) {
    val context = LocalContext.current
    val hasSource = !contentUri.isNullOrBlank() || !artUri.isNullOrBlank()

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (!hasSource) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.size(iconSize),
            )
        } else {
            val requestData = remember(contentUri, artUri) {
                SongArtRequest(contentUri = contentUri, fallbackAlbumArtUri = artUri)
            }
            val imageRequest = remember(requestData, fullResolution) {
                ImageRequest.Builder(context)
                    .data(requestData)
                    .apply {
                        if (fullResolution) {
                            size(Size.ORIGINAL)
                        }
                    }
                    .crossfade(true)
                    .build()
            }

            SubcomposeAsyncImage(
                model = imageRequest,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier.size(iconSize),
                        )
                    }
                },
                error = {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.size(iconSize),
                        )
                    }
                },
            )
        }
    }
}
