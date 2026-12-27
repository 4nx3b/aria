package com.aria.music.ui.screens.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2

private enum class IpodShellTheme(
    val label: String,
    val bodyTop: Color,
    val bodyBottom: Color,
    val wheelColor: Color,
    val wheelText: Color,
    val centerColor: Color,
) {
    SILVER("Silver", Color(0xFFE6E8EC), Color(0xFFC5C9D1), Color(0xFFF6F7F9), Color(0xFF6B7079), Color(0xFFDDE0E6)),
    OBSIDIAN("Obsidian", Color(0xFF282A30), Color(0xFF15161A), Color(0xFF1D1F24), Color(0xFFAEB4C0), Color(0xFF2E3138)),
    ROSE("Rose", Color(0xFFE8C8D2), Color(0xFFC89FAE), Color(0xFFF8ECF0), Color(0xFF7B5764), Color(0xFFE0BAC7)),
    CLASSIC_RED("U2", Color(0xFF1F1F22), Color(0xFF111113), Color(0xFFC62828), Color(0xFFFFFFFF), Color(0xFF1A1A1D)),
}

private enum class IpodScreenMode { NOW_PLAYING, UP_NEXT, COVER_FLOW }

/**
 * Retro iPod Classic Click-Wheel Player inspired by Sora (`ui/player/ipod/*`):
 * - Authentic circular drag gesture wheel (atan2 delta tracking + haptic detent ticks)
 * - Switchable brushed-metal chassis finishes (Silver, Obsidian, Rose, U2)
 * - 3 LCD modes cycled via MENU: Now Playing, Up Next Menu, and Cover Flow carousel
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
    val latestScreenMode by rememberUpdatedState(screenMode)
    val latestOnSeek by rememberUpdatedState(onSeek)
    var shell by remember { mutableStateOf(IpodShellTheme.OBSIDIAN) }
    var screenMode by remember { mutableStateOf(IpodScreenMode.NOW_PLAYING) }
    var focusedIndex by remember(currentIndex, queue.size) {
        mutableIntStateOf(currentIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0)))
    }
    var wheelAngleAccum by remember { mutableFloatStateOf(0f) }

    val listState = rememberLazyListState()
    val flowState = rememberLazyListState()

    LaunchedEffect(focusedIndex, screenMode) {
        if (queue.isEmpty()) return@LaunchedEffect
        val clamped = focusedIndex.coerceIn(0, queue.lastIndex)
        if (screenMode == IpodScreenMode.UP_NEXT) {
            listState.animateScrollToItem((clamped - 1).coerceAtLeast(0))
        } else if (screenMode == IpodScreenMode.COVER_FLOW) {
            flowState.animateScrollToItem(clamped)
        }
    }

    fun handleWheelStep(stepDelta: Int) {
        if (stepDelta == 0) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        when (latestScreenMode) {
            IpodScreenMode.NOW_PLAYING -> {
                val dur = latestDurationMs.coerceAtLeast(1L)
                val target = (latestPositionMs + stepDelta * 3_000L).coerceIn(0L, dur)
                latestOnSeek(target)
            }
            IpodScreenMode.UP_NEXT, IpodScreenMode.COVER_FLOW -> {
                val sz = latestQueueSize
                if (sz > 0) {
                    focusedIndex = (focusedIndex + stepDelta).coerceIn(0, sz - 1)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0E))
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        // Top exit & chassis finish switcher
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IpodShellTheme.entries.forEach { t ->
                    Surface(
                        shape = CircleShape,
                        color = if (shell == t) accentColor else Color.White.copy(alpha = 0.12f),
                        onClick = { shell = t },
                    ) {
                        Text(
                            t.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (shell == t) Color.White else Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            IconButton(onClick = onExit, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Exit iPod mode", tint = Color.White)
            }
        }

        // Brushed-metal iPod Classic chassis
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .clip(RoundedCornerShape(36.dp))
                .background(Brush.verticalGradient(listOf(shell.bodyTop, shell.bodyBottom)))
                .border(1.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(36.dp))
                .padding(horizontal = 22.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            // Crisp backlit LCD screen
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.18f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFFF6F7FB), Color(0xFFE3E7F0))))
                    .border(3.dp, Color(0xFF14151A), RoundedCornerShape(14.dp)),
            ) {
                // Status header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color(0xFFECEFF6), Color(0xFFD5DBE8))))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        when (screenMode) {
                            IpodScreenMode.NOW_PLAYING -> "Now Playing"
                            IpodScreenMode.UP_NEXT -> "Up Next"
                            IpodScreenMode.COVER_FLOW -> "Cover Flow"
                        },
                        color = Color(0xFF1A1D24),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (queue.isNotEmpty()) "${currentIndex + 1} of ${queue.size}" else "1 of 1",
                            color = Color(0xFF4F5666),
                            fontSize = 10.sp,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        )
                        Icon(
                            if (playing) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = null,
                            tint = Color(0xFF2860D8),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(10.dp)) {
                    AnimatedContent(
                        targetState = screenMode,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "ipodLcdMode",
                    ) { mode ->
                        when (mode) {
                            IpodScreenMode.NOW_PLAYING -> {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        ArtImage(
                                            url = track.thumbnailUrl,
                                            contentDescription = track.title,
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.size(106.dp),
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                track.title,
                                                color = Color(0xFF111319),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                track.artistText,
                                                color = Color(0xFF434A59),
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            track.album?.title?.takeIf { it.isNotBlank() }?.let { alb ->
                                                Text(
                                                    alb,
                                                    color = Color(0xFF6B7282),
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                    // Glossy blue classic scrubber bar
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        val frac = (positionMs.toFloat() / durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(10.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(Color(0xFFC8CFDD)),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(frac)
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.verticalGradient(listOf(Color(0xFF65A6FF), Color(0xFF1E64DC))),
                                                    ),
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                positionMs.formatDuration(),
                                                color = Color(0xFF282E3A),
                                                fontSize = 11.sp,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            )
                                            Text(
                                                "-${(durationMs - positionMs).coerceAtLeast(0L).formatDuration()}",
                                                color = Color(0xFF555D6E),
                                                fontSize = 11.sp,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            )
                                        }
                                    }
                                }
                            }
                            IpodScreenMode.UP_NEXT -> {
                                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                                    itemsIndexed(queue, key = { idx, m -> "ipod_${idx}_${m.id}" }) { idx, item ->
                                        val focused = idx == focusedIndex
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    if (focused) Brush.verticalGradient(listOf(Color(0xFF4F92FF), Color(0xFF1E62D8)))
                                                    else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent)),
                                                )
                                                .clickable {
                                                    focusedIndex = idx
                                                    onSelectQueueIndex(idx)
                                                    screenMode = IpodScreenMode.NOW_PLAYING
                                                }
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    item.title,
                                                    color = if (focused) Color.White else Color(0xFF181B22),
                                                    fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                                                    fontSize = 12.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    item.artistText,
                                                    color = if (focused) Color.White.copy(alpha = 0.85f) else Color(0xFF5C6372),
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            if (idx == currentIndex) {
                                                Icon(
                                                    Icons.Rounded.PlayArrow,
                                                    contentDescription = null,
                                                    tint = if (focused) Color.White else Color(0xFF1E62D8),
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            IpodScreenMode.COVER_FLOW -> {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    LazyRow(
                                        state = flowState,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth().weight(1f),
                                    ) {
                                        itemsIndexed(queue, key = { idx, m -> "cf_${idx}_${m.id}" }) { idx, item ->
                                            val delta = (idx - focusedIndex).coerceIn(-2, 2)
                                            ArtImage(
                                                url = item.thumbnailUrl,
                                                contentDescription = item.title,
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier
                                                    .size(if (delta == 0) 118.dp else 88.dp)
                                                    .graphicsLayer {
                                                        rotationY = -delta * 26f
                                                        alpha = if (delta == 0) 1f else 0.72f
                                                    }
                                                    .clickable {
                                                        focusedIndex = idx
                                                        onSelectQueueIndex(idx)
                                                    },
                                            )
                                        }
                                    }
                                    val sel = queue.getOrNull(focusedIndex) ?: track
                                    Text(sel.title, color = Color(0xFF14171F), fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(sel.artistText, color = Color(0xFF565E6F), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            // Authentic tactile Click-Wheel
            Box(
                modifier = Modifier
                    .size(236.dp)
                    .clip(CircleShape)
                    .background(shell.wheelColor)
                    .border(1.dp, Color.Black.copy(alpha = 0.14f), CircleShape)
                    .pointerInput(Unit) {
                        var lastAngle: Float? = null
                        detectDragGestures(
                            onDragStart = { offset ->
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                lastAngle = atan2(offset.y - cy, offset.x - cx)
                                wheelAngleAccum = 0f
                            },
                            onDragEnd = {
                                lastAngle = null
                                wheelAngleAccum = 0f
                            },
                            onDragCancel = {
                                lastAngle = null
                                wheelAngleAccum = 0f
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val angle = atan2(change.position.y - cy, change.position.x - cx)
                                val prev = lastAngle
                                lastAngle = angle
                                if (prev != null) {
                                    var delta = angle - prev
                                    if (delta > PI.toFloat()) delta -= (2 * PI).toFloat()
                                    if (delta < -PI.toFloat()) delta += (2 * PI).toFloat()
                                    wheelAngleAccum += delta
                                    val threshold = 0.24f // ~14 degrees per detent tick
                                    if (abs(wheelAngleAccum) >= threshold) {
                                        val steps = (wheelAngleAccum / threshold).toInt()
                                        wheelAngleAccum -= steps * threshold
                                        handleWheelStep(steps)
                                    }
                                }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                // MENU (top)
                Text(
                    "MENU",
                    color = shell.wheelText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 1.sp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 18.dp)
                        .clip(CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            screenMode = when (screenMode) {
                                IpodScreenMode.NOW_PLAYING -> IpodScreenMode.UP_NEXT
                                IpodScreenMode.UP_NEXT -> IpodScreenMode.COVER_FLOW
                                IpodScreenMode.COVER_FLOW -> IpodScreenMode.NOW_PLAYING
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                )
                // PREV (left)
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPrevious()
                    },
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 8.dp).size(48.dp),
                ) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = shell.wheelText, modifier = Modifier.size(28.dp))
                }
                // NEXT (right)
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNext()
                    },
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 8.dp).size(48.dp),
                ) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = shell.wheelText, modifier = Modifier.size(28.dp))
                }
                // PLAY/PAUSE (bottom)
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTogglePlay()
                    },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp).size(48.dp),
                ) {
                    Icon(
                        if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (playing) "Pause" else "Play",
                        tint = shell.wheelText,
                        modifier = Modifier.size(26.dp),
                    )
                }
                // Center Select button
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(shell.centerColor)
                        .border(1.dp, Color.Black.copy(alpha = 0.14f), CircleShape)
                        .pointerInput(screenMode, focusedIndex) {
                            detectTapGestures {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (screenMode == IpodScreenMode.NOW_PLAYING) {
                                    onTogglePlay()
                                } else {
                                    onSelectQueueIndex(focusedIndex)
                                    screenMode = IpodScreenMode.NOW_PLAYING
                                }
                            }
                        },
                )
            }
        }
    }
}
