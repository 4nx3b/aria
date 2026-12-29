package com.aria.music.ui.screens.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aria.music.constants.PlayerBackdropStyle
import com.aria.music.models.MediaMetadata
import com.aria.music.ui.components.CanvasMotionArtwork
import com.aria.music.ui.theme.AriaMotion
import com.aria.music.ui.theme.ArtworkColors

/**
 * Clean Material 3 Expressive backdrop engine (4 crisp, zero-blur modes):
 * - AMBIENT: soft artwork tonal wash melting cleanly into a deep surface
 * - GRADIENT: expressive vertical/diagonal dual-tone artwork gradient
 * - FOLLOW_THEME: follows active Material You / wallpaper theme surface & primary container
 * - SOLID: calm flat surface with zero gradients
 */
@Composable
fun PlayerBackdropLayer(
    style: PlayerBackdropStyle,
    artworkColors: ArtworkColors,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    when (style) {
        PlayerBackdropStyle.AMBIENT -> Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to artworkColors.midBackground.copy(alpha = 0.92f),
                        0.52f to artworkColors.deepBackground,
                        1.0f to Color(0xFF0A090E),
                    ),
                ),
        )
        PlayerBackdropStyle.GRADIENT -> Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(
                            artworkColors.primary.copy(alpha = 0.42f),
                            artworkColors.midBackground,
                            artworkColors.tertiary.copy(alpha = 0.34f),
                            Color(0xFF09080D),
                        ),
                    ),
                ),
        )
        PlayerBackdropStyle.FOLLOW_THEME -> Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to scheme.primaryContainer.copy(alpha = 0.52f),
                        0.45f to scheme.surfaceContainer,
                        1.0f to scheme.surface,
                    ),
                ),
        )
        PlayerBackdropStyle.SOLID -> Box(
            modifier = modifier
                .fillMaxSize()
                .background(scheme.surface),
        )
    }
}

/**
 * Returns `true` when the active backdrop is visually light so Now Playing text, icons,
 * and pills switch seamlessly to high-contrast dark ink on light Material You / Solid themes.
 */
@Composable
fun isPlayerBackdropLight(style: PlayerBackdropStyle): Boolean = when (style) {
    PlayerBackdropStyle.FOLLOW_THEME, PlayerBackdropStyle.SOLID -> MaterialTheme.colorScheme.surface.luminance() > 0.5f
    PlayerBackdropStyle.AMBIENT, PlayerBackdropStyle.GRADIENT -> false
}

/**
 * Single clean customizable artwork frame — artwork styles (vinyl, glass, etc.) completely removed.
 * Supports smooth user corner radius, thumbnail scale (65%–110%), and GPU Ken Burns drift.
 */
@Composable
fun PlayerArtworkFrame(
    track: MediaMetadata,
    canvasMotionEnabled: Boolean,
    playing: Boolean,
    artCorner: Dp,
    artworkScalePct: Int = 100,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(artCorner)
    val userScale by animateFloatAsState(
        targetValue = artworkScalePct.coerceIn(65, 110) / 100f,
        animationSpec = AriaMotion.spatialDefault(),
        label = "artUserScale",
    )

    Surface(
        shape = shape,
        shadowElevation = 14.dp,
        tonalElevation = 2.dp,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .widthIn(max = (376f * userScale).dp)
            .fillMaxWidth((0.92f * userScale).coerceIn(0.55f, 1.0f))
            .aspectRatio(1f),
    ) {
        AnimatedContent(
            targetState = track.id to track.thumbnailUrl,
            transitionSpec = {
                (fadeIn(tween(240)) + scaleIn(initialScale = 0.94f, animationSpec = AriaMotion.spatialDefault())) togetherWith
                    (fadeOut(tween(160)) + scaleOut(targetScale = 1.04f))
            },
            label = "cleanCoverSwap",
        ) { (_, url) ->
            CanvasMotionArtwork(
                url = url,
                contentDescription = track.title,
                playing = playing,
                shape = shape,
                enabled = canvasMotionEnabled,
                modifier = Modifier.fillMaxSize().clip(shape),
            )
        }
    }
}
