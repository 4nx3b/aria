package com.aria.music.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aria.music.data.db.AriaDao
import com.aria.music.data.db.SearchHistoryEntity
import com.music.innertube.YouTube
import com.music.innertube.models.SearchSuggestions
import com.music.innertube.models.YTItem
import com.music.innertube.pages.ExplorePage
import com.music.innertube.pages.HomePage
import com.music.innertube.pages.MoodAndGenres
import com.music.innertube.pages.SearchSummaryPage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val chips: List<HomePage.Chip> = emptyList(),
    val selectedChip: HomePage.Chip? = null,
    val sections: List<HomePage.Section> = emptyList(),
    val continuation: String? = null,
    val explore: ExplorePage? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor() : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        loadHome()
    }

    fun loadHome(chip: HomePage.Chip? = null, isRefresh: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            _state.value = _state.value.copy(
                loading = !isRefresh && _state.value.sections.isEmpty(),
                refreshing = isRefresh,
                selectedChip = chip,
                error = null,
            )
            if (YouTube.visitorData.isNullOrBlank()) {
                YouTube.refreshVisitorData()
            }
            val homeResult = YouTube.home(params = chip?.endpoint?.params)
            val exploreResult = if (_state.value.explore == null) YouTube.explore() else null
            homeResult.onSuccess { page ->
                _state.value = _state.value.copy(
                    loading = false,
                    refreshing = false,
                    chips = if (chip == null && !page.chips.isNullOrEmpty()) page.chips.orEmpty() else _state.value.chips,
                    sections = page.sections,
                    continuation = page.continuation,
                    explore = exploreResult?.getOrNull() ?: _state.value.explore,
                    error = null,
                )
            }.onFailure { err ->
                _state.value = _state.value.copy(
                    loading = false,
                    refreshing = false,
                    error = err.message ?: "Unable to reach YouTube Music",
                )
            }
        }
    }

    fun loadMore() {
        val cont = _state.value.continuation ?: return
        viewModelScope.launch(Dispatchers.IO) {
            YouTube.home(continuation = cont).onSuccess { page ->
                _state.value = _state.value.copy(
                    sections = _state.value.sections + page.sections,
                    continuation = page.continuation,
                )
            }
        }
    }
}

enum class AriaSearchFilter(val label: String, val filter: YouTube.SearchFilter?) {
    ALL("All", null),
    SONGS("Songs", YouTube.SearchFilter.FILTER_SONG),
    VIDEOS("Videos", YouTube.SearchFilter.FILTER_VIDEO),
    ALBUMS("Albums", YouTube.SearchFilter.FILTER_ALBUM),
    ARTISTS("Artists", YouTube.SearchFilter.FILTER_ARTIST),
    PLAYLISTS("Playlists", YouTube.SearchFilter.FILTER_COMMUNITY_PLAYLIST),
}

data class SearchUiState(
    val query: String = "",
    val activeFilter: AriaSearchFilter = AriaSearchFilter.ALL,
    val loading: Boolean = false,
    val error: String? = null,
    val suggestions: SearchSuggestions? = null,
    val summary: SearchSummaryPage? = null,
    val items: List<YTItem> = emptyList(),
    val moodsAndGenres: List<MoodAndGenres> = emptyList(),
    val submitted: Boolean = false,
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val dao: AriaDao,
) : ViewModel() {
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    val history: StateFlow<List<SearchHistoryEntity>> = dao.observeSearchHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var suggestJob: Job? = null

    init {
        loadMoods()
    }

    private fun loadMoods() {
        viewModelScope.launch(Dispatchers.IO) {
            YouTube.moodAndGenres().onSuccess { moods ->
                _state.value = _state.value.copy(moodsAndGenres = moods)
            }
        }
    }

    fun onQueryChange(newQuery: String) {
        _state.value = _state.value.copy(
            query = newQuery,
            submitted = if (newQuery.isBlank()) false else _state.value.submitted,
            summary = if (newQuery.isBlank()) null else _state.value.summary,
            items = if (newQuery.isBlank()) emptyList() else _state.value.items,
        )
        suggestJob?.cancel()
        if (newQuery.isBlank()) {
            _state.value = _state.value.copy(suggestions = null)
            return
        }
        suggestJob = viewModelScope.launch(Dispatchers.IO) {
            delay(220L)
            YouTube.searchSuggestions(newQuery).onSuccess { sug ->
                if (_state.value.query == newQuery) {
                    _state.value = _state.value.copy(suggestions = sug)
                }
            }
        }
    }

    fun submitSearch(overrideQuery: String? = null, filter: AriaSearchFilter = _state.value.activeFilter) {
        val q = (overrideQuery ?: _state.value.query).trim()
        if (q.isEmpty()) return
        suggestJob?.cancel()
        _state.value = _state.value.copy(
            query = q,
            activeFilter = filter,
            loading = true,
            submitted = true,
            error = null,
            suggestions = null,
        )
        viewModelScope.launch(Dispatchers.IO) {
            dao.saveSearchQuery(SearchHistoryEntity(q))
            if (filter.filter == null) {
                YouTube.searchSummary(q).onSuccess { page ->
                    _state.value = _state.value.copy(loading = false, summary = page, items = emptyList())
                }.onFailure { err ->
                    _state.value = _state.value.copy(loading = false, error = err.message ?: "Search failed")
                }
            } else {
                YouTube.search(q, filter.filter).onSuccess { res ->
                    _state.value = _state.value.copy(loading = false, items = res.items, summary = null)
                }.onFailure { err ->
                    _state.value = _state.value.copy(loading = false, error = err.message ?: "Search failed")
                }
            }
        }
    }

    fun setFilter(filter: AriaSearchFilter) {
        if (_state.value.activeFilter == filter) return
        _state.value = _state.value.copy(activeFilter = filter)
        if (_state.value.submitted && _state.value.query.isNotBlank()) {
            submitSearch(filter = filter)
        }
    }

    fun deleteHistoryItem(query: String) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteSearchQuery(query) }
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) { dao.clearSearchHistory() }
    }
}
