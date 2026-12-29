package com.aria.music.ui.screens.player

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.aria.music.constants.PlayerStyle
import com.aria.music.extensions.formatDuration
import com.aria.music.lyrics.LyricsTransliterator
import com.aria.music.lyrics.LyricsTranslator
import com.aria.music.models.AudioOutputRoute
import com.aria.music.models.LyricsData
import com.aria.music.models.MediaMetadata
import com.aria.music.models.StreamStats
import com.aria.music.nativecore.RustCore
import com.aria.music.ui.components.ArtImage
import com.aria.music.ui.components.M3EBadgeIconTile
import com.aria.music.ui.components.M3EShapes
import com.aria.music.ui.components.groupedItemShape
import com.aria.music.ui.motion.AriaPulseDot
import com.aria.music.ui.motion.AriaRollingText
import com.aria.music.ui.motion.AriaSparkBurst
import com.aria.music.ui.motion.M3EAnimatedCounter
import com.aria.music.ui.motion.M3EAudioReactiveBars
import com.aria.music.ui.motion.M3EAudioReactivePolygonHalo
import com.aria.music.ui.motion.M3ELikedHeartBurst
import com.aria.music.ui.motion.M3EReactivePlaybackRipple
import com.aria.music.ui.motion.m3eFloatIdle
import com.aria.music.ui.motion.m3ePressSquish
import com.aria.music.ui.motion.rememberLiveRustRms
import com.aria.music.ui.motion.rememberShouldAnimateFx
import com.aria.music.ui.theme.AriaMotion
import com.aria.music.ui.theme.ArtworkColors
import com.aria.music.ui.theme.LocalExpressiveMotionEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Redesigned Material 3 Expressive player chrome, artwork stage, lyrics stage, and queue stage.
 * Strictly invoked when `settings.uiPreset == AriaUiPreset.MATERIAL_3_EXPRESSIVE` so future
 * design presets stay completely isolated and free to replace every layout & animation rule.
 */
@Composable
internal fun M3EReactiveBackdropOrbs(
    artworkColors: ArtworkColors,
    playing: Boolean,
    modifier: Modifier = Modifier,
) {
    val animate = rememberShouldAnimateFx(active = playing)
    val rms = rememberLiveRustRms(active = playing)
    val orbit = if (animate) {
        rememberInfiniteTransition(label = "m3ePlayerOrbs").animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing)),
            label = "m3eOrbPhase",
        )
    } else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                val p = orbit?.value ?: 0.7f
                val energy = (rms.value * 1.9f).coerceIn(0f, 1f)
                val w = size.width
                val h = size.height

                val c1 = Offset(w * (0.20f + 0.16f * cos(p)), h * (0.26f + 0.10f * sin(p)))
                val r1 = w * (0.62f + energy * 0.16f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(artworkColors.primary.copy(alpha = 0.16f + energy * 0.12f), Color.Transparent),
                        center = c1,
                        radius = r1,
                    ),
                    center = c1,
                    radius = r1,
                )

                val c2 = Offset(w * (0.82f + 0.12f * sin(p * 0.8f)), h * (0.66f + 0.10f * cos(p * 0.9f)))
                val r2 = w * (0.58f + energy * 0.14f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(artworkColors.tertiary.copy(alpha = 0.14f + energy * 0.10f), Color.Transparent),
                        center = c2,
                        radius = r2,
                    ),
                    center = c2,
                    radius = r2,
                )
            },
    )
}

@Composable
internal fun M3EPlayerTopChrome(
    track: MediaMetadata,
    streamStats: StreamStats?,
    playing: Boolean,
    accentColor: Color,
    moreExpanded: Boolean,
    onDismiss: () -> Unit,
    onOpenSignal: () -> Unit,
    onOpenMore: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val handleW by animateDpAsState(
        targetValue = if (playing) 48.dp else 34.dp,
        animationSpec = AriaMotion.spatialDefault(),
        label = "m3eHandleW",
    )
    val moreRot by animateFloatAsState(
        targetValue = if (moreExpanded) 90f else 0f,
        animationSpec = AriaMotion.spatialFast(),
        label = "m3eMoreRot",
    )
    val dismissSrc = remember { MutableInteractionSource() }
    val moreSrc = remember { MutableInteractionSource() }
    val pillSrc = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .width(handleW)
                .height(4.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.28f)),
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.10f),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDismiss()
                },
                interactionSource = dismissSrc,
                modifier = Modifier.size(48.dp).m3ePressSquish(dismissSrc, pressedScale = 0.88f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Collapse player",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.08f),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenSignal()
                },
                interactionSource = pillSrc,
                modifier = Modifier.weight(1f).height(46.dp).m3ePressSquish(pillSrc, pressedScale = 0.96f),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    AnimatedVisibility(visible = playing) {
                        M3EAudioReactiveBars(
                            playing = playing,
                            color = accentColor,
                            barCount = 3,
                            width = 12.dp,
                            height = 12.dp,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f, fill = false)) {
                        AriaRollingText(
                            text = track.album?.title ?: "NOW PLAYING",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.86f),
                        )
                        if (streamStats != null) {
                            Text(
                                text = streamStats.shortBadge,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontFeatureSettings = "tnum"),
                                color = accentColor.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.10f),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenMore()
                },
                interactionSource = moreSrc,
                modifier = Modifier.size(48.dp).m3ePressSquish(moreSrc, pressedScale = 0.88f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.MoreHoriz,
                        contentDescription = "More player options",
                        tint = Color.White,
                        modifier = Modifier
                            .size(24.dp)
                            .graphicsLayer { rotationZ = moreRot },
                    )
                }
            }
        }
    }
}

@Composable
internal fun M3EArtworkStage(
    track: MediaMetadata,
    playing: Boolean,
    isLiked: Boolean,
    playerStyle: PlayerStyle,
    baseArtRadiusDp: Int,
    artworkScalePct: Int,
    canvasMotionEnabled: Boolean,
    showHeartBurst: Boolean,
    artworkColors: ArtworkColors,
    onSwipeNext: () -> Unit,
    onSwipePrev: () -> Unit,
    onDoubleTapLike: () -> Unit,
) {
    val motionEnabled = LocalExpressiveMotionEnabled.current
    val haptic = LocalHapticFeedback.current
    val liveRms = rememberLiveRustRms(active = playing)
    val userScale = artworkScalePct.coerceIn(65, 110) / 100f

    val artScale by animateFloatAsState(
        targetValue = if (playing || !motionEnabled) 1.0f else 0.90f,
        animationSpec = AriaMotion.spatialDefault(),
        label = "m3eArtScale",
    )
    val artCorner by animateDpAsState(
        targetValue = if (playing) baseArtRadiusDp.dp else (baseArtRadiusDp + 10).coerceAtMost(46).dp,
        animationSpec = AriaMotion.spatialDefault(),
        label = "m3eArtCorner",
    )
    var dragX by remember { mutableFloatStateOf(0f) }
    var detentFired by remember { mutableStateOf(false) }
    val animDragX by animateFloatAsState(dragX, AriaMotion.spatialFast(), label = "m3eArtDragX")

    val burstScale = remember { Animatable(0f) }
    val burstAlpha = remember { Animatable(0f) }
    var artBurstTrigger by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        // Organic rotating MaterialShapes halo hugging the artwork silhouette
        M3EAudioReactivePolygonHalo(
            shape = M3EShapes.cookie9,
            color = artworkColors.primary,
            playing = playing,
            baseScale = 0.96f * userScale,
            pulseStrength = 0.16f,
            rotationPeriodMs = 28_000,
            modifier = Modifier.size((340f * userScale).dp),
        )
        M3EAudioReactivePolygonHalo(
            shape = M3EShapes.softBurst,
            color = artworkColors.tertiary,
            playing = playing,
            baseScale = 0.88f * userScale,
            pulseStrength = 0.12f,
            rotationPeriodMs = 21_000,
            modifier = Modifier.size((318f * userScale).dp),
        )

        // Directional skip cue pills fade in smoothly when swiping artwork toward threshold
        val prevCueAlpha by animateFloatAsState(
            targetValue = (dragX / 140f).coerceIn(0f, 1f),
            animationSpec = AriaMotion.effects(),
            label = "prevCueA",
        )
        val nextCueAlpha by animateFloatAsState(
            targetValue = (-dragX / 140f).coerceIn(0f, 1f),
            animationSpec = AriaMotion.effects(),
            label = "nextCueA",
        )
        if (prevCueAlpha > 0.04f) {
            Surface(
                shape = CircleShape,
                color = artworkColors.primary.copy(alpha = 0.28f * prevCueAlpha),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
                    .size(44.dp)
                    .graphicsLayer {
                        alpha = prevCueAlpha
                        scaleX = 0.82f + 0.24f * prevCueAlpha
                        scaleY = 0.82f + 0.24f * prevCueAlpha
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = null, tint = Color.White)
                }
            }
        }
        if (nextCueAlpha > 0.04f) {
            Surface(
                shape = CircleShape,
                color = artworkColors.primary.copy(alpha = 0.28f * nextCueAlpha),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .size(44.dp)
                    .graphicsLayer {
                        alpha = nextCueAlpha
                        scaleX = 0.82f + 0.24f * nextCueAlpha
                        scaleY = 0.82f + 0.24f * nextCueAlpha
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = Color.White)
                }
            }
        }

        Box(
            modifier = Modifier
                .graphicsLayer {
                    val bassPulse = if (playing && motionEnabled) (liveRms.value * 0.052f).coerceIn(0f, 0.036f) else 0f
                    val s = artScale + bassPulse
                    translationX = animDragX
                    scaleX = s
                    scaleY = s
                    rotationZ = animDragX * 0.024f
                    alpha = (1f - (abs(animDragX) / 480f)).coerceIn(0.62f, 1f)
                }
                .pointerInput(track.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            when {
                                dragX < -140f -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSwipeNext()
                                }
                                dragX > 140f -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSwipePrev()
                                }
                            }
                            dragX = 0f
                            detentFired = false
                        },
                        onDragCancel = {
                            dragX = 0f
                            detentFired = false
                        },
                        onHorizontalDrag = { _, delta ->
                            val next = (dragX + delta * 0.72f).coerceIn(-220f, 220f)
                            val crossed = abs(next) >= 140f
                            if (crossed && !detentFired) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                detentFired = true
                            } else if (!crossed && detentFired) {
                                detentFired = false
                            }
                            dragX = next
                        },
                    )
                }
                .pointerInput(track.id, isLiked, showHeartBurst) {
                    detectTapGestures(
                        onDoubleTap = {
                            onDoubleTapLike()
                            if (showHeartBurst) {
                                artBurstTrigger++
                                scope.launch {
                                    burstScale.snapTo(0.35f)
                                    burstAlpha.snapTo(0.96f)
                                    launch { burstScale.animateTo(1.32f, AriaMotion.spatialFast()) }
                                    delay(260L)
                                    burstAlpha.animateTo(0f, tween(250))
                                }
                            }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            StyledArtworkFrame(
                track = track,
                playerStyle = playerStyle,
                canvasMotionEnabled = canvasMotionEnabled,
                playing = playing,
                artCorner = artCorner,
                artworkColors = artworkColors,
                artworkScalePct = artworkScalePct,
            )
            AriaSparkBurst(
                trigger = artBurstTrigger,
                color = artworkColors.primary,
                modifier = Modifier.align(Alignment.Center).size(180.dp),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(92.dp)
                    .graphicsLayer {
                        scaleX = burstScale.value
                        scaleY = burstScale.value
                        alpha = burstAlpha.value
                    }
                    .clip(M3EShapes.heart)
                    .background(artworkColors.primary),
            )
        }
    }
}

@Composable
internal fun M3EMetadataDeck(
    track: MediaMetadata,
    isLiked: Boolean,
    playing: Boolean,
    accent: Color,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onToggleLike: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnimatedContent(
                targetState = track.id to (track.title to track.artistText),
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInVertically(AriaMotion.spatialFast()) { it / 2 }) togetherWith
                        (fadeOut(tween(130)) + slideOutVertically(AriaMotion.spatialFast()) { -it / 2 })
                },
                modifier = Modifier.weight(1f),
                label = "m3eTitleSwap",
            ) { (_, meta) ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = meta.first,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        modifier = Modifier
                            .basicMarquee()
                            .clickable(enabled = track.album != null) { track.album?.id?.let(onOpenAlbum) },
                    )
                    Text(
                        text = meta.second,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(enabled = track.primaryArtistId != null) {
                            track.primaryArtistId?.let(onOpenArtist)
                        },
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = if (isLiked) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f),
            ) {
                M3ELikedHeartBurst(
                    liked = isLiked,
                    accentColor = accent,
                    onToggle = onToggleLike,
                )
            }
        }

        // Ultra-sleek subtle live Rust FFT ribbon hovering gently above the seek track
        AnimatedVisibility(
            visible = playing,
            enter = expandVertically(AriaMotion.spatialFast()) + fadeIn(AriaMotion.effects()),
            exit = shrinkVertically(AriaMotion.spatialFast()) + fadeOut(tween(140)),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                M3EAudioReactiveBars(
                    playing = playing,
                    color = accent.copy(alpha = 0.45f),
                    barCount = 14,
                    width = 128.dp,
                    height = 10.dp,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun M3EConnectedTransportDeck(
    playing: Boolean,
    buffering: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    accentColor: Color,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val motion = LocalExpressiveMotionEnabled.current

    val prevSrc = remember { MutableInteractionSource() }
    val playSrc = remember { MutableInteractionSource() }
    val nextSrc = remember { MutableInteractionSource() }
    val shuffleSrc = remember { MutableInteractionSource() }
    val repeatSrc = remember { MutableInteractionSource() }

    val prevPressed by prevSrc.collectIsPressedAsState()
    val playPressed by playSrc.collectIsPressedAsState()
    val nextPressed by nextSrc.collectIsPressedAsState()

    var shuffleRotTarget by remember { mutableFloatStateOf(0f) }
    var repeatRotTarget by remember { mutableFloatStateOf(0f) }
    val shuffleRot by animateFloatAsState(shuffleRotTarget, AriaMotion.spatialDefault(), label = "m3eShufRot")
    val repeatRot by animateFloatAsState(repeatRotTarget, AriaMotion.spatialDefault(), label = "m3eRepRot")

    val prevWeight by animateFloatAsState(
        targetValue = if (!motion) 1f else when {
            prevPressed -> 1.32f
            playPressed -> 0.85f
            else -> 1f
        },
        animationSpec = AriaMotion.spatialFast(),
        label = "m3ePrevW",
    )
    val playWeight by animateFloatAsState(
        targetValue = if (!motion) 1.62f else when {
            playPressed -> 1.92f
            prevPressed || nextPressed -> 1.38f
            else -> 1.62f
        },
        animationSpec = AriaMotion.spatialFast(),
        label = "m3ePlayW",
    )
    val nextWeight by animateFloatAsState(
        targetValue = if (!motion) 1f else when {
            nextPressed -> 1.32f
            playPressed -> 0.85f
            else -> 1f
        },
        animationSpec = AriaMotion.spatialFast(),
        label = "m3eNextW",
    )
    val playCorner by animateDpAsState(
        targetValue = if (playing) 24.dp else 40.dp,
        animationSpec = AriaMotion.spatialDefault(),
        label = "m3ePlayCorner",
    )
    val sideCornerPrev by animateDpAsState(
        targetValue = if (prevPressed) 16.dp else 36.dp,
        animationSpec = AriaMotion.spatialFast(),
        label = "m3eSidePrevC",
    )
    val sideCornerNext by animateDpAsState(
        targetValue = if (nextPressed) 16.dp else 36.dp,
        animationSpec = AriaMotion.spatialFast(),
        label = "m3eSideNextC",
    )
    val shufflePillW by animateDpAsState(if (shuffleEnabled) 14.dp else 0.dp, AriaMotion.spatialFast(), label = "shufPillW")
    val repeatPillW by animateDpAsState(if (repeatMode != Player.REPEAT_MODE_OFF) 14.dp else 0.dp, AriaMotion.spatialFast(), label = "repPillW")

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                shape = if (shuffleEnabled) M3EShapes.cookie4 else CircleShape,
                color = if (shuffleEnabled) accentColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    shuffleRotTarget += 180f
                    onToggleShuffle()
                },
                interactionSource = shuffleSrc,
                modifier = Modifier.size(48.dp).m3ePressSquish(shuffleSrc, pressedScale = 0.86f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (shuffleEnabled) accentColor else Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(21.dp).graphicsLayer { rotationZ = shuffleRot },
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Box(Modifier.width(shufflePillW).height(3.dp).clip(CircleShape).background(accentColor))
        }

        Box(
            modifier = Modifier.weight(1f).height(84.dp),
            contentAlignment = Alignment.Center,
        ) {
            M3EReactivePlaybackRipple(
                playing = playing,
                color = accentColor,
                modifier = Modifier.size(104.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().height(76.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(sideCornerPrev),
                    color = Color.White.copy(alpha = 0.13f),
                    contentColor = Color.White,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPrevious()
                    },
                    interactionSource = prevSrc,
                    modifier = Modifier.weight(prevWeight).fillMaxHeight().m3ePressSquish(prevSrc, pressedScale = 0.93f),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(34.dp))
                    }
                }
                Surface(
                    shape = RoundedCornerShape(playCorner),
                    color = accentColor,
                    contentColor = Color(0xFF0D0C10),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onTogglePlay()
                    },
                    interactionSource = playSrc,
                    modifier = Modifier.weight(playWeight).fillMaxHeight().m3ePressSquish(playSrc, pressedScale = 0.92f),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (buffering) {
                            LoadingIndicator(color = Color(0xFF0D0C10), modifier = Modifier.size(38.dp))
                        } else {
                            AnimatedContent(
                                targetState = playing,
                                transitionSpec = {
                                    (fadeIn(tween(150)) + scaleIn(initialScale = 0.65f, animationSpec = AriaMotion.spatialFast())) togetherWith
                                        (fadeOut(tween(100)) + scaleOut(targetScale = 0.65f))
                                },
                                label = "m3ePlaySwap",
                            ) { isPlaying ->
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    modifier = Modifier.size(42.dp),
                                )
                            }
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(sideCornerNext),
                    color = Color.White.copy(alpha = 0.13f),
                    contentColor = Color.White,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNext()
                    },
                    interactionSource = nextSrc,
                    modifier = Modifier.weight(nextWeight).fillMaxHeight().m3ePressSquish(nextSrc, pressedScale = 0.93f),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next", modifier = Modifier.size(34.dp))
                    }
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                shape = if (repeatMode != Player.REPEAT_MODE_OFF) M3EShapes.cookie4 else CircleShape,
                color = if (repeatMode != Player.REPEAT_MODE_OFF) accentColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    repeatRotTarget += 360f
                    onCycleRepeat()
                },
                interactionSource = repeatSrc,
                modifier = Modifier.size(48.dp).m3ePressSquish(repeatSrc, pressedScale = 0.86f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AnimatedContent(
                        targetState = repeatMode == Player.REPEAT_MODE_ONE,
                        transitionSpec = { (scaleIn(initialScale = 0.6f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.6f) + fadeOut()) },
                        label = "m3eRepIcon",
                    ) { isOne ->
                        Icon(
                            imageVector = if (isOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = "Repeat",
                            tint = if (repeatMode != Player.REPEAT_MODE_OFF) accentColor else Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(21.dp).graphicsLayer { rotationZ = repeatRot },
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Box(Modifier.width(repeatPillW).height(3.dp).clip(CircleShape).background(accentColor))
        }
    }
}

@Composable
internal fun M3EBottomDock(
    lyricsSelected: Boolean,
    queueSelected: Boolean,
    queueCount: Int,
    route: AudioOutputRoute,
    sleepTimerRemainingMs: Long?,
    sleepAfterTrack: Boolean,
    playbackSpeed: Float,
    eqEnabled: Boolean,
    playing: Boolean,
    showRoutePill: Boolean,
    accentColor: Color,
    onToggleLyrics: () -> Unit,
    onToggleQueue: () -> Unit,
    onOpenStatusAction: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val statusText = when {
        sleepAfterTrack -> "After song"
        sleepTimerRemainingMs != null -> "${(sleepTimerRemainingMs / 60_000L) + 1}m timer"
        playbackSpeed != 1f -> "${String.format(java.util.Locale.US, "%.2f", playbackSpeed).trimEnd('0').trimEnd('.')}x"
        else -> route.label
    }
    val statusIcon = when {
        sleepAfterTrack || sleepTimerRemainingMs != null -> Icons.Rounded.Bedtime
        playbackSpeed != 1f -> Icons.Rounded.Speed
        route.isUsb -> Icons.Rounded.Usb
        route.isBluetooth -> Icons.Rounded.BluetoothAudio
        route.isWired -> Icons.Rounded.Headphones
        else -> Icons.Rounded.Speaker
    }

    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.08f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            M3EDockTabButton(
                icon = Icons.Rounded.Lyrics,
                contentDescription = "Lyrics",
                selected = lyricsSelected,
                badgeCount = 0,
                accentColor = accentColor,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleLyrics()
                },
            )

            if (showRoutePill) {
                val chipSrc = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .m3ePressSquish(chipSrc, pressedScale = 0.94f)
                        .clickable(interactionSource = chipSrc, indication = null, onClick = onOpenStatusAction)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Icon(statusIcon, contentDescription = null, tint = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(16.dp))
                    AriaRollingText(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.84f),
                    )
                    if (RustCore.isAvailable && eqEnabled) {
                        AriaPulseDot(color = accentColor, active = playing, dotSize = 5.dp)
                    }
                }
            }

            M3EDockTabButton(
                icon = Icons.Rounded.QueueMusic,
                contentDescription = "Queue",
                selected = queueSelected,
                badgeCount = queueCount,
                accentColor = accentColor,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleQueue()
                },
            )
        }
    }
}

@Composable
private fun M3EDockTabButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    badgeCount: Int,
    accentColor: Color,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(if (selected) accentColor.copy(alpha = 0.24f) else Color.Transparent, AriaMotion.effects(), label = "dockBg")
    val fg by animateColorAsState(if (selected) accentColor else Color.White.copy(alpha = 0.74f), AriaMotion.effects(), label = "dockFg")
    val scale by animateFloatAsState(if (selected) 1.12f else 0.96f, AriaMotion.spatialFast(), label = "dockScale")
    val tilt by animateFloatAsState(if (selected) -6f else 0f, AriaMotion.spatialFast(), label = "dockTilt")
    val src = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .size(width = 58.dp, height = 46.dp)
            .clip(if (selected) M3EShapes.cookie4 else CircleShape)
            .background(bg)
            .m3ePressSquish(src, pressedScale = 0.88f)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    rotationZ = tilt
                },
        )
        if (badgeCount > 0 && !selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 9.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accentColor),
            )
        }
    }
}

/**
 * Redesigned, airy, kinetic Material 3 Expressive Lyrics Stage:
 * - Quiet source pill + single grouped `MoreHoriz` sheet trigger
 * - Audio-reactive radial glow + left accent rail pill on active line
 * - Crisp word-by-word karaoke sweep + live Rust RMS instrumental visualizer
 * - `BlendMode.DstIn` edge fade + floating recenter pill with `MyLocation`
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun M3ELyricsStage(
    track: MediaMetadata,
    lyrics: LyricsData?,
    loading: Boolean,
    translatedLines: List<String>?,
    translating: Boolean,
    romanizeEnabled: Boolean,
    positionMsFlow: StateFlow<Long>,
    syncOffsetMs: Long,
    fontScale: Float,
    wordSweepEnabled: Boolean,
    playing: Boolean,
    accentColor: Color,
    selectingForShare: Boolean,
    selectedLines: MutableList<String>,
    onToggleSelectMode: () -> Unit,
    onToggleRomanize: () -> Unit,
    onTranslate: () -> Unit,
    onExportLrc: (String, String) -> Unit,
    onExportTxt: (String, String) -> Unit,
    onOpenShareCard: () -> Unit,
    onOpenOffsetDialog: () -> Unit,
    onOpenManualSearch: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onRefresh: () -> Unit,
    centered: Boolean = false,
    inactiveBlur: Boolean = false,
    lineSpacingScale: Float = 1.25f,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val rawPosMs by positionMsFlow.collectAsState()
    val positionMs = rawPosMs + syncOffsetMs
    val listState = rememberLazyListState()
    val liveRms = rememberLiveRustRms(active = playing)
    var showOptionsSheet by remember { mutableStateOf(false) }

    val activeIdx = remember(lyrics, positionMs) {
        if (lyrics == null || !lyrics.synced) -1
        else lyrics.lines.indexOfLast { it.startMs <= positionMs + 120L }
    }
    val progressFrac = if (lyrics != null && lyrics.synced && lyrics.lines.isNotEmpty() && activeIdx >= 0) {
        (activeIdx + 1).toFloat() / lyrics.lines.size.toFloat()
    } else 0f
    val animProgress by animateFloatAsState(progressFrac, AriaMotion.effects(), label = "lyricProg")

    val showRecenter by remember(lyrics, activeIdx, selectingForShare) {
        derivedStateOf {
            if (lyrics == null || !lyrics.synced || activeIdx < 0 || selectingForShare) false
            else {
                val visible = listState.layoutInfo.visibleItemsInfo
                visible.isNotEmpty() && visible.none { it.index == activeIdx }
            }
        }
    }

    val edgeFadeBrush = remember {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.10f to Color.Black,
            0.88f to Color.Black,
            1.0f to Color.Transparent,
        )
    }

    LaunchedEffect(activeIdx, selectingForShare) {
        if (activeIdx >= 0 && !selectingForShare && !listState.isScrollInProgress) {
            listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Minimal floating header: provider pill + single options trigger
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val srcPill = remember { MutableInteractionSource() }
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.09f),
                onClick = onOpenManualSearch,
                interactionSource = srcPill,
                modifier = Modifier.m3ePressSquish(srcPill, pressedScale = 0.94f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    if (lyrics?.synced == true) {
                        AriaPulseDot(color = accentColor, active = playing, dotSize = 5.dp)
                    }
                    Text(
                        text = lyrics?.provider?.displayName ?: "Lyrics",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (syncOffsetMs != 0L) {
                        Text(
                            text = String.format("%+.1fs", syncOffsetMs / 1000.0),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = accentColor,
                            maxLines = 1,
                        )
                    }
                }
            }

            if (selectingForShare) {
                val doneSrc = remember { MutableInteractionSource() }
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.24f),
                    onClick = onToggleSelectMode,
                    interactionSource = doneSrc,
                    modifier = Modifier.m3ePressSquish(doneSrc, pressedScale = 0.92f),
                ) {
                    Text(
                        "Done",
                        color = accentColor,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            } else {
                val moreSrc = remember { MutableInteractionSource() }
                IconButton(
                    onClick = { showOptionsSheet = true },
                    interactionSource = moreSrc,
                    modifier = Modifier.size(48.dp).m3ePressSquish(moreSrc, pressedScale = 0.86f),
                ) {
                    Icon(
                        Icons.Rounded.MoreHoriz,
                        contentDescription = "Lyrics options",
                        tint = Color.White.copy(alpha = 0.86f),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        // Ultra-slim song lyric progress hairline
        if (lyrics?.synced == true) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animProgress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.72f)),
                )
            }
            Spacer(Modifier.height(6.dp))
        }

        AnimatedVisibility(
            visible = selectingForShare && selectedLines.isNotEmpty(),
            enter = expandVertically(AriaMotion.spatialFast()) + fadeIn(),
            exit = shrinkVertically(AriaMotion.spatialFast()) + fadeOut(),
        ) {
            val shareSrc = remember { MutableInteractionSource() }
            Button(
                onClick = onOpenShareCard,
                shape = CircleShape,
                interactionSource = shareSrc,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).m3ePressSquish(shareSrc, pressedScale = 0.96f),
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Create lyric card (${selectedLines.size}/5)")
            }
        }

        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ContainedLoadingIndicator()
            }
            lyrics == null || lyrics.lines.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    M3EBadgeIconTile(
                        icon = Icons.Rounded.Lyrics,
                        shape = M3EShapes.cookie6,
                        containerColor = accentColor.copy(alpha = 0.18f),
                        contentColor = accentColor,
                        size = 58.dp,
                        iconSize = 26.dp,
                        modifier = Modifier.m3eFloatIdle(amplitudeDp = 3.5f),
                    )
                    Text("No lyrics found", color = Color.White.copy(alpha = 0.86f), style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = onOpenManualSearch) { Text("Search manually", color = accentColor) }
                        TextButton(onClick = onRefresh) { Text("Retry", color = Color.White.copy(alpha = 0.72f)) }
                    }
                }
            }
            else -> Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            drawRect(brush = edgeFadeBrush, blendMode = BlendMode.DstIn)
                        },
                    contentPadding = PaddingValues(top = 52.dp, bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy((22f * (lineSpacingScale / 1.25f)).dp),
                ) {
                    itemsIndexed(
                        items = lyrics.lines,
                        key = { idx, line -> "${idx}_${line.startMs}" },
                        contentType = { _, line -> if (line.isInstrumental) "gap" else "lyric" },
                    ) { idx, line ->
                        val isActive = idx == activeIdx
                        val dist = if (activeIdx >= 0) abs(idx - activeIdx) else 0
                        val isSelected = line.text in selectedLines
                        val alpha by animateFloatAsState(
                            targetValue = when {
                                selectingForShare -> if (isSelected) 1f else 0.36f
                                !lyrics.synced -> 0.90f
                                isActive -> 1f
                                dist == 1 -> 0.50f
                                dist == 2 -> 0.28f
                                else -> 0.16f
                            },
                            animationSpec = AriaMotion.effects(),
                            label = "m3eLyricA",
                        )
                        val scale by animateFloatAsState(
                            targetValue = if (isActive && !selectingForShare) 1.05f else 0.96f,
                            animationSpec = AriaMotion.spatialFast(),
                            label = "m3eLyricS",
                        )
                        val railH by animateDpAsState(
                            targetValue = if (isActive && !selectingForShare && !centered) 26.dp else 0.dp,
                            animationSpec = AriaMotion.spatialFast(),
                            label = "m3eLyricRail",
                        )

                        if (line.isInstrumental) {
                            if (isActive) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                    contentAlignment = if (centered) Alignment.Center else Alignment.CenterStart,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        M3EBadgeIconTile(
                                            icon = Icons.Rounded.GraphicEq,
                                            shape = M3EShapes.flower,
                                            containerColor = accentColor.copy(alpha = 0.22f),
                                            contentColor = accentColor,
                                            size = 34.dp,
                                            iconSize = 18.dp,
                                            modifier = Modifier.graphicsLayer {
                                                val s = 0.92f + (liveRms.value * 0.25f).coerceIn(0f, 0.22f)
                                                scaleX = s
                                                scaleY = s
                                            },
                                        )
                                        M3EAudioReactiveBars(
                                            playing = playing,
                                            color = accentColor,
                                            barCount = 5,
                                            width = 36.dp,
                                            height = 18.dp,
                                        )
                                    }
                                }
                            }
                        } else {
                            val lineSrc = remember { MutableInteractionSource() }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .drawBehind {
                                        if (isActive && !selectingForShare) {
                                            val glow = (0.14f + liveRms.value * 0.22f).coerceIn(0f, 0.28f)
                                            drawRect(
                                                brush = Brush.horizontalGradient(
                                                    listOf(accentColor.copy(alpha = glow), Color.Transparent),
                                                ),
                                            )
                                        }
                                    }
                                    .background(if (isSelected) accentColor.copy(alpha = 0.24f) else Color.Transparent)
                                    .m3ePressSquish(lineSrc, pressedScale = 0.97f)
                                    .clickable(interactionSource = lineSrc, indication = null) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (selectingForShare) {
                                            if (isSelected) selectedLines.remove(line.text)
                                            else if (selectedLines.size < 5) selectedLines.add(line.text)
                                        } else if (lyrics.synced) {
                                            onSeekTo(line.startMs)
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (!centered && railH > 0.dp) {
                                    Box(
                                        modifier = Modifier
                                            .padding(end = 10.dp)
                                            .width(3.5.dp)
                                            .height(railH)
                                            .clip(CircleShape)
                                            .background(accentColor),
                                    )
                                }
                                val fontSize = (28f * fontScale).sp
                                val lineHeight = (36f * fontScale).sp
                                val romanized = remember(line.text, romanizeEnabled) {
                                    if (romanizeEnabled) LyricsTransliterator.romanize(line.text) else null
                                }
                                val translated = translatedLines?.getOrNull(idx)?.takeIf { it.isNotBlank() && it != line.text }
                                Column(
                                    horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
                                    modifier = Modifier
                                        .weight(1f)
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                            transformOrigin = TransformOrigin(if (centered) 0.5f else 0f, 0.5f)
                                            if (inactiveBlur && lyrics.synced && !isActive && !selectingForShare &&
                                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                                            ) {
                                                renderEffect = android.graphics.RenderEffect.createBlurEffect(
                                                    3.8f, 3.8f, android.graphics.Shader.TileMode.CLAMP,
                                                ).asComposeRenderEffect()
                                            } else {
                                                renderEffect = null
                                            }
                                        },
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (isActive && wordSweepEnabled && line.isWordSynced) {
                                        Text(
                                            text = buildAnnotatedString {
                                                line.words.forEach { w ->
                                                    val sung = positionMs >= w.startMs
                                                    withStyle(
                                                        SpanStyle(
                                                            color = if (sung) Color.White else Color.White.copy(alpha = 0.34f),
                                                            fontWeight = if (sung) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                        ),
                                                    ) { append(w.text) }
                                                }
                                            },
                                            fontSize = fontSize,
                                            lineHeight = lineHeight,
                                        )
                                    } else {
                                        Text(
                                            text = line.text,
                                            fontSize = fontSize,
                                            lineHeight = lineHeight,
                                            fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold,
                                            color = if (isActive) Color.White else Color.White,
                                            modifier = Modifier.graphicsLayer { this.alpha = alpha },
                                        )
                                    }
                                    if (romanized != null) {
                                        Text(
                                            text = romanized,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = accentColor.copy(alpha = if (isActive) 0.94f else 0.42f),
                                        )
                                    }
                                    if (translated != null) {
                                        Text(
                                            text = translated,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White.copy(alpha = if (isActive) 0.84f else 0.36f),
                                        )
                                    }
                                }
                                if (selectingForShare && isSelected) {
                                    M3EBadgeIconTile(
                                        icon = Icons.Rounded.Check,
                                        shape = M3EShapes.cookie4,
                                        containerColor = accentColor,
                                        contentColor = Color(0xFF0D0C10),
                                        size = 26.dp,
                                        iconSize = 15.dp,
                                    )
                                }
                            }
                        }
                    }
                }

                // Floating recenter pill
                androidx.compose.animation.AnimatedVisibility(
                    visible = showRecenter,
                    enter = fadeIn(AriaMotion.effects()) + scaleIn(initialScale = 0.84f, animationSpec = AriaMotion.spatialFast()),
                    exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.84f),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
                ) {
                    val syncSrc = remember { MutableInteractionSource() }
                    Surface(
                        shape = CircleShape,
                        color = accentColor,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch { listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0)) }
                        },
                        interactionSource = syncSrc,
                        modifier = Modifier.m3ePressSquish(syncSrc, pressedScale = 0.92f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = Color(0xFF0D0C10), modifier = Modifier.size(16.dp))
                            Text("Sync to line", style = MaterialTheme.typography.labelMedium, color = Color(0xFF0D0C10), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showOptionsSheet) {
        ModalBottomSheet(onDismissRequest = { showOptionsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Lyrics options", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 4.dp))
                val nonNullLyrics = lyrics?.takeIf { it.lines.isNotEmpty() }
                val primaryItems: List<Triple<ImageVector, String, () -> Unit>> = listOf(
                    Triple(Icons.Rounded.Search, "Search lyrics manually") { showOptionsSheet = false; onOpenManualSearch() },
                    Triple(Icons.Rounded.Tune, "Adjust sync timing") { showOptionsSheet = false; onOpenOffsetDialog() },
                    Triple(Icons.Rounded.Refresh, "Retry all providers") { showOptionsSheet = false; onRefresh() },
                )
                val primarySubs = listOf(
                    lyrics?.provider?.displayName,
                    if (syncOffsetMs != 0L) String.format("%+.1fs", syncOffsetMs / 1000.0) else "0.0s",
                    null,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    primaryItems.forEachIndexed { idx, (icon, label, action) ->
                        M3ESheetOptionRow(icon, label, primarySubs[idx], groupedItemShape(idx, primaryItems.size), action)
                    }
                }
                if (nonNullLyrics != null) {
                    val textItems: List<Triple<ImageVector, String, () -> Unit>> = listOf(
                        Triple(Icons.Rounded.AutoAwesome, if (romanizeEnabled) "Hide romanization" else "Romanize script (offline)") {
                            showOptionsSheet = false; onToggleRomanize()
                        },
                        Triple(
                            Icons.Rounded.Translate,
                            when {
                                translating -> "Translating…"
                                translatedLines != null -> "Hide translation"
                                else -> "Translate lyrics"
                            },
                        ) { showOptionsSheet = false; onTranslate() },
                        Triple(Icons.Rounded.Share, "Create lyric card") { showOptionsSheet = false; onToggleSelectMode() },
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        textItems.forEachIndexed { idx, (icon, label, action) ->
                            M3ESheetOptionRow(icon, label, null, groupedItemShape(idx, textItems.size), action)
                        }
                    }
                    val exportItems: List<Triple<ImageVector, String, () -> Unit>> = listOf(
                        Triple(Icons.Rounded.ContentCopy, "Copy lyrics") {
                            showOptionsSheet = false
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("${track.title} lyrics", nonNullLyrics.lines.joinToString("\n") { it.text }))
                            Toast.makeText(context, "Copied lyrics", Toast.LENGTH_SHORT).show()
                        },
                        Triple(Icons.Rounded.OfflinePin, "Export .lrc") {
                            showOptionsSheet = false
                            val safeName = "${track.artistText} - ${track.title}".replace(Regex("""[\\/:*?"<>|]"""), "_").take(80)
                            onExportLrc("$safeName.lrc", LyricsTranslator.formatAsLrc(track, nonNullLyrics))
                        },
                        Triple(Icons.Rounded.ContentCopy, "Export .txt (plain)") {
                            showOptionsSheet = false
                            val safeName = "${track.artistText} - ${track.title}".replace(Regex("""[\\/:*?"<>|]"""), "_").take(80)
                            onExportTxt("$safeName.txt", LyricsTranslator.formatAsPlainText(track, nonNullLyrics))
                        },
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        exportItems.forEachIndexed { idx, (icon, label, action) ->
                            M3ESheetOptionRow(icon, label, null, groupedItemShape(idx, exportItems.size), action)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Redesigned Material 3 Expressive Queue Stage:
 * - Editorial header with rolling track count & remaining duration (`tnum`)
 * - Highlighted `Now Playing` hero card with `Cookie9Sided` accent wash & live FFT bars
 * - Separated `Up next` and `Previously played` grouped tonal cards with `animateItem()`
 */
@Composable
internal fun M3EQueueStage(
    queue: List<MediaMetadata>,
    currentIndex: Int,
    playing: Boolean,
    accentColor: Color,
    onSelect: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onClear: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val currentTrack = queue.getOrNull(currentIndex)
    val upcoming = if (currentIndex in queue.indices && currentIndex + 1 < queue.size) {
        queue.subList(currentIndex + 1, queue.size).mapIndexed { offset, meta -> (currentIndex + 1 + offset) to meta }
    } else emptyList()
    val played = if (currentIndex > 0 && currentIndex <= queue.size) {
        queue.subList(0, currentIndex.coerceAtMost(queue.size)).mapIndexed { idx, meta -> idx to meta }
    } else emptyList()
    val remainingSec = upcoming.sumOf { it.second.duration.coerceAtLeast(0).toLong() } +
        (currentTrack?.duration?.coerceAtLeast(0)?.toLong() ?: 0L)
    val remMins = (remainingSec / 60L).toInt()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Queue", style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.ExtraBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    M3EAnimatedCounter(
                        value = "${queue.size} tracks",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.68f),
                    )
                    if (remMins > 0) {
                        Text(
                            "· ${remMins}m left",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = accentColor.copy(alpha = 0.90f),
                        )
                    }
                }
            }
            if (queue.isNotEmpty()) {
                val clrSrc = remember { MutableInteractionSource() }
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.10f),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClear()
                    },
                    interactionSource = clrSrc,
                    modifier = Modifier.m3ePressSquish(clrSrc, pressedScale = 0.92f),
                ) {
                    Text(
                        "Clear",
                        style = MaterialTheme.typography.labelMedium,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }

        if (queue.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    M3EBadgeIconTile(
                        icon = Icons.Rounded.QueueMusic,
                        shape = M3EShapes.cookie4,
                        containerColor = accentColor.copy(alpha = 0.18f),
                        contentColor = accentColor,
                        size = 58.dp,
                        iconSize = 26.dp,
                        modifier = Modifier.m3eFloatIdle(amplitudeDp = 3.5f),
                    )
                    Text("Queue is empty", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.86f))
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                if (currentTrack != null) {
                    item(key = "q_now_hero", contentType = "hero") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(accentColor.copy(alpha = 0.20f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(86.dp)
                                    .align(Alignment.CenterEnd)
                                    .graphicsLayer {
                                        translationX = 22f
                                        alpha = 0.22f
                                    }
                                    .clip(M3EShapes.cookie9)
                                    .background(accentColor),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                ArtImage(currentTrack.thumbnailUrl, currentTrack.title, shape = RoundedCornerShape(14.dp), modifier = Modifier.size(54.dp))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("NOW PLAYING", style = MaterialTheme.typography.labelSmall, color = accentColor, fontWeight = FontWeight.Bold)
                                    Text(currentTrack.title, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(currentTrack.artistText, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.74f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                M3EAudioReactiveBars(playing = playing, color = accentColor, barCount = 4, width = 20.dp, height = 18.dp)
                            }
                        }
                    }
                }

                if (upcoming.isNotEmpty()) {
                    item(key = "q_up_hdr", contentType = "subheader") {
                        Text(
                            "UP NEXT · ${upcoming.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.58f),
                            modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 6.dp),
                        )
                    }
                    itemsIndexed(
                        items = upcoming,
                        key = { _, pair -> "up_${pair.first}_${pair.second.id}" },
                        contentType = { _, _ -> "queue_row" },
                    ) { pos, (realIdx, item) ->
                        val rowSrc = remember { MutableInteractionSource() }
                        Surface(
                            shape = groupedItemShape(pos, upcoming.size),
                            color = Color.White.copy(alpha = 0.08f),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(realIdx)
                            },
                            interactionSource = rowSrc,
                            modifier = Modifier
                                .animateItem()
                                .fillMaxWidth()
                                .m3ePressSquish(rowSrc, pressedScale = 0.97f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${pos + 1}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = Color.White.copy(alpha = 0.52f),
                                    modifier = Modifier.width(22.dp),
                                )
                                ArtImage(item.thumbnailUrl, item.title, shape = RoundedCornerShape(10.dp), modifier = Modifier.size(44.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        buildString {
                                            append(item.artistText)
                                            if (item.duration > 0) append(" · ${(item.duration * 1000L).formatDuration()}")
                                        },
                                        color = Color.White.copy(alpha = 0.62f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onMove(realIdx, (realIdx - 1).coerceAtLeast(0))
                                    },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onMove(realIdx, (realIdx + 1).coerceAtMost(queue.lastIndex))
                                    },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onRemove(realIdx)
                                    },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove from queue", tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                if (played.isNotEmpty()) {
                    item(key = "q_prev_hdr", contentType = "subheader") {
                        Text(
                            "PREVIOUSLY PLAYED · ${played.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.42f),
                            modifier = Modifier.padding(start = 6.dp, top = 14.dp, bottom = 6.dp),
                        )
                    }
                    itemsIndexed(
                        items = played,
                        key = { _, pair -> "prev_${pair.first}_${pair.second.id}" },
                        contentType = { _, _ -> "queue_prev_row" },
                    ) { pos, (realIdx, item) ->
                        val rowSrc = remember { MutableInteractionSource() }
                        Surface(
                            shape = groupedItemShape(pos, played.size),
                            color = Color.White.copy(alpha = 0.04f),
                            onClick = { onSelect(realIdx) },
                            interactionSource = rowSrc,
                            modifier = Modifier.fillMaxWidth().m3ePressSquish(rowSrc, pressedScale = 0.98f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ArtImage(item.thumbnailUrl, item.title, shape = RoundedCornerShape(10.dp), modifier = Modifier.size(40.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, color = Color.White.copy(alpha = 0.64f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                                    Text(item.artistText, color = Color.White.copy(alpha = 0.44f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun M3ESheetOptionRow(
    icon: ImageVector,
    label: String,
    subtitle: String?,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        onClick = onClick,
        interactionSource = src,
        modifier = Modifier.fillMaxWidth().m3ePressSquish(src, pressedScale = 0.97f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
