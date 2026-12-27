package com.aria.music.ui.viewmodel

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.SimpleCache
import com.aria.music.constants.AudioNormalizationKey
import com.aria.music.constants.AutoMixMode
import com.aria.music.constants.AutoMixModeKey
import com.aria.music.constants.BassBoostKey
import com.aria.music.constants.BitPerfectModeKey
import com.aria.music.constants.CrossfadeSecondsKey
import com.aria.music.constants.CrossfeedPreset
import com.aria.music.constants.CrossfeedPresetKey
import com.aria.music.constants.Eq10BandLevelsKey
import com.aria.music.constants.EqBandLevelsKey
import com.aria.music.constants.EqEnabledKey
import com.aria.music.constants.EqPresetKey
import com.aria.music.constants.EqTenBandKey
import com.aria.music.constants.LyricsProviderId
import com.aria.music.constants.ReverbStrengthKey
import com.aria.music.constants.SkipSilenceKey
import com.aria.music.constants.VirtualizerKey
import com.aria.music.data.backup.BackupRestoreManager
import com.aria.music.data.backup.CloudBackupManager
import com.aria.music.listentogether.ListenTogetherManager
import com.aria.music.data.db.AriaDao
import com.aria.music.data.db.FollowedArtistEntity
import com.aria.music.data.db.PinnedItemEntity
import com.aria.music.data.db.PlayEventEntity
import com.aria.music.data.db.PlaylistEntity
import com.aria.music.data.db.PlaylistWithCount
import com.aria.music.data.db.SavedAlbumEntity
import com.aria.music.data.db.SongEntity
import com.aria.music.data.importer.ImportedPlaylistResult
import com.aria.music.data.importer.PlaylistImporter
import com.aria.music.data.preferences.AriaPreferencesRepository
import com.aria.music.data.preferences.dataStore
import com.aria.music.data.recommendation.RecommendationEngine
import com.aria.music.data.recommendation.SmartMix
import com.aria.music.lyrics.AriaLyricsRepository
import com.aria.music.lyrics.LyricsExtraConfig
import com.aria.music.lyrics.LyricsProbeResult
import com.aria.music.lyrics.LyricsTranslateConfig
import com.aria.music.lyrics.LyricsTranslator
import com.aria.music.models.AccountProfile
import com.aria.music.models.AriaSettings
import com.aria.music.models.EqualizerPreset
import com.aria.music.models.LyricsData
import com.aria.music.models.LyricsSearchCandidate
import com.aria.music.models.MediaMetadata
import com.aria.music.playback.AcousticAuditResult
import com.aria.music.playback.AcousticAuditor
import com.aria.music.playback.AudioEffectsManager
import com.aria.music.playback.OfflineCacheManager
import com.aria.music.playback.PlayerController
import com.aria.music.youtube.BotDetectionMitigator
import com.aria.music.youtube.PlaybackLogManager
import com.music.innertube.YouTube
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.WatchEndpoint
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import javax.inject.Inject

@UnstableApi
@HiltViewModel
class AriaAppStateViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    val preferences: AriaPreferencesRepository,
    val playerController: PlayerController,
    val effectsManager: AudioEffectsManager,
    val offlineCacheManager: OfflineCacheManager,
    val backupManager: BackupRestoreManager,
    val listenTogetherManager: ListenTogetherManager,
    private val acousticAuditor: AcousticAuditor,
    private val dao: AriaDao,
    private val lyricsRepository: AriaLyricsRepository,
    private val playerCache: SimpleCache,
) : ViewModel() {

    val settings: StateFlow<AriaSettings> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AriaSettings())

    val account: StateFlow<AccountProfile> = preferences.accountFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AccountProfile())

    val savedAccounts: StateFlow<List<AriaPreferencesRepository.SavedYouTubeSlot>> = preferences.savedAccountsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val likedSongs: StateFlow<List<SongEntity>> = dao.observeLikedSongs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val likedSongIds: StateFlow<Set<String>> = likedSongs
        .map { list -> list.mapTo(HashSet()) { it.id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val playlists: StateFlow<List<PlaylistWithCount>> = dao.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val savedAlbums: StateFlow<List<SavedAlbumEntity>> = dao.observeSavedAlbums()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val followedArtists: StateFlow<List<FollowedArtistEntity>> = dao.observeFollowedArtists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentlyPlayed: StateFlow<List<SongEntity>> = dao.observeRecentlyPlayed(30)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val history: StateFlow<List<PlayEventEntity>> = dao.observeHistory(200)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allSongs: StateFlow<List<SongEntity>> = dao.observeAllSongs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val pinnedItems: StateFlow<List<PinnedItemEntity>> = dao.observePinnedItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val smartMixes: StateFlow<List<SmartMix>> = kotlinx.coroutines.flow.combine(history, likedSongs, settings) { h, likes, s ->
        RecommendationEngine.buildOnDeviceMixes(h, likes, s.aiContentFilter)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val offlineTracks: StateFlow<List<MediaMetadata>> = kotlinx.coroutines.flow.combine(allSongs, playerController.cachedTrackIds) { songs, cached ->
        songs.filter { it.id in cached }.map { it.toMediaMetadata() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _remotePlaylists = MutableStateFlow<List<PlaylistItem>>(emptyList())
    val remotePlaylists: StateFlow<List<PlaylistItem>> = _remotePlaylists.asStateFlow()

    private val _currentLyrics = MutableStateFlow<LyricsData?>(null)
    val currentLyrics: StateFlow<LyricsData?> = _currentLyrics.asStateFlow()

    private val _lyricsLoading = MutableStateFlow(false)
    val lyricsLoading: StateFlow<Boolean> = _lyricsLoading.asStateFlow()

    private val _translatedLyrics = MutableStateFlow<List<String>?>(null)
    val translatedLyrics: StateFlow<List<String>?> = _translatedLyrics.asStateFlow()

    private val _translatingLyrics = MutableStateFlow(false)
    val translatingLyrics: StateFlow<Boolean> = _translatingLyrics.asStateFlow()

    private val _manualLyricsResults = MutableStateFlow<List<LyricsSearchCandidate>>(emptyList())
    val manualLyricsResults: StateFlow<List<LyricsSearchCandidate>> = _manualLyricsResults.asStateFlow()

    private val _manualLyricsSearching = MutableStateFlow(false)
    val manualLyricsSearching: StateFlow<Boolean> = _manualLyricsSearching.asStateFlow()

    private val _backupNotice = MutableStateFlow<String?>(null)
    val backupNotice: StateFlow<String?> = _backupNotice.asStateFlow()

    val activeDownloads = offlineCacheManager.activeDownloads

    private val _cacheUsageBytes = MutableStateFlow(0L)
    val cacheUsageBytes: StateFlow<Long> = _cacheUsageBytes.asStateFlow()

    private val _audioCacheBytes = MutableStateFlow(0L)
    val audioCacheBytes: StateFlow<Long> = _audioCacheBytes.asStateFlow()

    private val _imageCacheBytes = MutableStateFlow(0L)
    val imageCacheBytes: StateFlow<Long> = _imageCacheBytes.asStateFlow()

    private val _localTracks = MutableStateFlow<List<MediaMetadata>>(emptyList())
    val localTracks: StateFlow<List<MediaMetadata>> = _localTracks.asStateFlow()

    private val _localScanning = MutableStateFlow(false)
    val localScanning: StateFlow<Boolean> = _localScanning.asStateFlow()

    val playbackLogs = PlaybackLogManager.logs

    private var lastLyricsVideoId: String? = null
    private var translateJob: kotlinx.coroutines.Job? = null

    init {
        viewModelScope.launch {
            playerController.currentTrack.collect { track ->
                if (track != null && track.id != lastLyricsVideoId) {
                    lastLyricsVideoId = track.id
                    // Discard guard: immediately abort any in-flight translation from previous song
                    translateJob?.cancel()
                    _translatedLyrics.value = null
                    _translatingLyrics.value = false
                    fetchLyrics(track, force = false)
                } else if (track == null) {
                    lastLyricsVideoId = null
                    translateJob?.cancel()
                    _currentLyrics.value = null
                    _translatedLyrics.value = null
                    _translatingLyrics.value = false
                }
            }
        }
        viewModelScope.launch {
            account.collect { acc ->
                if (acc.signedIn) loadRemotePlaylists() else _remotePlaylists.value = emptyList()
            }
        }
        viewModelScope.launch {
            settings.collect { s ->
                com.aria.music.diagnostics.AriaCrashHandler.syncConfig(
                    context = context,
                    autoSave = s.autoSaveCrashLogs,
                    folderUri = s.crashLogFolderUri,
                    folderLabel = s.crashLogFolderLabel,
                )
            }
        }
        viewModelScope.launch {
            var lastHeader = ""
            var lastLine = ""
            var lastPlaying = false
            kotlinx.coroutines.flow.combine(
                playerController.currentTrack,
                currentLyrics,
                playerController.positionMs,
                playerController.isPlaying,
                settings,
            ) { track, lyrics, posMs, playing, s ->
                val eff = (posMs + s.lyricsSyncOffsetMs).coerceAtLeast(0L)
                val line = lyrics?.lines?.lastOrNull { it.startMs <= eff }?.text?.takeIf { it.isNotBlank() }
                    ?: track?.artistText
                    ?: "Play a track to see synced lyrics here"
                val header = track?.title ?: "Aria · Lyrics"
                Triple(header, line, playing)
            }.collect { (header, line, playing) ->
                if (header != lastHeader || line != lastLine || playing != lastPlaying) {
                    lastHeader = header
                    lastLine = line
                    lastPlaying = playing
                    com.aria.music.widget.AriaLyricWidget.updateAll(context, header, line, playing)
                    com.aria.music.floating.FloatingLyricsService.pushUpdate(line, playing)
                }
            }
        }
        refreshCacheUsage()
    }

    private fun buildLyricsExtraConfig(): LyricsExtraConfig {
        val s = settings.value
        return LyricsExtraConfig(
            paxsenixEndpoint = s.paxsenixEndpoint,
            paxsenixApiKey = s.paxsenixApiKey,
            deezerArl = s.deezerArl,
            musixmatchToken = s.musixmatchToken,
        )
    }

    fun fetchLyrics(track: MediaMetadata, force: Boolean = false) {
        viewModelScope.launch {
            _lyricsLoading.value = true
            val s = settings.value
            val customLyricsRaw = com.aria.music.songedit.SongOverrideStore.get(context, track.id)?.customLyrics
            val overrideLyrics = if (!force && !customLyricsRaw.isNullOrBlank()) {
                val parsed = com.aria.music.lyrics.AriaLyricsParsers.parseLrc(customLyricsRaw)
                if (parsed.size >= 2) {
                    com.aria.music.models.LyricsData(parsed, synced = true, wordSynced = false, provider = LyricsProviderId.LRCLIB)
                } else {
                    com.aria.music.models.LyricsData(
                        customLyricsRaw.lines().map { com.aria.music.models.LyricLine(0L, text = it.trim()) },
                        synced = false,
                        wordSynced = false,
                        provider = LyricsProviderId.YOUTUBE_MUSIC,
                        plainFallback = customLyricsRaw,
                    )
                }
            } else null
            val local = if (overrideLyrics == null && !force && track.localUri != null) {
                com.aria.music.lyrics.LocalLyricsLoader.loadForLocalTrack(context, track)
            } else null
            val data = overrideLyrics ?: local ?: lyricsRepository.getLyrics(
                metadata = track,
                providerOrder = s.lyricsProviderOrder,
                disabledProviders = s.disabledLyricsProviders,
                extraConfig = buildLyricsExtraConfig(),
                forceRefresh = force,
            )
            if (lastLyricsVideoId == track.id) {
                _currentLyrics.value = data
                translateJob?.cancel()
                _translatedLyrics.value = null
                _translatingLyrics.value = false
            }
            _lyricsLoading.value = false
        }
    }

    fun translateCurrentLyrics(track: MediaMetadata) {
        val lyrics = _currentLyrics.value ?: return
        if (lyrics.lines.isEmpty()) return
        if (_translatedLyrics.value != null) {
            // Toggle off when already showing translation
            _translatedLyrics.value = null
            return
        }
        val expectedId = track.id
        translateJob?.cancel()
        translateJob = viewModelScope.launch {
            _translatingLyrics.value = true
            val s = settings.value
            val cfg = LyricsTranslateConfig(
                targetLang = s.lyricsTranslateLang,
                aiEndpoint = s.lyricsTranslateEndpoint,
                aiApiKey = s.lyricsTranslateApiKey,
                aiModel = s.lyricsTranslateModel,
            )
            val result = LyricsTranslator.translateLines(lyrics.lines.map { it.text }, cfg)
            // Strict track-swap discard guard
            if (lastLyricsVideoId == expectedId) {
                result
                    .onSuccess { translated -> _translatedLyrics.value = translated }
                    .onFailure { err -> _backupNotice.value = "Translation failed: ${err.message ?: "error"}" }
            }
            _translatingLyrics.value = false
        }
    }

    suspend fun probeLyricsProviders(sample: MediaMetadata): List<LyricsProbeResult> =
        lyricsRepository.probeAllProviders(sample, buildLyricsExtraConfig())

    fun exportTextToUri(uri: android.net.Uri, text: String, label: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(text.toByteArray(Charsets.UTF_8))
                } ?: error("Cannot open output stream")
            }.onSuccess {
                _backupNotice.value = "Saved $label"
            }.onFailure { err ->
                _backupNotice.value = "Export failed: ${err.message}"
            }
        }
    }

    fun toggleLike(track: MediaMetadata) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertSongIgnore(SongEntity.fromMetadata(track))
            val currentlyLiked = dao.getSong(track.id)?.liked == true
            val next = !currentlyLiked
            dao.setLiked(track.id, next, if (next) System.currentTimeMillis() else null)
            if (!YouTube.cookie.isNullOrBlank()) {
                runCatching { YouTube.likeVideo(track.id, next) }
            }
        }
    }

    fun startRadioFrom(track: MediaMetadata) {
        viewModelScope.launch(Dispatchers.IO) {
            val next = YouTube.next(WatchEndpoint(videoId = track.id)).getOrNull()
            val queue = buildList {
                add(track)
                next?.items?.filterNot { it.id == track.id }?.forEach { item ->
                    add(
                        MediaMetadata(
                            id = item.id,
                            title = item.title,
                            artists = item.artists.map { MediaMetadata.Artist(it.id, it.name) },
                            duration = item.duration ?: 0,
                            thumbnailUrl = item.thumbnail,
                            album = item.album?.let { MediaMetadata.Album(it.id, it.name) },
                            explicit = item.explicit,
                        ),
                    )
                }
            }
            kotlinx.coroutines.withContext(Dispatchers.Main.immediate) {
                playerController.playTracks(queue, 0)
            }
        }
    }

    fun createPlaylist(name: String, description: String = "") {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertPlaylist(
                PlaylistEntity(
                    id = "local_${UUID.randomUUID()}",
                    name = trimmed,
                    description = description.trim(),
                ),
            )
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deletePlaylist(playlistId)
        }
    }

    fun renamePlaylist(playlistId: String, name: String, description: String = "") {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.updatePlaylistMeta(playlistId, trimmed, description.trim(), System.currentTimeMillis())
        }
    }

    fun updatePlaylistTag(playlistId: String, tag: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.updatePlaylistTag(playlistId, tag.trim(), System.currentTimeMillis())
        }
    }

    suspend fun importPlaylistFromUrl(
        url: String,
        onProgress: (String) -> Unit,
    ): Result<ImportedPlaylistResult> {
        val trimmed = url.trim()
        val res = if (trimmed.contains("soundcloud.com", ignoreCase = true)) {
            com.aria.music.data.importer.CsvAndSoundCloudImporter.importFromSoundCloudUrl(trimmed, onProgress)
        } else {
            PlaylistImporter.importFromUrl(trimmed, onProgress)
        }
        res.onSuccess { imported ->
            if (imported.matchedTracks.isNotEmpty()) {
                val id = "local_${UUID.randomUUID()}"
                val desc = "Imported from ${imported.sourceService}" +
                    if (imported.unmatchedCount > 0) " (${imported.unmatchedCount} unmatched)" else ""
                kotlinx.coroutines.withContext(Dispatchers.IO) {
                    dao.upsertPlaylist(
                        PlaylistEntity(
                            id = id,
                            name = imported.title,
                            description = desc,
                            thumbnailUrl = imported.matchedTracks.firstOrNull()?.thumbnailUrl,
                            tag = imported.sourceService,
                        ),
                    )
                    imported.matchedTracks.forEach { t ->
                        dao.addSongToPlaylist(id, SongEntity.fromMetadata(t))
                    }
                }
                _backupNotice.value = "Imported \"${imported.title}\" (${imported.matchedTracks.size} tracks)"
            }
        }
        return res
    }

    fun importPlaylistFromCsv(uri: android.net.Uri) {
        viewModelScope.launch {
            _backupNotice.value = "Reading CSV playlist…"
            com.aria.music.data.importer.CsvAndSoundCloudImporter.importFromCsvUri(context, uri) { msg ->
                _backupNotice.value = msg
            }.onSuccess { imported ->
                if (imported.matchedTracks.isNotEmpty()) {
                    val id = "local_${UUID.randomUUID()}"
                    kotlinx.coroutines.withContext(Dispatchers.IO) {
                        dao.upsertPlaylist(
                            PlaylistEntity(
                                id = id,
                                name = imported.title,
                                description = "Imported from CSV (${imported.unmatchedCount} unmatched)",
                                thumbnailUrl = imported.matchedTracks.firstOrNull()?.thumbnailUrl,
                                tag = "CSV",
                            ),
                        )
                        imported.matchedTracks.forEach { t -> dao.addSongToPlaylist(id, SongEntity.fromMetadata(t)) }
                    }
                    _backupNotice.value = "Imported CSV playlist (${imported.matchedTracks.size} tracks)"
                }
            }.onFailure { err ->
                _backupNotice.value = "CSV import failed: ${err.message}"
            }
        }
    }

    fun buildAndPlayMixIt(
        seed: com.aria.music.mixit.MixItSeed,
        vibe: com.aria.music.mixit.MixItVibe,
        count: Int,
        aiFilter: Boolean,
    ) {
        val queue = com.aria.music.mixit.MixItEngine.buildQueue(
            seed = seed,
            vibe = vibe,
            targetCount = count,
            filterAiAndSpam = aiFilter,
            likedSongs = likedSongs.value,
            recentSongs = recentlyPlayed.value,
            localTracks = localTracks.value,
            history = history.value,
        )
        if (queue.isEmpty()) {
            _backupNotice.value = "No songs available in ${seed.label} yet"
        } else {
            playerController.playTracks(queue, 0)
            _backupNotice.value = "Playing MixIt ${vibe.label} (${queue.size} tracks)"
        }
    }

    fun saveSongOverride(override: com.aria.music.songedit.SongMetadataOverride) {
        viewModelScope.launch(Dispatchers.IO) {
            com.aria.music.songedit.SongOverrideStore.save(context, override)
            if (lastLyricsVideoId == override.songId && !override.customLyrics.isNullOrBlank()) {
                val track = playerController.currentTrack.value
                if (track != null && track.id == override.songId) fetchLyrics(track, force = false)
            }
            _backupNotice.value = "Saved metadata override"
        }
    }

    fun clearSongOverride(songId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            com.aria.music.songedit.SongOverrideStore.clear(context, songId)
            _backupNotice.value = "Reset metadata override"
        }
    }

    fun generatePlaylistMosaicCover(playlistId: String, thumbUrls: List<String>) {
        viewModelScope.launch {
            val uri = com.aria.music.playlistcover.PlaylistCoverGenerator.generateMosaicCover(context, playlistId, thumbUrls)
            if (uri != null) {
                kotlinx.coroutines.withContext(Dispatchers.IO) {
                    dao.touchPlaylist(playlistId, System.currentTimeMillis(), uri)
                }
                _backupNotice.value = "Updated playlist cover"
            } else {
                _backupNotice.value = "Need track artwork to build mosaic"
            }
        }
    }

    fun generatePlaylistGradientCover(playlistId: String, name: String, top: Int, bottom: Int, monogram: String) {
        viewModelScope.launch {
            val uri = com.aria.music.playlistcover.PlaylistCoverGenerator.generateGradientCover(context, playlistId, name, top, bottom, monogram)
            if (uri != null) {
                kotlinx.coroutines.withContext(Dispatchers.IO) {
                    dao.touchPlaylist(playlistId, System.currentTimeMillis(), uri)
                }
                _backupNotice.value = "Updated playlist cover"
            }
        }
    }

    fun listCachedItems(): List<com.aria.music.storage.CachedItemInfo> =
        com.aria.music.storage.CacheExporter.listCachedItems(playerCache)

    fun lookupCachedTitle(mediaId: String): String =
        allSongs.value.firstOrNull { it.id == mediaId }?.title ?: mediaId

    fun exportCachedItem(item: com.aria.music.storage.CachedItemInfo, displayTitle: String) {
        viewModelScope.launch {
            com.aria.music.storage.CacheExporter.exportCachedTrackToDownloads(context, playerCache, item.mediaId, displayTitle)
                .onSuccess { loc -> _backupNotice.value = "Exported to $loc" }
                .onFailure { err -> _backupNotice.value = "Export failed: ${err.message}" }
        }
    }

    fun deleteCachedItem(mediaId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { playerCache.removeResource(mediaId) }
            offlineCacheManager.removeCachedTrack(mediaId)
            refreshCacheUsage()
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, songId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.removeSongFromPlaylist(playlistId, songId)
            dao.touchPlaylist(playlistId, System.currentTimeMillis())
        }
    }

    fun reorderLocalPlaylist(playlistId: String, orderedSongIds: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.updatePlaylistOrder(playlistId, orderedSongIds)
        }
    }

    fun scanLocalMusic() {
        viewModelScope.launch {
            _localScanning.value = true
            _localTracks.value = com.aria.music.data.local.LocalMusicScanner.scanDeviceAudio(context)
            _localScanning.value = false
        }
    }

    fun playVideoById(videoId: String) {
        if (videoId.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val next = YouTube.next(WatchEndpoint(videoId = videoId)).getOrNull()
            val items = next?.items?.map { item ->
                MediaMetadata(
                    id = item.id,
                    title = item.title,
                    artists = item.artists.map { MediaMetadata.Artist(it.id, it.name) },
                    duration = item.duration ?: 0,
                    thumbnailUrl = item.thumbnail,
                    album = item.album?.let { MediaMetadata.Album(it.id, it.name) },
                    explicit = item.explicit,
                )
            }.orEmpty()
            val tracks = if (items.isNotEmpty()) items else listOf(
                MediaMetadata(
                    id = videoId,
                    title = "YouTube Track",
                    artists = listOf(MediaMetadata.Artist(null, "YouTube Music")),
                ),
            )
            kotlinx.coroutines.withContext(Dispatchers.Main.immediate) {
                playerController.playTracks(tracks, 0)
            }
        }
    }

    fun addTrackToPlaylist(playlistId: String, track: MediaMetadata) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.addSongToPlaylist(playlistId, SongEntity.fromMetadata(track))
        }
    }

    fun downloadPlaylistOffline(tracks: List<MediaMetadata>) {
        val cached = playerController.cachedTrackIds.value
        val pending = tracks.filter { it.id !in cached }
        if (pending.isEmpty()) {
            _backupNotice.value = "All tracks are already saved offline"
            return
        }
        val quality = settings.value.audioQuality
        _backupNotice.value = "Saving ${pending.size} track${if (pending.size == 1) "" else "s"} offline…"
        viewModelScope.launch(Dispatchers.IO) {
            pending.forEach { track ->
                offlineCacheManager.cacheTrackSync(track, quality)
            }
            _backupNotice.value = "Finished saving ${pending.size} track${if (pending.size == 1) "" else "s"} offline"
        }
    }

    fun togglePin(id: String, type: String, title: String, subtitle: String, thumbnailUrl: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            val exists = pinnedItems.value.any { it.id == id }
            if (exists) {
                dao.unpinItem(id)
            } else {
                dao.pinItem(PinnedItemEntity(id, type, title, subtitle, thumbnailUrl))
            }
        }
    }

    fun toggleSaveAlbum(id: String, title: String, artistName: String, artistId: String?, year: Int?, thumbnailUrl: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            if (savedAlbums.value.any { it.id == id }) {
                dao.removeSavedAlbum(id)
            } else {
                dao.saveAlbum(SavedAlbumEntity(id, title, artistName, artistId, year, thumbnailUrl))
            }
        }
    }

    fun toggleFollowArtist(id: String, name: String, thumbnailUrl: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            val exists = followedArtists.value.any { it.id == id }
            if (exists) {
                dao.unfollowArtist(id)
            } else {
                dao.followArtist(FollowedArtistEntity(id, name, thumbnailUrl))
            }
            if (!YouTube.cookie.isNullOrBlank()) {
                runCatching { YouTube.subscribeChannel(id, !exists) }
            }
        }
    }

    fun loadRemotePlaylists() {
        if (YouTube.cookie.isNullOrBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            YouTube.library("FEmusic_liked_playlists").onSuccess { page ->
                _remotePlaylists.value = page.items.filterIsInstance<PlaylistItem>()
            }
        }
    }

    fun signOutYouTube() {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.signOutYouTube()
        }
    }

    fun rotateGuestSession() {
        viewModelScope.launch(Dispatchers.IO) {
            BotDetectionMitigator.rotateGuestSession()
        }
    }

    /**
     * Preference writer enforcing Aria's bidirectional audiophile conflict matrix:
     * - Enabling Bit-Perfect bypasses EQ, crossfeed, reverb, normalization, skip silence & AutoMix.
     * - Enabling any conflicting DSP/transition automatically exits Bit-Perfect.
     */
    fun <T> updatePref(key: androidx.datastore.preferences.core.Preferences.Key<T>, value: T) {
        viewModelScope.launch(Dispatchers.IO) {
            var notice: String? = null
            context.dataStore.edit { prefs ->
                val wasBitPerfect = prefs[BitPerfectModeKey] ?: false
                when {
                    key == BitPerfectModeKey && value == true -> {
                        prefs[BitPerfectModeKey] = true
                        prefs[EqEnabledKey] = false
                        prefs[AudioNormalizationKey] = false
                        prefs[SkipSilenceKey] = false
                        prefs[CrossfadeSecondsKey] = 0
                        prefs[AutoMixModeKey] = AutoMixMode.OFF.name
                        prefs[CrossfeedPresetKey] = CrossfeedPreset.OFF.name
                        prefs[BassBoostKey] = 0
                        prefs[VirtualizerKey] = 0
                        prefs[ReverbStrengthKey] = 0
                        notice = "Bit-Perfect enabled — DSP & transitions bypassed"
                    }
                    else -> {
                        prefs[key] = value
                        // Keep AutoMixMode & crossfade duration coherent
                        if (key == CrossfadeSecondsKey && value is Int) {
                            val currentMode = prefs[AutoMixModeKey]
                            if (value == 0) {
                                prefs[AutoMixModeKey] = AutoMixMode.OFF.name
                            } else if (currentMode == null || currentMode == AutoMixMode.OFF.name) {
                                prefs[AutoMixModeKey] = AutoMixMode.CROSSFADE.name
                            }
                        } else if (key == AutoMixModeKey && value is String) {
                            val currentSec = prefs[CrossfadeSecondsKey] ?: 0
                            if (value == AutoMixMode.OFF.name) {
                                prefs[CrossfadeSecondsKey] = 0
                            } else if (currentSec == 0) {
                                prefs[CrossfadeSecondsKey] = 4
                            }
                        }

                        val activatesDsp = (key == EqEnabledKey && value == true) ||
                            (key == AudioNormalizationKey && value == true) ||
                            (key == SkipSilenceKey && value == true) ||
                            (key == CrossfadeSecondsKey && (value as? Int ?: 0) > 0) ||
                            (key == AutoMixModeKey && value is String && value != AutoMixMode.OFF.name) ||
                            (key == CrossfeedPresetKey && value is String && value != CrossfeedPreset.OFF.name) ||
                            (key == BassBoostKey && (value as? Int ?: 0) > 0) ||
                            (key == VirtualizerKey && (value as? Int ?: 0) > 0) ||
                            (key == ReverbStrengthKey && (value as? Int ?: 0) > 0)
                        if (wasBitPerfect && activatesDsp) {
                            prefs[BitPerfectModeKey] = false
                            notice = "Bit-Perfect disabled (DSP active)"
                        }
                    }
                }
            }
            if (notice != null) {
                _backupNotice.value = notice
            }
        }
    }

    fun selectEqPreset(preset: EqualizerPreset) {
        viewModelScope.launch(Dispatchers.IO) {
            val bands5 = preset.levelsMillibels.take(5).let { if (it.size == 5) it else List(5) { 0 } }
            val bands10 = AriaSettings.resampleEqBands(bands5, 10)
            var exitedBp = false
            context.dataStore.edit { prefs ->
                if (prefs[BitPerfectModeKey] == true) {
                    prefs[BitPerfectModeKey] = false
                    exitedBp = true
                }
                prefs[EqPresetKey] = preset.id
                prefs[EqBandLevelsKey] = bands5.joinToString(",")
                prefs[Eq10BandLevelsKey] = bands10.joinToString(",")
            }
            if (exitedBp) _backupNotice.value = "Bit-Perfect disabled (EQ preset applied)"
        }
    }

    fun toggleEqTenBand(enableTenBand: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            context.dataStore.edit { prefs ->
                val cur5 = prefs[EqBandLevelsKey]?.split(",")?.mapNotNull { it.toIntOrNull() }
                    ?.takeIf { it.size == 5 } ?: listOf(0, 0, 0, 0, 0)
                val cur10 = prefs[Eq10BandLevelsKey]?.split(",")?.mapNotNull { it.toIntOrNull() }
                    ?.takeIf { it.size == 10 } ?: AriaSettings.resampleEqBands(cur5, 10)
                prefs[EqTenBandKey] = enableTenBand
                if (enableTenBand) {
                    prefs[Eq10BandLevelsKey] = cur10.joinToString(",")
                } else {
                    prefs[EqBandLevelsKey] = AriaSettings.resampleEqBands(cur10, 5).joinToString(",")
                }
            }
        }
    }

    fun resetEqFlat() {
        selectEqPreset(EqualizerPreset.defaults.first())
    }

    fun importEqJson(raw: String): Boolean {
        val nums = Regex("""-?\d+""").findAll(raw).mapNotNull { it.value.toIntOrNull() }.toList()
        // If JSON includes `"bands":5|10`, drop the leading band-count field
        val cleaned = if (raw.contains("bands", ignoreCase = true) && (nums.size == 6 || nums.size == 11)) {
            nums.drop(1)
        } else nums
        if (cleaned.size != 5 && cleaned.size != 10) return false
        val clamped = cleaned.map { it.coerceIn(-1500, 1500) }
        val bands5 = if (clamped.size == 5) clamped else AriaSettings.resampleEqBands(clamped, 5)
        val bands10 = if (clamped.size == 10) clamped else AriaSettings.resampleEqBands(clamped, 10)
        viewModelScope.launch(Dispatchers.IO) {
            context.dataStore.edit { prefs ->
                prefs[BitPerfectModeKey] = false
                prefs[EqEnabledKey] = true
                prefs[EqPresetKey] = "custom"
                prefs[EqTenBandKey] = (clamped.size == 10)
                prefs[EqBandLevelsKey] = bands5.joinToString(",")
                prefs[Eq10BandLevelsKey] = bands10.joinToString(",")
            }
            _backupNotice.value = "Imported ${clamped.size}-band EQ preset"
        }
        return true
    }

    suspend fun runAcousticAudit(
        track: MediaMetadata,
        onProgress: (Float) -> Unit,
    ): Result<AcousticAuditResult> = acousticAuditor.analyze(track, settings.value.audioQuality, onProgress)

    fun moveLyricsProvider(provider: LyricsProviderId, delta: Int) {
        val current = settings.value.lyricsProviderOrder.toMutableList()
        val idx = current.indexOf(provider)
        if (idx == -1) return
        val target = (idx + delta).coerceIn(0, current.lastIndex)
        if (target == idx) return
        current.removeAt(idx)
        current.add(target, provider)
        updatePref(com.aria.music.constants.LyricsProviderOrderKey, current.joinToString(",") { it.name })
    }

    fun toggleLyricsProvider(provider: LyricsProviderId) {
        val disabled = settings.value.disabledLyricsProviders.toMutableSet()
        if (!disabled.add(provider)) disabled.remove(provider)
        updatePref(com.aria.music.constants.DisabledLyricsProvidersKey, disabled.joinToString(",") { it.name })
    }

    fun refreshCacheUsage() {
        viewModelScope.launch(Dispatchers.IO) {
            val mediaSize = directorySize(File(context.cacheDir, "aria_media_cache"))
            val imgSize = directorySize(File(context.cacheDir, "aria_image_cache"))
            _audioCacheBytes.value = mediaSize
            _imageCacheBytes.value = imgSize
            _cacheUsageBytes.value = mediaSize + imgSize
        }
    }

    fun clearMediaCache() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                playerCache.keys.toList().forEach { playerCache.removeResource(it) }
            }
            refreshCacheUsage()
        }
    }

    fun clearImageCache() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { File(context.cacheDir, "aria_image_cache").deleteRecursively() }
            refreshCacheUsage()
        }
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            dao.clearHistory()
        }
    }

    fun clearPlaybackLogs() {
        PlaybackLogManager.clearLogs()
    }

    fun searchLyricsManually(query: String) {
        viewModelScope.launch {
            _manualLyricsSearching.value = true
            _manualLyricsResults.value = lyricsRepository.searchLrcLib(query)
            _manualLyricsSearching.value = false
        }
    }

    fun applyManualLyrics(videoId: String, data: LyricsData) {
        lyricsRepository.applyManualLyrics(videoId, data)
        if (lastLyricsVideoId == videoId) {
            _currentLyrics.value = data
        }
    }

    fun clearManualLyricsResults() {
        _manualLyricsResults.value = emptyList()
    }

    fun downloadTrackForOffline(track: MediaMetadata) {
        offlineCacheManager.cacheTrack(track, settings.value.audioQuality)
    }

    fun removeOfflineTrack(videoId: String) {
        offlineCacheManager.removeCachedTrack(videoId)
    }

    fun exportBackup(uri: android.net.Uri) {
        viewModelScope.launch {
            backupManager.exportToUri(uri)
                .onSuccess { count -> _backupNotice.value = "Exported $count library items to backup." }
                .onFailure { err -> _backupNotice.value = "Export failed: ${err.message}" }
        }
    }

    fun importBackup(uri: android.net.Uri) {
        viewModelScope.launch {
            backupManager.importFromUri(uri)
                .onSuccess { count -> _backupNotice.value = "Restored $count library items." }
                .onFailure { err -> _backupNotice.value = "Import failed: ${err.message}" }
        }
    }

    fun clearBackupNotice() {
        _backupNotice.value = null
    }

    fun saveCurrentAccountSlot() {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = preferences.saveCurrentAccountSlot()
            _backupNotice.value = if (ok) "Saved current account for quick switching" else "Sign in first to save an account slot"
        }
    }

    fun switchAccountSlot(slot: AriaPreferencesRepository.SavedYouTubeSlot) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.switchToAccountSlot(slot)
            loadRemotePlaylists()
            _backupNotice.value = "Switched to ${slot.name}"
        }
    }

    fun uploadBackupWebDav(url: String, user: String, pass: String) {
        viewModelScope.launch {
            backupManager.buildBackupJson()
                .onSuccess { jsonBody ->
                    CloudBackupManager.uploadToWebDav(url, user, pass, jsonBody)
                        .onSuccess { _backupNotice.value = "Backup uploaded to WebDAV" }
                        .onFailure { _backupNotice.value = "WebDAV upload failed: ${it.message}" }
                }
                .onFailure { _backupNotice.value = "Backup failed: ${it.message}" }
        }
    }

    fun restoreBackupWebDav(url: String, user: String, pass: String) {
        viewModelScope.launch {
            CloudBackupManager.downloadFromWebDav(url, user, pass)
                .onSuccess { raw ->
                    backupManager.importFromJson(raw)
                        .onSuccess { c -> _backupNotice.value = "Restored $c items from WebDAV" }
                        .onFailure { _backupNotice.value = "Restore parse failed: ${it.message}" }
                }
                .onFailure { _backupNotice.value = "WebDAV restore failed: ${it.message}" }
        }
    }

    fun syncBackupToSafFolder(treeUri: android.net.Uri) {
        viewModelScope.launch {
            backupManager.buildBackupJson()
                .onSuccess { jsonBody ->
                    CloudBackupManager.writeToSafFolder(context, treeUri, "aria-cloud-backup.json", jsonBody)
                        .onSuccess { _backupNotice.value = "Synced aria-cloud-backup.json to selected folder" }
                        .onFailure { _backupNotice.value = "Folder sync failed: ${it.message}" }
                }
                .onFailure { _backupNotice.value = "Backup failed: ${it.message}" }
        }
    }

    fun setCrashLogFolder(treeUri: android.net.Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(treeUri, flags)
            }
            val label = com.aria.music.diagnostics.AriaCrashHandler.formatFolderLabel(treeUri)
            context.dataStore.edit { prefs ->
                prefs[com.aria.music.constants.CrashLogFolderUriKey] = treeUri.toString()
                prefs[com.aria.music.constants.CrashLogFolderLabelKey] = label
                prefs[com.aria.music.constants.AutoSaveCrashLogsKey] = true
            }
            com.aria.music.diagnostics.AriaCrashHandler.syncConfig(
                context = context,
                autoSave = true,
                folderUri = treeUri.toString(),
                folderLabel = label,
            )
            _backupNotice.value = "Crash logs will save to $label"
        }
    }

    fun resetCrashLogFolder() {
        viewModelScope.launch(Dispatchers.IO) {
            context.dataStore.edit { prefs ->
                prefs[com.aria.music.constants.CrashLogFolderUriKey] = ""
                prefs[com.aria.music.constants.CrashLogFolderLabelKey] = ""
            }
            com.aria.music.diagnostics.AriaCrashHandler.syncConfig(
                context = context,
                autoSave = settings.value.autoSaveCrashLogs,
                folderUri = "",
                folderLabel = "",
            )
            _backupNotice.value = "Crash log folder reset to Downloads/Aria"
        }
    }

    fun testCrashLogSave() {
        viewModelScope.launch(Dispatchers.IO) {
            val s = settings.value
            com.aria.music.diagnostics.AriaCrashHandler.saveTestLog(
                context = context,
                customTreeUri = s.crashLogFolderUri,
                customLabel = s.crashLogFolderLabel,
            ).onSuccess { loc ->
                _backupNotice.value = "Saved test log to $loc"
            }.onFailure { err ->
                _backupNotice.value = "Test log failed: ${err.message ?: "error"}"
            }
        }
    }

    fun setProFx(eightDSpeed: Int, stageWidthPct: Int, tubeWarmth: Int, compAmount: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            context.dataStore.edit { prefs ->
                prefs[com.aria.music.constants.EightDSpeedKey] = eightDSpeed.coerceIn(0, 1000)
                prefs[com.aria.music.constants.StageWidthPctKey] = stageWidthPct.coerceIn(0, 200)
                prefs[com.aria.music.constants.TubeWarmthKey] = tubeWarmth.coerceIn(0, 1000)
                prefs[com.aria.music.constants.CompAmountKey] = compAmount.coerceIn(0, 1000)
                if ((eightDSpeed > 0 || stageWidthPct != 100 || tubeWarmth > 0 || compAmount > 0) &&
                    prefs[BitPerfectModeKey] == true
                ) {
                    prefs[BitPerfectModeKey] = false
                }
            }
        }
    }

    fun savePeqProfile(profile: com.aria.music.audio.ParametricEqProfile?) {
        viewModelScope.launch(Dispatchers.IO) {
            val encoded = if (profile == null) "" else {
                kotlinx.serialization.json.Json.encodeToString(
                    com.aria.music.audio.ParametricEqProfile.serializer(),
                    profile,
                )
            }
            context.dataStore.edit { prefs ->
                prefs[com.aria.music.constants.PeqProfileJsonKey] = encoded
                if (profile != null && prefs[BitPerfectModeKey] == true) {
                    prefs[BitPerfectModeKey] = false
                }
            }
            _backupNotice.value = if (profile == null) "Cleared Parametric EQ profile" else "Loaded PEQ: ${profile.name} (${profile.bands.size} bands)"
        }
    }

    fun saveDeviceAudioProfile(deviceClass: com.aria.music.audio.OutputDeviceClass) {
        viewModelScope.launch(Dispatchers.IO) {
            val s = settings.value
            val currentMap = com.aria.music.audio.DeviceAudioProfileStore.decode(s.deviceAudioProfilesJson).toMutableMap()
            currentMap[deviceClass.key] = com.aria.music.audio.DeviceAudioProfile(
                eqEnabled = s.eqEnabled,
                eqTenBand = s.eqTenBand,
                eqBandLevels = s.eqBandLevels,
                eq10BandLevels = s.eq10BandLevels,
                bassBoost = s.bassBoostStrength,
                virtualizer = s.virtualizerStrength,
                reverb = s.reverbStrength,
                crossfeedPresetName = s.crossfeedPreset.name,
                eightDSpeed = s.eightDSpeed,
                stageWidthPct = s.stageWidthPct,
                tubeWarmth = s.tubeWarmth,
                compAmount = s.compAmount,
                peqEnabled = s.peqEnabled,
                peqProfileJson = s.peqProfileJson,
            )
            context.dataStore.edit { prefs ->
                prefs[com.aria.music.constants.DeviceAudioProfilesJsonKey] =
                    com.aria.music.audio.DeviceAudioProfileStore.encode(currentMap)
            }
            _backupNotice.value = "Saved DSP profile for ${deviceClass.label}"
        }
    }

    fun applyDeviceAudioProfile(deviceClass: com.aria.music.audio.OutputDeviceClass) {
        viewModelScope.launch(Dispatchers.IO) {
            val s = settings.value
            val p = com.aria.music.audio.DeviceAudioProfileStore.decode(s.deviceAudioProfilesJson)[deviceClass.key]
                ?: return@launch
            context.dataStore.edit { prefs ->
                prefs[BitPerfectModeKey] = false
                prefs[EqEnabledKey] = p.eqEnabled
                prefs[EqTenBandKey] = p.eqTenBand
                prefs[EqBandLevelsKey] = p.eqBandLevels.joinToString(",")
                prefs[Eq10BandLevelsKey] = p.eq10BandLevels.joinToString(",")
                prefs[BassBoostKey] = p.bassBoost
                prefs[VirtualizerKey] = p.virtualizer
                prefs[ReverbStrengthKey] = p.reverb
                prefs[CrossfeedPresetKey] = p.crossfeedPresetName
                prefs[com.aria.music.constants.EightDSpeedKey] = p.eightDSpeed
                prefs[com.aria.music.constants.StageWidthPctKey] = p.stageWidthPct
                prefs[com.aria.music.constants.TubeWarmthKey] = p.tubeWarmth
                prefs[com.aria.music.constants.CompAmountKey] = p.compAmount
                prefs[com.aria.music.constants.PeqEnabledKey] = p.peqEnabled
                prefs[com.aria.music.constants.PeqProfileJsonKey] = p.peqProfileJson
            }
            _backupNotice.value = "Applied ${deviceClass.label} DSP profile"
        }
    }

    private fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
