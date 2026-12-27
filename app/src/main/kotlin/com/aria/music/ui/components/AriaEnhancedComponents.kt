package com.aria.music.ui.components

import android.os.Build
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
import com.aria.music.models.MediaMetadata
import com.aria.music.models.StreamStats
import com.aria.music.playback.detectAudioOutputRoute
import com.aria.music.ui.theme.ArtworkColors
import com.aria.music.ui.theme.LocalExpressiveMotionEnabled
import com.valentinilk.shimmer.shimmer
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
    val dspText = buildList {
        if (eqEnabled) add("EQ")
        if (normalizationEnabled) add("NORM")
    }.joinToString("+").ifBlank { "DIRECT" }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
        modifier = modifier.fillMaxWidth(),
    ) {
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
            ChainNode("DSP", dspText, if (eqEnabled || normalizationEnabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant)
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

/**
 * Animated drifting mesh backdrop for Now Playing (Mornye & ArchiveTune inspired).
 */
@Composable
fun DynamicMeshBackdrop(
    colors: ArtworkColors,
    playing: Boolean,
    modifier: Modifier = Modifier,
) {
    val motion = LocalExpressiveMotionEnabled.current
    val transition = rememberInfiniteTransition(label = "mesh")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing), RepeatMode.Restart),
        label = "meshAngle",
    )
    val t = if (motion && playing) angle else 0.7f
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(
            Brush.verticalGradient(
                listOf(colors.deepBackground, Color(0xFF07070B)),
            ),
        )
        val c1 = Offset(size.width * (0.3f + 0.18f * cos(t)), size.height * (0.24f + 0.12f * sin(t)))
        val c2 = Offset(size.width * (0.72f + 0.16f * sin(t * 0.8f)), size.height * (0.42f + 0.14f * cos(t * 0.9f)))
        val c3 = Offset(size.width * (0.45f + 0.2f * cos(t * 0.6f + 2f)), size.height * (0.72f + 0.1f * sin(t * 0.7f)))
        drawCircle(
            brush = Brush.radialGradient(listOf(colors.primary.copy(alpha = 0.42f), Color.Transparent), c1, size.width * 0.85f),
            radius = size.width * 0.85f,
            center = c1,
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(colors.secondary.copy(alpha = 0.34f), Color.Transparent), c2, size.width * 0.75f),
            radius = size.width * 0.75f,
            center = c2,
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(colors.tertiary.copy(alpha = 0.30f), Color.Transparent), c3, size.width * 0.8f),
            radius = size.width * 0.8f,
            center = c3,
        )
    }
}

/** Blurred album artwork backdrop for Now Playing (Android 12+ RenderEffect, graceful fallback below). */
@Composable
fun BlurredCoverBackdrop(
    thumbnailUrl: String?,
    fallback: ArtworkColors,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize().background(fallback.deepBackground)) {
        if (!thumbnailUrl.isNullOrBlank() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(64.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.34f),
                        0.55f to Color.Black.copy(alpha = 0.62f),
                        1.0f to Color(0xFF07070A).copy(alpha = 0.92f),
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

/** Clean geometric Aria waveform brand emblem. */
@Composable
fun AriaBrandEmblem(
    modifier: Modifier = Modifier.size(36.dp),
    accent: Color = MaterialTheme.colorScheme.primary,
    secondary: Color = MaterialTheme.colorScheme.tertiary,
) {
    Canvas(modifier = modifier) {
        val barHeights = listOf(0.32f, 0.68f, 0.92f, 0.58f, 0.28f)
        val count = barHeights.size
        val barW = size.width / (count * 1.75f)
        val gap = (size.width - barW * count) / (count - 1)
        val brush = Brush.verticalGradient(listOf(accent, secondary))
        barHeights.forEachIndexed { idx, frac ->
            val h = size.height * frac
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
