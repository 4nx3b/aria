package com.aria.music.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.SimpleCache
import com.aria.music.constants.LyricsProviderId
import com.aria.music.data.backup.BackupRestoreManager
import com.aria.music.data.db.AriaDao
import com.aria.music.data.db.FollowedArtistEntity
import com.aria.music.data.db.PinnedItemEntity
import com.aria.music.data.db.PlayEventEntity
import com.aria.music.data.db.PlaylistEntity
import com.aria.music.data.db.PlaylistWithCount
import com.aria.music.data.db.SavedAlbumEntity
import com.aria.music.data.db.SongEntity
import com.aria.music.data.preferences.AriaPreferencesRepository
import com.aria.music.lyrics.AriaLyricsRepository
import com.aria.music.models.AccountProfile
import com.aria.music.models.AriaSettings
import com.aria.music.models.LyricsData
import com.aria.music.models.LyricsSearchCandidate
import com.aria.music.models.MediaMetadata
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
    private val dao: AriaDao,
    private val lyricsRepository: AriaLyricsRepository,
    private val playerCache: SimpleCache,
) : ViewModel() {

    val settings: StateFlow<AriaSettings> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AriaSettings())

    val account: StateFlow<AccountProfile> = preferences.accountFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AccountProfile())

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

    val pinnedItems: StateFlow<List<PinnedItemEntity>> = dao.observePinnedItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _remotePlaylists = MutableStateFlow<List<PlaylistItem>>(emptyList())
    val remotePlaylists: StateFlow<List<PlaylistItem>> = _remotePlaylists.asStateFlow()

    private val _currentLyrics = MutableStateFlow<LyricsData?>(null)
    val currentLyrics: StateFlow<LyricsData?> = _currentLyrics.asStateFlow()

    private val _lyricsLoading = MutableStateFlow(false)
    val lyricsLoading: StateFlow<Boolean> = _lyricsLoading.asStateFlow()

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

    init {
        viewModelScope.launch {
            playerController.currentTrack.collect { track ->
                if (track != null && track.id != lastLyricsVideoId) {
                    lastLyricsVideoId = track.id
                    fetchLyrics(track, force = false)
                } else if (track == null) {
                    lastLyricsVideoId = null
                    _currentLyrics.value = null
                }
            }
        }
        viewModelScope.launch {
            account.collect { acc ->
                if (acc.signedIn) loadRemotePlaylists() else _remotePlaylists.value = emptyList()
            }
        }
        refreshCacheUsage()
    }

    fun fetchLyrics(track: MediaMetadata, force: Boolean = false) {
        viewModelScope.launch {
            _lyricsLoading.value = true
            val s = settings.value
            val data = lyricsRepository.getLyrics(
                metadata = track,
                providerOrder = s.lyricsProviderOrder,
                disabledProviders = s.disabledLyricsProviders,
                forceRefresh = force,
            )
            if (lastLyricsVideoId == track.id) {
                _currentLyrics.value = data
            }
            _lyricsLoading.value = false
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

    fun <T> updatePref(key: androidx.datastore.preferences.core.Preferences.Key<T>, value: T) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.set(key, value)
        }
    }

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

    private fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
