package com.aria.music.ui.components

import android.content.Context
import android.graphics.RuntimeShader
import android.os.Build
import android.os.PowerManager
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.aria.music.nativecore.RustCore
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.aria.music.models.MediaMetadata
import com.aria.music.models.StreamStats
import com.aria.music.playback.detectAudioOutputRoute
import com.aria.music.ui.motion.AriaSheenBorder
import com.aria.music.ui.motion.rememberShouldAnimateFx
import com.aria.music.ui.theme.ArtworkColors
import com.aria.music.ui.theme.LocalExpressiveMotionEnabled
import com.valentinilk.shimmer.shimmer
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Live audio chain visualization inspired by 4nx3b/ArchiveTune's LiveAudioChainPill
 * and Mochy's SignalPath: shows SOURCE -> CODEC -> DSP -> OUTPUT ROUTE.
 */
@Composable
fun LiveAudioChainPill(
    streamStats: StreamStats?,
    eqEnabled: Boolean,
    normalizationEnabled: Boolean,
    accentColor: Color,
    bitPerfectMode: Boolean = false,
    crossfeedActive: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val route = remember { detectAudioOutputRoute(context) }
    val routeIcon = when {
        route.isUsb -> Icons.Rounded.Usb
        route.isBluetooth -> Icons.Rounded.BluetoothAudio
        route.isWired -> Icons.Rounded.Headphones
        else -> Icons.Rounded.Speaker
    }
    val dspText = if (bitPerfectMode) {
        "BIT-PERFECT"
    } else {
        buildList {
            if (RustCore.isAvailable) add("RUST")
            if (eqEnabled) add("EQ")
            if (crossfeedActive) add("XFEED")
            if (normalizationEnabled) add("NORM")
        }.joinToString("·").ifBlank { "DIRECT" }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AriaSheenBorder(
                accentColor = accentColor,
                cornerRadius = 18.dp,
                active = true,
                modifier = Modifier.matchParentSize(),
            )
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ChainNode("SOURCE", streamStats?.sourceClient ?: "YouTube", accentColor)
                Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                ChainNode("STREAM", streamStats?.let { "${it.codec} ${it.bitrateKbps}k" } ?: "—", accentColor)
                Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                ChainNode("DSP", dspText, if (bitPerfectMode || eqEnabled || crossfeedActive || normalizationEnabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant)
                Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentColor.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(routeIcon, null, tint = accentColor, modifier = Modifier.size(15.dp))
                    Column {
                        Text("OUTPUT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(route.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChainNode(label: String, value: String, accent: Color) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = accent)
        Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}

private const val MESH_AGSL = """
uniform float2 uResolution;
uniform float uTime;
layout(color) uniform half4 uColor1;
layout(color) uniform half4 uColor2;
layout(color) uniform half4 uColor3;
layout(color) uniform half4 uBase;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(uResolution, float2(1.0));
    float2 p1 = float2(0.28 + 0.18 * cos(uTime * 0.7), 0.24 + 0.12 * sin(uTime * 0.6));
    float2 p2 = float2(0.72 + 0.16 * sin(uTime * 0.5), 0.42 + 0.14 * cos(uTime * 0.55));
    float2 p3 = float2(0.45 + 0.20 * cos(uTime * 0.4 + 2.0), 0.74 + 0.10 * sin(uTime * 0.45));
    float w1 = exp(-dot(uv - p1, uv - p1) * 3.1) * 0.65;
    float w2 = exp(-dot(uv - p2, uv - p2) * 3.6) * 0.55;
    float w3 = exp(-dot(uv - p3, uv - p3) * 3.3) * 0.45;
    half3 col = uBase.rgb * half(1.0 - uv.y * 0.55);
    col = mix(col, uColor1.rgb, half(w1));
    col = mix(col, uColor2.rgb, half(w2));
    col = mix(col, uColor3.rgb, half(w3));
    return half4(col, half(1.0));
}
"""

/**
 * Single-pass GPU AGSL animated mesh backdrop on Android 13+ (zero multi-layer overdraw),
 * automatically pausing when app is backgrounded or Power Saver mode is active.
 */
@Composable
fun DynamicMeshBackdrop(
    colors: ArtworkColors,
    playing: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val motion = LocalExpressiveMotionEnabled.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val powerSave = remember(context) {
        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
    }
    val animate = motion && playing && !powerSave && lifecycleState.isAtLeast(Lifecycle.State.RESUMED)

    val angleState = if (animate) {
        val transition = rememberInfiniteTransition(label = "mesh")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart),
            label = "meshAngle",
        )
    } else remember { androidx.compose.runtime.mutableFloatStateOf(0.7f) }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember { RuntimeShader(MESH_AGSL) }
        val brush = remember(shader) { ShaderBrush(shader) }
        val c1 = colors.primary.toArgb()
        val c2 = colors.secondary.toArgb()
        val c3 = colors.tertiary.toArgb()
        val base = colors.deepBackground.toArgb()
        // Scope size & color uniforms in drawWithCache; only uTime updates per frame!
        Box(
            modifier = modifier
                .fillMaxSize()
                .drawWithCache {
                    shader.setFloatUniform("uResolution", size.width, size.height)
                    shader.setColorUniform("uColor1", c1)
                    shader.setColorUniform("uColor2", c2)
                    shader.setColorUniform("uColor3", c3)
                    shader.setColorUniform("uBase", base)
                    onDrawBehind {
                        shader.setFloatUniform("uTime", angleState.value)
                        drawRect(brush = brush)
                    }
                },
        )
    } else {
        Canvas(modifier = modifier.fillMaxSize()) {
            val angle = angleState.value
            drawRect(Brush.verticalGradient(listOf(colors.deepBackground, Color(0xFF07070B))))
            val c1 = Offset(size.width * (0.3f + 0.18f * cos(angle)), size.height * (0.24f + 0.12f * sin(angle)))
            val c2 = Offset(size.width * (0.72f + 0.16f * sin(angle * 0.8f)), size.height * (0.42f + 0.14f * cos(angle * 0.9f)))
            val c3 = Offset(size.width * (0.45f + 0.2f * cos(angle * 0.6f + 2f)), size.height * (0.72f + 0.1f * sin(angle * 0.7f)))
            drawCircle(Brush.radialGradient(listOf(colors.primary.copy(alpha = 0.42f), Color.Transparent), c1, size.width * 0.85f), size.width * 0.85f, c1)
            drawCircle(Brush.radialGradient(listOf(colors.secondary.copy(alpha = 0.34f), Color.Transparent), c2, size.width * 0.75f), size.width * 0.75f, c2)
            drawCircle(Brush.radialGradient(listOf(colors.tertiary.copy(alpha = 0.30f), Color.Transparent), c3, size.width * 0.8f), size.width * 0.8f, c3)
        }
    }
}

/**
 * Downsampled blurred album artwork backdrop for Now Playing.
 * Decoding at 96×96 before RenderEffect blur cuts GPU fill cost dramatically
 * while yielding an even smoother, silkier wash with zero stutter.
 */
@Composable
fun BlurredCoverBackdrop(
    thumbnailUrl: String?,
    fallback: ArtworkColors,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val request = remember(thumbnailUrl, context) {
        thumbnailUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(96, 96)
                .crossfade(true)
                .build()
        }
    }
    Box(modifier = modifier.fillMaxSize().background(fallback.deepBackground)) {
        if (request != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(26.dp),
            )
        } else if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.42f,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.30f),
                        0.50f to Color.Black.copy(alpha = 0.56f),
                        1.0f to Color(0xFF07070A).copy(alpha = 0.90f),
                    ),
                ),
        )
    }
}

/**
 * Swipe-enabled track row (inspired by Mochy & ArchiveTune):
 * - Swipe right -> Play Next
 * - Swipe left -> Toggle Like
 */
@Composable
fun SwipeableTrackRow(
    track: MediaMetadata,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isLiked: Boolean,
    isCached: Boolean = false,
    swipeEnabled: Boolean = true,
    trackNumber: Int? = null,
    showArtwork: Boolean = true,
    onClick: () -> Unit,
    onSwipePlayNext: () -> Unit,
    onSwipeToggleLike: () -> Unit,
    onMoreClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (!swipeEnabled) {
        TrackRow(track, isCurrent, isPlaying, isCached, trackNumber, showArtwork, onClick, onMoreClick, modifier)
        return
    }
    val haptic = LocalHapticFeedback.current
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSwipePlayNext()
                    false // Snap back smoothly
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSwipeToggleLike()
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        backgroundContent = {
            val dir = dismissState.dismissDirection
            val bg by animateColorAsState(
                targetValue = when (dir) {
                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.secondaryContainer
                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.primaryContainer
                    SwipeToDismissBoxValue.Settled -> Color.Transparent
                },
                label = "swipeBg",
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(bg)
                    .padding(horizontal = 20.dp),
            ) {
                if (dir == SwipeToDismissBoxValue.StartToEnd) {
                    Row(modifier = Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.QueuePlayNext, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text("Play next", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                } else if (dir == SwipeToDismissBoxValue.EndToStart) {
                    Row(modifier = Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (isLiked) "Unlike" else "Like", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Icon(if (isLiked) Icons.Rounded.FavoriteBorder else Icons.Rounded.Favorite, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        },
    ) {
        TrackRow(track, isCurrent, isPlaying, isCached, trackNumber, showArtwork, onClick, onMoreClick)
    }
}

/** Smooth shimmer skeleton placeholder shelves while Home/Details load. */
@Composable
fun ShimmerHomeSkeleton(modifier: Modifier = Modifier) {
    val bone = MaterialTheme.colorScheme.surfaceContainerHighest
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shimmer()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        repeat(2) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.width(150.dp).height(22.dp).clip(RoundedCornerShape(8.dp)).background(bone))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(3) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(20.dp)).background(bone))
                            Box(modifier = Modifier.fillMaxWidth(0.8f).height(14.dp).clip(RoundedCornerShape(6.dp)).background(bone))
                            Box(modifier = Modifier.fillMaxWidth(0.55f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(bone))
                        }
                    }
                }
            }
        }
    }
}

/** Clean geometric Aria waveform brand emblem with optional breathing pulse. */
@Composable
fun AriaBrandEmblem(
    modifier: Modifier = Modifier.size(36.dp),
    accent: Color = MaterialTheme.colorScheme.primary,
    secondary: Color = MaterialTheme.colorScheme.tertiary,
    breathing: Boolean = false,
) {
    val animate = rememberShouldAnimateFx(active = breathing)
    val pulseState = if (animate) {
        rememberInfiniteTransition(label = "emblemBreath").animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(2_800, easing = LinearEasing)),
            label = "emblemPhase",
        )
    } else null

    Canvas(
        modifier = modifier.graphicsLayer {
            val s = if (pulseState != null) 1f + 0.045f * sin(pulseState.value) else 1f
            scaleX = s
            scaleY = s
        },
    ) {
        val barHeights = listOf(0.32f, 0.68f, 0.92f, 0.58f, 0.28f)
        val count = barHeights.size
        val barW = size.width / (count * 1.75f)
        val gap = (size.width - barW * count) / (count - 1)
        val brush = Brush.verticalGradient(listOf(accent, secondary))
        barHeights.forEachIndexed { idx, frac ->
            val phaseOffset = if (pulseState != null) 0.14f * sin(pulseState.value + idx * 0.9f) else 0f
            val h = size.height * (frac + phaseOffset).coerceIn(0.18f, 1f)
            val x = idx * (barW + gap)
            val y = (size.height - h) / 2f
            drawRoundRect(
                brush = brush,
                topLeft = Offset(x, y),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}
