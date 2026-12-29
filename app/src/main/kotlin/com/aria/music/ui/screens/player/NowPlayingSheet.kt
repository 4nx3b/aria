package com.aria.music.ui.screens.player

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.media3.common.Player
import com.aria.music.constants.AriaUiPreset
import com.aria.music.constants.PlayerBackdropStyle
import com.aria.music.constants.PlayerGestureAction
import com.aria.music.constants.SeekBarStyle
import com.aria.music.extensions.formatDuration
import com.aria.music.lyrics.LyricsTransliterator
import com.aria.music.lyrics.LyricsTranslator
import com.aria.music.models.AriaSettings
import com.aria.music.models.LyricsData
import com.aria.music.models.LyricsSearchCandidate
import com.aria.music.models.MediaMetadata
import com.aria.music.models.StreamStats
import com.aria.music.nativecore.RustCore
import com.aria.music.playback.detectAudioOutputRoute
import com.aria.music.ui.components.ArtImage
import com.aria.music.ui.components.BlurredCoverBackdrop
import com.aria.music.ui.components.DynamicMeshBackdrop
import com.aria.music.ui.components.ExpressivePlaybackTransport
import com.aria.music.ui.components.ExpressiveWavySeekBar
import com.aria.music.ui.components.LiveAudioChainPill
import com.aria.music.ui.components.M3EShapes
import com.aria.music.ui.components.NowPlayingBarsGlyph
import com.aria.music.ui.components.expressivePressScale
import com.aria.music.ui.components.groupedItemShape
import com.aria.music.ui.motion.AriaPulseDot
import com.aria.music.ui.motion.AriaRollingText
import com.aria.music.ui.motion.AriaSparkBurst
import com.aria.music.ui.motion.M3ELikedHeartBurst
import com.aria.music.ui.motion.M3EReactivePlaybackRipple
import com.aria.music.ui.motion.m3ePressSquish
import com.aria.music.ui.motion.rememberLiveRustRms
import com.aria.music.ui.theme.AriaMotion
import com.aria.music.ui.theme.ArtworkColors
import com.aria.music.ui.theme.LocalExpressiveMotionEnabled
import com.aria.music.ui.theme.rememberAnimatedArtworkColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class PlayerPane { ARTWORK, VIDEO, LYRICS, QUEUE }

/**
 * Minimal, serene, butter-smooth Material 3 Expressive Now Playing screen.
 * - Playback position ticks are strictly isolated to [PlayerSeekSection] & [LyricsStage]
 *   so the backdrop, artwork, metadata, and transport controls NEVER recompose per tick.
 * - Heavy secondary tools live cleanly inside the unified More sheet so the main player
 *   keeps generous spacing and calm visual hierarchy.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    track: MediaMetadata,
    queue: List<MediaMetadata>,
    currentIndex: Int,
    playing: Boolean,
    buffering: Boolean,
    positionMsFlow: StateFlow<Long>,
    durationMsFlow: StateFlow<Long>,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    playbackSpeed: Float,
    playbackPitch: Float,
    isLiked: Boolean,
    isCached: Boolean,
    streamStats: StreamStats?,
    sleepTimerRemainingMs: Long?,
    sleepAfterTrack: Boolean,
    loopStartMs: Long?,
    loopEndMs: Long?,
    lyrics: LyricsData?,
    lyricsLoading: Boolean,
    translatedLyrics: List<String>?,
    translatingLyrics: Boolean,
    manualLyricsResults: List<LyricsSearchCandidate>,
    manualLyricsSearching: Boolean,
    settings: AriaSettings,
    onDismiss: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onStartRadio: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleOffline: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onRefreshLyrics: () -> Unit,
    onToggleRomanize: () -> Unit,
    onTranslateLyrics: () -> Unit,
    onExportLyricsLrc: (String, String) -> Unit,
    onExportLyricsTxt: (String, String) -> Unit,
    onSetLyricsOffset: (Long) -> Unit,
    onManualLyricsSearch: (String) -> Unit,
    onApplyManualLyrics: (LyricsData) -> Unit,
    onQueueSelect: (Int) -> Unit,
    onQueueMove: (Int, Int) -> Unit,
    onQueueRemove: (Int) -> Unit,
    onQueueClear: () -> Unit,
    onSetSleepMinutes: (Int) -> Unit,
    onSleepAfterTrack: () -> Unit,
    onCancelSleep: () -> Unit,
    onSetSpeedPitch: (Float, Float) -> Unit,
    onSetLoopA: () -> Unit,
    onSetLoopB: () -> Unit,
    onClearLoop: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onInspectQuality: () -> Unit,
    onSelectBackdrop: (PlayerBackdropStyle) -> Unit = {},
    onSelectSeekBarStyle: (com.aria.music.constants.SeekBarStyle) -> Unit = {},
    onArtworkRadiusChange: (Int) -> Unit = {},
    onArtworkScaleChange: (Int) -> Unit = {},
    onToggleCanvasMotion: (Boolean) -> Unit = {},
    onToggleBottomRoutePill: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var activePane by remember { mutableStateOf(PlayerPane.ARTWORK) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showSignalSheet by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showOffsetDialog by remember { mutableStateOf(false) }
    var showManualLyricsDialog by remember { mutableStateOf(false) }
    var showAod by remember { mutableStateOf(false) }
    var showIpod by remember { mutableStateOf(false) }
    var showBedside by remember { mutableStateOf(false) }
    var showStudio by remember { mutableStateOf(false) }
    var selectingLyricsForShare by remember { mutableStateOf(false) }
    val selectedLyricLines = remember { mutableStateListOf<String>() }
    var showShareLyricCard by remember { mutableStateOf(false) }

    val isM3E = settings.uiPreset == AriaUiPreset.MATERIAL_3_EXPRESSIVE
    val isLightBackdrop = isPlayerBackdropLight(settings.playerBackdropStyle)
    val inkColor = if (isLightBackdrop) MaterialTheme.colorScheme.onSurface else Color.White
    val onAccentColor = if (isLightBackdrop) MaterialTheme.colorScheme.onPrimary else Color(0xFF0D0C10)
    val artworkColors = rememberAnimatedArtworkColors(
        thumbnailUrl = if (settings.artworkPlayerTheme && settings.playerBackdropStyle != PlayerBackdropStyle.FOLLOW_THEME) track.thumbnailUrl else null,
        fallbackPrimary = MaterialTheme.colorScheme.primary,
        fallbackSurface = MaterialTheme.colorScheme.surfaceContainerHighest,
    )
    val accentColor = if (settings.playerBackdropStyle == PlayerBackdropStyle.FOLLOW_THEME || settings.playerBackdropStyle == PlayerBackdropStyle.SOLID) {
        MaterialTheme.colorScheme.primary
    } else artworkColors.primary
    val route = remember(context) { detectAudioOutputRoute(context) }

    DisposableEffect(activePane, settings.lyricsKeepScreenOn) {
        val window = (context as? Activity)?.window
        if (activePane == PlayerPane.LYRICS && settings.lyricsKeepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        PlayerBackdropLayer(
            style = settings.playerBackdropStyle,
            artworkColors = artworkColors,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isM3E) {
                M3EPlayerTopChrome(
                    track = track,
                    streamStats = streamStats,
                    playing = playing,
                    accentColor = accentColor,
                    inkColor = inkColor,
                    moreExpanded = showMoreSheet,
                    onDismiss = onDismiss,
                    onOpenSignal = { showSignalSheet = true },
                    onOpenMore = { showMoreSheet = true },
                )
            } else {
                // Subtle handle bar + minimal top row
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.24f)),
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Collapse player",
                            tint = Color.White.copy(alpha = 0.90f),
                            modifier = Modifier.size(30.dp),
                        )
                    }

                    // Quiet context label: album name or stream quality badge
                    val pillSrc = remember { MutableInteractionSource() }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .expressivePressScale(0.95f, pillSrc)
                            .clickable(interactionSource = pillSrc, indication = null) { showSignalSheet = true }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        AriaRollingText(
                            text = track.album?.title ?: "NOW PLAYING",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.62f),
                        )
                        if (streamStats != null) {
                            AriaRollingText(
                                text = streamStats.shortBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = artworkColors.primary.copy(alpha = 0.92f),
                            )
                        }
                    }

                    IconButton(onClick = { showMoreSheet = true }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Rounded.MoreHoriz,
                            contentDescription = "More player options",
                            tint = Color.White.copy(alpha = 0.90f),
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }

            // Adaptive two-pane on wide / landscape screens, spacious single column on phones
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val isWide = settings.forceTabletLayout || settings.tvFocusMode || maxWidth >= 600.dp
                val handleDoubleTap: () -> Unit = {
                    when (settings.playerDoubleTapAction) {
                        PlayerGestureAction.LIKE -> {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleLike()
                        }
                        PlayerGestureAction.LYRICS -> activePane = if (activePane == PlayerPane.LYRICS) PlayerPane.ARTWORK else PlayerPane.LYRICS
                        PlayerGestureAction.AOD -> showAod = true
                        PlayerGestureAction.SKIP_NEXT -> onNext()
                        PlayerGestureAction.NONE -> {}
                    }
                }
                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            if (isM3E) {
                                M3EArtworkStage(
                                    track = track,
                                    playing = playing,
                                    isLiked = isLiked,
                                    baseArtRadiusDp = settings.artworkRadiusDp,
                                    artworkScalePct = settings.artworkScalePct,
                                    canvasMotionEnabled = settings.canvasMotionEnabled,
                                    showHeartBurst = settings.playerDoubleTapAction == PlayerGestureAction.LIKE,
                                    accentColor = accentColor,
                                    inkColor = inkColor,
                                    onSwipeNext = onNext,
                                    onSwipePrev = onPrevious,
                                    onDoubleTapLike = handleDoubleTap,
                                )
                            } else {
                                ArtworkStage(
                                    track = track,
                                    playing = playing,
                                    isLiked = isLiked,
                                    baseArtRadiusDp = settings.artworkRadiusDp,
                                    artworkScalePct = settings.artworkScalePct,
                                    canvasMotionEnabled = settings.canvasMotionEnabled,
                                    showHeartBurst = settings.playerDoubleTapAction == PlayerGestureAction.LIKE,
                                    artworkColors = artworkColors,
                                    onSwipeNext = onNext,
                                    onSwipePrev = onPrevious,
                                    onDoubleTapLike = handleDoubleTap,
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            AnimatedContent(
                                targetState = activePane,
                                transitionSpec = {
                                    (fadeIn(tween(200)) + scaleIn(initialScale = 0.96f, animationSpec = AriaMotion.spatialFast())) togetherWith
                                        (fadeOut(tween(150)) + scaleOut(targetScale = 0.96f))
                                },
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                label = "widePane",
                            ) { pane ->
                                when (pane) {
                                    PlayerPane.LYRICS -> if (isM3E) {
                                        M3ELyricsStage(
                                            track = track,
                                            lyrics = lyrics,
                                            loading = lyricsLoading,
                                            translatedLines = translatedLyrics,
                                            translating = translatingLyrics,
                                            romanizeEnabled = settings.lyricsRomanize,
                                            positionMsFlow = positionMsFlow,
                                            syncOffsetMs = settings.lyricsSyncOffsetMs,
                                            fontScale = settings.lyricsFontScale,
                                            centered = settings.lyricsCentered,
                                            inactiveBlur = settings.lyricsInactiveBlur,
                                            lineSpacingScale = settings.lyricsLineSpacing,
                                            wordSweepEnabled = settings.lyricsWordSweep,
                                            playing = playing,
                                            accentColor = accentColor,
                                            onAccentColor = onAccentColor,
                                            inkColor = inkColor,
                                            selectingForShare = selectingLyricsForShare,
                                            selectedLines = selectedLyricLines,
                                            onToggleSelectMode = {
                                                selectingLyricsForShare = !selectingLyricsForShare
                                                if (!selectingLyricsForShare) selectedLyricLines.clear()
                                            },
                                            onToggleRomanize = onToggleRomanize,
                                            onTranslate = onTranslateLyrics,
                                            onExportLrc = onExportLyricsLrc,
                                            onExportTxt = onExportLyricsTxt,
                                            onOpenShareCard = { showShareLyricCard = true },
                                            onOpenOffsetDialog = { showOffsetDialog = true },
                                            onOpenManualSearch = { showManualLyricsDialog = true },
                                            onSeekTo = { target -> onSeek((target - settings.lyricsSyncOffsetMs).coerceAtLeast(0L)) },
                                            onRefresh = onRefreshLyrics,
                                        )
                                    } else {
                                        LyricsStage(
                                            track = track,
                                            lyrics = lyrics,
                                            loading = lyricsLoading,
                                            translatedLines = translatedLyrics,
                                            translating = translatingLyrics,
                                            romanizeEnabled = settings.lyricsRomanize,
                                            positionMsFlow = positionMsFlow,
                                            syncOffsetMs = settings.lyricsSyncOffsetMs,
                                            fontScale = settings.lyricsFontScale,
                                            centered = settings.lyricsCentered,
                                            inactiveBlur = settings.lyricsInactiveBlur,
                                            lineSpacingScale = settings.lyricsLineSpacing,
                                            wordSweepEnabled = settings.lyricsWordSweep,
                                            accentColor = artworkColors.primary,
                                            selectingForShare = selectingLyricsForShare,
                                            selectedLines = selectedLyricLines,
                                            onToggleSelectMode = {
                                                selectingLyricsForShare = !selectingLyricsForShare
                                                if (!selectingLyricsForShare) selectedLyricLines.clear()
                                            },
                                            onToggleRomanize = onToggleRomanize,
                                            onTranslate = onTranslateLyrics,
                                            onExportLrc = onExportLyricsLrc,
                                            onExportTxt = onExportLyricsTxt,
                                            onOpenShareCard = { showShareLyricCard = true },
                                            onOpenOffsetDialog = { showOffsetDialog = true },
                                            onOpenManualSearch = { showManualLyricsDialog = true },
                                            onSeekTo = { target -> onSeek((target - settings.lyricsSyncOffsetMs).coerceAtLeast(0L)) },
                                            onRefresh = onRefreshLyrics,
                                        )
                                    }
                                    PlayerPane.QUEUE -> if (isM3E) {
                                        M3EQueueStage(
                                            queue = queue,
                                            currentIndex = currentIndex,
                                            playing = playing,
                                            accentColor = accentColor,
                                            inkColor = inkColor,
                                            onSelect = onQueueSelect,
                                            onMove = onQueueMove,
                                            onRemove = onQueueRemove,
                                            onClear = onQueueClear,
                                        )
                                    } else {
                                        QueueStage(
                                            queue = queue,
                                            currentIndex = currentIndex,
                                            playing = playing,
                                            accentColor = artworkColors.primary,
                                            onSelect = onQueueSelect,
                                            onMove = onQueueMove,
                                            onRemove = onQueueRemove,
                                            onClear = onQueueClear,
                                        )
                                    }
                                    PlayerPane.ARTWORK -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
                                        if (isM3E) {
                                            M3EMetadataDeck(
                                                track = track,
                                                isLiked = isLiked,
                                                accent = accentColor,
                                                inkColor = inkColor,
                                                onOpenAlbum = onOpenAlbum,
                                                onOpenArtist = onOpenArtist,
                                                onToggleLike = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onToggleLike()
                                                },
                                            )
                                        } else {
                                            PlayerMetadataRow(
                                                track = track,
                                                isLiked = isLiked,
                                                accent = artworkColors.primary,
                                                onOpenAlbum = onOpenAlbum,
                                                onOpenArtist = onOpenArtist,
                                                onToggleLike = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onToggleLike()
                                                },
                                            )
                                        }
                                    }
                                    PlayerPane.VIDEO -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        VideoModePane(
                                            track = track,
                                            playing = playing,
                                            positionMsFlow = positionMsFlow,
                                            lyrics = lyrics,
                                            syncOffsetMs = settings.lyricsSyncOffsetMs,
                                            accentColor = artworkColors.primary,
                                        )
                                    }
                                }
                            }
                            if (activePane != PlayerPane.ARTWORK) {
                                Spacer(Modifier.height(10.dp))
                                if (isM3E) {
                                    M3EMetadataDeck(
                                        track = track,
                                        isLiked = isLiked,
                                        accent = accentColor,
                                        inkColor = inkColor,
                                        onOpenAlbum = onOpenAlbum,
                                        onOpenArtist = onOpenArtist,
                                        onToggleLike = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onToggleLike()
                                        },
                                    )
                                } else {
                                    PlayerMetadataRow(
                                        track = track,
                                        isLiked = isLiked,
                                        accent = artworkColors.primary,
                                        onOpenAlbum = onOpenAlbum,
                                        onOpenArtist = onOpenArtist,
                                        onToggleLike = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onToggleLike()
                                        },
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            PlayerSeekSection(
                                positionMsFlow = positionMsFlow,
                                durationMsFlow = durationMsFlow,
                                playing = playing,
                                accentColor = accentColor,
                                inkColor = inkColor,
                                seekBarStyle = settings.seekBarStyle,
                                loopStartMs = loopStartMs,
                                loopEndMs = loopEndMs,
                                onClearLoop = onClearLoop,
                                onSeek = onSeek,
                            )
                            Spacer(Modifier.height(16.dp))
                            if (isM3E) {
                                M3EConnectedTransportDeck(
                                    playing = playing,
                                    buffering = buffering,
                                    shuffleEnabled = shuffleEnabled,
                                    repeatMode = repeatMode,
                                    accentColor = accentColor,
                                    onAccentColor = onAccentColor,
                                    inkColor = inkColor,
                                    onToggleShuffle = onToggleShuffle,
                                    onPrevious = onPrevious,
                                    onTogglePlay = onTogglePlay,
                                    onNext = onNext,
                                    onCycleRepeat = onCycleRepeat,
                                )
                            } else {
                                PlayerTransportRow(
                                    playing = playing,
                                    buffering = buffering,
                                    shuffleEnabled = shuffleEnabled,
                                    repeatMode = repeatMode,
                                    accentColor = artworkColors.primary,
                                    onToggleShuffle = onToggleShuffle,
                                    onPrevious = onPrevious,
                                    onTogglePlay = onTogglePlay,
                                    onNext = onNext,
                                    onCycleRepeat = onCycleRepeat,
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Spacer(Modifier.height(10.dp))
                        // Generous hero stage: Artwork / Lyrics / Queue
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            AnimatedContent(
                                targetState = activePane,
                                transitionSpec = {
                                    (fadeIn(tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = AriaMotion.spatialFast())) togetherWith
                                        (fadeOut(tween(150)) + scaleOut(targetScale = 0.96f))
                                },
                                label = "playerPane",
                            ) { pane ->
                                when (pane) {
                                    PlayerPane.ARTWORK -> if (isM3E) {
                                        M3EArtworkStage(
                                            track = track,
                                            playing = playing,
                                            isLiked = isLiked,
                                            baseArtRadiusDp = settings.artworkRadiusDp,
                                            artworkScalePct = settings.artworkScalePct,
                                            canvasMotionEnabled = settings.canvasMotionEnabled,
                                            showHeartBurst = settings.playerDoubleTapAction == PlayerGestureAction.LIKE,
                                            accentColor = accentColor,
                                            inkColor = inkColor,
                                            onSwipeNext = onNext,
                                            onSwipePrev = onPrevious,
                                            onDoubleTapLike = handleDoubleTap,
                                        )
                                    } else {
                                        ArtworkStage(
                                            track = track,
                                            playing = playing,
                                            isLiked = isLiked,
                                            baseArtRadiusDp = settings.artworkRadiusDp,
                                            artworkScalePct = settings.artworkScalePct,
                                            canvasMotionEnabled = settings.canvasMotionEnabled,
                                            showHeartBurst = settings.playerDoubleTapAction == PlayerGestureAction.LIKE,
                                            artworkColors = artworkColors,
                                            onSwipeNext = onNext,
                                            onSwipePrev = onPrevious,
                                            onDoubleTapLike = handleDoubleTap,
                                        )
                                    }
                                    PlayerPane.VIDEO -> VideoModePane(
                                        track = track,
                                        playing = playing,
                                        positionMsFlow = positionMsFlow,
                                        lyrics = lyrics,
                                        syncOffsetMs = settings.lyricsSyncOffsetMs,
                                        accentColor = artworkColors.primary,
                                    )
                                    PlayerPane.LYRICS -> if (isM3E) {
                                        M3ELyricsStage(
                                            track = track,
                                            lyrics = lyrics,
                                            loading = lyricsLoading,
                                            translatedLines = translatedLyrics,
                                            translating = translatingLyrics,
                                            romanizeEnabled = settings.lyricsRomanize,
                                            positionMsFlow = positionMsFlow,
                                            syncOffsetMs = settings.lyricsSyncOffsetMs,
                                            fontScale = settings.lyricsFontScale,
                                            centered = settings.lyricsCentered,
                                            inactiveBlur = settings.lyricsInactiveBlur,
                                            lineSpacingScale = settings.lyricsLineSpacing,
                                            wordSweepEnabled = settings.lyricsWordSweep,
                                            playing = playing,
                                            accentColor = accentColor,
                                            onAccentColor = onAccentColor,
                                            inkColor = inkColor,
                                            selectingForShare = selectingLyricsForShare,
                                            selectedLines = selectedLyricLines,
                                            onToggleSelectMode = {
                                                selectingLyricsForShare = !selectingLyricsForShare
                                                if (!selectingLyricsForShare) selectedLyricLines.clear()
                                            },
                                            onToggleRomanize = onToggleRomanize,
                                            onTranslate = onTranslateLyrics,
                                            onExportLrc = onExportLyricsLrc,
                                            onExportTxt = onExportLyricsTxt,
                                            onOpenShareCard = { showShareLyricCard = true },
                                            onOpenOffsetDialog = { showOffsetDialog = true },
                                            onOpenManualSearch = { showManualLyricsDialog = true },
                                            onSeekTo = { target -> onSeek((target - settings.lyricsSyncOffsetMs).coerceAtLeast(0L)) },
                                            onRefresh = onRefreshLyrics,
                                        )
                                    } else {
                                        LyricsStage(
                                            track = track,
                                            lyrics = lyrics,
                                            loading = lyricsLoading,
                                            translatedLines = translatedLyrics,
                                            translating = translatingLyrics,
                                            romanizeEnabled = settings.lyricsRomanize,
                                            positionMsFlow = positionMsFlow,
                                            syncOffsetMs = settings.lyricsSyncOffsetMs,
                                            fontScale = settings.lyricsFontScale,
                                            centered = settings.lyricsCentered,
                                            inactiveBlur = settings.lyricsInactiveBlur,
                                            lineSpacingScale = settings.lyricsLineSpacing,
                                            wordSweepEnabled = settings.lyricsWordSweep,
                                            accentColor = artworkColors.primary,
                                            selectingForShare = selectingLyricsForShare,
                                            selectedLines = selectedLyricLines,
                                            onToggleSelectMode = {
                                                selectingLyricsForShare = !selectingLyricsForShare
                                                if (!selectingLyricsForShare) selectedLyricLines.clear()
                                            },
                                            onToggleRomanize = onToggleRomanize,
                                            onTranslate = onTranslateLyrics,
                                            onExportLrc = onExportLyricsLrc,
                                            onExportTxt = onExportLyricsTxt,
                                            onOpenShareCard = { showShareLyricCard = true },
                                            onOpenOffsetDialog = { showOffsetDialog = true },
                                            onOpenManualSearch = { showManualLyricsDialog = true },
                                            onSeekTo = { target -> onSeek((target - settings.lyricsSyncOffsetMs).coerceAtLeast(0L)) },
                                            onRefresh = onRefreshLyrics,
                                        )
                                    }
                                    PlayerPane.QUEUE -> if (isM3E) {
                                        M3EQueueStage(
                                            queue = queue,
                                            currentIndex = currentIndex,
                                            playing = playing,
                                            accentColor = accentColor,
                                            inkColor = inkColor,
                                            onSelect = onQueueSelect,
                                            onMove = onQueueMove,
                                            onRemove = onQueueRemove,
                                            onClear = onQueueClear,
                                        )
                                    } else {
                                        QueueStage(
                                            queue = queue,
                                            currentIndex = currentIndex,
                                            playing = playing,
                                            accentColor = artworkColors.primary,
                                            onSelect = onQueueSelect,
                                            onMove = onQueueMove,
                                            onRemove = onQueueRemove,
                                            onClear = onQueueClear,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        if (isM3E) {
                                M3EMetadataDeck(
                                    track = track,
                                    isLiked = isLiked,
                                    accent = accentColor,
                                    inkColor = inkColor,
                                    onOpenAlbum = onOpenAlbum,
                                    onOpenArtist = onOpenArtist,
                                    onToggleLike = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleLike()
                                    },
                                )
                        } else {
                            PlayerMetadataRow(
                                track = track,
                                isLiked = isLiked,
                                accent = artworkColors.primary,
                                onOpenAlbum = onOpenAlbum,
                                onOpenArtist = onOpenArtist,
                                onToggleLike = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleLike()
                                },
                            )
                        }

                        Spacer(Modifier.height(12.dp))

                        PlayerSeekSection(
                            positionMsFlow = positionMsFlow,
                            durationMsFlow = durationMsFlow,
                            playing = playing,
                            accentColor = accentColor,
                            inkColor = inkColor,
                            seekBarStyle = settings.seekBarStyle,
                            loopStartMs = loopStartMs,
                            loopEndMs = loopEndMs,
                            onClearLoop = onClearLoop,
                            onSeek = onSeek,
                        )

                        Spacer(Modifier.height(16.dp))

                        if (isM3E) {
                            M3EConnectedTransportDeck(
                                playing = playing,
                                buffering = buffering,
                                shuffleEnabled = shuffleEnabled,
                                repeatMode = repeatMode,
                                accentColor = accentColor,
                                onAccentColor = onAccentColor,
                                inkColor = inkColor,
                                onToggleShuffle = onToggleShuffle,
                                onPrevious = onPrevious,
                                onTogglePlay = onTogglePlay,
                                onNext = onNext,
                                onCycleRepeat = onCycleRepeat,
                            )
                        } else {
                            PlayerTransportRow(
                                playing = playing,
                                buffering = buffering,
                                shuffleEnabled = shuffleEnabled,
                                repeatMode = repeatMode,
                                accentColor = artworkColors.primary,
                                onToggleShuffle = onToggleShuffle,
                                onPrevious = onPrevious,
                                onTogglePlay = onTogglePlay,
                                onNext = onNext,
                                onCycleRepeat = onCycleRepeat,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            if (isM3E) {
                M3EBottomDock(
                    lyricsSelected = activePane == PlayerPane.LYRICS,
                    queueSelected = activePane == PlayerPane.QUEUE,
                    queueCount = queue.size,
                    route = route,
                    sleepTimerRemainingMs = sleepTimerRemainingMs,
                    sleepAfterTrack = sleepAfterTrack,
                    playbackSpeed = playbackSpeed,
                    eqEnabled = settings.eqEnabled,
                    playing = playing,
                    showRoutePill = settings.showBottomRoutePill,
                    accentColor = accentColor,
                    inkColor = inkColor,
                    onToggleLyrics = { activePane = if (activePane == PlayerPane.LYRICS) PlayerPane.ARTWORK else PlayerPane.LYRICS },
                    onToggleQueue = { activePane = if (activePane == PlayerPane.QUEUE) PlayerPane.ARTWORK else PlayerPane.QUEUE },
                    onOpenStatusAction = {
                        when {
                            sleepAfterTrack || sleepTimerRemainingMs != null -> showSleepSheet = true
                            playbackSpeed != 1f -> showSpeedSheet = true
                            else -> showSignalSheet = true
                        }
                    },
                )
            } else {
                // Minimal 3-slot bottom bar: Lyrics | subtle Output/Status pill | Queue
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MinimalPaneToggleButton(
                        icon = Icons.Rounded.Lyrics,
                        contentDescription = "Lyrics",
                        selected = activePane == PlayerPane.LYRICS,
                        accent = artworkColors.primary,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            activePane = if (activePane == PlayerPane.LYRICS) PlayerPane.ARTWORK else PlayerPane.LYRICS
                        },
                    )

                    val statusText = when {
                        sleepAfterTrack -> "Stops after song"
                        sleepTimerRemainingMs != null -> "${(sleepTimerRemainingMs / 60_000L) + 1}m timer"
                        playbackSpeed != 1f -> "${formatRate(playbackSpeed)} speed"
                        else -> route.label
                    }
                    val routeIcon = when {
                        sleepAfterTrack || sleepTimerRemainingMs != null -> Icons.Rounded.Bedtime
                        playbackSpeed != 1f -> Icons.Rounded.Speed
                        route.isUsb -> Icons.Rounded.Usb
                        route.isBluetooth -> Icons.Rounded.BluetoothAudio
                        route.isWired -> Icons.Rounded.Headphones
                        else -> Icons.Rounded.Speaker
                    }
                    if (settings.showBottomRoutePill) {
                        val chipSrc = remember { MutableInteractionSource() }
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.08f),
                            onClick = {
                                when {
                                    sleepAfterTrack || sleepTimerRemainingMs != null -> showSleepSheet = true
                                    playbackSpeed != 1f -> showSpeedSheet = true
                                    else -> showSignalSheet = true
                                }
                            },
                            interactionSource = chipSrc,
                            modifier = Modifier.expressivePressScale(0.94f, chipSrc),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    routeIcon,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.72f),
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 1,
                                )
                                if (RustCore.isAvailable && settings.eqEnabled) {
                                    AriaPulseDot(
                                        color = artworkColors.primary,
                                        active = playing,
                                        dotSize = 5.dp,
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(Modifier.width(12.dp))
                    }

                    MinimalPaneToggleButton(
                        icon = Icons.Rounded.QueueMusic,
                        contentDescription = "Queue",
                        selected = activePane == PlayerPane.QUEUE,
                        accent = artworkColors.primary,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            activePane = if (activePane == PlayerPane.QUEUE) PlayerPane.ARTWORK else PlayerPane.QUEUE
                        },
                    )
                }
            }
        }
    }

    // Unified grouped M3E Player Actions Sheet (keeps main player serene & minimal)
    if (showMoreSheet) {
        ModalBottomSheet(onDismissRequest = { showMoreSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header preview
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                ) {
                    ArtImage(track.thumbnailUrl, track.title, shape = RoundedCornerShape(12.dp), modifier = Modifier.size(48.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(track.artistText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                // Group 1: Library & Discovery
                val group1 = listOf(
                    Triple(Icons.Rounded.PlaylistAdd, "Add to playlist") { showMoreSheet = false; onAddToPlaylist() },
                    Triple(Icons.Rounded.Radio, "Start radio mix") { showMoreSheet = false; onStartRadio() },
                    Triple(
                        if (isCached) Icons.Rounded.DeleteOutline else Icons.Rounded.OfflinePin,
                        if (isCached) "Remove offline copy" else "Save for offline",
                    ) { showMoreSheet = false; onToggleOffline() },
                    Triple(Icons.Rounded.Share, "Share song link") {
                        showMoreSheet = false
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "${track.title} — ${track.artistText}\nhttps://music.youtube.com/watch?v=${track.id}",
                            )
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share song"))
                    },
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    group1.forEachIndexed { idx, (icon, label, action) ->
                        GroupedSheetRow(icon, label, null, groupedItemShape(idx, group1.size), action)
                    }
                }

                // Group 2: Audio & Playback Tools
                val group2 = listOf(
                    Triple(
                        Icons.Rounded.Equalizer,
                        "Equalizer & audio FX",
                    ) { showMoreSheet = false; onOpenEqualizer() },
                    Triple(
                        Icons.Rounded.GraphicEq,
                        "Audio signal path",
                    ) { showMoreSheet = false; showSignalSheet = true },
                    Triple(
                        Icons.Rounded.Info,
                        "Acoustic quality audit",
                    ) { showMoreSheet = false; onInspectQuality() },
                    Triple(
                        Icons.Rounded.Bedtime,
                        "Sleep timer",
                    ) { showMoreSheet = false; showSleepSheet = true },
                    Triple(
                        Icons.Rounded.Speed,
                        "Playback speed & pitch",
                    ) { showMoreSheet = false; showSpeedSheet = true },
                    Triple(
                        Icons.Rounded.Bedtime,
                        "Always-On Display (AOD)",
                    ) { showMoreSheet = false; showAod = true },
                )
                val group2Subtitles = listOf(
                    when {
                        settings.bitPerfectMode -> "Bit-Perfect bypass"
                        RustCore.isAvailable -> "Rust DSP · ${if (settings.eqEnabled) "Active" else "Bypass"}"
                        settings.eqEnabled -> "Active"
                        else -> "Off"
                    },
                    streamStats?.shortBadge ?: route.label,
                    "1024-pt FFT spectrogram",
                    when {
                        sleepAfterTrack -> "End of song"
                        sleepTimerRemainingMs != null -> "${(sleepTimerRemainingMs / 60_000L) + 1}m left"
                        else -> "Off"
                    },
                    if (playbackSpeed != 1f || playbackPitch != 1f) "${formatRate(playbackSpeed)} · pitch ${formatRate(playbackPitch)}" else "1.0x",
                    "OLED burn-in safe",
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    group2.forEachIndexed { idx, (icon, label, action) ->
                        GroupedSheetRow(icon, label, group2Subtitles[idx], groupedItemShape(idx, group2.size), action)
                    }
                }

                // Group 3: Aria Signature Modes & Studio
                val group3 = listOf(
                    Triple(
                        Icons.Rounded.Tune,
                        "Player layout studio",
                    ) { showMoreSheet = false; showStudio = true },
                    Triple(
                        Icons.Rounded.GraphicEq,
                        if (activePane == PlayerPane.VIDEO) "Back to artwork" else "Music video mode",
                    ) {
                        showMoreSheet = false
                        activePane = if (activePane == PlayerPane.VIDEO) PlayerPane.ARTWORK else PlayerPane.VIDEO
                    },
                    Triple(
                        Icons.Rounded.Loop,
                        "Aria Rotary Deck",
                    ) { showMoreSheet = false; showIpod = true },
                    Triple(
                        Icons.Rounded.Bedtime,
                        "Bedside clock mode",
                    ) { showMoreSheet = false; showBedside = true },
                )
                val group3Subtitles = listOf(
                    "Seek bar, radius & backdrop",
                    "Muted synced video + Rust DSP",
                    "Orbital jog dial & cover orbit",
                    "Nightstand dimmer & sleep chips",
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    group3.forEachIndexed { idx, (icon, label, action) ->
                        GroupedSheetRow(icon, label, group3Subtitles[idx], groupedItemShape(idx, group3.size), action)
                    }
                }

                // A-B Section Loop compact pill row
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Loop, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Text("A–B loop", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    Surface(
                        shape = CircleShape,
                        color = if (loopStartMs != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        onClick = onSetLoopA,
                    ) {
                        Text(loopStartMs?.let { "A ${it.formatDuration()}" } ?: "Set A", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (loopEndMs != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        onClick = onSetLoopB,
                    ) {
                        Text(loopEndMs?.let { "B ${it.formatDuration()}" } ?: "Set B", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                    }
                    if (loopStartMs != null || loopEndMs != null) {
                        TextButton(onClick = onClearLoop) { Text("Clear") }
                    }
                }
            }
        }
    }

    if (showSignalSheet) {
        ModalBottomSheet(onDismissRequest = { showSignalSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Audio Signal Path", style = MaterialTheme.typography.titleLarge)
                }
                LiveAudioChainPill(
                    streamStats = streamStats,
                    eqEnabled = settings.eqEnabled,
                    normalizationEnabled = settings.audioNormalization,
                    accentColor = artworkColors.primary,
                    bitPerfectMode = settings.bitPerfectMode,
                    crossfeedActive = !settings.bitPerfectMode && settings.crossfeedPreset != com.aria.music.constants.CrossfeedPreset.OFF,
                )
                if (streamStats == null) {
                    Text("No active stream metadata yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    SignalRow("Quality tier", streamStats.qualityTierBadge)
                    SignalRow("Codec", "${streamStats.codec}${if (streamStats.itag > 0) " (itag ${streamStats.itag})" else ""}")
                    if (streamStats.bitrateKbps > 0) SignalRow("Bitrate", "${streamStats.bitrateKbps} kbps")
                    streamStats.sampleRateHz?.let { SignalRow("Sample rate", "$it Hz") }
                    streamStats.bitDepth?.let { SignalRow("Bit depth", "$it-bit · ${streamStats.channelCount}ch") }
                    streamStats.nominalPcmKbps?.let { SignalRow("Decoded PCM rate", "$it kbps") }
                    SignalRow("MIME type", streamStats.mimeType)
                    SignalRow("Source client", streamStats.sourceClient)
                    SignalRow("Resolver backend", streamStats.backendName)
                    streamStats.loudnessDb?.let { SignalRow("YouTube loudness", String.format("%.2f dB", it)) }
                    streamStats.replayGainDb?.let { SignalRow("ReplayGain tag", String.format("%+.2f dB", it)) }
                    if (streamStats.expiresInSeconds > 0) {
                        SignalRow("URL expires in", "${streamStats.expiresInSeconds / 60} min")
                    }
                    streamStats.contentLengthBytes?.let {
                        SignalRow("Stream size", String.format("%.1f MB", it / (1024.0 * 1024.0)))
                    }
                }
                val crossmixPlan = remember(track.id, queue, currentIndex) {
                    com.aria.music.crossmix.CrossmixPlanner.recommend(track, queue.getOrNull(currentIndex + 1))
                }
                SignalRow("CrossMix suggestion", "${crossmixPlan.recommendedMode.label}${if (crossmixPlan.recommendedSeconds > 0) " (${crossmixPlan.recommendedSeconds}s)" else ""}")
                Button(
                    onClick = {
                        showSignalSheet = false
                        onInspectQuality()
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Inspect acoustic quality (Spectrogram)")
                }
            }
        }
    }

    if (showSleepSheet) {
        ModalBottomSheet(onDismissRequest = { showSleepSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("Sleep timer", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 8.dp))
                val presets = listOf(10, 15, 30, 45, 60, 90)
                presets.forEachIndexed { idx, min ->
                    Surface(
                        shape = groupedItemShape(idx, presets.size + 1),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        onClick = {
                            onSetSleepMinutes(min)
                            showSleepSheet = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("$min minutes", modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Surface(
                    shape = groupedItemShape(presets.size, presets.size + 1),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    onClick = {
                        onSleepAfterTrack()
                        showSleepSheet = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "End of current song",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                if (sleepTimerRemainingMs != null || sleepAfterTrack) {
                    TextButton(
                        onClick = {
                            onCancelSleep()
                            showSleepSheet = false
                        },
                        modifier = Modifier.align(Alignment.End).padding(top = 4.dp),
                    ) { Text("Turn off timer") }
                }
            }
        }
    }

    if (showSpeedSheet) {
        var speed by remember { mutableFloatStateOf(playbackSpeed) }
        var pitch by remember { mutableFloatStateOf(playbackPitch) }
        ModalBottomSheet(onDismissRequest = { showSpeedSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("Playback speed & pitch", style = MaterialTheme.typography.titleLarge)
                Text("Speed: ${String.format("%.2fx", speed)}", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = speed,
                    onValueChange = {
                        speed = it
                        onSetSpeedPitch(speed, pitch)
                    },
                    valueRange = 0.5f..2.0f,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { preset ->
                        val selected = abs(speed - preset) < 0.03f
                        val shape by animateDpAsState(if (selected) 10.dp else 20.dp, AriaMotion.spatialFast(), label = "spdCorner")
                        Surface(
                            shape = RoundedCornerShape(shape),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = {
                                speed = preset
                                onSetSpeedPitch(speed, pitch)
                            },
                        ) {
                            Text("${preset}x", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                        }
                    }
                }
                Text("Pitch: ${String.format("%.2fx", pitch)}", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = pitch,
                    onValueChange = {
                        pitch = it
                        onSetSpeedPitch(speed, pitch)
                    },
                    valueRange = 0.5f..2.0f,
                )
                TextButton(
                    onClick = {
                        speed = 1.0f
                        pitch = 1.0f
                        onSetSpeedPitch(1.0f, 1.0f)
                    },
                    modifier = Modifier.align(Alignment.End),
                ) { Text("Reset") }
            }
        }
    }

    if (showOffsetDialog) {
        val nextCue = lyrics?.takeIf { it.synced }?.lines?.firstOrNull { it.text.isNotBlank() && it.startMs >= 0L }
        LyricsSyncOffsetDialog(
            currentOffsetMs = settings.lyricsSyncOffsetMs,
            currentPositionMs = positionMsFlow.value,
            firstLyricLineMs = nextCue?.startMs,
            firstLyricLineText = nextCue?.text,
            onApply = onSetLyricsOffset,
            onDismiss = { showOffsetDialog = false },
        )
    }

    if (showManualLyricsDialog) {
        ManualLyricsSearchDialog(
            initialQuery = "${track.title} ${track.artistText}",
            results = manualLyricsResults,
            searching = manualLyricsSearching,
            onSearch = onManualLyricsSearch,
            onSelect = onApplyManualLyrics,
            onDismiss = { showManualLyricsDialog = false },
        )
    }

    if (showShareLyricCard && selectedLyricLines.isNotEmpty()) {
        LyricsShareDialog(
            track = track,
            lines = selectedLyricLines.toList(),
            artworkColors = artworkColors,
            onDismiss = { showShareLyricCard = false },
        )
    }

    if (showAod) {
        AodPlayerOverlay(
            track = track,
            playing = playing,
            accentColor = artworkColors.primary,
            onTogglePlay = onTogglePlay,
            onPrevious = onPrevious,
            onNext = onNext,
            onExit = { showAod = false },
        )
    }

    if (showIpod) {
        IpodPlayerOverlay(
            track = track,
            queue = queue,
            currentIndex = currentIndex,
            playing = playing,
            positionMsFlow = positionMsFlow,
            durationMsFlow = durationMsFlow,
            accentColor = artworkColors.primary,
            onTogglePlay = onTogglePlay,
            onSeek = onSeek,
            onPrevious = onPrevious,
            onNext = onNext,
            onSelectQueueIndex = onQueueSelect,
            onExit = { showIpod = false },
        )
    }

    if (showBedside) {
        BedsideClockOverlay(
            track = track,
            playing = playing,
            sleepTimerRemainingMs = sleepTimerRemainingMs,
            sleepAfterTrack = sleepAfterTrack,
            accentColor = artworkColors.primary,
            onTogglePlay = onTogglePlay,
            onPrevious = onPrevious,
            onNext = onNext,
            onSetSleepMinutes = onSetSleepMinutes,
            onSleepAfterTrack = onSleepAfterTrack,
            onCancelSleep = onCancelSleep,
            onExit = { showBedside = false },
        )
    }

    if (showStudio) {
        PlayerStudioSheet(
            settings = settings,
            onSelectBackdrop = onSelectBackdrop,
            onSelectSeekBarStyle = onSelectSeekBarStyle,
            onArtworkRadiusChange = onArtworkRadiusChange,
            onArtworkScaleChange = onArtworkScaleChange,
            onToggleCanvasMotion = onToggleCanvasMotion,
            onToggleBottomRoutePill = onToggleBottomRoutePill,
            onDismiss = { showStudio = false },
        )
    }
}

@Composable
private fun PlayerMetadataRow(
    track: MediaMetadata,
    isLiked: Boolean,
    accent: Color,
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
                (fadeIn(tween(210)) + slideInVertically { it / 3 }) togetherWith
                    (fadeOut(tween(140)) + slideOutVertically { -it / 3 })
            },
            modifier = Modifier.weight(1f),
            label = "npTitleSwap",
        ) { (_, meta) ->
            Column {
                Text(
                    text = meta.first,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier
                        .basicMarquee()
                        .clickable(enabled = track.album != null) { track.album?.id?.let(onOpenAlbum) },
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = meta.second,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.68f),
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
            onToggle = onToggleLike,
        )
    }
}

/** Strictly isolated tick consumer: only this tiny subtree recomposes while audio plays. */
@Composable
private fun PlayerSeekSection(
    positionMsFlow: StateFlow<Long>,
    durationMsFlow: StateFlow<Long>,
    playing: Boolean,
    accentColor: Color,
    seekBarStyle: com.aria.music.constants.SeekBarStyle,
    loopStartMs: Long?,
    loopEndMs: Long?,
    onClearLoop: () -> Unit,
    onSeek: (Long) -> Unit,
    inkColor: Color = Color.White,
) {
    val positionMs by positionMsFlow.collectAsState()
    val durationMs by durationMsFlow.collectAsState()
    var previewFraction by remember { mutableStateOf<Float?>(null) }

    val safeDuration = durationMs.coerceAtLeast(1L)
    val effectiveProgress = previewFraction ?: (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val shownPositionMs = (effectiveProgress * safeDuration).toLong()

    Column(modifier = Modifier.fillMaxWidth()) {
        ExpressiveWavySeekBar(
            progress = effectiveProgress,
            playing = playing,
            activeColor = accentColor,
            inactiveColor = inkColor.copy(alpha = 0.20f),
            seekBarStyle = seekBarStyle,
            onSeekPreview = { previewFraction = it },
            onSeekCommit = { frac -> onSeek((frac * safeDuration).toLong()) },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                shownPositionMs.formatDuration(),
                style = MaterialTheme.typography.labelSmall,
                color = inkColor.copy(alpha = 0.68f),
            )
            AnimatedVisibility(visible = loopStartMs != null || loopEndMs != null, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.20f),
                    onClick = onClearLoop,
                ) {
                    Text(
                        "A–B ${loopStartMs?.formatDuration() ?: "—"} / ${loopEndMs?.formatDuration() ?: "—"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                durationMs.formatDuration(),
                style = MaterialTheme.typography.labelSmall,
                color = inkColor.copy(alpha = 0.68f),
            )
        }
    }
}

@Composable
private fun PlayerTransportRow(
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
    var shuffleRotTarget by remember { mutableFloatStateOf(0f) }
    var repeatRotTarget by remember { mutableFloatStateOf(0f) }
    val shuffleRot by animateFloatAsState(shuffleRotTarget, AriaMotion.spatialDefault(), label = "shuffleRot")
    val repeatRot by animateFloatAsState(repeatRotTarget, AriaMotion.spatialDefault(), label = "repeatRot")
    val shuffleSrc = remember { MutableInteractionSource() }
    val repeatSrc = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
                    tint = if (shuffleEnabled) accentColor else Color.White.copy(alpha = 0.56f),
                    modifier = Modifier.graphicsLayer { rotationZ = shuffleRot },
                )
            }
            AnimatedVisibility(visible = shuffleEnabled, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                Box(Modifier.size(4.dp).clip(CircleShape).background(accentColor))
            }
        }
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            M3EReactivePlaybackRipple(
                playing = playing,
                color = accentColor,
                modifier = Modifier.size(86.dp),
            )
            ExpressivePlaybackTransport(
                playing = playing,
                buffering = buffering,
                primaryContainer = accentColor,
                onPrimaryContainer = Color(0xFF0D0C10),
                secondaryContainer = Color.White.copy(alpha = 0.13f),
                onSecondaryContainer = Color.White,
                onPrevious = onPrevious,
                onPlayPause = onTogglePlay,
                onNext = onNext,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
                    tint = if (repeatMode != Player.REPEAT_MODE_OFF) accentColor else Color.White.copy(alpha = 0.56f),
                    modifier = Modifier.graphicsLayer { rotationZ = repeatRot },
                )
            }
            AnimatedVisibility(visible = repeatMode != Player.REPEAT_MODE_OFF, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                Box(Modifier.size(4.dp).clip(CircleShape).background(accentColor))
            }
        }
    }
}

@Composable
private fun MinimalPaneToggleButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.22f) else Color.Transparent,
        animationSpec = AriaMotion.effects(),
        label = "paneBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) accent else Color.White.copy(alpha = 0.72f),
        animationSpec = AriaMotion.effects(),
        label = "paneFg",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 0.96f,
        animationSpec = AriaMotion.spatialFast(),
        label = "paneScale",
    )
    val iconTilt by animateFloatAsState(
        targetValue = if (selected) -6f else 0f,
        animationSpec = AriaMotion.spatialFast(),
        label = "paneTilt",
    )
    val src = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(if (selected) M3EShapes.cookie4 else CircleShape)
            .background(bg)
            .m3ePressSquish(src, pressedScale = 0.88f)
            .clickable(
                interactionSource = src,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier
                .size(23.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                    rotationZ = iconTilt
                },
        )
    }
}

@Composable
private fun ArtworkStage(
    track: MediaMetadata,
    playing: Boolean,
    isLiked: Boolean,
    baseArtRadiusDp: Int,
    artworkScalePct: Int = 100,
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
    val artScale by animateFloatAsState(
        targetValue = if (playing || !motionEnabled) 1.0f else 0.90f,
        animationSpec = AriaMotion.spatialDefault(),
        label = "artScale",
    )
    val artCorner by animateDpAsState(
        targetValue = if (playing) baseArtRadiusDp.dp else (baseArtRadiusDp + 8).coerceAtMost(44).dp,
        animationSpec = AriaMotion.spatialDefault(),
        label = "artCorner",
    )
    var dragX by remember { mutableFloatStateOf(0f) }
    var detentFired by remember { mutableStateOf(false) }
    val animDragX by animateFloatAsState(dragX, AriaMotion.spatialFast(), label = "artDragX")

    val burstScale = remember { Animatable(0f) }
    val burstAlpha = remember { Animatable(0f) }
    var artBurstTrigger by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    val bassPulse = if (playing && motionEnabled) (liveRms.value * 0.048f).coerceIn(0f, 0.032f) else 0f
                    val s = artScale + bassPulse
                    translationX = animDragX
                    scaleX = s
                    scaleY = s
                    rotationZ = animDragX * 0.018f
                }
                .pointerInput(track.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            when {
                                dragX < -140f -> onSwipeNext()
                                dragX > 140f -> onSwipePrev()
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
                            val crossed = kotlin.math.abs(next) >= 140f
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
                                    burstScale.snapTo(0.4f)
                                    burstAlpha.snapTo(0.95f)
                                    launch { burstScale.animateTo(1.25f, AriaMotion.spatialFast()) }
                                    delay(280L)
                                    burstAlpha.animateTo(0f, tween(260))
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
            // Double-tap spark + heart burst feedback
            AriaSparkBurst(
                trigger = artBurstTrigger,
                color = artworkColors.primary,
                modifier = Modifier.align(Alignment.Center).size(168.dp),
            )
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = artworkColors.primary,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(88.dp)
                    .graphicsLayer {
                        scaleX = burstScale.value
                        scaleY = burstScale.value
                        alpha = burstAlpha.value
                    },
            )
        }
    }
}

@Composable
private fun LyricsStage(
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
    val scope = rememberCoroutineScope()
    val rawPosMs by positionMsFlow.collectAsState()
    val positionMs = rawPosMs + syncOffsetMs
    val listState = rememberLazyListState()
    var showOptionsSheet by remember { mutableStateOf(false) }

    val activeIdx = remember(lyrics, positionMs) {
        if (lyrics == null || !lyrics.synced) -1
        else lyrics.lines.indexOfLast { it.startMs <= positionMs + 120L }
    }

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
        // Minimal Material 3 Expressive lyrics header: quiet source pill + single options trigger
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.08f),
                onClick = onOpenManualSearch,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = lyrics?.provider?.displayName ?: "Lyrics",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.84f),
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
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.22f),
                    onClick = onToggleSelectMode,
                ) {
                    Text(
                        "Done",
                        color = accentColor,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            } else {
                IconButton(onClick = { showOptionsSheet = true }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Rounded.MoreHoriz,
                        contentDescription = "Lyrics options",
                        tint = Color.White.copy(alpha = 0.84f),
                        modifier = Modifier.size(22.dp),
                    )
                }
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
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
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
                    Text("No lyrics found", color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onOpenManualSearch) {
                        Text("Search manually", color = accentColor)
                    }
                    TextButton(onClick = onRefresh) {
                        Text("Retry providers", color = Color.White.copy(alpha = 0.65f))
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
                    contentPadding = PaddingValues(top = 56.dp, bottom = 72.dp),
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
                                !lyrics.synced -> 0.88f
                                isActive -> 1f
                                dist == 1 -> 0.48f
                                dist == 2 -> 0.30f
                                else -> 0.18f
                            },
                            animationSpec = AriaMotion.effects(),
                            label = "lyricAlpha",
                        )
                        val scale by animateFloatAsState(
                            targetValue = if (isActive && !selectingForShare) 1.04f else 0.96f,
                            animationSpec = AriaMotion.spatialFast(),
                            label = "lyricScale",
                        )

                        if (line.isInstrumental) {
                            if (isActive) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    contentAlignment = if (centered) Alignment.Center else Alignment.CenterStart,
                                ) {
                                    InstrumentalGapDots(color = accentColor)
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(if (isSelected) accentColor.copy(alpha = 0.20f) else Color.Transparent)
                                    .clickable {
                                        if (selectingForShare) {
                                            if (isSelected) selectedLines.remove(line.text)
                                            else if (selectedLines.size < 5) selectedLines.add(line.text)
                                        } else if (lyrics.synced) {
                                            onSeekTo(line.startMs)
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                val fontSize = (27f * fontScale).sp
                                val lineHeight = (35f * fontScale).sp
                                val romanized = remember(line.text, romanizeEnabled) {
                                    if (romanizeEnabled) LyricsTransliterator.romanize(line.text) else null
                                }
                                val translated = translatedLines?.getOrNull(idx)?.takeIf { it.isNotBlank() && it != line.text }
                                Column(
                                    horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                            transformOrigin = TransformOrigin(if (centered) 0.5f else 0f, 0.5f)
                                            if (inactiveBlur && lyrics.synced && !isActive && !selectingForShare &&
                                                android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
                                            ) {
                                                renderEffect = android.graphics.RenderEffect.createBlurEffect(
                                                    3.5f, 3.5f, android.graphics.Shader.TileMode.CLAMP,
                                                ).asComposeRenderEffect()
                                            } else {
                                                renderEffect = null
                                            }
                                        },
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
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
                                            color = Color.White,
                                            modifier = Modifier.graphicsLayer { this.alpha = alpha },
                                        )
                                    }
                                    if (romanized != null) {
                                        Text(
                                            text = romanized,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = accentColor.copy(alpha = if (isActive) 0.90f else 0.42f),
                                        )
                                    }
                                    if (translated != null) {
                                        Text(
                                            text = translated,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White.copy(alpha = if (isActive) 0.80f else 0.34f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Floating recenter pill — only shown when scrolled away from current synced line
                androidx.compose.animation.AnimatedVisibility(
                    visible = showRecenter,
                    enter = fadeIn(AriaMotion.effects()) + scaleIn(initialScale = 0.88f, animationSpec = AriaMotion.spatialFast()),
                    exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.88f),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accentColor.copy(alpha = 0.92f),
                        onClick = {
                            scope.launch {
                                listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
                            }
                        },
                    ) {
                        Text(
                            text = "Sync to current line",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF0D0C10),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        )
                    }
                }
            }
        }
    }

    // Grouped Material 3 Expressive Lyrics Options Sheet
    if (showOptionsSheet) {
        ModalBottomSheet(onDismissRequest = { showOptionsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "Lyrics options",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                val nonNullLyrics = lyrics?.takeIf { it.lines.isNotEmpty() }
                val primaryItems: List<Triple<ImageVector, String, () -> Unit>> = listOf(
                    Triple(Icons.Rounded.Search, "Search lyrics manually") {
                        showOptionsSheet = false; onOpenManualSearch()
                    },
                    Triple(Icons.Rounded.Tune, "Adjust sync timing") {
                        showOptionsSheet = false; onOpenOffsetDialog()
                    },
                    Triple(Icons.Rounded.Refresh, "Retry all providers") {
                        showOptionsSheet = false; onRefresh()
                    },
                )
                val primarySubs = listOf(
                    lyrics?.provider?.displayName,
                    if (syncOffsetMs != 0L) String.format("%+.1fs", syncOffsetMs / 1000.0) else "0.0s",
                    null,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    primaryItems.forEachIndexed { idx, (icon, label, action) ->
                        GroupedSheetRow(icon, label, primarySubs[idx], groupedItemShape(idx, primaryItems.size), action)
                    }
                }
                if (nonNullLyrics != null) {
                    val textItems: List<Triple<ImageVector, String, () -> Unit>> = listOf(
                        Triple(Icons.Rounded.Tune, if (romanizeEnabled) "Hide romanization" else "Romanize script (offline)") {
                            showOptionsSheet = false; onToggleRomanize()
                        },
                        Triple(
                            Icons.Rounded.Lyrics,
                            when {
                                translating -> "Translating…"
                                translatedLines != null -> "Hide translation"
                                else -> "Translate lyrics"
                            },
                        ) {
                            showOptionsSheet = false; onTranslate()
                        },
                        Triple(Icons.Rounded.Share, "Create lyric card") {
                            showOptionsSheet = false; onToggleSelectMode()
                        },
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        textItems.forEachIndexed { idx, (icon, label, action) ->
                            GroupedSheetRow(icon, label, null, groupedItemShape(idx, textItems.size), action)
                        }
                    }
                    val exportItems: List<Triple<ImageVector, String, () -> Unit>> = listOf(
                        Triple(Icons.Rounded.ContentCopy, "Copy lyrics") {
                            showOptionsSheet = false
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val text = nonNullLyrics.lines.joinToString("\n") { it.text }
                            cb.setPrimaryClip(ClipData.newPlainText("${track.title} lyrics", text))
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
                            GroupedSheetRow(icon, label, null, groupedItemShape(idx, exportItems.size), action)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstrumentalGapDots(color: Color) {
    val context = LocalContext.current
    val motion = LocalExpressiveMotionEnabled.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val powerSave = remember(context) {
        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
    }
    val animate = motion && !powerSave && lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val transition = if (animate) rememberInfiniteTransition(label = "gapDots") else null
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(8.dp)) {
        repeat(3) { i ->
            val aState = transition?.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    tween(550, delayMillis = i * 160, easing = FastOutSlowInEasing),
                    RepeatMode.Reverse,
                ),
                label = "dot$i",
            )
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .graphicsLayer { alpha = aState?.value ?: 0.6f }
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
private fun QueueStage(
    queue: List<MediaMetadata>,
    currentIndex: Int,
    playing: Boolean,
    accentColor: Color,
    onSelect: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onClear: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Up next · ${queue.size}", style = MaterialTheme.typography.titleMedium, color = Color.White)
            if (queue.isNotEmpty()) {
                TextButton(onClick = onClear) {
                    Text("Clear", color = accentColor)
                }
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(
                items = queue,
                key = { i, m -> "${i}_${m.id}" },
                contentType = { _, _ -> "queue_item" },
            ) { idx, item ->
                val isCurrent = idx == currentIndex
                val rowSrc = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .animateItem()
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isCurrent) accentColor.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.06f))
                        .expressivePressScale(0.97f, rowSrc)
                        .clickable(interactionSource = rowSrc, indication = null) { onSelect(idx) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ArtImage(
                        url = item.thumbnailUrl,
                        contentDescription = item.title,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(46.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            item.title,
                            color = if (isCurrent) accentColor else Color.White,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            item.artistText,
                            color = Color.White.copy(alpha = 0.62f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (isCurrent) {
                        NowPlayingBarsGlyph(playing = playing, color = accentColor)
                        Spacer(Modifier.width(8.dp))
                    } else {
                        IconButton(onClick = { onMove(idx, (idx - 1).coerceAtLeast(0)) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(17.dp))
                        }
                        IconButton(onClick = { onMove(idx, (idx + 1).coerceAtMost(queue.lastIndex)) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(17.dp))
                        }
                        IconButton(onClick = { onRemove(idx) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupedSheetRow(
    icon: ImageVector,
    label: String,
    subtitle: String?,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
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

@Composable
private fun SignalRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

private fun formatRate(rate: Float): String {
    val s = String.format(java.util.Locale.US, "%.2f", rate).trimEnd('0').trimEnd('.')
    return "${s}x"
}
