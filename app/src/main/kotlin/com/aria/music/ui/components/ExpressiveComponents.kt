package com.aria.music.ui.components

import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explicit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import com.aria.music.constants.NavBarStyle
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.aria.music.extensions.formatDurationSeconds
import com.aria.music.models.MediaMetadata
import com.aria.music.ui.motion.M3EAudioReactiveBars
import com.aria.music.ui.motion.m3ePressSquish
import com.aria.music.ui.theme.AriaMotion
import com.aria.music.ui.theme.LocalAriaTokens
import com.aria.music.ui.theme.LocalExpressiveMotionEnabled
import com.aria.music.constants.SeekBarStyle
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** Spring press-scale tactile feedback used throughout Aria. */
fun Modifier.expressivePressScale(
    pressedScale: Float = 0.94f,
    interactionSource: MutableInteractionSource? = null,
): Modifier = composed {
    val enabled = LocalExpressiveMotionEnabled.current
    val src = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = AriaMotion.spatialFast(),
        label = "pressScale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Shared artwork loader with graceful tonal placeholder. */
@Composable
fun ArtImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(LocalAriaTokens.current.radiusThumb),
    contentScale: ContentScale = ContentScale.Crop,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
            modifier = Modifier.size(22.dp),
        )
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Animated 3-bar equalizer glyph indicating the currently playing track. */
@Composable
fun NowPlayingBarsGlyph(
    playing: Boolean,
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val motion = LocalExpressiveMotionEnabled.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val powerSave = remember(context) {
        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
    }
    val animate = playing && motion && !powerSave && lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    M3EAudioReactiveBars(
        playing = animate,
        color = color,
        barCount = 3,
        width = 16.dp,
        height = 14.dp,
        modifier = modifier,
    )
}

/**
 * Material 3 Expressive wavy seek bar inspired by Mornye's ExpressiveSeekTrack:
 * - Animated sine-wave active segment while playing
 * - Smoothly flattens when paused
 * - Thickens track (4dp -> 9dp) & grows pill thumb (24dp -> 34dp) while scrubbing
 * - Subtle haptic feedback on scrub start/commit
 */
@Composable
fun ExpressiveWavySeekBar(
    progress: Float,
    playing: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    onSeekPreview: (Float?) -> Unit,
    onSeekCommit: (Float) -> Unit,
    modifier: Modifier = Modifier,
    seekBarStyle: SeekBarStyle = SeekBarStyle.WAVY,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val motionEnabled = LocalExpressiveMotionEnabled.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val powerSave = remember(context) {
        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
    }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress) }
    val shown = (if (isDragging) dragFraction else progress).coerceIn(0f, 1f)
    val animateWave = seekBarStyle == SeekBarStyle.WAVY && playing && !isDragging && motionEnabled && !powerSave && lifecycleState.isAtLeast(Lifecycle.State.RESUMED)

    val waveAmp by animateFloatAsState(
        targetValue = if (animateWave) 1f else 0f,
        animationSpec = AriaMotion.effects(),
        label = "waveAmp",
    )
    val baseTrackDp = when (seekBarStyle) {
        SeekBarStyle.THICK -> 10.dp
        SeekBarStyle.PILL -> 12.dp
        else -> 4.dp
    }
    val trackHeightDp by animateDpAsState(
        targetValue = if (isDragging) (baseTrackDp + 4.dp).coerceAtMost(16.dp) else baseTrackDp,
        animationSpec = AriaMotion.spatialFast(),
        label = "trackH",
    )
    val thumbHeightDp by animateDpAsState(
        targetValue = if (seekBarStyle == SeekBarStyle.PILL) 18.dp else if (isDragging) 34.dp else 24.dp,
        animationSpec = AriaMotion.spatialFast(),
        label = "thumbH",
    )
    // Reusable Path retains internal buffers across animation frames via rewind()
    val wavePath = remember { Path() }
    val phaseState = if (animateWave) {
        val phaseTransition = rememberInfiniteTransition(label = "wavePhase")
        phaseTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing)),
            label = "phase",
        )
    } else null

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSeekCommit(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeekPreview(dragFraction)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeekPreview(dragFraction)
                    },
                    onDragEnd = {
                        val commit = dragFraction
                        isDragging = false
                        onSeekPreview(null)
                        onSeekCommit(commit)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    onDragCancel = {
                        isDragging = false
                        onSeekPreview(null)
                    },
                )
            },
    ) {
        val cy = size.height / 2f
        val thumbW = 4.5.dp.toPx()
        val thumbH = thumbHeightDp.toPx()
        val gapPx = 8.dp.toPx()
        val trackStroke = trackHeightDp.toPx()
        val activeEndX = (shown * size.width).coerceIn(0f, size.width)

        // Inactive track (right side of thumb gap)
        val inactiveStart = (activeEndX + gapPx).coerceAtMost(size.width)
        if (inactiveStart < size.width) {
            drawLine(
                color = inactiveColor,
                start = Offset(inactiveStart, cy),
                end = Offset(size.width, cy),
                strokeWidth = trackStroke,
                cap = StrokeCap.Round,
            )
        }

        // Active wavy track (left side of thumb gap)
        val activeLimit = (activeEndX - gapPx).coerceAtLeast(0f)
        if (activeLimit > 2f) {
            if (waveAmp > 0.02f) {
                val phase = phaseState?.value ?: 0f
                wavePath.rewind()
                val wavelength = 34.dp.toPx()
                val maxAmp = 4.2.dp.toPx() * waveAmp
                var x = 0f
                val step = 3.dp.toPx()
                while (x <= activeLimit) {
                    val y = cy + sin((x / wavelength) * 2f * PI.toFloat() - phase) * maxAmp
                    if (x == 0f) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
                    x += step
                }
                val endY = cy + sin((activeLimit / wavelength) * 2f * PI.toFloat() - phase) * maxAmp
                wavePath.lineTo(activeLimit, endY)
                drawPath(
                    path = wavePath,
                    color = activeColor,
                    style = Stroke(width = trackStroke, cap = StrokeCap.Round),
                )
            } else {
                drawLine(
                    color = activeColor,
                    start = Offset(0f, cy),
                    end = Offset(activeLimit, cy),
                    strokeWidth = trackStroke,
                    cap = StrokeCap.Round,
                )
            }
        }

        // Tall expressive pill handle thumb
        drawRoundRect(
            color = activeColor,
            topLeft = Offset(activeEndX - thumbW / 2f, cy - thumbH / 2f),
            size = Size(thumbW, thumbH),
            cornerRadius = CornerRadius(thumbW / 2f, thumbW / 2f),
        )
    }
}

/**
 * Material 3 Expressive connected playback transport inspired by Mornye:
 * - Play/Pause rests as a pill when paused and morphs into a soft rounded square when playing
 * - Pressing any of Prev / Play / Next widens it and gently squishes its neighbors
 */
@Composable
fun ExpressivePlaybackTransport(
    playing: Boolean,
    buffering: Boolean,
    primaryContainer: Color,
    onPrimaryContainer: Color,
    secondaryContainer: Color,
    onSecondaryContainer: Color,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val prevSrc = remember { MutableInteractionSource() }
    val playSrc = remember { MutableInteractionSource() }
    val nextSrc = remember { MutableInteractionSource() }

    val prevPressed by prevSrc.collectIsPressedAsState()
    val playPressed by playSrc.collectIsPressedAsState()
    val nextPressed by nextSrc.collectIsPressedAsState()
    val motion = LocalExpressiveMotionEnabled.current

    val prevWeight by animateFloatAsState(
        targetValue = if (!motion) 1f else when {
            prevPressed -> 1.32f
            playPressed -> 0.86f
            else -> 1f
        },
        animationSpec = AriaMotion.spatialFast(),
        label = "prevW",
    )
    val playWeight by animateFloatAsState(
        targetValue = if (!motion) 1.55f else when {
            playPressed -> 1.88f
            prevPressed || nextPressed -> 1.36f
            else -> 1.55f
        },
        animationSpec = AriaMotion.spatialFast(),
        label = "playW",
    )
    val nextWeight by animateFloatAsState(
        targetValue = if (!motion) 1f else when {
            nextPressed -> 1.32f
            playPressed -> 0.86f
            else -> 1f
        },
        animationSpec = AriaMotion.spatialFast(),
        label = "nextW",
    )
    val playCorner by animateDpAsState(
        targetValue = if (playing) 22.dp else 38.dp,
        animationSpec = AriaMotion.spatialDefault(),
        label = "playCorner",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(74.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            color = secondaryContainer,
            contentColor = onSecondaryContainer,
            shape = CircleShape,
            onClick = onPrevious,
            interactionSource = prevSrc,
            modifier = Modifier
                .weight(prevWeight)
                .fillMaxHeight(),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(34.dp))
            }
        }
        Surface(
            color = primaryContainer,
            contentColor = onPrimaryContainer,
            shape = RoundedCornerShape(playCorner),
            onClick = onPlayPause,
            interactionSource = playSrc,
            modifier = Modifier
                .weight(playWeight)
                .fillMaxHeight(),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (buffering) {
                    LoadingIndicator(
                        color = onPrimaryContainer,
                        modifier = Modifier.size(36.dp),
                    )
                } else {
                    AnimatedContent(
                        targetState = playing,
                        transitionSpec = {
                            (fadeIn(tween(150)) + scaleIn(initialScale = 0.72f)) togetherWith
                                (fadeOut(tween(120)) + scaleOut(targetScale = 0.72f))
                        },
                        label = "playPauseIcon",
                    ) { isPlaying ->
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
            }
        }
        Surface(
            color = secondaryContainer,
            contentColor = onSecondaryContainer,
            shape = CircleShape,
            onClick = onNext,
            interactionSource = nextSrc,
            modifier = Modifier
                .weight(nextWeight)
                .fillMaxHeight(),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", modifier = Modifier.size(34.dp))
            }
        }
    }
}

/**
 * Floating expressive mini player docked directly above the floating nav pill.
 * Progress ticks are isolated inside [MiniPlayerProgressBar] so playback never
 * recomposes the track row, artwork, or root scaffold.
 */
@Composable
fun ExpressiveMiniPlayer(
    track: MediaMetadata,
    playing: Boolean,
    buffering: Boolean,
    positionMsFlow: StateFlow<Long>,
    durationMsFlow: StateFlow<Long>,
    blurEnabled: Boolean,
    onOpenPlayer: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier,
    heightDp: Int = 64,
    cornerDp: Int = 26,
    artCornerDp: Int = 14,
    showProgress: Boolean = true,
    wavyProgress: Boolean = true,
    showPrevNext: Boolean = false,
    showLiveBars: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    var dragX by remember { mutableFloatStateOf(0f) }
    var thresholdCrossed by remember { mutableStateOf(false) }
    val animatedDragX by animateFloatAsState(
        targetValue = dragX,
        animationSpec = AriaMotion.spatialFast(),
        label = "miniDragX",
    )
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
        alpha = if (blurEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.90f else 0.98f,
    )
    val animHeight by animateDpAsState(heightDp.coerceIn(54, 82).dp, AriaMotion.spatialFast(), label = "miniH")
    val animCorner by animateDpAsState(cornerDp.coerceIn(10, 38).dp, AriaMotion.spatialFast(), label = "miniC")
    val playCorner by animateDpAsState(
        targetValue = if (playing) 14.dp else 22.dp,
        animationSpec = AriaMotion.spatialDefault(),
        label = "miniPlayCorner",
    )
    val artCorner by animateDpAsState(
        targetValue = artCornerDp.coerceIn(4, 32).dp,
        animationSpec = AriaMotion.spatialDefault(),
        label = "miniArtCorner",
    )
    val artSize = (heightDp.coerceIn(54, 82) - 18).coerceIn(36, 60).dp
    val tapSrc = remember { MutableInteractionSource() }

    Surface(
        shape = RoundedCornerShape(animCorner),
        color = surfaceColor,
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(animHeight)
            .m3ePressSquish(tapSrc, pressedScale = 0.98f)
            .graphicsLayer {
                translationX = animatedDragX
                rotationZ = animatedDragX * 0.015f
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { thresholdCrossed = false },
                    onDragEnd = {
                        when {
                            dragX < -115f -> {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onNext()
                            }
                            dragX > 115f -> {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onPrevious()
                            }
                        }
                        dragX = 0f
                        thresholdCrossed = false
                    },
                    onDragCancel = { dragX = 0f; thresholdCrossed = false },
                    onHorizontalDrag = { _, dragAmount ->
                        val next = (dragX + dragAmount * 0.65f).coerceIn(-190f, 190f)
                        val crossedNow = next < -115f || next > 115f
                        if (crossedNow && !thresholdCrossed) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        thresholdCrossed = crossedNow
                        dragX = next
                    },
                )
            }
            .clickable(interactionSource = tapSrc, indication = null, onClick = onOpenPlayer),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 9.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedContent(
                    targetState = track.id to track.thumbnailUrl,
                    transitionSpec = {
                        (fadeIn(tween(220)) + scaleIn(initialScale = 0.86f, animationSpec = AriaMotion.spatialFast())) togetherWith
                            (fadeOut(tween(150)) + scaleOut(targetScale = 0.86f))
                    },
                    label = "miniArtSwap",
                ) { (_, url) ->
                    ArtImage(
                        url = url,
                        contentDescription = track.title,
                        shape = RoundedCornerShape(artCorner),
                        modifier = Modifier.size(artSize),
                    )
                }
                Spacer(Modifier.width(10.dp))
                AnimatedContent(
                    targetState = track.id to (track.title to track.artistText),
                    transitionSpec = {
                        (fadeIn(tween(180)) + androidx.compose.animation.slideInVertically { it / 3 }) togetherWith
                            (fadeOut(tween(120)) + androidx.compose.animation.slideOutVertically { -it / 3 })
                    },
                    modifier = Modifier.weight(1f),
                    label = "miniTrackSwap",
                ) { (_, meta) ->
                    Column {
                        Text(
                            text = meta.first,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(),
                        )
                        Text(
                            text = meta.second,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                AnimatedVisibility(
                    visible = showLiveBars && playing && !buffering,
                    enter = expandHorizontally(AriaMotion.spatialFast()) + fadeIn(AriaMotion.effects()),
                    exit = shrinkHorizontally(AriaMotion.spatialFast()) + fadeOut(tween(110)),
                ) {
                    M3EAudioReactiveBars(
                        playing = playing,
                        color = MaterialTheme.colorScheme.primary,
                        barCount = 3,
                        width = 14.dp,
                        height = 14.dp,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
                AnimatedVisibility(visible = showPrevNext) {
                    IconButton(onClick = onPrevious, modifier = Modifier.size(38.dp)) {
                        Icon(
                            Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                val playBtnSrc = remember { MutableInteractionSource() }
                Surface(
                    shape = RoundedCornerShape(playCorner),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = onTogglePlay,
                    interactionSource = playBtnSrc,
                    modifier = Modifier
                        .size(width = 44.dp, height = 38.dp)
                        .m3ePressSquish(playBtnSrc, pressedScale = 0.90f),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (buffering) {
                            LoadingIndicator(
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            AnimatedContent(
                                targetState = playing,
                                transitionSpec = {
                                    (fadeIn(tween(140)) + scaleIn(initialScale = 0.72f)) togetherWith
                                        (fadeOut(tween(100)) + scaleOut(targetScale = 0.72f))
                                },
                                label = "miniPlayIcon",
                            ) { isPlaying ->
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
                IconButton(onClick = onNext, modifier = Modifier.size(40.dp)) {
                    Icon(
                        Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            if (showProgress) {
                MiniPlayerProgressBar(
                    positionMsFlow = positionMsFlow,
                    durationMsFlow = durationMsFlow,
                    playing = playing,
                    wavy = wavyProgress,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = (cornerDp * 0.72f).coerceIn(10f, 24f).dp, vertical = 1.dp),
                )
            }
        }
    }
}

@Composable
private fun MiniPlayerProgressBar(
    positionMsFlow: StateFlow<Long>,
    durationMsFlow: StateFlow<Long>,
    playing: Boolean,
    wavy: Boolean,
    modifier: Modifier = Modifier,
) {
    val pos by positionMsFlow.collectAsState()
    val dur by durationMsFlow.collectAsState()
    val progress = (pos.toFloat() / dur.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    if (playing && wavy) {
        LinearWavyProgressIndicator(
            progress = { progress },
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f),
            modifier = modifier.fillMaxWidth().height(7.dp),
        )
    } else {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = progress
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

/**
 * Redesigned Material 3 Expressive floating navigation bar with 3 distinct styles:
 * - ADAPTIVE: active tab expands cleanly with icon + label; unselected tabs show upright icons
 * - EXPANDED: all tabs stay evenly balanced showing upright icon + label inside pill capsule
 * - COMPACT: sleek icon-only floating bar
 * Icons sit dead upright (zero idle rotation!) with crisp spring weight/scale/color feedback.
 */
@Composable
fun ExpressiveFloatingNavBar(
    items: List<NavDestinationItem>,
    selectedRoute: String,
    blurEnabled: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    style: NavBarStyle = NavBarStyle.ADAPTIVE,
    heightDp: Int = 66,
    cornerPct: Int = 100,
) {
    val haptic = LocalHapticFeedback.current
    val animHeight by animateDpAsState(heightDp.coerceIn(52, 82).dp, AriaMotion.spatialFast(), label = "navH")
    val maxCorner = (heightDp.coerceIn(52, 82) / 2f)
    val targetCorner = (maxCorner * (cornerPct.coerceIn(20, 100) / 100f)).coerceAtLeast(8f).dp
    val animCorner by animateDpAsState(targetCorner, AriaMotion.spatialFast(), label = "navCorner")
    val innerCorner by animateDpAsState((targetCorner * 0.85f).coerceAtLeast(8.dp), AriaMotion.spatialFast(), label = "navInnerC")
    val bgColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
        alpha = if (blurEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.90f else 0.98f,
    )

    Surface(
        shape = RoundedCornerShape(animCorner),
        color = bgColor,
        tonalElevation = 8.dp,
        shadowElevation = 12.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(animHeight),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 7.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                val selected = selectedRoute == item.route
                val pillColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    animationSpec = AriaMotion.effects(),
                    label = "navPill",
                )
                val contentColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = AriaMotion.effects(),
                    label = "navContent",
                )
                val weight by animateFloatAsState(
                    targetValue = when (style) {
                        NavBarStyle.ADAPTIVE -> if (selected) 1.42f else 1f
                        NavBarStyle.EXPANDED, NavBarStyle.COMPACT -> 1f
                    },
                    animationSpec = AriaMotion.spatialFast(),
                    label = "navWeight",
                )
                val showLabel = when (style) {
                    NavBarStyle.ADAPTIVE -> selected
                    NavBarStyle.EXPANDED -> true
                    NavBarStyle.COMPACT -> false
                }
                val tabSrc = remember { MutableInteractionSource() }
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.08f else 0.96f,
                    animationSpec = AriaMotion.spatialFast(),
                    label = "navIconScale",
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(weight)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(innerCorner))
                        .background(pillColor)
                        .m3ePressSquish(tabSrc, pressedScale = 0.92f)
                        .clickable(
                            interactionSource = tabSrc,
                            indication = null,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(item.route)
                            },
                        ),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 8.dp),
                    ) {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.label,
                            tint = contentColor,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                        )
                        AnimatedVisibility(
                            visible = showLabel,
                            enter = expandHorizontally(AriaMotion.spatialFast()) + fadeIn(AriaMotion.effects()),
                            exit = shrinkHorizontally(AriaMotion.spatialFast()) + fadeOut(tween(110)),
                        ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = contentColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Bottom chrome gradient scrim fading scrolling content smoothly under floating shapes. */
@Composable
fun FloatingBottomScrim(
    modifier: Modifier = Modifier,
    bottomMarginDp: Int = 10,
    gapDp: Int = 8,
    content: @Composable ColumnScope.() -> Unit,
) {
    val surface = MaterialTheme.colorScheme.surface
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0.0f to surface.copy(alpha = 0f),
                    0.35f to surface.copy(alpha = 0.72f),
                    0.75f to surface.copy(alpha = 0.96f),
                    1.0f to surface,
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(top = 10.dp, bottom = bottomMarginDp.coerceIn(4, 28).dp),
            verticalArrangement = Arrangement.spacedBy(gapDp.coerceIn(2, 20).dp),
            content = content,
        )
    }
}

/** Standard Material 3 Expressive grouped settings card item shape helper. */
fun groupedItemShape(index: Int, count: Int): RoundedCornerShape {
    val outer = 22.dp
    val inner = 6.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

/** Reusable expressive track row used across Home, Search, Album, Playlist, and Library. */
@Composable
fun TrackRow(
    track: MediaMetadata,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isCached: Boolean = false,
    trackNumber: Int? = null,
    showArtwork: Boolean = true,
    onClick: () -> Unit,
    onMoreClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else Color.Transparent,
        animationSpec = AriaMotion.effects(),
        label = "trackBg",
    )
    val rowCorner by animateDpAsState(
        targetValue = if (isCurrent) 20.dp else 14.dp,
        animationSpec = AriaMotion.spatialFast(),
        label = "trackCorner",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(rowCorner))
            .background(bgColor)
            .m3ePressSquish(interactionSource, pressedScale = 0.97f)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(
            visible = isCurrent,
            enter = expandHorizontally(AriaMotion.spatialFast()) + fadeIn(AriaMotion.effects()),
            exit = shrinkHorizontally(AriaMotion.spatialFast()) + fadeOut(tween(110)),
        ) {
            Box(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .width(3.5.dp)
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        if (trackNumber != null && !showArtwork) {
            Box(modifier = Modifier.width(32.dp), contentAlignment = Alignment.Center) {
                if (isCurrent) {
                    NowPlayingBarsGlyph(playing = isPlaying)
                } else {
                    Text(
                        text = trackNumber.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
        } else if (showArtwork) {
            Box(modifier = Modifier.size(52.dp)) {
                ArtImage(
                    url = track.thumbnailUrl,
                    contentDescription = track.title,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxSize(),
                )
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        NowPlayingBarsGlyph(playing = isPlaying, color = Color.White)
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (track.explicit) {
                    Icon(
                        Icons.Rounded.Explicit,
                        contentDescription = "Explicit",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                }
                if (isCached) {
                    Icon(
                        Icons.Rounded.OfflinePin,
                        contentDescription = "Cached",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Text(
                    text = track.artistText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (track.duration > 0) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = track.duration.formatDurationSeconds(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onMoreClick != null) {
            IconButton(onClick = onMoreClick, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Rounded.MoreVert,
                    contentDescription = "More options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun ExpressiveSectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            val actionSrc = remember { MutableInteractionSource() }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                onClick = onAction,
                interactionSource = actionSrc,
                modifier = Modifier.expressivePressScale(0.93f, actionSrc),
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}
