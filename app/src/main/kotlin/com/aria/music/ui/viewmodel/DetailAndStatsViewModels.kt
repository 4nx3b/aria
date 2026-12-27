package com.aria.music.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aria.music.constants.ReplayPeriod
import com.aria.music.data.db.AriaDao
import com.aria.music.data.db.DailyListeningStat
import com.aria.music.data.db.TopArtistStat
import com.aria.music.data.db.TopTrackStat
import com.music.innertube.YouTube
import com.music.innertube.pages.AlbumPage
import com.music.innertube.pages.ArtistPage
import com.music.innertube.pages.BrowseResult
import com.music.innertube.pages.PlaylistPage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StatsUiState(
    val period: ReplayPeriod = ReplayPeriod.MONTH,
    val totalListeningMs: Long = 0L,
    val totalPlays: Int = 0,
    val uniqueArtists: Int = 0,
    val topTracks: List<TopTrackStat> = emptyList(),
    val topArtists: List<TopArtistStat> = emptyList(),
    val dailyStats: List<DailyListeningStat> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel @Inject constructor(
    private val dao: AriaDao,
) : ViewModel() {
    private val _period = MutableStateFlow(ReplayPeriod.MONTH)
    val period: StateFlow<ReplayPeriod> = _period.asStateFlow()

    val state: StateFlow<StatsUiState> = _period.flatMapLatest { p ->
        val since = if (p.days != null) {
            System.currentTimeMillis() - p.days * 86_400_000L
        } else 0L
        combine(
            dao.observeTotalListeningMs(since),
            dao.observeTotalPlayCount(since),
            dao.observeUniqueArtistCount(since),
            dao.observeTopTracks(since, 15),
            dao.observeTopArtists(since, 12),
            dao.observeDailyStats(since),
        ) { arr ->
            @Suppress("UNCHECKED_CAST")
            StatsUiState(
                period = p,
                totalListeningMs = arr[0] as Long,
                totalPlays = arr[1] as Int,
                uniqueArtists = arr[2] as Int,
                topTracks = arr[3] as List<TopTrackStat>,
                topArtists = arr[4] as List<TopArtistStat>,
                dailyStats = arr[5] as List<DailyListeningStat>,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    fun selectPeriod(period: ReplayPeriod) {
        _period.value = period
    }
}

sealed interface DetailLoadState<out T> {
    data object Loading : DetailLoadState<Nothing>
    data class Success<T>(val data: T) : DetailLoadState<T>
    data class Error(val message: String) : DetailLoadState<Nothing>
}

@HiltViewModel
class DetailViewModel @Inject constructor() : ViewModel() {
    private val _album = MutableStateFlow<DetailLoadState<AlbumPage>>(DetailLoadState.Loading)
    val album: StateFlow<DetailLoadState<AlbumPage>> = _album.asStateFlow()

    private val _artist = MutableStateFlow<DetailLoadState<ArtistPage>>(DetailLoadState.Loading)
    val artist: StateFlow<DetailLoadState<ArtistPage>> = _artist.asStateFlow()

    private val _playlist = MutableStateFlow<DetailLoadState<PlaylistPage>>(DetailLoadState.Loading)
    val playlist: StateFlow<DetailLoadState<PlaylistPage>> = _playlist.asStateFlow()

    private val _browse = MutableStateFlow<DetailLoadState<BrowseResult>>(DetailLoadState.Loading)
    val browse: StateFlow<DetailLoadState<BrowseResult>> = _browse.asStateFlow()

    fun loadAlbum(browseId: String) {
        _album.value = DetailLoadState.Loading
        viewModelScope.launch(Dispatchers.IO) {
            YouTube.album(browseId)
                .onSuccess { _album.value = DetailLoadState.Success(it) }
                .onFailure { _album.value = DetailLoadState.Error(it.message ?: "Failed to load album") }
        }
    }

    fun loadArtist(browseId: String) {
        _artist.value = DetailLoadState.Loading
        viewModelScope.launch(Dispatchers.IO) {
            YouTube.artist(browseId)
                .onSuccess { _artist.value = DetailLoadState.Success(it) }
                .onFailure { _artist.value = DetailLoadState.Error(it.message ?: "Failed to load artist") }
        }
    }

    fun loadPlaylist(playlistId: String) {
        _playlist.value = DetailLoadState.Loading
        viewModelScope.launch(Dispatchers.IO) {
            YouTube.playlist(playlistId)
                .onSuccess { _playlist.value = DetailLoadState.Success(it) }
                .onFailure { _playlist.value = DetailLoadState.Error(it.message ?: "Failed to load playlist") }
        }
    }

    fun loadBrowse(browseId: String, params: String?) {
        _browse.value = DetailLoadState.Loading
        viewModelScope.launch(Dispatchers.IO) {
            YouTube.browse(browseId, params)
                .onSuccess { _browse.value = DetailLoadState.Success(it) }
                .onFailure { _browse.value = DetailLoadState.Error(it.message ?: "Failed to load mood") }
        }
    }
}
