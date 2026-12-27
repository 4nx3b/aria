package com.aria.music.ui.screens.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aria.music.extensions.formatDuration
import com.aria.music.models.MediaMetadata
import com.aria.music.ui.components.ArtImage
import com.aria.music.ui.motion.AriaAudioAuraRing
import com.aria.music.ui.motion.AriaLiquidRibbonBackdrop
import com.aria.music.ui.motion.AriaSheenBorder
import com.aria.music.ui.theme.AriaMotion
import com.aria.music.ui.theme.ArtworkColors
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private enum class RotaryViewMode(val label: String) {
    DECK("Deck"),
    QUEUE("Queue"),
    GALLERY("Orbit"),
}

/**
 * 100% Original Aria Rotary Deck Player:
 * Keeps tactile rotary-dial scrubbing & queue/cover-flow browsing with an original
 * futuristic frosted-glass orbital console — zero borrowed retro hardware UI.
 */
@Composable
fun IpodPlayerOverlay(
    track: MediaMetadata,
    queue: List<MediaMetadata>,
    currentIndex: Int,
    playing: Boolean,
    positionMsFlow: StateFlow<Long>,
    durationMsFlow: StateFlow<Long>,
    accentColor: Color,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onExit: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val positionMs by positionMsFlow.collectAsState()
    val durationMs by durationMsFlow.collectAsState()
    val latestPositionMs by rememberUpdatedState(positionMs)
    val latestDurationMs by rememberUpdatedState(durationMs)
    val latestQueueSize by rememberUpdatedState(queue.size)
    val latestOnSeek by rememberUpdatedState(onSeek)

    var viewMode by remember { mutableStateOf(RotaryViewMode.DECK) }
    val latestViewMode by rememberUpdatedState(viewMode)
    var focusedIndex by remember(currentIndex, queue.size) {
        mutableIntStateOf(currentIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0)))
    }
    var wheelAngleAccum by remember { mutableFloatStateOf(0f) }
    var dialVisualAngle by remember { mutableFloatStateOf(0f) }
    val animatedDialAngle by animateFloatAsState(dialVisualAngle, AriaMotion.spatialFast(), label = "rotaryDialDeg")

    val listState = rememberLazyListState()
    val galleryState = rememberLazyListState()

    LaunchedEffect(focusedIndex, viewMode) {
        if (queue.isEmpty()) return@LaunchedEffect
        val clamped = focusedIndex.coerceIn(0, queue.lastIndex)
        if (viewMode == RotaryViewMode.QUEUE) {
            listState.animateScrollToItem((clamped - 1).coerceAtLeast(0))
        } else if (viewMode == RotaryViewMode.GALLERY) {
            galleryState.animateScrollToItem(clamped)
        }
    }

    fun handleRotaryStep(stepDelta: Int) {
        if (stepDelta == 0) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        dialVisualAngle += stepDelta * 14f
        when (latestViewMode) {
            RotaryViewMode.DECK -> {
                val dur = latestDurationMs.coerceAtLeast(1L)
                latestOnSeek((latestPositionMs + stepDelta * 3_000L).coerceIn(0L, dur))
            }
            RotaryViewMode.QUEUE, RotaryViewMode.GALLERY -> {
                val sz = latestQueueSize
                if (sz > 0) focusedIndex = (focusedIndex + stepDelta).coerceIn(0, sz - 1)
            }
        }
    }

    val safeDur = durationMs.coerceAtLeast(1L)
    val progress = (positionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
    val deckColors = remember(accentColor) {
        ArtworkColors(
            primary = accentColor,
            secondary = accentColor.copy(alpha = 0.72f),
            tertiary = Color(0xFF7B9CFF),
            deepBackground = Color(0xFF0A0A12),
            midBackground = Color(0xFF17162A),
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AriaLiquidRibbonBackdrop(colors = deckColors, playing = playing)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 22.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top mode selector pills + close
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RotaryViewMode.entries.forEach { m ->
                        val active = viewMode == m
                        Surface(
                            shape = if (active) RoundedCornerShape(12.dp) else CircleShape,
                            color = if (active) accentColor.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f),
                            onClick = { viewMode = m },
                        ) {
                            Text(
                                m.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) Color.White else Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
                IconButton(onClick = onExit, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Close, "Exit rotary deck", tint = Color.White)
                }
            }

            // Frosted Glass Display Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.12f)
                    .clip(RoundedCornerShape(34.dp))
                    .background(Color.White.copy(alpha = 0.06f)),
            ) {
                AriaSheenBorder(accentColor = accentColor, cornerRadius = 34.dp, active = playing)
                AnimatedContent(
                    targetState = viewMode,
                    transitionSpec = {
                        (fadeIn(tween(220)) + scaleIn(initialScale = 0.94f, animationSpec = AriaMotion.spatialFast())) togetherWith
                            (fadeOut(tween(150)) + scaleOut(targetScale = 0.96f))
                    },
                    modifier = Modifier.fillMaxSize().padding(18.dp),
                    label = "rotaryStage",
                ) { mode ->
                    when (mode) {
                        RotaryViewMode.DECK -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                Box(modifier = Modifier.size(168.dp), contentAlignment = Alignment.Center) {
                                    AriaAudioAuraRing(
                                        playing = playing,
                                        primaryColor = accentColor,
                                        secondaryColor = deckColors.tertiary,
                                    )
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val stroke = 5.dp.toPx()
                                        val inset = stroke * 1.4f
                                        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                                        drawArc(
                                            color = Color.White.copy(alpha = 0.14f),
                                            startAngle = -90f,
                                            sweepAngle = 360f,
                                            useCenter = false,
                                            topLeft = Offset(inset, inset),
                                            size = arcSize,
                                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                                        )
                                        drawArc(
                                            brush = Brush.sweepGradient(listOf(accentColor, deckColors.tertiary, accentColor)),
                                            startAngle = -90f,
                                            sweepAngle = progress * 360f,
                                            useCenter = false,
                                            topLeft = Offset(inset, inset),
                                            size = arcSize,
                                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                                        )
                                    }
                                    ArtImage(
                                        url = track.thumbnailUrl,
                                        contentDescription = track.title,
                                        shape = CircleShape,
                                        modifier = Modifier.size(126.dp),
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(track.title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(track.artistText, color = Color.White.copy(alpha = 0.68f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${positionMs.formatDuration()}  /  ${durationMs.formatDuration()}",
                                        color = accentColor,
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        modifier = Modifier.padding(top = 6.dp),
                                    )
                                }
                            }
                        }
                        RotaryViewMode.QUEUE -> {
                            LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                itemsIndexed(queue, key = { i, m -> "rot_${i}_${m.id}" }, contentType = { _, _ -> "q" }) { idx, item ->
                                    val focused = idx == focusedIndex
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (focused) accentColor.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.05f))
                                            .clickable {
                                                focusedIndex = idx
                                                onSelectQueueIndex(idx)
                                                viewMode = RotaryViewMode.DECK
                                            }
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.title, color = Color.White, fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(item.artistText, color = Color.White.copy(alpha = 0.62f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        if (idx == currentIndex) {
                                            Icon(Icons.Rounded.PlayArrow, null, tint = accentColor, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                        RotaryViewMode.GALLERY -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                LazyRow(
                                    state = galleryState,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                ) {
                                    itemsIndexed(queue, key = { i, m -> "orb_${i}_${m.id}" }, contentType = { _, _ -> "g" }) { idx, item ->
                                        val delta = (idx - focusedIndex).coerceIn(-2, 2)
                                        ArtImage(
                                            url = item.thumbnailUrl,
                                            contentDescription = item.title,
                                            shape = RoundedCornerShape(22.dp),
                                            modifier = Modifier
                                                .size(if (delta == 0) 148.dp else 104.dp)
                                                .graphicsLayer {
                                                    rotationY = -delta * 24f
                                                    alpha = if (delta == 0) 1f else 0.58f
                                                    scaleX = if (delta == 0) 1.0f else 0.9f
                                                    scaleY = if (delta == 0) 1.0f else 0.9f
                                                }
                                                .clickable {
                                                    focusedIndex = idx
                                                    onSelectQueueIndex(idx)
                                                },
                                        )
                                    }
                                }
                                val sel = queue.getOrNull(focusedIndex) ?: track
                                Text(sel.title, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(sel.artistText, color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // Original Futuristic Glass Rotary Jog Dial
            Box(
                modifier = Modifier
                    .size(236.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF222136).copy(alpha = 0.92f), Color(0xFF0E0E17).copy(alpha = 0.96f)),
                        ),
                    )
                    .border(1.5.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                    .pointerInput(Unit) {
                        var lastAngle: Float? = null
                        detectDragGestures(
                            onDragStart = { offset ->
                                lastAngle = atan2(offset.y - size.height / 2f, offset.x - size.width / 2f)
                                wheelAngleAccum = 0f
                            },
                            onDragEnd = { lastAngle = null; wheelAngleAccum = 0f },
                            onDragCancel = { lastAngle = null; wheelAngleAccum = 0f },
                            onDrag = { change, _ ->
                                change.consume()
                                val a = atan2(change.position.y - size.height / 2f, change.position.x - size.width / 2f)
                                val prev = lastAngle
                                lastAngle = a
                                if (prev != null) {
                                    var delta = a - prev
                                    if (delta > PI.toFloat()) delta -= (2 * PI).toFloat()
                                    if (delta < -PI.toFloat()) delta += (2 * PI).toFloat()
                                    wheelAngleAccum += delta
                                    val step = 0.24f
                                    if (abs(wheelAngleAccum) >= step) {
                                        val ticks = (wheelAngleAccum / step).toInt()
                                        wheelAngleAccum -= ticks * step
                                        handleRotaryStep(ticks)
                                    }
                                }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                // Luminous rotating tick marks
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                        .graphicsLayer { rotationZ = animatedDialAngle },
                ) {
                    val r = size.minDimension / 2f
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    for (i in 0 until 24) {
                        val a = (i * 15.0 * PI / 180.0).toFloat()
                        val inner = if (i % 6 == 0) r * 0.84f else r * 0.90f
                        drawLine(
                            color = if (i == 0) accentColor else Color.White.copy(alpha = if (i % 6 == 0) 0.48f else 0.16f),
                            start = Offset(cx + cos(a) * inner, cy + sin(a) * inner),
                            end = Offset(cx + cos(a) * r * 0.96f, cy + sin(a) * r * 0.96f),
                            strokeWidth = if (i == 0) 3.dp.toPx() else 1.5.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }

                // Mode cycle (top)
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewMode = when (viewMode) {
                            RotaryViewMode.DECK -> RotaryViewMode.QUEUE
                            RotaryViewMode.QUEUE -> RotaryViewMode.GALLERY
                            RotaryViewMode.GALLERY -> RotaryViewMode.DECK
                        }
                    },
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 18.dp).size(48.dp),
                ) {
                    Icon(Icons.Rounded.Layers, "Cycle mode", tint = Color.White.copy(alpha = 0.82f))
                }
                IconButton(onClick = onPrevious, modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp).size(48.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(28.dp))
                }
                IconButton(onClick = onNext, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp).size(48.dp)) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(28.dp))
                }
                IconButton(onClick = onTogglePlay, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp).size(48.dp)) {
                    Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play or pause", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(28.dp))
                }

                // Glowing Center Select Pad
                Box(
                    modifier = Modifier
                        .size(82.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.22f))
                        .border(1.5.dp, accentColor.copy(alpha = 0.65f), CircleShape)
                        .pointerInput(viewMode, focusedIndex) {
                            detectTapGestures {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (viewMode == RotaryViewMode.DECK) onTogglePlay()
                                else {
                                    onSelectQueueIndex(focusedIndex)
                                    viewMode = RotaryViewMode.DECK
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (viewMode == RotaryViewMode.DECK && playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Select",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
        }
    }
}
