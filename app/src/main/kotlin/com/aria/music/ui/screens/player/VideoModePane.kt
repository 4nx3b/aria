package com.aria.music.ui.screens.player

import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.aria.music.models.LyricsData
import com.aria.music.models.MediaMetadata
import com.music.innertube.YouTube
import com.music.innertube.models.YouTubeClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Inline Music Video Mode inspired by Sora (`ui/player/video/*`).
 * Streams the muted video track synced to Aria's main ExoPlayer position so
 * Aria's full Rust DSP chain (10-band EQ, crossfeed, reverb, SponsorBlock) keeps
 * running uninterrupted with zero double-audio echo.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoModePane(
    track: MediaMetadata,
    playing: Boolean,
    positionMsFlow: StateFlow<Long>,
    lyrics: LyricsData?,
    syncOffsetMs: Long,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val positionMs by positionMsFlow.collectAsState()
    var videoUrl by remember(track.id) { mutableStateOf<String?>(null) }
    var loading by remember(track.id) { mutableStateOf(true) }
    var errorMsg by remember(track.id) { mutableStateOf<String?>(null) }

    val videoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            volume = 0f // Muted: Aria's Rust-processed audio remains the sole audio source
            repeatMode = Player.REPEAT_MODE_OFF
        }
    }

    DisposableEffect(videoPlayer) {
        onDispose {
            videoPlayer.release()
        }
    }

    LaunchedEffect(track.id) {
        if (track.localUri != null || track.id.startsWith("local_media_")) {
            loading = false
            videoUrl = null
            errorMsg = "Video mode is available for YouTube streams only."
            return@LaunchedEffect
        }
        loading = true
        errorMsg = null
        videoUrl = null
        val resolved = withContext(Dispatchers.IO) {
            resolveBestVideoUrl(track.id)
        }
        loading = false
        if (resolved != null) {
            videoUrl = resolved
            videoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(resolved)))
            videoPlayer.prepare()
            videoPlayer.seekTo(positionMsFlow.value.coerceAtLeast(0L))
            videoPlayer.playWhenReady = playing
        } else {
            errorMsg = "No compatible video stream found for this track."
        }
    }

    LaunchedEffect(playing, videoUrl) {
        if (videoUrl != null) {
            videoPlayer.playWhenReady = playing
        }
    }

    LaunchedEffect(positionMs, videoUrl) {
        if (videoUrl != null && videoPlayer.playbackState == Player.STATE_READY) {
            val drift = abs(videoPlayer.currentPosition - positionMs)
            if (drift > 1_600L) {
                videoPlayer.seekTo(positionMs.coerceAtLeast(0L))
            }
        }
    }

    val activeLyric = remember(lyrics, positionMs, syncOffsetMs) {
        val eff = (positionMs + syncOffsetMs).coerceAtLeast(0L)
        lyrics?.lines?.lastOrNull { it.startMs <= eff }?.text?.takeIf { it.isNotBlank() }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f)
            .clip(RoundedCornerShape(24.dp))
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        when {
            loading -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ContainedLoadingIndicator()
                Text("Loading music video…", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelMedium)
            }
            videoUrl != null -> {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            player = videoPlayer
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                // Optional subtle bottom lyric caption overlay
                if (activeLyric != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            activeLyric,
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            else -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(20.dp),
            ) {
                Icon(Icons.Rounded.VideocamOff, contentDescription = null, tint = accentColor.copy(alpha = 0.7f))
                Text(
                    errorMsg ?: "Video unavailable",
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private suspend fun resolveBestVideoUrl(videoId: String): String? {
    val clients = listOf(
        YouTubeClient.ANDROID_VR_1_43_32,
        YouTubeClient.IOS,
        YouTubeClient.ANDROID_VR_NO_AUTH,
    )
    for (client in clients) {
        val resp = YouTube.player(videoId, client = client).getOrNull() ?: continue
        val allFormats = buildList {
            resp.streamingData?.formats?.let(::addAll)
            resp.streamingData?.adaptiveFormats?.let(::addAll)
        }
        val mp4Direct = allFormats
            .filter { !it.url.isNullOrBlank() && it.mimeType.startsWith("video/mp4", ignoreCase = true) }
            .sortedBy { kotlin.math.abs((it.height ?: 480) - 480) }
            .firstOrNull()
        if (mp4Direct?.url != null) return mp4Direct.url

        val anyVideo = allFormats
            .filter { !it.url.isNullOrBlank() && it.mimeType.startsWith("video/", ignoreCase = true) }
            .sortedBy { kotlin.math.abs((it.height ?: 480) - 480) }
            .firstOrNull()
        if (anyVideo?.url != null) return anyVideo.url
    }
    return null
}
