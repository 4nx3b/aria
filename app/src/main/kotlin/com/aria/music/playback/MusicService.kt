package com.aria.music.playback

import android.app.PendingIntent
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.core.content.getSystemService
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.aria.music.MainActivity
import com.aria.music.data.db.AriaDao
import com.aria.music.data.db.PlayEventEntity
import com.aria.music.data.db.SongEntity
import com.aria.music.data.preferences.AriaPreferencesRepository
import com.aria.music.extensions.toAriaMetadata
import com.aria.music.extensions.toMediaItem
import com.aria.music.models.AriaSettings
import com.aria.music.models.MediaMetadata
import com.aria.music.models.StreamStats
import com.aria.music.youtube.AppProxy
import com.aria.music.youtube.PlaybackLogLevel
import com.aria.music.youtube.PlaybackLogManager
import com.aria.music.youtube.YTPlayerUtils
import com.aria.music.youtube.reportException
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.music.innertube.YouTube
import com.music.innertube.models.WatchEndpoint
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/**
 * Aria's Media3 background playback service powered directly by Mochy-Music's
 * YTPlayerUtils (InnerTubeX + multi-client fallback + BotGuard PoToken + Cipher
 * deobfuscation), YouTubePlayReporter, SimpleCache, DSP EQ, and Room history.
 */
@UnstableApi
@AndroidEntryPoint
class MusicService : MediaLibraryService() {
    @Inject lateinit var playerCache: SimpleCache
    @Inject lateinit var preferences: AriaPreferencesRepository
    @Inject lateinit var dao: AriaDao
    @Inject lateinit var effectsManager: AudioEffectsManager
    @Inject lateinit var stateBus: PlaybackStateBus
    @Inject lateinit var sponsorBlockClient: SponsorBlockClient

    private lateinit var player: ExoPlayer
    private var mediaSession: MediaLibrarySession? = null
    private lateinit var connectivityManager: ConnectivityManager
    private lateinit var playReporter: YouTubePlayReporter

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val json = Json { ignoreUnknownKeys = true }

    // Cached resolved stream URLs with expiry timestamps so seeking/reopening stays instant
    private val resolvedUrls = ConcurrentHashMap<String, CachedStream>()
    private val headerOverrides = ConcurrentHashMap<String, Map<String, String>>()

    @Volatile
    private var currentSettings = AriaSettings()
    private var activeListenStartElapsed = 0L
    private var activeListenMeta: MediaMetadata? = null
    private var sleepJob: Job? = null
    private var automationJob: Job? = null
    private var sponsorSegments: List<SponsorSegment> = emptyList()
    private val skippedSegments = mutableSetOf<String>()
    private var lastAppliedDeviceClass: String? = null
    private var radioLoading = false

    private data class CachedStream(
        val url: String,
        val expiresAtElapsedMs: Long,
        val stats: StreamStats,
    )

    override fun onCreate() {
        super.onCreate()
        connectivityManager = getSystemService()!!
        playReporter = YouTubePlayReporter(
            scope = { serviceScope },
            positionMs = { if (::player.isInitialized) player.currentPosition else 0L },
        )

        val okHttpFactory = OkHttpDataSource.Factory(AppProxy.sharedClient)
        val upstreamFactory = DefaultDataSource.Factory(this, okHttpFactory)
        val cacheFactory = CacheDataSource.Factory()
            .setCache(playerCache)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setCacheWriteDataSinkFactory(
                androidx.media3.datasource.cache.CacheDataSink.Factory()
                    .setCache(playerCache)
                    .setFragmentSize(5L * 1024L * 1024L),
            )
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        val resolvingFactory = ResolvingDataSource.Factory(cacheFactory) { dataSpec ->
            val mediaId = dataSpec.key ?: dataSpec.uri.toString()
            val scheme = dataSpec.uri.scheme
            if (scheme == "content" || scheme == "file" || mediaId.startsWith("local_media_")) {
                // Local device audio plays straight through ExoPlayer + Rust DSP with zero network lookup
                return@Factory dataSpec
            }
            if (isResolvedUrlCacheKey(mediaId)) {
                return@Factory dataSpec
            }
            // If ExoPlayer already cached the start of this song, skip network resolution
            val cachedBytes = playerCache.getCachedBytes(mediaId, dataSpec.position, 1)
            if (cachedBytes > 0 && dataSpec.position > 0) {
                stateBus.markCached(mediaId)
            }

            val existing = resolvedUrls[mediaId]
            if (existing != null && SystemClock.elapsedRealtime() < existing.expiresAtElapsedMs) {
                val headers = headerOverrides[mediaId].orEmpty()
                return@Factory dataSpec.withUri(Uri.parse(existing.url)).withAdditionalHeaders(headers)
            }

            val playbackData = runBlocking(Dispatchers.IO) {
                YTPlayerUtils.playerResponseForPlayback(
                    videoId = mediaId,
                    audioQuality = currentSettings.audioQuality,
                    connectivityManager = connectivityManager,
                )
            }.getOrElse { err ->
                reportException(err)
                stateBus.postError(err.message ?: "Could not load stream")
                throw IOException(err.message ?: "Could not resolve YouTube stream for $mediaId", err)
            }

            val stats = buildStreamStats(mediaId, playbackData)
            val expiresAt = SystemClock.elapsedRealtime() +
                (playbackData.streamExpiresInSeconds - 60).coerceAtLeast(30) * 1000L
            resolvedUrls[mediaId] = CachedStream(playbackData.streamUrl, expiresAt, stats)
            if (playbackData.streamHeaders.isNotEmpty()) {
                headerOverrides[mediaId] = playbackData.streamHeaders
            }
            stateBus.recordResolvedSource(mediaId, playbackData.streamUrl, playbackData.streamHeaders)
            stateBus.recordStreamStats(stats)
            stateBus.postError(null)
            playReporter.offerTracking(mediaId, playbackData.playbackTracking)

            PlaybackLogManager.log(
                PlaybackLogLevel.INFO,
                "Resolved $mediaId",
                "${stats.shortBadge} via ${stats.sourceClient} (${stats.backendName})",
            )

            serviceScope.launch(Dispatchers.Main.immediate) {
                if (player.currentMediaItem?.mediaId == mediaId) {
                    val localRg = player.currentMediaItem?.toAriaMetadata()?.replayGainDb
                    effectsManager.applyNormalization(stats.loudnessDb, localRg)
                }
            }

            dataSpec
                .withUri(Uri.parse(playbackData.streamUrl))
                .withAdditionalHeaders(playbackData.streamHeaders)
        }

        // Tuned low-memory LoadControl: fast start, tight 12MB cap, modest back buffer
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 15_000,
                /* maxBufferMs = */ 45_000,
                /* bufferForPlaybackMs = */ 1_500,
                /* bufferForPlaybackAfterRebufferMs = */ 3_000,
            )
            .setBackBuffer(/* backBufferDurationMs = */ 10_000, /* retainBackBufferFromKeyframe = */ false)
            .setTargetBufferBytes(12 * 1024 * 1024)
            .build()

        // Inject Aria's zero-copy Rust DSP AudioProcessor into ExoPlayer's AudioSink
        val renderersFactory = object : androidx.media3.exoplayer.DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): androidx.media3.exoplayer.audio.AudioSink =
                androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(RustDspAudioProcessor()))
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
        }

        player = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(resolvingFactory))
            .setLoadControl(loadControl)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        player.addListener(playerListener)
        effectsManager.attachToSession(player.audioSessionId)

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_player", true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        mediaSession = MediaLibrarySession.Builder(this, player, sessionCallback)
            .setSessionActivity(openAppIntent)
            .build()

        serviceScope.launch {
            preferences.settingsFlow.collect { settings ->
                currentSettings = settings
                player.skipSilenceEnabled = !settings.bitPerfectMode && settings.skipSilence
                playReporter.isEnabled = settings.reportPlaysToYouTube
                effectsManager.applySettings(settings)
                if (settings.bitPerfectMode || settings.autoMixMode != com.aria.music.constants.AutoMixMode.SOFT_BEAT_MIX) {
                    com.aria.music.nativecore.RustCore.setAutoMixLpf(0)
                }
            }
        }

        serviceScope.launch(Dispatchers.IO) {
            refreshCachedTrackIds()
            val settings = preferences.settingsFlow.first()
            if (settings.persistentQueue) {
                restoreQueue()
            }
        }
        startPlaybackAutomation()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_WIDGET_PLAY_PAUSE -> if (::player.isInitialized) {
                if (player.isPlaying) player.pause() else {
                    if (player.playbackState == Player.STATE_IDLE && player.mediaItemCount > 0) player.prepare()
                    player.play()
                }
            }
            ACTION_WIDGET_NEXT -> if (::player.isInitialized && player.hasNextMediaItem()) {
                player.seekToNextMediaItem(); player.play()
            }
            ACTION_WIDGET_PREV -> if (::player.isInitialized) {
                if (player.currentPosition > 3_500L) player.seekTo(0L)
                else if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem()
                player.play()
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun startPlaybackAutomation() {
        automationJob?.cancel()
        automationJob = serviceScope.launch {
            while (true) {
                if (::player.isInitialized && player.isPlaying) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration
                    // SponsorBlock auto-skip (ArchiveTune feature)
                    if (currentSettings.sponsorBlockEnabled && sponsorSegments.isNotEmpty()) {
                        val hit = sponsorSegments.firstOrNull { seg ->
                            val key = "${player.currentMediaItem?.mediaId}_${seg.startMs}"
                            key !in skippedSegments && pos >= seg.startMs && pos < seg.endMs - 400L
                        }
                        if (hit != null) {
                            skippedSegments.add("${player.currentMediaItem?.mediaId}_${hit.startMs}")
                            player.seekTo(hit.endMs)
                            stateBus.postInfo("Skipped ${hit.label}")
                        }
                    }
                    // AutoMix transition modes: Off / Crossfade / Soft Beat-Aware Mix (LPF sweep in Rust)
                    val mode = currentSettings.autoMixMode
                    val cfSec = currentSettings.crossfadeSeconds
                    val activeMix = !currentSettings.bitPerfectMode &&
                        mode != com.aria.music.constants.AutoMixMode.OFF &&
                        cfSec > 0 && dur > (cfSec * 2_000L) && player.hasNextMediaItem()
                    if (activeMix) {
                        val cfMs = cfSec * 1_000L
                        val remaining = dur - pos
                        val fadeInMs = cfMs.coerceAtMost(3_500L)
                        val vol: Float
                        val lpfHz: Int
                        when {
                            remaining in 0L..cfMs -> {
                                val t = (remaining.toFloat() / cfMs.toFloat()).coerceIn(0f, 1f)
                                // Equal-power-like curve keeps transition smooth
                                vol = (0.06f + 0.94f * kotlin.math.sqrt(t)).coerceIn(0.06f, 1f)
                                lpfHz = if (mode == com.aria.music.constants.AutoMixMode.SOFT_BEAT_MIX) {
                                    (900f + 19_100f * t * t).toInt().coerceIn(900, 20_000)
                                } else 0
                            }
                            pos < fadeInMs -> {
                                val t = (pos.toFloat() / fadeInMs.toFloat()).coerceIn(0f, 1f)
                                vol = (0.20f + 0.80f * kotlin.math.sqrt(t)).coerceIn(0.20f, 1f)
                                lpfHz = if (mode == com.aria.music.constants.AutoMixMode.SOFT_BEAT_MIX) {
                                    (1_200f + 18_800f * t).toInt().coerceIn(1_200, 20_000)
                                } else 0
                            }
                            else -> {
                                vol = 1f
                                lpfHz = 0
                            }
                        }
                        if (kotlin.math.abs(player.volume - vol) > 0.02f) player.volume = vol
                        com.aria.music.nativecore.RustCore.setAutoMixLpf(lpfHz)
                    } else {
                        if (player.volume < 0.99f) player.volume = 1f
                        com.aria.music.nativecore.RustCore.setAutoMixLpf(0)
                    }
                    delay(180L)
                } else {
                    com.aria.music.nativecore.RustCore.setAutoMixLpf(0)
                    delay(600L)
                }
            }
        }
    }

    private fun buildStreamStats(videoId: String, data: YTPlayerUtils.PlaybackData): StreamStats {
        val mime = data.format.mimeType
        val codec = when {
            mime.contains("opus", ignoreCase = true) -> "OPUS"
            mime.contains("mp4a", ignoreCase = true) || mime.contains("aac", ignoreCase = true) -> "AAC"
            mime.contains("vorbis", ignoreCase = true) -> "VORBIS"
            mime.contains("flac", ignoreCase = true) -> "FLAC"
            else -> mime.substringAfter('/').substringBefore(';').uppercase()
        }
        val bitrateKbps = ((data.format.averageBitrate ?: data.format.bitrate) / 1000).coerceAtLeast(0)
        return StreamStats(
            videoId = videoId,
            itag = data.format.itag,
            mimeType = mime,
            codec = codec,
            bitrateKbps = bitrateKbps,
            sampleRateHz = data.format.audioSampleRate,
            loudnessDb = data.audioConfig?.loudnessDb ?: data.format.loudnessDb,
            sourceClient = data.streamClient,
            backendName = currentSettings.streamBackend.name,
            expiresInSeconds = data.streamExpiresInSeconds,
            contentLengthBytes = data.format.contentLength,
            bitDepth = 16,
            channelCount = 2,
        )
    }

    private fun inspectLocalStreamStats(meta: MediaMetadata) {
        val localUriStr = meta.localUri ?: return
        serviceScope.launch(Dispatchers.IO) {
            val extractor = android.media.MediaExtractor()
            try {
                extractor.setDataSource(this@MusicService, Uri.parse(localUriStr), null)
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(android.media.MediaFormat.KEY_MIME).orEmpty()
                    if (!mime.startsWith("audio/")) continue
                    val codec = when {
                        mime.contains("flac", true) -> "FLAC"
                        mime.contains("opus", true) -> "OPUS"
                        mime.contains("mp4a", true) || mime.contains("aac", true) -> "AAC"
                        mime.contains("mpeg", true) -> "MP3"
                        mime.contains("vorbis", true) -> "VORBIS"
                        mime.contains("raw", true) || mime.contains("pcm", true) -> "WAV"
                        mime.contains("alac", true) -> "ALAC"
                        else -> mime.substringAfter('/').uppercase()
                    }
                    val sr = if (fmt.containsKey(android.media.MediaFormat.KEY_SAMPLE_RATE)) fmt.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE) else null
                    val ch = if (fmt.containsKey(android.media.MediaFormat.KEY_CHANNEL_COUNT)) fmt.getInteger(android.media.MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1) else 2
                    val br = if (fmt.containsKey(android.media.MediaFormat.KEY_BIT_RATE)) fmt.getInteger(android.media.MediaFormat.KEY_BIT_RATE) / 1000 else 0
                    val bitDepth = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N &&
                        fmt.containsKey(android.media.MediaFormat.KEY_PCM_ENCODING)
                    ) {
                        when (fmt.getInteger(android.media.MediaFormat.KEY_PCM_ENCODING)) {
                            android.media.AudioFormat.ENCODING_PCM_FLOAT -> 32
                            android.media.AudioFormat.ENCODING_PCM_8BIT -> 8
                            android.media.AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
                            else -> 16
                        }
                    } else 16
                    val stats = StreamStats(
                        videoId = meta.id,
                        itag = 0,
                        mimeType = mime,
                        codec = codec,
                        bitrateKbps = br,
                        sampleRateHz = sr,
                        loudnessDb = null,
                        sourceClient = "Local Device",
                        backendName = "MediaStore",
                        expiresInSeconds = 0,
                        contentLengthBytes = null,
                        bitDepth = bitDepth,
                        channelCount = ch,
                        replayGainDb = meta.replayGainDb,
                    )
                    stateBus.recordStreamStats(stats)
                    break
                }
            } catch (e: Exception) {
                Timber.d(e, "Local track format probe skipped for ${meta.id}")
            } finally {
                runCatching { extractor.release() }
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            effectsManager.attachToSession(audioSessionId)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            commitActiveListen()
            val meta = mediaItem?.toAriaMetadata()
            activeListenMeta = meta
            activeListenStartElapsed = if (player.isPlaying) SystemClock.elapsedRealtime() else 0L
            stateBus.setActiveVideo(mediaItem?.mediaId)
            com.aria.music.nativecore.RustCore.setAutoMixLpf(0)
            val cachedStats = mediaItem?.mediaId?.let { stateBus.getStats(it) }
            if (currentSettings.autoSwitchDeviceProfile && !currentSettings.bitPerfectMode) {
                val dc = com.aria.music.audio.OutputDeviceClass.fromRoute(detectAudioOutputRoute(this@MusicService))
                if (dc.key != lastAppliedDeviceClass) {
                    val saved = com.aria.music.audio.DeviceAudioProfileStore.decode(currentSettings.deviceAudioProfilesJson)[dc.key]
                    if (saved != null) {
                        lastAppliedDeviceClass = dc.key
                        val applied = currentSettings.copy(
                            eqEnabled = saved.eqEnabled,
                            eqTenBand = saved.eqTenBand,
                            eqBandLevels = saved.eqBandLevels,
                            eq10BandLevels = saved.eq10BandLevels,
                            bassBoostStrength = saved.bassBoost,
                            virtualizerStrength = saved.virtualizer,
                            reverbStrength = saved.reverb,
                            eightDSpeed = saved.eightDSpeed,
                            stageWidthPct = saved.stageWidthPct,
                            tubeWarmth = saved.tubeWarmth,
                            compAmount = saved.compAmount,
                            peqEnabled = saved.peqEnabled,
                            peqProfileJson = saved.peqProfileJson,
                        )
                        effectsManager.applySettings(applied)
                        stateBus.postInfo("Applied ${dc.label} DSP profile")
                    }
                }
            }
            effectsManager.applyNormalization(cachedStats?.loudnessDb, meta?.replayGainDb)
            if (meta?.localUri != null && cachedStats == null) {
                inspectLocalStreamStats(meta)
            }
            playReporter.onSongStart(meta, player.duration.coerceAtLeast(0L))

            // Sleep after current track
            if (stateBus.sleepAfterCurrentTrack.value && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                stateBus.setSleepAfterCurrentTrack(false)
                player.pause()
            }

            // Persist queue
            persistQueue()

            // Refresh SponsorBlock segments for YouTube tracks
            sponsorSegments = emptyList()
            skippedSegments.clear()
            if (meta != null) {
                val s = currentSettings
                if (s.lastFmApiKey.isNotBlank() && s.lastFmSessionKey.isNotBlank()) {
                    serviceScope.launch(Dispatchers.IO) {
                        com.aria.music.integrations.LastFmClient.updateNowPlaying(
                            com.aria.music.integrations.LastFmConfig(s.lastFmApiKey, s.lastFmApiSecret, s.lastFmSessionKey, s.lastFmUsername),
                            meta.title,
                            meta.artistText,
                            meta.duration,
                        )
                    }
                }
                if (s.listenBrainzToken.isNotBlank()) {
                    serviceScope.launch(Dispatchers.IO) {
                        com.aria.music.integrations.ListenBrainzClient.submitNowPlaying(
                            s.listenBrainzToken,
                            meta.title,
                            meta.artistText,
                            meta.album?.title,
                        )
                    }
                }
                if (s.discordToken.isNotBlank()) {
                    com.aria.music.integrations.DiscordRpcClient.updatePresence(s.discordToken, meta, player.isPlaying)
                }
            }
            if (currentSettings.sponsorBlockEnabled && mediaItem != null && !mediaItem.mediaId.startsWith("local_media_")) {
                val vid = mediaItem.mediaId
                serviceScope.launch(Dispatchers.IO) {
                    val segs = sponsorBlockClient.getSegments(vid)
                    withContext(Dispatchers.Main.immediate) {
                        if (::player.isInitialized && player.currentMediaItem?.mediaId == vid) {
                            sponsorSegments = segs
                        }
                    }
                }
            }

            // Update Android Home Screen Widgets
            com.aria.music.widget.AriaMusicWidget.updateAll(
                context = this@MusicService,
                title = meta?.title ?: "Aria",
                artist = meta?.artistText ?: "Tap to play",
                isPlaying = player.isPlaying,
            )
            com.aria.music.widget.AriaWideWidget.updateAll(
                context = this@MusicService,
                title = meta?.title ?: "Aria",
                artist = meta?.artistText ?: "Tap to play",
                isPlaying = player.isPlaying,
            )
            com.aria.music.widget.AriaTurntableWidget.updateAll(
                context = this@MusicService,
                title = meta?.title ?: "Aria",
                artist = meta?.artistText ?: "Tap to play",
                isPlaying = player.isPlaying,
            )

            // Autoplay radio when near end of queue (skip for local device tracks)
            if (currentSettings.autoPlayRadio && player.mediaItemCount > 0 &&
                player.currentMediaItemIndex >= player.mediaItemCount - 2 &&
                mediaItem != null && !mediaItem.mediaId.startsWith("local_media_")
            ) {
                loadRadioRecommendations(mediaItem.mediaId)
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val now = SystemClock.elapsedRealtime()
            val curMeta = player.currentMediaItem?.toAriaMetadata()
            com.aria.music.widget.AriaMusicWidget.updateAll(
                context = this@MusicService,
                title = curMeta?.title ?: "Aria",
                artist = curMeta?.artistText ?: "Tap to play",
                isPlaying = isPlaying,
            )
            com.aria.music.widget.AriaWideWidget.updateAll(
                context = this@MusicService,
                title = curMeta?.title ?: "Aria",
                artist = curMeta?.artistText ?: "Tap to play",
                isPlaying = isPlaying,
            )
            com.aria.music.widget.AriaTurntableWidget.updateAll(
                context = this@MusicService,
                title = curMeta?.title ?: "Aria",
                artist = curMeta?.artistText ?: "Tap to play",
                isPlaying = isPlaying,
            )
            if (isPlaying) {
                if (activeListenMeta == null) {
                    activeListenMeta = curMeta
                }
                if (activeListenStartElapsed == 0L) activeListenStartElapsed = now
            } else {
                commitActiveListen(keepCurrent = true)
            }
            playReporter.onPlayingChanged(
                isPlaying = isPlaying,
                metadata = curMeta,
                durationMs = player.duration.coerceAtLeast(0L),
            )
            if (currentSettings.discordToken.isNotBlank()) {
                com.aria.music.integrations.DiscordRpcClient.updatePresence(currentSettings.discordToken, curMeta, isPlaying)
            }
            persistQueue()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            playReporter.onJump(
                fromMs = oldPosition.positionMs,
                toMs = newPosition.positionMs,
                sameSong = oldPosition.mediaItemIndex == newPosition.mediaItemIndex,
            )
        }

        override fun onPlayerError(error: PlaybackException) {
            reportException(error)
            val failedId = player.currentMediaItem?.mediaId
            if (failedId != null) {
                // Invalidate cached URL so a retry fetches a fresh signed URL
                resolvedUrls.remove(failedId)
            }
            stateBus.postError(error.localizedMessage ?: "Playback failed")
            if (player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
                player.prepare()
                player.play()
            }
        }
    }

    private fun commitActiveListen(keepCurrent: Boolean = false) {
        val meta = activeListenMeta ?: return
        val started = activeListenStartElapsed
        activeListenStartElapsed = 0L
        if (!keepCurrent) activeListenMeta = null
        if (started == 0L) return
        val playedMs = (SystemClock.elapsedRealtime() - started).coerceAtLeast(0L)
        if (playedMs < 5_000L) return // Ignore accidental taps
        serviceScope.launch(Dispatchers.IO) {
            dao.insertSongIgnore(SongEntity.fromMetadata(meta))
            dao.recordSongPlay(meta.id, playedMs, System.currentTimeMillis())
            dao.insertPlayEvent(
                PlayEventEntity(
                    songId = meta.id,
                    title = meta.title,
                    artistName = meta.artistText,
                    artistId = meta.primaryArtistId,
                    albumId = meta.album?.id,
                    albumTitle = meta.album?.title,
                    thumbnailUrl = meta.thumbnailUrl,
                    durationPlayedMs = playedMs,
                    timestampMs = System.currentTimeMillis(),
                ),
            )
            stateBus.markCached(meta.id)
            val s = currentSettings
            if (playedMs >= 30_000L) {
                if (s.lastFmApiKey.isNotBlank() && s.lastFmSessionKey.isNotBlank()) {
                    com.aria.music.integrations.LastFmClient.scrobble(
                        com.aria.music.integrations.LastFmConfig(s.lastFmApiKey, s.lastFmApiSecret, s.lastFmSessionKey, s.lastFmUsername),
                        meta.title,
                        meta.artistText,
                        album = meta.album?.title,
                    )
                }
                if (s.listenBrainzToken.isNotBlank()) {
                    com.aria.music.integrations.ListenBrainzClient.submitListen(
                        s.listenBrainzToken,
                        meta.title,
                        meta.artistText,
                        album = meta.album?.title,
                    )
                }
            }
        }
    }

    private fun loadRadioRecommendations(seedVideoId: String) {
        if (radioLoading) return
        radioLoading = true
        serviceScope.launch(Dispatchers.IO) {
            try {
                val next = YouTube.next(WatchEndpoint(videoId = seedVideoId)).getOrNull() ?: return@launch
                val existingIds = withContext(Dispatchers.Main.immediate) {
                    (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }.toSet()
                }
                val newItems = next.items
                    .filterNot { it.id in existingIds }
                    .take(15)
                    .map { it.toAriaMetadata().toMediaItem() }
                if (newItems.isNotEmpty()) {
                    withContext(Dispatchers.Main.immediate) {
                        player.addMediaItems(newItems)
                    }
                }
            } catch (e: Exception) {
                Timber.w(e, "Autoplay radio lookup failed")
            } finally {
                radioLoading = false
            }
        }
    }

    private val sessionCallback = object : MediaLibrarySession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
                .add(SessionCommand(CMD_SET_SLEEP_TIMER, Bundle.EMPTY))
                .add(SessionCommand(CMD_CANCEL_SLEEP_TIMER, Bundle.EMPTY))
                .add(SessionCommand(CMD_SLEEP_END_OF_TRACK, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                CMD_SET_SLEEP_TIMER -> startSleepTimer(args.getLong("duration_ms", 0L))
                CMD_CANCEL_SLEEP_TIMER -> cancelSleepTimer()
                CMD_SLEEP_END_OF_TRACK -> {
                    cancelSleepTimer()
                    stateBus.setSleepAfterCurrentTrack(true)
                }
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        // #47 Android Auto MediaLibraryService browse tree
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<androidx.media3.session.LibraryResult<MediaItem>> {
            val root = MediaItem.Builder()
                .setMediaId("aria_root")
                .setMediaMetadata(
                    androidx.media3.common.MediaMetadata.Builder()
                        .setTitle("Aria")
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .setMediaType(androidx.media3.common.MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                        .build(),
                )
                .build()
            return Futures.immediateFuture(androidx.media3.session.LibraryResult.ofItem(root, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<androidx.media3.session.LibraryResult<com.google.common.collect.ImmutableList<MediaItem>>> {
            val items: List<MediaItem> = when (parentId) {
                "aria_root" -> listOf(
                    autoFolder("auto_liked", "Liked Songs"),
                    autoFolder("auto_recent", "Recently Played"),
                    autoFolder("auto_playlists", "Playlists"),
                    autoFolder("auto_albums", "Saved Albums"),
                    autoFolder("auto_artists", "Followed Artists"),
                )
                "auto_liked" -> runBlocking(Dispatchers.IO) {
                    dao.observeLikedSongs().first().take(50).map { it.toMediaMetadata().toMediaItem() }
                }
                "auto_recent" -> runBlocking(Dispatchers.IO) {
                    dao.observeRecentlyPlayed(40).first().map { it.toMediaMetadata().toMediaItem() }
                }
                "auto_playlists" -> runBlocking(Dispatchers.IO) {
                    dao.observePlaylists().first().map { pw ->
                        autoFolder("auto_pl_${pw.playlist.id}", "${pw.playlist.name} (${pw.songCount})")
                    }
                }
                "auto_albums" -> runBlocking(Dispatchers.IO) {
                    dao.observeSavedAlbums().first().take(40).map { a ->
                        autoFolder("auto_alb_${a.id}", a.title)
                    }
                }
                "auto_artists" -> runBlocking(Dispatchers.IO) {
                    dao.observeFollowedArtists().first().take(40).map { a ->
                        autoFolder("auto_art_${a.id}", a.name)
                    }
                }
                else -> if (parentId.startsWith("auto_pl_")) {
                    val plId = parentId.removePrefix("auto_pl_")
                    runBlocking(Dispatchers.IO) {
                        dao.observePlaylistSongs(plId).first().take(100).map { it.toMediaMetadata().toMediaItem() }
                    }
                } else emptyList()
            }
            return Futures.immediateFuture(
                androidx.media3.session.LibraryResult.ofItemList(
                    com.google.common.collect.ImmutableList.copyOf(items),
                    params,
                ),
            )
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?,
        ): ListenableFuture<androidx.media3.session.LibraryResult<Void>> {
            session.notifySearchResultChanged(browser, query, 1, params)
            return Futures.immediateFuture(androidx.media3.session.LibraryResult.ofVoid(params))
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<androidx.media3.session.LibraryResult<com.google.common.collect.ImmutableList<MediaItem>>> {
            val q = query.trim().lowercase()
            val matches = if (q.isEmpty()) emptyList() else runBlocking(Dispatchers.IO) {
                dao.observeAllSongs().first()
                    .filter { it.title.lowercase().contains(q) || it.artistsJson.lowercase().contains(q) }
                    .take(25)
                    .map { it.toMediaMetadata().toMediaItem() }
            }
            return Futures.immediateFuture(
                androidx.media3.session.LibraryResult.ofItemList(
                    com.google.common.collect.ImmutableList.copyOf(matches),
                    params,
                ),
            )
        }
    }

    private fun autoFolder(id: String, title: String): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                androidx.media3.common.MediaMetadata.Builder()
                    .setTitle(title)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(androidx.media3.common.MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS)
                    .build(),
            )
            .build()

    private fun startSleepTimer(durationMs: Long) {
        cancelSleepTimer()
        if (durationMs <= 0L) return
        stateBus.setSleepAfterCurrentTrack(false)
        sleepJob = serviceScope.launch {
            val endAt = SystemClock.elapsedRealtime() + durationMs
            while (true) {
                val left = endAt - SystemClock.elapsedRealtime()
                if (left <= 0L) {
                    stateBus.updateSleepTimer(null)
                    player.pause()
                    break
                }
                stateBus.updateSleepTimer(left)
                delay(1_000L)
            }
        }
    }

    private fun cancelSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        stateBus.updateSleepTimer(null)
        stateBus.setSleepAfterCurrentTrack(false)
    }

    private fun queueFile(): File = File(filesDir, "aria_queue.json")

    private fun persistQueue() {
        if (!currentSettings.persistentQueue || !::player.isInitialized) return
        val items = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).toAriaMetadata() }
        val index = player.currentMediaItemIndex.coerceAtLeast(0)
        val pos = player.currentPosition.coerceAtLeast(0L)
        serviceScope.launch(Dispatchers.IO) {
            runCatching {
                val payload = PersistedQueueState(items, index, pos)
                queueFile().writeText(json.encodeToString(payload))
            }
        }
    }

    private suspend fun restoreQueue() {
        val file = queueFile()
        if (!file.exists()) return
        val state = runCatching { json.decodeFromString<PersistedQueueState>(file.readText()) }.getOrNull() ?: return
        if (state.items.isEmpty()) return
        withContext(Dispatchers.Main.immediate) {
            if (player.mediaItemCount == 0) {
                player.setMediaItems(
                    state.items.map { it.toMediaItem() },
                    state.index.coerceIn(0, state.items.lastIndex),
                    state.positionMs.coerceAtLeast(0L),
                )
                player.prepare()
                stateBus.setActiveVideo(state.items.getOrNull(state.index)?.id)
            }
        }
    }

    private fun refreshCachedTrackIds() {
        runCatching {
            val keys = playerCache.keys.filterNot { isResolvedUrlCacheKey(it) }.toSet()
            stateBus.updateCachedIds(keys)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        commitActiveListen()
        com.aria.music.integrations.DiscordRpcClient.clearPresence()
        playReporter.onSongStop()
        persistQueue()
        cancelSleepTimer()
        automationJob?.cancel()
        effectsManager.release()
        serviceScope.cancel()
        mediaSession?.run {
            player.removeListener(playerListener)
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    companion object {
        const val CMD_SET_SLEEP_TIMER = "com.aria.music.SET_SLEEP_TIMER"
        const val CMD_CANCEL_SLEEP_TIMER = "com.aria.music.CANCEL_SLEEP_TIMER"
        const val CMD_SLEEP_END_OF_TRACK = "com.aria.music.SLEEP_END_OF_TRACK"
        const val ACTION_WIDGET_PLAY_PAUSE = "com.aria.music.WIDGET_PLAY_PAUSE"
        const val ACTION_WIDGET_NEXT = "com.aria.music.WIDGET_NEXT"
        const val ACTION_WIDGET_PREV = "com.aria.music.WIDGET_PREV"
    }
}

@kotlinx.serialization.Serializable
private data class PersistedQueueState(
    val items: List<MediaMetadata>,
    val index: Int,
    val positionMs: Long,
)
