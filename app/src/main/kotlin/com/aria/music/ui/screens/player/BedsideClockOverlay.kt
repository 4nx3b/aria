package com.aria.music.ui.screens.player

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aria.music.models.MediaMetadata
import com.aria.music.ui.components.ArtImage
import com.aria.music.ui.components.expressivePressScale
import com.aria.music.ui.motion.AriaAmbientHeaderAura
import com.aria.music.ui.motion.AriaSheenBorder
import com.aria.music.ui.motion.rememberShouldAnimateFx
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * Bedside / Nightstand Clock Player inspired by Sora (`ui/player/bedside`):
 * - Pure black OLED canvas with gentle anti-burn-in drift every 45s
 * - Keeps screen awake while visible, restores on exit
 * - User brightness dimmer slider + quick sleep timer chips
 * - Adapts seamlessly between portrait stack and landscape nightstand split
 */
@Composable
fun BedsideClockOverlay(
    track: MediaMetadata,
    playing: Boolean,
    sleepTimerRemainingMs: Long?,
    sleepAfterTrack: Boolean,
    accentColor: Color,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSetSleepMinutes: (Int) -> Unit,
    onSleepAfterTrack: () -> Unit,
    onCancelSleep: () -> Unit,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    var dimBrightness by remember { mutableFloatStateOf(0.55f) }
    var timeText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    var driftX by remember { mutableFloatStateOf(0f) }
    var driftY by remember { mutableFloatStateOf(0f) }

    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(Unit) {
        val tFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
        var step = 0
        while (true) {
            val now = Date()
            timeText = tFmt.format(now)
            dateText = dFmt.format(now)
            driftX = (cos(step * 0.7) * 10f).toFloat()
            driftY = (sin(step * 0.7) * 14f).toFloat()
            step++
            delay(15_000L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AriaAmbientHeaderAura(
            primaryColor = accentColor.copy(alpha = 0.28f),
            secondaryColor = accentColor.copy(alpha = 0.14f),
            height = 220.dp,
            modifier = Modifier.align(Alignment.TopCenter),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(24.dp),
        ) {
        IconButton(
            onClick = onExit,
            modifier = Modifier.align(Alignment.TopEnd).size(48.dp),
        ) {
            Icon(Icons.Rounded.Close, "Exit bedside clock", tint = Color.White.copy(alpha = 0.6f))
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = dimBrightness.coerceIn(0.18f, 1f)
                    translationX = driftX
                    translationY = driftY
                },
        ) {
            val isWide = maxWidth >= 560.dp
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                ) {
                    ClockColumn(timeText, dateText, sleepTimerRemainingMs, sleepAfterTrack, accentColor, Modifier.weight(1.1f))
                    NowPlayingBedsideTile(
                        track, playing, accentColor, onTogglePlay, onPrevious, onNext,
                        onSetSleepMinutes, onSleepAfterTrack, onCancelSleep, Modifier.weight(1f),
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().padding(top = 48.dp, bottom = 52.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    ClockColumn(timeText, dateText, sleepTimerRemainingMs, sleepAfterTrack, accentColor)
                    NowPlayingBedsideTile(
                        track, playing, accentColor, onTogglePlay, onPrevious, onNext,
                        onSetSleepMinutes, onSleepAfterTrack, onCancelSleep, Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Brightness dimmer bar anchored safely at bottom
        Row(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(18.dp))
            Slider(
                value = dimBrightness,
                onValueChange = { dimBrightness = it },
                valueRange = 0.18f..1.0f,
                modifier = Modifier.weight(1f),
            )
            Text(
                "${(dimBrightness * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = Color.White.copy(alpha = 0.5f),
            )
        }
        }
    }
}

@Composable
private fun ClockColumn(
    timeText: String,
    dateText: String,
    sleepTimerRemainingMs: Long?,
    sleepAfterTrack: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val animate = rememberShouldAnimateFx(active = true)
    val colonAlpha = if (animate) {
        rememberInfiniteTransition(label = "bedColon").animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
            label = "colonA",
        )
    } else null
    val parts = timeText.split(":")
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (parts.size == 2) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = parts[0],
                    fontSize = 84.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-2).sp,
                    color = Color.White.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                )
                Text(
                    text = ":",
                    fontSize = 80.sp,
                    fontWeight = FontWeight.Light,
                    color = accentColor,
                    modifier = Modifier.graphicsLayer { alpha = colonAlpha?.value ?: 0.85f },
                )
                Text(
                    text = parts[1],
                    fontSize = 84.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-2).sp,
                    color = Color.White.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                )
            }
        } else {
            Text(
                text = timeText,
                fontSize = 84.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-2).sp,
                color = Color.White.copy(alpha = 0.92f),
                style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
            )
        }
        Text(
            text = dateText.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            letterSpacing = 2.sp,
            color = accentColor.copy(alpha = 0.85f),
        )
        if (sleepAfterTrack || sleepTimerRemainingMs != null) {
            Spacer(Modifier.height(10.dp))
            Surface(shape = CircleShape, color = accentColor.copy(alpha = 0.18f)) {
                Text(
                    text = if (sleepAfterTrack) "Sleep after song"
                    else sleepTimerRemainingMs?.let { "Sleep in ${(it / 60_000L) + 1}m" }.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun NowPlayingBedsideTile(
    track: MediaMetadata,
    playing: Boolean,
    accentColor: Color,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSetSleepMinutes: (Int) -> Unit,
    onSleepAfterTrack: () -> Unit,
    onCancelSleep: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFF141418),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                AriaSheenBorder(
                    accentColor = accentColor.copy(alpha = 0.6f),
                    cornerRadius = 26.dp,
                    active = playing,
                    modifier = Modifier.matchParentSize(),
                )
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    ArtImage(track.thumbnailUrl, track.title, shape = RoundedCornerShape(14.dp), modifier = Modifier.size(62.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.title, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(track.artistText, color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White.copy(alpha = 0.78f))
                    }
                    Spacer(Modifier.width(12.dp))
                    Surface(shape = CircleShape, color = accentColor.copy(alpha = 0.25f), onClick = onTogglePlay, modifier = Modifier.size(56.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play or pause", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White.copy(alpha = 0.78f))
                    }
                }
            }
            }
        }
        // Quick sleep presets
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 30, 60).forEach { m ->
                Surface(shape = CircleShape, color = Color(0xFF1A1A20), onClick = { onSetSleepMinutes(m) }, modifier = Modifier.expressivePressScale(0.92f)) {
                    Text("${m}m", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f), modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                }
            }
            Surface(shape = CircleShape, color = Color(0xFF1A1A20), onClick = onSleepAfterTrack, modifier = Modifier.expressivePressScale(0.92f)) {
                Text("Song", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f), modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
            }
            Surface(shape = CircleShape, color = Color(0xFF1A1A20), onClick = onCancelSleep, modifier = Modifier.expressivePressScale(0.92f)) {
                Text("Off", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.55f), modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
            }
        }
    }
}
