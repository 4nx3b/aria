package com.aria.music.ui.screens.stats

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.aria.music.ui.components.ArtImage
import com.aria.music.ui.components.M3EBadgeIconTile
import com.aria.music.ui.components.M3EShapes
import com.aria.music.ui.motion.AriaSparkBurst
import com.aria.music.ui.motion.m3eFloatIdle
import com.aria.music.ui.motion.m3ePressSquish
import com.aria.music.ui.motion.rememberShouldAnimateFx
import com.aria.music.ui.theme.AriaMotion
import com.aria.music.ui.viewmodel.StatsUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val SLIDE_DURATION_MS = 6_200L
private const val REWIND_SLIDES = 7

/**
 * 2026 YouTube Music Recap-inspired cinematic video-story Rewind dialog.
 * - Auto-advancing 6.2s story reel with smooth multi-segment top bars
 * - Tap left third = back, tap right two-thirds = next, press-and-hold anywhere = pause
 * - Swipeable HorizontalPager with parallax scale, tilt, and depth fade
 * - 7 bespoke keepsake chapters including digital ticket stub, Ken Burns #1 track,
 *   Cookie9Sided Top Fan spotlight, interactive scratch-off trivia, Top 5 countdown,
 *   and shareable 1080x1920 PNG poster export.
 */
@Composable
internal fun Rewind2026StoryDialog(
    state: StatsUiState,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(pageCount = { REWIND_SLIDES })
    var manualPaused by remember { mutableStateOf(false) }
    var holdingPause by remember { mutableStateOf(false) }
    val isPaused = manualPaused || holdingPause
    val slideProgress = remember { Animatable(0f) }

    val chapterPalettes = remember {
        listOf(
            Triple(Color(0xFFFF1744), Color(0xFF4A00E0), Color(0xFF0A0618)), // 0 Opening Title
            Triple(Color(0xFF00E5FF), Color(0xFF1A237E), Color(0xFF050B1C)), // 1 Ticket Stub
            Triple(Color(0xFFFF6D00), Color(0xFFD500F9), Color(0xFF12041A)), // 2 #1 Track
            Triple(Color(0xFF00E676), Color(0xFF006064), Color(0xFF041412)), // 3 #1 Artist
            Triple(Color(0xFFFFD600), Color(0xFFFF1744), Color(0xFF190710)), // 4 Scratch-Off Trivia
            Triple(Color(0xFF651FFF), Color(0xFFFF4081), Color(0xFF0B051A)), // 5 Top 5 Countdown
            Triple(Color(0xFF2979FF), Color(0xFFFF1744), Color(0xFF0A0A14)), // 6 Recap Poster
        )
    }

    val curPalette = chapterPalettes[pager.currentPage.coerceIn(0, chapterPalettes.lastIndex)]
    val accentA by animateColorAsState(curPalette.first, tween(700), label = "rewPalA")
    val accentB by animateColorAsState(curPalette.second, tween(700), label = "rewPalB")
    val bgDeep by animateColorAsState(curPalette.third, tween(700), label = "rewPalDeep")

    val holdScale by animateFloatAsState(
        targetValue = if (holdingPause) 0.975f else 1f,
        animationSpec = AriaMotion.spatialFast(),
        label = "rewHoldScale",
    )

    // Auto-advance timer synced to current slide; resets cleanly on manual swipe/tap
    LaunchedEffect(pager.currentPage) {
        slideProgress.snapTo(0f)
    }
    LaunchedEffect(pager.currentPage, isPaused) {
        if (isPaused || pager.currentPage >= REWIND_SLIDES - 1) return@LaunchedEffect
        val remaining = (1f - slideProgress.value).coerceIn(0f, 1f)
        val ms = (remaining * SLIDE_DURATION_MS).toLong().coerceAtLeast(120L)
        slideProgress.animateTo(1f, tween(durationMillis = ms.toInt(), easing = LinearEasing))
        if (!isPaused && pager.currentPage < REWIND_SLIDES - 1) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            pager.animateScrollToPage(pager.currentPage + 1)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgDeep)
                .graphicsLayer {
                    scaleX = holdScale
                    scaleY = holdScale
                },
        ) {
            RewindKineticVideoBackdrop(
                accentA = accentA,
                accentB = accentB,
                bgDeep = bgDeep,
                active = !isPaused,
                slideSeed = pager.currentPage,
            )

            // Tap left/right navigation + press-and-hold pause beneath interactive elements
            HorizontalPager(
                state = pager,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(pager.currentPage) {
                        detectTapGestures(
                            onPress = {
                                val job = scope.launch {
                                    delay(160L)
                                    holdingPause = true
                                }
                                tryAwaitRelease()
                                job.cancel()
                                holdingPause = false
                            },
                            onTap = { offset ->
                                val isLeft = offset.x < size.width * 0.30f
                                scope.launch {
                                    if (isLeft && pager.currentPage > 0) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        pager.animateScrollToPage(pager.currentPage - 1)
                                    } else if (!isLeft && pager.currentPage < REWIND_SLIDES - 1) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        pager.animateScrollToPage(pager.currentPage + 1)
                                    }
                                }
                            },
                        )
                    },
            ) { page ->
                val pageOffset = (pager.currentPage - page) + pager.currentPageOffsetFraction
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val absOff = abs(pageOffset).coerceIn(0f, 1f)
                            scaleX = 1f - absOff * 0.08f
                            scaleY = 1f - absOff * 0.08f
                            rotationZ = pageOffset * -2.2f
                            alpha = 1f - absOff * 0.35f
                            translationX = pageOffset * 48f
                        }
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(start = 22.dp, end = 22.dp, top = 74.dp, bottom = 30.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val isVisible = pager.currentPage == page
                    when (page) {
                        0 -> RewindChapterOpening(state, isVisible, accentA, accentB)
                        1 -> RewindChapterTicketStub(state, isVisible, accentA, accentB)
                        2 -> RewindChapterTopTrack(state, isVisible, accentA, accentB, !isPaused)
                        3 -> RewindChapterTopArtist(state, isVisible, accentA, accentB, !isPaused)
                        4 -> RewindChapterScratchTrivia(state, isVisible, accentA, accentB)
                        5 -> RewindChapterTopFive(state, isVisible, accentA, accentB)
                        else -> RewindChapterPosterExport(
                            state = state,
                            accentA = accentA,
                            accentB = accentB,
                            onSharePng = {
                                scope.launch {
                                    val file = exportRewind2026PosterPng(context, state)
                                    if (file != null) {
                                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "image/png"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Share Aria Rewind"))
                                    }
                                }
                            },
                        )
                    }
                }
            }

            // Story Reel Top Chrome (multi-segment animated progress bars + pause & close)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    repeat(REWIND_SLIDES) { idx ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.5.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.25f)),
                        ) {
                            val frac = when {
                                idx < pager.currentPage -> 1f
                                idx == pager.currentPage -> slideProgress.value
                                else -> 0f
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(frac.coerceIn(0f, 1f))
                                    .clip(CircleShape)
                                    .background(Color.White),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(M3EShapes.softBurst)
                                .background(accentA),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Color(0xFF0B0A10), modifier = Modifier.size(14.dp))
                        }
                        Text(
                            "ARIA REWIND · 2026",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.6.sp,
                            color = Color.White,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { manualPaused = !manualPaused },
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = if (isPaused) "Resume story" else "Pause story",
                                tint = Color.White,
                            )
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close Rewind", tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}

/** Smooth video-like kinetic backdrop with drifting color fields, rotating polygon layers & bokeh particles. */
@Composable
private fun RewindKineticVideoBackdrop(
    accentA: Color,
    accentB: Color,
    bgDeep: Color,
    active: Boolean,
    slideSeed: Int,
) {
    val animate = rememberShouldAnimateFx(active = active)
    val t = if (animate) {
        rememberInfiniteTransition(label = "rewVideoBg").animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(11_000, easing = LinearEasing)),
            label = "rewVideoT",
        )
    } else null

    val particles = remember(slideSeed) {
        List(20) { i ->
            FloatArray(4) { ch ->
                when (ch) {
                    0 -> ((i * 53 + slideSeed * 19) % 100) / 100f
                    1 -> ((i * 37 + slideSeed * 29) % 100) / 100f
                    2 -> 2.5f + (i % 5) * 1.4f
                    else -> 0.08f + (i % 4) * 0.055f
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val phase = t?.value ?: 0.8f
            val w = size.width
            val h = size.height
            drawRect(color = bgDeep)

            val orb1 = Offset(w * (0.22f + 0.24f * cos(phase)), h * (0.20f + 0.14f * sin(phase)))
            drawCircle(
                brush = Brush.radialGradient(listOf(accentA.copy(alpha = 0.56f), Color.Transparent), orb1, w * 0.92f),
                center = orb1,
                radius = w * 0.92f,
            )

            val orb2 = Offset(w * (0.80f + 0.20f * sin(phase * 0.9f)), h * (0.76f + 0.16f * cos(phase * 0.8f)))
            drawCircle(
                brush = Brush.radialGradient(listOf(accentB.copy(alpha = 0.58f), Color.Transparent), orb2, w * 0.95f),
                center = orb2,
                radius = w * 0.95f,
            )

            // Floating bokeh video dust
            particles.forEachIndexed { idx, p ->
                val px = (p[0] * w + sin(phase + idx) * 26f)
                val py = ((p[1] - (phase / (2f * PI.toFloat())) * 0.25f) % 1f).let { if (it < 0f) it + 1f else it } * h
                drawCircle(
                    color = Color.White.copy(alpha = p[3]),
                    radius = p[2].dp.toPx(),
                    center = Offset(px, py),
                )
            }
        }
    }
}

@Composable
private fun RewindStaggerBlock(
    visible: Boolean,
    delayMs: Int,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        if (visible) {
            progress.snapTo(0f)
            delay(delayMs.toLong())
            progress.animateTo(1f, AriaMotion.spatialDefault())
        } else {
            progress.snapTo(0f)
        }
    }
    Box(
        modifier = Modifier.graphicsLayer {
            alpha = progress.value.coerceIn(0f, 1f)
            translationY = (1f - progress.value) * 44f
            val s = 0.90f + 0.10f * progress.value
            scaleX = s
            scaleY = s
        },
    ) {
        content()
    }
}

@Composable
private fun RewindChapterOpening(
    state: StatsUiState,
    visible: Boolean,
    accentA: Color,
    accentB: Color,
) {
    val totalMin = (state.totalListeningMs / 60_000L).toInt()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        RewindStaggerBlock(visible, 0) {
            Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.16f)) {
                Text(
                    text = "${state.period.label.uppercase()} RECAP",
                    style = MaterialTheme.typography.labelLarge,
                    letterSpacing = 2.sp,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                )
            }
        }
        RewindStaggerBlock(visible, 120) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(168.dp)) {
                Box(
                    modifier = Modifier
                        .size(160.dp)
                        .m3eFloatIdle(amplitudeDp = 6f, periodMs = 2_800)
                        .clip(M3EShapes.softBurst)
                        .background(Brush.linearGradient(listOf(accentA, accentB))),
                )
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .clip(M3EShapes.cookie9)
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "26",
                        fontSize = 48.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0C0A14),
                    )
                }
            }
        }
        RewindStaggerBlock(visible, 220) {
            Text(
                "Your sound,\nreimagined.",
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
        }
        RewindStaggerBlock(visible, 340) {
            Text(
                "$totalMin minutes · ${state.totalPlays} plays · ${state.uniqueArtists} artists",
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = Color.White.copy(alpha = 0.86f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun RewindChapterTicketStub(
    state: StatsUiState,
    visible: Boolean,
    accentA: Color,
    accentB: Color,
) {
    val targetMin = (state.totalListeningMs / 60_000L).toInt()
    val counter = remember { Animatable(0f) }
    LaunchedEffect(visible, targetMin) {
        if (visible) {
            counter.snapTo(0f)
            delay(180L)
            counter.animateTo(targetMin.toFloat(), tween(1_200, easing = FastOutSlowInEasing))
        }
    }
    val avgMin = if (state.totalPlays > 0) String.format(Locale.US, "%.1f", targetMin.toFloat() / state.totalPlays) else "0.0"

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        RewindStaggerBlock(visible, 0) {
            Text("YOUR RHYTHM PASS", style = MaterialTheme.typography.labelLarge, letterSpacing = 2.sp, color = Color.White.copy(alpha = 0.82f))
        }
        RewindStaggerBlock(visible, 120) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(30.dp))
                    .background(Color.White)
                    .padding(horizontal = 24.dp, vertical = 26.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("ARIA ADMIT ONE", style = MaterialTheme.typography.labelSmall, letterSpacing = 1.6.sp, color = Color(0xFF4A4A55), fontWeight = FontWeight.Bold)
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Brush.horizontalGradient(listOf(accentA, accentB)))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(state.period.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                    Column {
                        Text(
                            text = "${counter.value.toInt()}",
                            fontSize = 68.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0D0B14),
                            style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                            lineHeight = 70.sp,
                        )
                        Text("MINUTES PLAYED", style = MaterialTheme.typography.titleSmall, color = accentB, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                    }
                    Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
                        drawLine(
                            color = Color(0xFFD6D6DE),
                            start = Offset(0f, size.height / 2f),
                            end = Offset(size.width, size.height / 2f),
                            strokeWidth = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
                            cap = StrokeCap.Round,
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TicketStatCell("PLAYS", "${state.totalPlays}")
                        TicketStatCell("ARTISTS", "${state.uniqueArtists}")
                        TicketStatCell("HOURS", "${targetMin / 60}h ${targetMin % 60}m")
                    }
                    Text(
                        "Average ${avgMin}m per play — nonstop energy.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF4E4E5A),
                    )
                }
            }
        }
    }
}

@Composable
private fun TicketStatCell(label: String, value: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"), color = Color(0xFF0D0B14), fontWeight = FontWeight.ExtraBold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFF666674), fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RewindChapterTopTrack(
    state: StatsUiState,
    visible: Boolean,
    accentA: Color,
    accentB: Color,
    active: Boolean,
) {
    val top = state.topTracks.firstOrNull()
    val animate = rememberShouldAnimateFx(active = active && visible)
    val kenBurns = if (animate) {
        rememberInfiniteTransition(label = "kbTrack").animateFloat(
            initialValue = 1.0f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(tween(6_000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "kbTrackS",
        )
    } else null

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        RewindStaggerBlock(visible, 0) {
            Text("#1 SONG ON REPEAT", style = MaterialTheme.typography.labelLarge, letterSpacing = 2.sp, color = Color.White.copy(alpha = 0.85f))
        }
        if (top != null) {
            RewindStaggerBlock(visible, 120) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(258.dp)) {
                    Box(
                        modifier = Modifier
                            .size(256.dp)
                            .clip(M3EShapes.softBurst)
                            .background(Brush.linearGradient(listOf(accentA.copy(alpha = 0.45f), accentB.copy(alpha = 0.45f)))),
                    )
                    ArtImage(
                        url = top.thumbnailUrl,
                        contentDescription = top.title,
                        shape = RoundedCornerShape(34.dp),
                        modifier = Modifier
                            .size(226.dp)
                            .graphicsLayer {
                                val s = kenBurns?.value ?: 1f
                                scaleX = s
                                scaleY = s
                            },
                    )
                    Surface(
                        shape = CircleShape,
                        color = accentA,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                    ) {
                        Text(
                            "${top.playCount}x",
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            RewindStaggerBlock(visible, 240) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        top.title,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(top.artistName, style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.82f))
                    Text("${top.totalMs / 60_000L} minutes locked in", style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = accentA)
                }
            }
        }
    }
}

@Composable
private fun RewindChapterTopArtist(
    state: StatsUiState,
    visible: Boolean,
    accentA: Color,
    accentB: Color,
    active: Boolean,
) {
    val top = state.topArtists.firstOrNull()
    val animate = rememberShouldAnimateFx(active = active && visible)
    val rot = if (animate) {
        rememberInfiniteTransition(label = "artistRingRot").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(20_000, easing = LinearEasing)),
            label = "artistRingDeg",
        )
    } else null

    val sharePct = if (top != null && state.totalListeningMs > 0L) {
        ((top.totalMs * 100L) / state.totalListeningMs).coerceIn(1L, 100L)
    } else 0L

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        RewindStaggerBlock(visible, 0) {
            Text("TOP LISTENER SPOTLIGHT", style = MaterialTheme.typography.labelLarge, letterSpacing = 2.sp, color = Color.White.copy(alpha = 0.85f))
        }
        if (top != null) {
            RewindStaggerBlock(visible, 120) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(250.dp)) {
                    Box(
                        modifier = Modifier
                            .size(246.dp)
                            .graphicsLayer { rotationZ = rot?.value ?: 0f }
                            .clip(M3EShapes.verySunny)
                            .background(Brush.sweepGradient(listOf(accentA, accentB, accentA))),
                    )
                    ArtImage(
                        url = top.thumbnailUrl,
                        contentDescription = top.artistName,
                        shape = M3EShapes.cookie9,
                        modifier = Modifier.size(214.dp),
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        modifier = Modifier.align(Alignment.TopStart).padding(4.dp),
                    ) {
                        Text(
                            "TOP FAN",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0A0A10),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            RewindStaggerBlock(visible, 250) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        top.artistName,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        "${top.totalMs / 60_000L} minutes · $sharePct% of your listening",
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = Color.White.copy(alpha = 0.86f),
                    )
                }
            }
        }
    }
}

/** Signature 2026 YouTube Recap interactive scratch-off / tap-to-reveal trivia card. */
@Composable
private fun RewindChapterScratchTrivia(
    state: StatsUiState,
    visible: Boolean,
    accentA: Color,
    accentB: Color,
) {
    val haptic = LocalHapticFeedback.current
    var scratchPct by remember { mutableFloatStateOf(0f) }
    var revealed by remember { mutableStateOf(false) }
    var burstCount by remember { mutableIntStateOf(0) }

    val peakDay = remember(state.dailyStats) { state.dailyStats.maxByOrNull { it.totalMs } }
    val peakDayLabel = remember(peakDay) {
        if (peakDay == null) "Right now"
        else SimpleDateFormat("EEEE, MMM d", Locale.US).format(Date(peakDay.dayKey * 86_400_000L))
    }
    val peakMin = (peakDay?.totalMs ?: 0L) / 60_000L
    val secretTrack = state.topTracks.getOrNull(1) ?: state.topTracks.firstOrNull()

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        RewindStaggerBlock(visible, 0) {
            Text("SECRET TRIVIA REVEAL", style = MaterialTheme.typography.labelLarge, letterSpacing = 2.sp, color = Color.White.copy(alpha = 0.85f))
        }
        RewindStaggerBlock(visible, 120) {
            Text(
                if (revealed) "Your biggest music day!" else "Scratch or tap to reveal\nyour peak day",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
        }
        RewindStaggerBlock(visible, 200) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(30.dp)),
                contentAlignment = Alignment.Center,
            ) {
                // Revealed prize card beneath foil
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(peakDayLabel.uppercase(), style = MaterialTheme.typography.labelLarge, color = accentB, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "$peakMin min",
                        fontSize = 54.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0C0A14),
                        style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                    )
                    Spacer(Modifier.height(10.dp))
                    if (secretTrack != null) {
                        Text(
                            "Runner-up obsession: ${secretTrack.title}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF3E3D4B),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Interactive shimmering foil overlay
                val foilAlpha by animateFloatAsState(
                    targetValue = if (revealed) 0f else (1f - scratchPct * 0.65f).coerceIn(0.2f, 1f),
                    animationSpec = AriaMotion.effects(),
                    label = "foilA",
                )
                if (foilAlpha > 0.02f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = foilAlpha }
                            .background(Brush.linearGradient(listOf(accentA, accentB, Color(0xFFFFEA00))))
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDrag = { _, _ ->
                                        scratchPct = (scratchPct + 0.09f).coerceAtMost(1f)
                                        if (scratchPct > 0.55f && !revealed) {
                                            revealed = true
                                            burstCount++
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                    },
                                )
                            }
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = {
                                        revealed = true
                                        burstCount++
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            M3EBadgeIconTile(
                                icon = Icons.Rounded.TouchApp,
                                shape = M3EShapes.softBurst,
                                containerColor = Color.White.copy(alpha = 0.28f),
                                contentColor = Color.White,
                                size = 66.dp,
                                iconSize = 32.dp,
                                modifier = Modifier.m3eFloatIdle(amplitudeDp = 4f),
                            )
                            Text("TAP OR SCRATCH", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = Color.White, letterSpacing = 1.6.sp)
                        }
                    }
                }
                AriaSparkBurst(trigger = burstCount, color = accentA, modifier = Modifier.size(220.dp))
            }
        }
    }
}

@Composable
private fun RewindChapterTopFive(
    state: StatsUiState,
    visible: Boolean,
    accentA: Color,
    accentB: Color,
) {
    val topFive = state.topTracks.take(5)
    val maxMs = (topFive.maxOfOrNull { it.totalMs } ?: 1L).coerceAtLeast(1L)
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RewindStaggerBlock(visible, 0) {
            Column {
                Text("THE SOUNDTRACK", style = MaterialTheme.typography.labelLarge, letterSpacing = 2.sp, color = Color.White.copy(alpha = 0.78f))
                Text("Your Top 5", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold, color = Color.White)
            }
        }
        Spacer(Modifier.height(4.dp))
        topFive.forEachIndexed { idx, track ->
            RewindStaggerBlock(visible, 100 + idx * 80) {
                val frac = (track.totalMs.toFloat() / maxMs.toFloat()).coerceIn(0.18f, 1f)
                val barAnim = remember { Animatable(0f) }
                LaunchedEffect(visible) {
                    if (visible) {
                        barAnim.snapTo(0f)
                        delay(160L + idx * 80L)
                        barAnim.animateTo(frac, AriaMotion.spatialDefault())
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .drawBehind {
                            drawRect(
                                brush = Brush.horizontalGradient(listOf(accentA.copy(alpha = 0.36f), accentB.copy(alpha = 0.22f))),
                                size = Size(size.width * barAnim.value, size.height),
                            )
                        },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            "#${idx + 1}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.width(30.dp),
                        )
                        ArtImage(track.thumbnailUrl, track.title, shape = RoundedCornerShape(10.dp), modifier = Modifier.size(46.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artistName, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("${track.totalMs / 60_000L}m", style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun RewindChapterPosterExport(
    state: StatsUiState,
    accentA: Color,
    accentB: Color,
    onSharePng: () -> Unit,
) {
    val topSong = state.topTracks.firstOrNull()
    val topArtist = state.topArtists.firstOrNull()
    val totalMin = state.totalListeningMs / 60_000L
    val shareSrc = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = Color(0xFF101018),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(listOf(accentA.copy(alpha = 0.34f), Color(0xFF12121D), accentB.copy(alpha = 0.34f))))
                    .padding(22.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("ARIA REWIND 2026", style = MaterialTheme.typography.labelLarge, letterSpacing = 1.6.sp, color = Color.White, fontWeight = FontWeight.ExtraBold)
                        Text(state.period.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.76f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (topArtist != null) {
                            ArtImage(topArtist.thumbnailUrl, topArtist.artistName, shape = M3EShapes.cookie9, modifier = Modifier.size(74.dp))
                        }
                        if (topSong != null) {
                            ArtImage(topSong.thumbnailUrl, topSong.title, shape = RoundedCornerShape(16.dp), modifier = Modifier.size(74.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("$totalMin", style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"), color = Color.White, fontWeight = FontWeight.ExtraBold)
                            Text("minutes played", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.80f))
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (topSong != null) {
                            Text("#1 Song: ${topSong.title}", style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (topArtist != null) {
                            Text("#1 Artist: ${topArtist.artistName}", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.84f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    // Mini daily rhythm sparkline
                    val spark = state.dailyStats.takeLast(14)
                    if (spark.isNotEmpty()) {
                        val maxMs = (spark.maxOfOrNull { it.totalMs } ?: 1L).coerceAtLeast(1L)
                        Canvas(modifier = Modifier.fillMaxWidth().height(34.dp)) {
                            val gap = 4.dp.toPx()
                            val barW = ((size.width - gap * (spark.size - 1)) / spark.size).coerceAtLeast(4f)
                            spark.forEachIndexed { i, d ->
                                val f = (d.totalMs.toFloat() / maxMs.toFloat()).coerceIn(0.14f, 1f)
                                val h = size.height * f
                                drawRoundRect(
                                    color = accentA,
                                    topLeft = Offset(i * (barW + gap), size.height - h),
                                    size = Size(barW, h),
                                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                                )
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${state.totalPlays} plays", style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = Color.White)
                        Text("${state.uniqueArtists} artists", style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = Color.White)
                    }
                }
            }
        }

        Button(
            onClick = onSharePng,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0C0B14)),
            interactionSource = shareSrc,
            modifier = Modifier.fillMaxWidth().height(54.dp).m3ePressSquish(shareSrc, pressedScale = 0.95f),
        ) {
            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Share 2026 Recap PNG", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        }
    }
}

private suspend fun exportRewind2026PosterPng(
    context: Context,
    state: StatsUiState,
): File? = withContext(Dispatchers.IO) {
    runCatching {
        val w = 1080
        val h = 1920
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(
                    android.graphics.Color.rgb(255, 23, 68),
                    android.graphics.Color.rgb(34, 14, 72),
                    android.graphics.Color.rgb(16, 18, 42),
                ),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(232, 16, 14, 24) }
        c.drawRoundRect(RectF(72f, 200f, w - 72f, h - 220f), 64f, 64f, cardPaint)

        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(255, 92, 138)
            textSize = 40f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.12f
        }
        val heroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 152f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 54f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(210, 255, 255, 255)
            textSize = 40f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val totalMin = state.totalListeningMs / 60_000L
        c.drawText("ARIA REWIND · 2026 (${state.period.label.uppercase()})", 130f, 330f, labelPaint)
        c.drawText("$totalMin", 130f, 520f, heroPaint)
        c.drawText("minutes played · ${state.totalPlays} plays · ${state.uniqueArtists} artists", 130f, 595f, bodyPaint)

        c.drawText("TOP SONGS", 130f, 750f, labelPaint)
        var y = 835f
        state.topTracks.take(5).forEachIndexed { idx, track ->
            c.drawText("${idx + 1}. ${track.title.take(26)}", 130f, y, titlePaint)
            c.drawText("${track.artistName.take(30)} · ${track.totalMs / 60_000L}m", 130f, y + 52f, bodyPaint)
            y += 145f
        }

        state.topArtists.firstOrNull()?.let { a ->
            c.drawText("#1 ARTIST", 130f, 1590f, labelPaint)
            c.drawText("${a.artistName.take(26)} (${a.totalMs / 60_000L}m)", 130f, 1660f, titlePaint)
        }

        val dir = File(context.cacheDir, "rewind_cards").apply { mkdirs() }
        val out = File(dir, "aria-rewind-2026-${System.currentTimeMillis()}.png")
        FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        bmp.recycle()
        out
    }.getOrNull()
}
