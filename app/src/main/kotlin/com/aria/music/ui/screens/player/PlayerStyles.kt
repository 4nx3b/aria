package com.aria.music.ui.screens.player

import android.content.Context
import android.os.PowerManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.aria.music.constants.PlayerBackdropStyle
import com.aria.music.constants.PlayerStyle
import com.aria.music.models.MediaMetadata
import com.aria.music.ui.components.BlurredCoverBackdrop
import com.aria.music.ui.components.CanvasMotionArtwork
import com.aria.music.ui.components.DynamicMeshBackdrop
import com.aria.music.ui.motion.AriaAudioAuraRing
import com.aria.music.ui.motion.AriaLiquidRibbonBackdrop
import com.aria.music.ui.motion.AriaSheenBorder
import com.aria.music.ui.theme.AriaMotion
import com.aria.music.ui.theme.ArtworkColors
import com.aria.music.ui.theme.LocalExpressiveMotionEnabled

/**
 * Renders all 8 Now Playing backdrops (ArchiveTune #27).
 */
@Composable
fun PlayerBackdropLayer(
    style: PlayerBackdropStyle,
    artworkColors: ArtworkColors,
    thumbnailUrl: String?,
    playing: Boolean,
) {
    when (style) {
        PlayerBackdropStyle.DYNAMIC_MESH -> DynamicMeshBackdrop(colors = artworkColors, playing = playing)
        PlayerBackdropStyle.BLURRED_COVER -> BlurredCoverBackdrop(thumbnailUrl = thumbnailUrl, fallback = artworkColors)
        PlayerBackdropStyle.OLED_BLACK -> Box(Modifier.fillMaxSize().background(Color.Black))
        PlayerBackdropStyle.AMBIENT_GRADIENT -> Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0.0f to artworkColors.midBackground,
                    0.46f to artworkColors.deepBackground,
                    1.0f to Color(0xFF07070A),
                ),
            ),
        )
        PlayerBackdropStyle.ALBUM_AURORA -> Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(
                    listOf(
                        artworkColors.primary.copy(alpha = 0.36f),
                        artworkColors.deepBackground,
                        artworkColors.tertiary.copy(alpha = 0.30f),
                        Color(0xFF050508),
                    ),
                ),
            ),
        )
        PlayerBackdropStyle.MONOCHROME -> Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color(0xFF232327), Color(0xFF101013), Color(0xFF050507)),
                ),
            ),
        )
        PlayerBackdropStyle.STATIC_TINT -> Box(
            Modifier.fillMaxSize().background(artworkColors.deepBackground),
        )
        PlayerBackdropStyle.APPLE_GRADIENT -> AriaLiquidRibbonBackdrop(
            colors = artworkColors,
            playing = playing,
        )
    }
}

/**
 * Renders the 7 selectable Now Playing artwork frames (ArchiveTune #26)
 * paired with lifecycle- & battery-gated [CanvasMotionArtwork] (#28).
 */
@Composable
fun StyledArtworkFrame(
    track: MediaMetadata,
    playerStyle: PlayerStyle,
    canvasMotionEnabled: Boolean,
    playing: Boolean,
    artCorner: Dp,
    artworkColors: ArtworkColors,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val motion = LocalExpressiveMotionEnabled.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val powerSave = remember(context) {
        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
    }

    val spinDeg = if (playerStyle == PlayerStyle.VINYL_TURNTABLE && playing && motion && !powerSave &&
        lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    ) {
        rememberInfiniteTransition(label = "vinylSpin").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(20_000, easing = LinearEasing), RepeatMode.Restart),
            label = "vinylAngle",
        )
    } else null

    val aspect = when (playerStyle) {
        PlayerStyle.VERTICAL_CARD -> 0.78f
        PlayerStyle.SPATIAL_FLOW -> 1.06f
        else -> 1.0f
    }
    val shape = when (playerStyle) {
        PlayerStyle.VINYL_TURNTABLE -> CircleShape
        PlayerStyle.FLAMINGO_GLASS -> RoundedCornerShape(36.dp)
        PlayerStyle.BITCHORD -> RoundedCornerShape(14.dp)
        PlayerStyle.SIMP_MUSIC -> RoundedCornerShape(22.dp)
        PlayerStyle.SPATIAL_FLOW -> RoundedCornerShape(30.dp)
        PlayerStyle.VERTICAL_CARD -> RoundedCornerShape(32.dp)
        PlayerStyle.ARIA_MINIMAL -> RoundedCornerShape(artCorner)
    }
    val borderColor = when (playerStyle) {
        PlayerStyle.FLAMINGO_GLASS -> Color.White.copy(alpha = 0.24f)
        PlayerStyle.BITCHORD -> artworkColors.primary.copy(alpha = 0.45f)
        PlayerStyle.SPATIAL_FLOW -> artworkColors.tertiary.copy(alpha = 0.35f)
        else -> Color.White.copy(alpha = 0.09f)
    }
    val borderWidth = if (playerStyle == PlayerStyle.FLAMINGO_GLASS || playerStyle == PlayerStyle.BITCHORD) 1.5.dp else 1.dp

    Box(
        modifier = modifier
            .widthIn(max = if (playerStyle == PlayerStyle.VERTICAL_CARD) 310.dp else 380.dp)
            .fillMaxWidth(if (playerStyle == PlayerStyle.SPATIAL_FLOW) 0.96f else 0.92f)
            .aspectRatio(aspect),
        contentAlignment = Alignment.Center,
    ) {
        // Signature Aria Rust-RMS audio-reactive luminous aura behind the artwork
        AriaAudioAuraRing(
            playing = playing,
            primaryColor = artworkColors.primary,
            secondaryColor = artworkColors.tertiary,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize(0.92f)
                .graphicsLayer {
                    if (playerStyle == PlayerStyle.VINYL_TURNTABLE && spinDeg != null) {
                        rotationZ = spinDeg.value
                    }
                }
                .clip(shape)
                .border(width = borderWidth, color = borderColor, shape = shape),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = track.id to track.thumbnailUrl,
                transitionSpec = {
                    (fadeIn(tween(260)) + scaleIn(initialScale = 0.94f, animationSpec = AriaMotion.spatialDefault())) togetherWith
                        (fadeOut(tween(180)) + scaleOut(targetScale = 1.04f))
                },
                label = "styledCoverSwap",
            ) { (_, url) ->
                if (playerStyle == PlayerStyle.VINYL_TURNTABLE) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CanvasMotionArtwork(
                            url = url,
                            contentDescription = track.title,
                            playing = playing,
                            shape = CircleShape,
                            enabled = canvasMotionEnabled,
                            modifier = Modifier.fillMaxSize().padding(18.dp),
                        )
                        // Subtle vinyl grooves + center spindle ring
                        Canvas(Modifier.fillMaxSize()) {
                            val r = size.minDimension / 2f
                            drawCircle(Color.Black.copy(alpha = 0.55f), radius = r * 0.97f, style = Stroke(width = 18.dp.toPx()))
                            drawCircle(Color.White.copy(alpha = 0.08f), radius = r * 0.88f, style = Stroke(width = 1.dp.toPx()))
                            drawCircle(Color.White.copy(alpha = 0.08f), radius = r * 0.72f, style = Stroke(width = 1.dp.toPx()))
                            drawCircle(Color.Black.copy(alpha = 0.82f), radius = r * 0.14f)
                            drawCircle(artworkColors.primary.copy(alpha = 0.65f), radius = r * 0.11f, style = Stroke(width = 2.dp.toPx()))
                            drawCircle(Color(0xFF0A0A0C), radius = r * 0.045f)
                        }
                    }
                } else {
                    CanvasMotionArtwork(
                        url = url,
                        contentDescription = track.title,
                        playing = playing,
                        shape = shape,
                        enabled = canvasMotionEnabled,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            if (playerStyle == PlayerStyle.FLAMINGO_GLASS || playerStyle == PlayerStyle.BITCHORD || playerStyle == PlayerStyle.SPATIAL_FLOW) {
                AriaSheenBorder(
                    accentColor = artworkColors.primary,
                    cornerRadius = if (playerStyle == PlayerStyle.BITCHORD) 14.dp else 32.dp,
                    active = playing,
                )
            }
        }
    }
}
