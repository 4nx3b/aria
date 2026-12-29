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
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.draw.drawWithContent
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
import com.aria.music.ui.motion.M3EAudioReactiveBars
import com.aria.music.ui.motion.M3ELikedHeartBurst
import com.aria.music.ui.motion.M3EReactivePlaybackRipple
import com.aria.music.ui.motion.m3ePressSquish
import com.aria.music.ui.motion.rememberLiveRustRms
import com.aria.music.ui.theme.AriaMotion
import com.aria.music.ui.theme.ArtworkColors
import com.aria.music.ui.theme.LocalExpressiveMotionEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Clean, architectural Material 3 Expressive player suite (Round 21).
 * Strictly scoped to `AriaUiPreset.MATERIAL_3_EXPRESSIVE` with full Light & Dark ink adaptation:
 * - Zero cluttered artwork halos, zero blur backdrops, zero sheen borders
 * - Ultra-minimal high-density Lyrics & Queue views so significantly more lines fit at once
 * - Tactile connected M3E transport with spring weight shift & subtle live audio feedback
 */
@Composable
internal fun M3EPlayerTopChrome(
    track: MediaMetadata,
    streamStats: StreamStats?,
    playing: Boolean,
    accentColor: Color,
    inkColor: Color,
    moreExpanded: Boolean,
    onDismiss: () -> Unit,
    onOpenSignal: () -> Unit,
    onOpenMore: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val dismissSrc = remember { MutableInteractionSource() }
    val moreSrc = remember { MutableInteractionSource() }
    val pillSrc = remember { MutableInteractionSource() }
    val moreRot by animateFloatAsState(if (moreExpanded) 90f else 0f, AriaMotion.spatialFast(), label = "m3eTopMoreRot")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = inkColor.copy(alpha = 0.08f),
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onDismiss()
            },
            interactionSource = dismissSrc,
            modifier = Modifier.size(44.dp).m3ePressSquish(dismissSrc, pressedScale = 0.88f),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Collapse player", tint = inkColor, modifier = Modifier.size(26.dp))
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .clip(CircleShape)
                .m3ePressSquish(pillSrc, pressedScale = 0.96f)
                .clickable(interactionSource = pillSrc, indication = null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenSignal()
                }
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (playing) {
                    AriaPulseDot(color = accentColor, active = true, dotSize = 5.dp)
                }
                AriaRollingText(
                    text = track.album?.title ?: "NOW PLAYING",
                    style = MaterialTheme.typography.labelSmall,
                    color = inkColor.copy(alpha = 0.72f),
                )
            }
            if (streamStats != null) {
                Text(
                    text = streamStats.shortBadge,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontFeatureSettings = "tnum"),
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = inkColor.copy(alpha = 0.08f),
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenMore()
            },
            interactionSource = moreSrc,
            modifier = Modifier.size(44.dp).m3ePressSquish(moreSrc, pressedScale = 0.88f),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.MoreHoriz,
                    contentDescription = "More player options",
                    tint = inkColor,
                    modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = moreRot },
                )
            }
        }
    }
}

@Composable
internal fun M3EArtworkStage(
    track: MediaMetadata,
    playing: Boolean,
    isLiked: Boolean,
    baseArtRadiusDp: Int,
    artworkScalePct: Int,
    canvasMotionEnabled: Boolean,
    showHeartBurst: Boolean,
    accentColor: Color,
    inkColor: Color,
    onSwipeNext: () -> Unit,
    onSwipePrev: () -> Unit,
    onDoubleTapLike: () -> Unit,
) {
    val motionEnabled = LocalExpressiveMotionEnabled.current
    val haptic = LocalHapticFeedback.current
    val liveRms = rememberLiveRustRms(active = playing)

    val artScale by animateFloatAsState(
        targetValue = if (playing || !motionEnabled) 1.0f else 0.92f,
        animationSpec = AriaMotion.spatialDefault(),
        label = "m3eCleanArtScale",
    )
    val artCorner by animateDpAsState(
        targetValue = if (playing) baseArtRadiusDp.dp else (baseArtRadiusDp + 8).coerceAtMost(42).dp,
        animationSpec = AriaMotion.spatialDefault(),
        label = "m3eCleanArtCorner",
    )
    var dragX by remember { mutableFloatStateOf(0f) }
    var detentFired by remember { mutableStateOf(false) }
    val animDragX by animateFloatAsState(dragX, AriaMotion.spatialFast(), label = "m3eCleanArtDragX")

    val burstScale = remember { Animatable(0f) }
    val burstAlpha = remember { Animatable(0f) }
    var artBurstTrigger by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val prevCueAlpha by animateFloatAsState((dragX / 140f).coerceIn(0f, 1f), AriaMotion.effects(), label = "cuePrev")
        val nextCueAlpha by animateFloatAsState((-dragX / 140f).coerceIn(0f, 1f), AriaMotion.effects(), label = "cueNext")

        if (prevCueAlpha > 0.05f) {
            Surface(
                shape = CircleShape,
                color = inkColor.copy(alpha = 0.14f * prevCueAlpha),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(42.dp)
                    .graphicsLayer {
                        alpha = prevCueAlpha
                        scaleX = 0.85f + 0.2f * prevCueAlpha
                        scaleY = 0.85f + 0.2f * prevCueAlpha
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.SkipPrevious, null, tint = inkColor)
                }
            }
        }
        if (nextCueAlpha > 0.05f) {
            Surface(
                shape = CircleShape,
                color = inkColor.copy(alpha = 0.14f * nextCueAlpha),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(42.dp)
                    .graphicsLayer {
                        alpha = nextCueAlpha
                        scaleX = 0.85f + 0.2f * nextCueAlpha
                        scaleY = 0.85f + 0.2f * nextCueAlpha
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.SkipNext, null, tint = inkColor)
                }
            }
        }

        Box(
            modifier = Modifier
                .graphicsLayer {
                    val bassBreath = if (playing && motionEnabled) (liveRms.value * 0.035f).coerceIn(0f, 0.025f) else 0f
                    val s = artScale + bassBreath
                    translationX = animDragX
                    scaleX = s
                    scaleY = s
                    rotationZ = animDragX * 0.018f
                    alpha = (1f - (abs(animDragX) / 520f)).coerceIn(0.65f, 1f)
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
                            val next = (dragX + delta * 0.72f).coerceIn(-210f, 210f)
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
                                    burstAlpha.snapTo(0.95f)
                                    launch { burstScale.animateTo(1.25f, AriaMotion.spatialFast()) }
                                    delay(240L)
                                    burstAlpha.animateTo(0f, tween(220))
                                }
                            }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            PlayerArtworkFrame(
                track = track,
                canvasMotionEnabled = canvasMotionEnabled,
                playing = playing,
                artCorner = artCorner,
                artworkScalePct = artworkScalePct,
            )
            AriaSparkBurst(trigger = artBurstTrigger, color = accentColor, modifier = Modifier.size(164.dp))
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .graphicsLayer {
                        scaleX = burstScale.value
                        scaleY = burstScale.value
                        alpha = burstAlpha.value
                    }
                    .clip(M3EShapes.heart)
                    .background(accentColor),
            )
        }
    }
}

@Composable
internal fun M3EMetadataDeck(
    track: MediaMetadata,
    isLiked: Boolean,
    accent: Color,
    inkColor: Color,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onToggleLike: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AnimatedContent(
            targetState = track.id to (track.title to track.artistText),
            transitionSpec = {
                (fadeIn(tween(200)) + slideInVertically(AriaMotion.spatialFast()) { it / 3 }) togetherWith
                    (fadeOut(tween(120)) + slideOutVertically(AriaMotion.spatialFast()) { -it / 3 })
            },
            modifier = Modifier.weight(1f),
            label = "m3eMetaSwap",
        ) { (_, meta) ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = meta.first,
                    style = MaterialTheme.typography.headlineMedium,
                    color = inkColor,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    modifier = Modifier
                        .basicMarquee()
                        .clickable(enabled = track.album != null) { track.album?.id?.let(onOpenAlbum) },
                )
                Text(
                    text = meta.second,
                    style = MaterialTheme.typography.bodyLarge,
                    color = inkColor.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(enabled = track.primaryArtistId != null) {
                        track.primaryArtistId?.let(onOpenArtist)
                    },
                )
            }
        }
        M3ELikedHeartBurst(
            liked = isLiked,
            accentColor = accent,
            idleTint = inkColor.copy(alpha = 0.72f),
            onToggle = onToggleLike,
        )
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
    onAccentColor: Color,
    inkColor: Color,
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
    val shuffleRot by animateFloatAsState(shuffleRotTarget, AriaMotion.spatialDefault(), label = "m3eShufR")
    val repeatRot by animateFloatAsState(repeatRotTarget, AriaMotion.spatialDefault(), label = "m3eRepR")

    val prevWeight by animateFloatAsState(
        targetValue = if (!motion) 1f else when {
            prevPressed -> 1.28f
            playPressed -> 0.88f
            else -> 1f
        },
        animationSpec = AriaMotion.spatialFast(),
        label = "m3ePW",
    )
    val playWeight by animateFloatAsState(
        targetValue = if (!motion) 1.56f else when {
            playPressed -> 1.84f
            prevPressed || nextPressed -> 1.38f
            else -> 1.56f
        },
        animationSpec = AriaMotion.spatialFast(),
        label = "m3ePlayW",
    )
    val nextWeight by animateFloatAsState(
        targetValue = if (!motion) 1f else when {
            nextPressed -> 1.28f
            playPressed -> 0.88f
            else -> 1f
        },
        animationSpec = AriaMotion.spatialFast(),
        label = "m3eNW",
    )
    val playCorner by animateDpAsState(if (playing) 22.dp else 38.dp, AriaMotion.spatialDefault(), label = "m3ePC")

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                shuffleRotTarget += 180f
                onToggleShuffle()
            },
            interactionSource = shuffleSrc,
            modifier = Modifier.size(48.dp).m3ePressSquish(shuffleSrc, pressedScale = 0.86f),
        ) {
            Icon(
                Icons.Rounded.Shuffle,
                contentDescription = "Shuffle",
                tint = if (shuffleEnabled) accentColor else inkColor.copy(alpha = 0.50f),
                modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = shuffleRot },
            )
        }

        Box(modifier = Modifier.weight(1f).height(76.dp), contentAlignment = Alignment.Center) {
            M3EReactivePlaybackRipple(playing = playing, color = accentColor, modifier = Modifier.size(96.dp))
            Row(
                modifier = Modifier.fillMaxWidth().height(72.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = inkColor.copy(alpha = 0.10f),
                    contentColor = inkColor,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPrevious()
                    },
                    interactionSource = prevSrc,
                    modifier = Modifier.weight(prevWeight).fillMaxHeight().m3ePressSquish(prevSrc, pressedScale = 0.94f),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(32.dp))
                    }
                }
                Surface(
                    shape = RoundedCornerShape(playCorner),
                    color = accentColor,
                    contentColor = onAccentColor,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onTogglePlay()
                    },
                    interactionSource = playSrc,
                    modifier = Modifier.weight(playWeight).fillMaxHeight().m3ePressSquish(playSrc, pressedScale = 0.92f),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (buffering) {
                            LoadingIndicator(color = onAccentColor, modifier = Modifier.size(36.dp))
                        } else {
                            AnimatedContent(
                                targetState = playing,
                                transitionSpec = {
                                    (fadeIn(tween(140)) + scaleIn(initialScale = 0.7f, animationSpec = AriaMotion.spatialFast())) togetherWith
                                        (fadeOut(tween(100)) + scaleOut(targetScale = 0.7f))
                                },
                                label = "m3ePISwap",
                            ) { isPlaying ->
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    modifier = Modifier.size(38.dp),
                                )
                            }
                        }
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = inkColor.copy(alpha = 0.10f),
                    contentColor = inkColor,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNext()
                    },
                    interactionSource = nextSrc,
                    modifier = Modifier.weight(nextWeight).fillMaxHeight().m3ePressSquish(nextSrc, pressedScale = 0.94f),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next", modifier = Modifier.size(32.dp))
                    }
                }
            }
        }

        IconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                repeatRotTarget += 360f
                onCycleRepeat()
            },
            interactionSource = repeatSrc,
            modifier = Modifier.size(48.dp).m3ePressSquish(repeatSrc, pressedScale = 0.86f),
        ) {
            Icon(
                imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                contentDescription = "Repeat",
                tint = if (repeatMode != Player.REPEAT_MODE_OFF) accentColor else inkColor.copy(alpha = 0.50f),
                modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = repeatRot },
            )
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
    inkColor: Color,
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        M3EDockPillButton(
            icon = Icons.Rounded.Lyrics,
            contentDescription = "Lyrics",
            selected = lyricsSelected,
            badge = false,
            accentColor = accentColor,
            inkColor = inkColor,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleLyrics()
            },
        )

        if (showRoutePill) {
            val chipSrc = remember { MutableInteractionSource() }
            Surface(
                shape = CircleShape,
                color = inkColor.copy(alpha = 0.08f),
                onClick = onOpenStatusAction,
                interactionSource = chipSrc,
                modifier = Modifier.m3ePressSquish(chipSrc, pressedScale = 0.94f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(statusIcon, null, tint = inkColor.copy(alpha = 0.76f), modifier = Modifier.size(15.dp))
                    AriaRollingText(text = statusText, style = MaterialTheme.typography.labelSmall, color = inkColor.copy(alpha = 0.84f))
                    if (RustCore.isAvailable && eqEnabled) {
                        AriaPulseDot(color = accentColor, active = playing, dotSize = 5.dp)
                    }
                }
            }
        }

        M3EDockPillButton(
            icon = Icons.Rounded.QueueMusic,
            contentDescription = "Queue",
            selected = queueSelected,
            badge = queueCount > 1 && !queueSelected,
            accentColor = accentColor,
            inkColor = inkColor,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleQueue()
            },
        )
    }
}

@Composable
private fun M3EDockPillButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    badge: Boolean,
    accentColor: Color,
    inkColor: Color,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(if (selected) accentColor.copy(alpha = 0.22f) else inkColor.copy(alpha = 0.06f), AriaMotion.effects(), label = "dBg")
    val fg by animateColorAsState(if (selected) accentColor else inkColor.copy(alpha = 0.72f), AriaMotion.effects(), label = "dFg")
    val scale by animateFloatAsState(if (selected) 1.08f else 0.96f, AriaMotion.spatialFast(), label = "dS")
    val src = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .size(width = 52.dp, height = 42.dp)
            .clip(CircleShape)
            .background(bg)
            .m3ePressSquish(src, pressedScale = 0.88f)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier.size(21.dp).graphicsLayer { scaleX = scale; scaleY = scale },
        )
        if (badge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 7.dp, end = 10.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(accentColor),
            )
        }
    }
}

/**
 * EXTREMELY minimal high-density M3E Lyrics Stage:
 * Fits ~2x more lyric lines simultaneously via tight 18.5sp/23.5sp baseline typography,
 * 10dp spacing, slim 34dp header, crisp left rail emphasis, and clean edge fading.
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
    onAccentColor: Color,
    inkColor: Color,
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
    lineSpacingScale: Float = 1.0f,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val rawPosMs by positionMsFlow.collectAsState()
    val positionMs = rawPosMs + syncOffsetMs
    val listState = rememberLazyListState()
    var showOptionsSheet by remember { mutableStateOf(false) }

    val activeIdx = remember(lyrics, positionMs) {
        if (lyrics == null || !lyrics.synced) -1
        else lyrics.lines.indexOfLast { it.startMs <= positionMs + 120L }
    }
    val progressFrac = if (lyrics != null && lyrics.synced && lyrics.lines.isNotEmpty() && activeIdx >= 0) {
        (activeIdx + 1).toFloat() / lyrics.lines.size.toFloat()
    } else 0f
    val animProgress by animateFloatAsState(progressFrac, AriaMotion.effects(), label = "minLyricProg")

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
            0.07f to Color.Black,
            0.92f to Color.Black,
            1.0f to Color.Transparent,
        )
    }

    LaunchedEffect(activeIdx, selectingForShare) {
        if (activeIdx >= 0 && !selectingForShare && !listState.isScrollInProgress) {
            listState.animateScrollToItem((activeIdx - 4).coerceAtLeast(0))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Ultra-compact single-line header (34dp)
        Row(
            modifier = Modifier.fillMaxWidth().height(36.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = buildString {
                    append(lyrics?.provider?.displayName ?: "Lyrics")
                    if (syncOffsetMs != 0L) append(String.format(" · %+.1fs", syncOffsetMs / 1000.0))
                },
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = inkColor.copy(alpha = 0.62f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onOpenManualSearch)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
            if (selectingForShare) {
                Text(
                    "Done",
                    color = accentColor,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onToggleSelectMode)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            } else {
                IconButton(onClick = { showOptionsSheet = true }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.MoreHoriz, "Lyrics options", tint = inkColor.copy(alpha = 0.72f), modifier = Modifier.size(20.dp))
                }
            }
        }

        if (lyrics?.synced == true) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(inkColor.copy(alpha = 0.10f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animProgress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(accentColor),
                )
            }
        }

        AnimatedVisibility(
            visible = selectingForShare && selectedLines.isNotEmpty(),
            enter = expandVertically(AriaMotion.spatialFast()) + fadeIn(),
            exit = shrinkVertically(AriaMotion.spatialFast()) + fadeOut(),
        ) {
            Button(
                onClick = onOpenShareCard,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            ) {
                Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Create lyric card (${selectedLines.size}/5)")
            }
        }

        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ContainedLoadingIndicator() }
            lyrics == null || lyrics.lines.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("No lyrics", color = inkColor.copy(alpha = 0.68f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = onOpenManualSearch) { Text("Search", color = accentColor) }
                    TextButton(onClick = onRefresh) { Text("Retry", color = inkColor.copy(alpha = 0.72f)) }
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
                    contentPadding = PaddingValues(top = 18.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy((10f * (lineSpacingScale / 1.25f).coerceIn(0.75f, 1.3f)).dp),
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
                                selectingForShare -> if (isSelected) 1f else 0.34f
                                !lyrics.synced -> 0.88f
                                isActive -> 1f
                                dist == 1 -> 0.56f
                                dist == 2 -> 0.40f
                                else -> 0.28f
                            },
                            animationSpec = AriaMotion.effects(),
                            label = "mlAlpha",
                        )
                        val scale by animateFloatAsState(
                            targetValue = if (isActive && !selectingForShare) 1.02f else 1.0f,
                            animationSpec = AriaMotion.spatialFast(),
                            label = "mlScale",
                        )

                        if (line.isInstrumental) {
                            if (isActive) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    contentAlignment = if (centered) Alignment.Center else Alignment.CenterStart,
                                ) {
                                    M3EAudioReactiveBars(playing = playing, color = accentColor, barCount = 4, width = 26.dp, height = 14.dp)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) accentColor.copy(alpha = 0.22f) else Color.Transparent)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (selectingForShare) {
                                            if (isSelected) selectedLines.remove(line.text)
                                            else if (selectedLines.size < 5) selectedLines.add(line.text)
                                        } else if (lyrics.synced) {
                                            onSeekTo(line.startMs)
                                        }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (!centered && isActive && !selectingForShare) {
                                    Box(
                                        modifier = Modifier
                                            .padding(end = 8.dp)
                                            .width(3.dp)
                                            .height(18.dp)
                                            .clip(CircleShape)
                                            .background(accentColor),
                                    )
                                }
                                val fontSize = (18.5f * fontScale).sp
                                val lineHeight = (23.5f * fontScale).sp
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
                                                    2.8f, 2.8f, android.graphics.Shader.TileMode.CLAMP,
                                                ).asComposeRenderEffect()
                                            } else {
                                                renderEffect = null
                                            }
                                        },
                                ) {
                                    if (isActive && wordSweepEnabled && line.isWordSynced) {
                                        Text(
                                            text = buildAnnotatedString {
                                                line.words.forEach { w ->
                                                    val sung = positionMs >= w.startMs
                                                    withStyle(
                                                        SpanStyle(
                                                            color = if (sung) inkColor else inkColor.copy(alpha = 0.34f),
                                                            fontWeight = if (sung) FontWeight.ExtraBold else FontWeight.Medium,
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
                                            fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Medium,
                                            color = inkColor,
                                            modifier = Modifier.graphicsLayer { this.alpha = alpha },
                                        )
                                    }
                                    if (romanized != null) {
                                        Text(
                                            text = romanized,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accentColor.copy(alpha = if (isActive) 0.90f else 0.45f),
                                        )
                                    }
                                    if (translated != null) {
                                        Text(
                                            text = translated,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = inkColor.copy(alpha = if (isActive) 0.78f else 0.38f),
                                        )
                                    }
                                }
                                if (selectingForShare && isSelected) {
                                    Icon(Icons.Rounded.Check, null, tint = accentColor, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showRecenter,
                    enter = fadeIn(AriaMotion.effects()) + scaleIn(initialScale = 0.86f, animationSpec = AriaMotion.spatialFast()),
                    exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.86f),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accentColor,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch { listState.animateScrollToItem((activeIdx - 4).coerceAtLeast(0)) }
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Rounded.MyLocation, null, tint = onAccentColor, modifier = Modifier.size(14.dp))
                            Text("Sync", style = MaterialTheme.typography.labelSmall, color = onAccentColor, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showOptionsSheet) {
        ModalBottomSheet(onDismissRequest = { showOptionsSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Lyrics options", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 4.dp))
                val nonNullLyrics = lyrics?.takeIf { it.lines.isNotEmpty() }
                val primaryItems: List<Triple<ImageVector, String, () -> Unit>> = listOf(
                    Triple(Icons.Rounded.Search, "Search lyrics manually") { showOptionsSheet = false; onOpenManualSearch() },
                    Triple(Icons.Rounded.Tune, "Adjust sync timing") { showOptionsSheet = false; onOpenOffsetDialog() },
                    Triple(Icons.Rounded.Refresh, "Retry all providers") { showOptionsSheet = false; onRefresh() },
                )
                val primarySubs = listOf(lyrics?.provider?.displayName, if (syncOffsetMs != 0L) String.format("%+.1fs", syncOffsetMs / 1000.0) else "0.0s", null)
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
 * EXTREMELY minimal high-density M3E Queue Stage:
 * Slim 36dp header, compact 38dp rows with tight 2dp gaps so ~2x more songs fit at once.
 */
@Composable
internal fun M3EQueueStage(
    queue: List<MediaMetadata>,
    currentIndex: Int,
    playing: Boolean,
    accentColor: Color,
    inkColor: Color,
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
    val remMins = ((upcoming.sumOf { it.second.duration.coerceAtLeast(0).toLong() } +
        (currentTrack?.duration?.coerceAtLeast(0)?.toLong() ?: 0L)) / 60L).toInt()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(36.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = buildString {
                    append("Queue · ${queue.size}")
                    if (remMins > 0) append(" · ${remMins}m")
                },
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                color = inkColor,
                fontWeight = FontWeight.Bold,
            )
            if (queue.isNotEmpty()) {
                Text(
                    "Clear",
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClear()
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))

        if (queue.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Queue is empty", style = MaterialTheme.typography.bodyMedium, color = inkColor.copy(alpha = 0.6f))
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                contentPadding = PaddingValues(bottom = 10.dp),
            ) {
                if (currentTrack != null) {
                    item(key = "q_cur", contentType = "cur") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(accentColor.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ArtImage(currentTrack.thumbnailUrl, currentTrack.title, shape = RoundedCornerShape(8.dp), modifier = Modifier.size(34.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(currentTrack.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = accentColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(currentTrack.artistText, style = MaterialTheme.typography.labelSmall, color = inkColor.copy(alpha = 0.68f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            M3EAudioReactiveBars(playing = playing, color = accentColor, barCount = 3, width = 14.dp, height = 12.dp)
                        }
                    }
                }

                itemsIndexed(
                    items = upcoming,
                    key = { _, p -> "u_${p.first}_${p.second.id}" },
                    contentType = { _, _ -> "q_row" },
                ) { pos, (realIdx, item) ->
                    Row(
                        modifier = Modifier
                            .animateItem()
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(inkColor.copy(alpha = 0.05f))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(realIdx)
                            }
                            .padding(start = 8.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${pos + 1}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = inkColor.copy(alpha = 0.44f),
                            modifier = Modifier.width(20.dp),
                        )
                        ArtImage(item.thumbnailUrl, item.title, shape = RoundedCornerShape(7.dp), modifier = Modifier.size(34.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.bodyMedium, color = inkColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                buildString {
                                    append(item.artistText)
                                    if (item.duration > 0) append(" · ${(item.duration * 1000L).formatDuration()}")
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = inkColor.copy(alpha = 0.56f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { onMove(realIdx, (realIdx - 1).coerceAtLeast(0)) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.ArrowUpward, "Move up", tint = inkColor.copy(alpha = 0.56f), modifier = Modifier.size(14.dp))
                        }
                        IconButton(onClick = { onMove(realIdx, (realIdx + 1).coerceAtMost(queue.lastIndex)) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.ArrowDownward, "Move down", tint = inkColor.copy(alpha = 0.56f), modifier = Modifier.size(14.dp))
                        }
                        IconButton(onClick = { onRemove(realIdx) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, "Remove", tint = inkColor.copy(alpha = 0.56f), modifier = Modifier.size(14.dp))
                        }
                    }
                }

                if (played.isNotEmpty()) {
                    item(key = "q_prev_hdr", contentType = "hdr") {
                        Text(
                            "Played (${played.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = inkColor.copy(alpha = 0.40f),
                            modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 2.dp),
                        )
                    }
                    itemsIndexed(
                        items = played,
                        key = { _, p -> "p_${p.first}_${p.second.id}" },
                        contentType = { _, _ -> "q_prev" },
                    ) { _, (realIdx, item) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelect(realIdx) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ArtImage(item.thumbnailUrl, item.title, shape = RoundedCornerShape(7.dp), modifier = Modifier.size(30.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "${item.title} · ${item.artistText}",
                                style = MaterialTheme.typography.bodySmall,
                                color = inkColor.copy(alpha = 0.50f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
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
