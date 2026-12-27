package com.aria.music.ui.screens.player

import android.app.Activity
import android.content.Intent
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.aria.music.constants.PlayerBackdropStyle
import com.aria.music.extensions.formatDuration
import com.aria.music.models.AriaSettings
import com.aria.music.models.LyricLine
import com.aria.music.models.LyricsData
import com.aria.music.models.LyricsSearchCandidate
import com.aria.music.models.MediaMetadata
import com.aria.music.models.StreamStats
import com.aria.music.ui.components.ArtImage
import com.aria.music.ui.components.BlurredCoverBackdrop
import com.aria.music.ui.components.DynamicMeshBackdrop
import com.aria.music.ui.components.ExpressivePlaybackTransport
import com.aria.music.ui.components.ExpressiveWavySeekBar
import com.aria.music.ui.components.LiveAudioChainPill
import com.aria.music.ui.components.NowPlayingBarsGlyph
import com.aria.music.ui.theme.AriaMotion
import com.aria.music.ui.theme.ArtworkColors
import com.aria.music.ui.theme.rememberAnimatedArtworkColors
import kotlin.math.roundToInt

private enum class PlayerPane { ARTWORK, LYRICS, QUEUE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    track: MediaMetadata,
    queue: List<MediaMetadata>,
    currentIndex: Int,
    playing: Boolean,
    buffering: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    playbackSpeed: Float,
    playbackPitch: Float,
    isLiked: Boolean,
    streamStats: StreamStats?,
    sleepTimerRemainingMs: Long?,
    sleepAfterTrack: Boolean,
    loopStartMs: Long?,
    loopEndMs: Long?,
    lyrics: LyricsData?,
    lyricsLoading: Boolean,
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
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onRefreshLyrics: () -> Unit,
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
) {
    val context = LocalContext.current
    var activePane by remember { mutableStateOf(PlayerPane.ARTWORK) }
    var previewFraction by remember { mutableStateOf<Float?>(null) }
    var showSignalSheet by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showOffsetDialog by remember { mutableStateOf(false) }
    var showManualLyricsDialog by remember { mutableStateOf(false) }
    var selectingLyricsForShare by remember { mutableStateOf(false) }
    val selectedLyricLines = remember { mutableStateListOf<String>() }
    var showShareLyricCard by remember { mutableStateOf(false) }

    val artworkColors = rememberAnimatedArtworkColors(
        thumbnailUrl = if (settings.artworkPlayerTheme) track.thumbnailUrl else null,
        fallbackPrimary = MaterialTheme.colorScheme.primary,
        fallbackSurface = MaterialTheme.colorScheme.surfaceContainerHighest,
    )

    // Keep screen awake while viewing synced lyrics if enabled
    DisposableEffect(activePane, settings.lyricsKeepScreenOn) {
        val window = (context as? Activity)?.window
        if (activePane == PlayerPane.LYRICS && settings.lyricsKeepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val safeDuration = durationMs.coerceAtLeast(1L)
    val effectiveProgress = previewFraction ?: (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val shownPositionMs = (effectiveProgress * safeDuration).toLong()

    Box(modifier = Modifier.fillMaxSize()) {
        // Selectable Expressive Player Backdrop (Mornye & ArchiveTune inspired)
        when (settings.playerBackdropStyle) {
            PlayerBackdropStyle.DYNAMIC_MESH -> DynamicMeshBackdrop(colors = artworkColors, playing = playing)
            PlayerBackdropStyle.BLURRED_COVER -> BlurredCoverBackdrop(thumbnailUrl = track.thumbnailUrl, fallback = artworkColors)
            PlayerBackdropStyle.OLED_BLACK -> Box(Modifier.fillMaxSize().background(Color.Black))
            PlayerBackdropStyle.AMBIENT_GRADIENT -> Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0.0f to artworkColors.midBackground,
                        0.48f to artworkColors.deepBackground,
                        1.0f to Color(0xFF07070A),
                    ),
                ),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 22.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Collapse player",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }

                // Audio quality / format badge (Mornye-inspired!)
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f),
                    onClick = { showSignalSheet = true },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = artworkColors.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = streamStats?.shortBadge ?: "STREAMING",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                IconButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "${track.title} — ${track.artistText}\nhttps://music.youtube.com/watch?v=${track.id}",
                            )
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share song"))
                    },
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share", tint = Color.White)
                }
            }

            Spacer(Modifier.height(8.dp))

            // Main center stage: Artwork / Lyrics / Queue
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = activePane,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                    label = "playerPane",
                ) { pane ->
                    when (pane) {
                        PlayerPane.ARTWORK -> ArtworkStage(
                            track = track,
                            playing = playing,
                            artworkColors = artworkColors,
                            onSwipeNext = onNext,
                            onSwipePrev = onPrevious,
                            onTapLyrics = { activePane = PlayerPane.LYRICS },
                        )
                        PlayerPane.LYRICS -> LyricsStage(
                            track = track,
                            lyrics = lyrics,
                            loading = lyricsLoading,
                            positionMs = positionMs + settings.lyricsSyncOffsetMs,
                            syncOffsetMs = settings.lyricsSyncOffsetMs,
                            fontScale = settings.lyricsFontScale,
                            wordSweepEnabled = settings.lyricsWordSweep,
                            accentColor = artworkColors.primary,
                            selectingForShare = selectingLyricsForShare,
                            selectedLines = selectedLyricLines,
                            onToggleSelectMode = {
                                selectingLyricsForShare = !selectingLyricsForShare
                                if (!selectingLyricsForShare) selectedLyricLines.clear()
                            },
                            onOpenShareCard = { showShareLyricCard = true },
                            onOpenOffsetDialog = { showOffsetDialog = true },
                            onOpenManualSearch = { showManualLyricsDialog = true },
                            onSeekTo = { target -> onSeek((target - settings.lyricsSyncOffsetMs).coerceAtLeast(0L)) },
                            onRefresh = onRefreshLyrics,
                        )
                        PlayerPane.QUEUE -> QueueStage(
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

            Spacer(Modifier.height(10.dp))

            // Track Metadata + Like / Playlist Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedContent(
                    targetState = track.id to (track.title to track.artistText),
                    transitionSpec = {
                        (fadeIn(tween(200)) + slideInVertically { it / 3 }) togetherWith
                            (fadeOut(tween(150)) + slideOutVertically { -it / 3 })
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
                                .clickable(enabled = track.album != null) {
                                    track.album?.id?.let(onOpenAlbum)
                                },
                        )
                        Text(
                            text = meta.second,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.74f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable(enabled = track.primaryArtistId != null) {
                                track.primaryArtistId?.let(onOpenArtist)
                            },
                        )
                    }
                }
                IconButton(onClick = onAddToPlaylist) {
                    Icon(Icons.Rounded.PlaylistAdd, contentDescription = "Add to playlist", tint = Color.White.copy(alpha = 0.85f))
                }
                IconButton(onClick = onToggleLike) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (isLiked) artworkColors.primary else Color.White.copy(alpha = 0.85f),
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Expressive Wavy Seek Bar
            ExpressiveWavySeekBar(
                progress = effectiveProgress,
                playing = playing,
                activeColor = artworkColors.primary,
                inactiveColor = Color.White.copy(alpha = 0.22f),
                onSeekPreview = { previewFraction = it },
                onSeekCommit = { frac -> onSeek((frac * safeDuration).toLong()) },
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    shownPositionMs.formatDuration(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f),
                )
                Text(
                    durationMs.formatDuration(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f),
                )
            }

            Spacer(Modifier.height(14.dp))

            // Shuffle / Transport / Repeat
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onToggleShuffle, modifier = Modifier.size(44.dp)) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (shuffleEnabled) artworkColors.primary else Color.White.copy(alpha = 0.65f),
                    )
                }
                ExpressivePlaybackTransport(
                    playing = playing,
                    buffering = buffering,
                    primaryContainer = artworkColors.primary,
                    onPrimaryContainer = Color(0xFF0D0C10),
                    secondaryContainer = Color.White.copy(alpha = 0.14f),
                    onSecondaryContainer = Color.White,
                    onPrevious = onPrevious,
                    onPlayPause = onTogglePlay,
                    onNext = onNext,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onCycleRepeat, modifier = Modifier.size(44.dp)) {
                    Icon(
                        imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repeat",
                        tint = if (repeatMode != Player.REPEAT_MODE_OFF) artworkColors.primary else Color.White.copy(alpha = 0.65f),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Bottom Expressive Utility Dock
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.10f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerDockButton(
                        icon = Icons.Rounded.Lyrics,
                        label = "Lyrics",
                        selected = activePane == PlayerPane.LYRICS,
                        accent = artworkColors.primary,
                        onClick = {
                            activePane = if (activePane == PlayerPane.LYRICS) PlayerPane.ARTWORK else PlayerPane.LYRICS
                        },
                    )
                    PlayerDockButton(
                        icon = Icons.Rounded.QueueMusic,
                        label = "Queue",
                        selected = activePane == PlayerPane.QUEUE,
                        accent = artworkColors.primary,
                        onClick = {
                            activePane = if (activePane == PlayerPane.QUEUE) PlayerPane.ARTWORK else PlayerPane.QUEUE
                        },
                    )
                    PlayerDockButton(
                        icon = Icons.Rounded.Equalizer,
                        label = "EQ",
                        selected = settings.eqEnabled,
                        accent = artworkColors.primary,
                        onClick = onOpenEqualizer,
                    )
                    PlayerDockButton(
                        icon = Icons.Rounded.Bedtime,
                        label = if (sleepAfterTrack) "End" else sleepTimerRemainingMs?.let { "${(it / 60_000L) + 1}m" } ?: "Timer",
                        selected = sleepAfterTrack || sleepTimerRemainingMs != null,
                        accent = artworkColors.primary,
                        onClick = { showSleepSheet = true },
                    )
                    PlayerDockButton(
                        icon = Icons.Rounded.Speed,
                        label = if (playbackSpeed != 1f) "${String.format("%.1f", playbackSpeed)}x" else "Speed",
                        selected = playbackSpeed != 1f || playbackPitch != 1f,
                        accent = artworkColors.primary,
                        onClick = { showSpeedSheet = true },
                    )
                    PlayerDockButton(
                        icon = Icons.Rounded.Radio,
                        label = "Radio",
                        selected = false,
                        accent = artworkColors.primary,
                        onClick = onStartRadio,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }

    // Audio Signal Info Sheet (Mornye-inspired!)
    if (showSignalSheet) {
        ModalBottomSheet(onDismissRequest = { showSignalSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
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
                )
                // A-B Section Loop quick controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (loopStartMs != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        onClick = onSetLoopA,
                    ) {
                        Text(
                            loopStartMs?.let { "A: ${it.formatDuration()}" } ?: "Set A",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (loopEndMs != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        onClick = onSetLoopB,
                    ) {
                        Text(
                            loopEndMs?.let { "B: ${it.formatDuration()}" } ?: "Set B",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                    if (loopStartMs != null || loopEndMs != null) {
                        TextButton(onClick = onClearLoop) { Text("Clear loop") }
                    }
                }
                if (streamStats == null) {
                    Text("No active stream metadata yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    SignalRow("Codec", "${streamStats.codec} (itag ${streamStats.itag})")
                    SignalRow("Bitrate", "${streamStats.bitrateKbps} kbps")
                    streamStats.sampleRateHz?.let { SignalRow("Sample rate", "$it Hz") }
                    SignalRow("MIME type", streamStats.mimeType)
                    SignalRow("YouTube client", streamStats.sourceClient)
                    SignalRow("Resolver backend", streamStats.backendName)
                    streamStats.loudnessDb?.let { SignalRow("Loudness", String.format("%.2f dB", it)) }
                    SignalRow("URL expires in", "${streamStats.expiresInSeconds / 60} min")
                    streamStats.contentLengthBytes?.let {
                        SignalRow("Stream size", String.format("%.1f MB", it / (1024.0 * 1024.0)))
                    }
                }
            }
        }
    }

    // Sleep Timer Sheet
    if (showSleepSheet) {
        ModalBottomSheet(onDismissRequest = { showSleepSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Sleep timer", style = MaterialTheme.typography.titleLarge)
                listOf(10, 15, 30, 45, 60, 90).forEach { min ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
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
                    shape = RoundedCornerShape(16.dp),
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
                        modifier = Modifier.align(Alignment.End),
                    ) { Text("Turn off timer") }
                }
            }
        }
    }

    // Speed & Pitch Sheet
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
                        Surface(
                            shape = CircleShape,
                            color = if (kotlin.math.abs(speed - preset) < 0.03f) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = {
                                speed = preset
                                onSetSpeedPitch(speed, pitch)
                            },
                        ) {
                            Text("${preset}x", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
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
        LyricsSyncOffsetDialog(
            currentOffsetMs = settings.lyricsSyncOffsetMs,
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
}

@Composable
private fun ArtworkStage(
    track: MediaMetadata,
    playing: Boolean,
    artworkColors: ArtworkColors,
    onSwipeNext: () -> Unit,
    onSwipePrev: () -> Unit,
    onTapLyrics: () -> Unit,
) {
    val artScale by animateFloatAsState(
        targetValue = if (playing) 1.0f else 0.90f,
        animationSpec = AriaMotion.spatialDefault(),
        label = "artScale",
    )
    val artCorner by animateDpAsState(
        targetValue = if (playing) 28.dp else 36.dp,
        animationSpec = AriaMotion.spatialDefault(),
        label = "artCorner",
    )
    var dragX by remember { mutableFloatStateOf(0f) }
    val animDragX by animateFloatAsState(dragX, AriaMotion.spatialFast(), label = "artDragX")

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(artCorner),
            shadowElevation = if (playing) 26.dp else 8.dp,
            color = artworkColors.midBackground,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .aspectRatio(1f)
                .offset { IntOffset(animDragX.roundToInt(), 0) }
                .scale(artScale)
                .pointerInput(track.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            when {
                                dragX < -150f -> onSwipeNext()
                                dragX > 150f -> onSwipePrev()
                            }
                            dragX = 0f
                        },
                        onDragCancel = { dragX = 0f },
                        onHorizontalDrag = { _, delta ->
                            dragX = (dragX + delta * 0.7f).coerceIn(-220f, 220f)
                        },
                    )
                }
                .clickable(onClick = onTapLyrics),
        ) {
            ArtImage(
                url = track.thumbnailUrl,
                contentDescription = track.title,
                shape = RoundedCornerShape(artCorner),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun LyricsStage(
    track: MediaMetadata,
    lyrics: LyricsData?,
    loading: Boolean,
    positionMs: Long,
    syncOffsetMs: Long,
    fontScale: Float,
    wordSweepEnabled: Boolean,
    accentColor: Color,
    selectingForShare: Boolean,
    selectedLines: MutableList<String>,
    onToggleSelectMode: () -> Unit,
    onOpenShareCard: () -> Unit,
    onOpenOffsetDialog: () -> Unit,
    onOpenManualSearch: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onRefresh: () -> Unit,
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val activeIdx = remember(lyrics, positionMs) {
        if (lyrics == null || !lyrics.synced) -1
        else lyrics.lines.indexOfLast { it.startMs <= positionMs + 120L }
    }

    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0 && !selectingForShare) {
            listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.12f)) {
                Text(
                    text = lyrics?.let {
                        buildString {
                            append(it.provider.displayName)
                            if (syncOffsetMs != 0L) append(String.format(" · %+.1fs", syncOffsetMs / 1000.0))
                        }
                    } ?: "Lyrics",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onOpenManualSearch, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search lyrics", tint = Color.White.copy(alpha = 0.82f), modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onOpenOffsetDialog, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Tune, contentDescription = "Sync offset", tint = if (syncOffsetMs != 0L) accentColor else Color.White.copy(alpha = 0.82f), modifier = Modifier.size(18.dp))
                }
                if (lyrics != null && lyrics.lines.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            val cb = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            val text = lyrics.lines.joinToString("\n") { it.text }
                            cb.setPrimaryClip(android.content.ClipData.newPlainText("${track.title} lyrics", text))
                            android.widget.Toast.makeText(context, "Copied lyrics", android.widget.Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy lyrics", tint = Color.White.copy(alpha = 0.82f), modifier = Modifier.size(17.dp))
                    }
                    TextButton(onClick = onToggleSelectMode) {
                        Text(
                            if (selectingForShare) "Done" else "Card",
                            color = accentColor,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                IconButton(onClick = onRefresh, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Retry lyrics", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                }
            }
        }

        if (selectingForShare && selectedLines.isNotEmpty()) {
            Button(
                onClick = onOpenShareCard,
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
                    Text("No lyrics found for this track", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onRefresh) {
                        Text("Search providers again", color = accentColor)
                    }
                }
            }
            else -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                itemsIndexed(lyrics.lines) { idx, line ->
                    val isActive = idx == activeIdx
                    val isPast = lyrics.synced && idx < activeIdx
                    val isSelected = line.text in selectedLines
                    val alpha by animateFloatAsState(
                        targetValue = when {
                            selectingForShare -> if (isSelected) 1f else 0.45f
                            !lyrics.synced -> 0.9f
                            isActive -> 1f
                            isPast -> 0.34f
                            else -> 0.46f
                        },
                        animationSpec = AriaMotion.effects(),
                        label = "lyricAlpha",
                    )
                    val scale by animateFloatAsState(
                        targetValue = if (isActive && !selectingForShare) 1.04f else 0.97f,
                        animationSpec = AriaMotion.spatialFast(),
                        label = "lyricScale",
                    )

                    if (line.isInstrumental) {
                        if (isActive) InstrumentalGapDots(color = accentColor)
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) accentColor.copy(alpha = 0.22f) else Color.Transparent)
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
                            val fontSize = (23f * fontScale).sp
                            val lineHeight = (31f * fontScale).sp
                            if (isActive && wordSweepEnabled && line.isWordSynced) {
                                Text(
                                    text = buildAnnotatedString {
                                        line.words.forEach { w ->
                                            val sung = positionMs >= w.startMs
                                            withStyle(
                                                SpanStyle(
                                                    color = if (sung) Color.White else Color.White.copy(alpha = 0.38f),
                                                    fontWeight = if (sung) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                ),
                                            ) {
                                                append(w.text)
                                            }
                                        }
                                    },
                                    fontSize = fontSize,
                                    lineHeight = lineHeight,
                                    modifier = Modifier.scale(scale),
                                )
                            } else {
                                Text(
                                    text = line.text,
                                    fontSize = fontSize,
                                    lineHeight = lineHeight,
                                    fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier
                                        .alpha(alpha)
                                        .scale(scale),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstrumentalGapDots(color: Color) {
    val transition = rememberInfiniteTransition(label = "gapDots")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(8.dp)) {
        repeat(3) { i ->
            val a by transition.animateFloat(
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
                    .alpha(a)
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
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Up next (${queue.size})",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
            )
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
            itemsIndexed(queue, key = { i, m -> "${i}_${m.id}" }) { idx, item ->
                val isCurrent = idx == currentIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isCurrent) accentColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
                        .clickable { onSelect(idx) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ArtImage(
                        url = item.thumbnailUrl,
                        contentDescription = item.title,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(Modifier.width(10.dp))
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
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (isCurrent) {
                        NowPlayingBarsGlyph(playing = playing, color = accentColor)
                        Spacer(Modifier.width(6.dp))
                    } else {
                        IconButton(onClick = { onMove(idx, (idx - 1).coerceAtLeast(0)) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onMove(idx, (idx + 1).coerceAtMost(queue.lastIndex)) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onRemove(idx) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerDockButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val fg by animateColorAsState(if (selected) accent else Color.White.copy(alpha = 0.72f), label = "dockFg")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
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
