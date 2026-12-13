package io.github.cinetrack.ui.screens.discover

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.cinetrack.data.local.PreferencesStore
import io.github.cinetrack.data.repository.CatalogRepository
import io.github.cinetrack.data.repository.CatalogResult
import io.github.cinetrack.data.repository.LibraryRepository
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.RemoteCatalogItem
import io.github.cinetrack.domain.WatchStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class DiscoverUiState(
    val query: String = "",
    val typeFilter: MediaType? = null,
    val popularMovies: List<RemoteCatalogItem> = emptyList(),
    val popularSeries: List<RemoteCatalogItem> = emptyList(),
    val searchResults: List<RemoteCatalogItem> = emptyList(),
    val isLoadingPopular: Boolean = false,
    val isRefreshing: Boolean = false,
    val isSearching: Boolean = false,
    val errorMessage: String? = null,
    val usedFallback: Boolean = false,
    val recentSearches: List<String> = emptyList(),
    val trackedStatusById: Map<String, WatchStatus> = emptyMap(),
    val trackedStatusByTmdbKey: Map<String, WatchStatus> = emptyMap(),
    val trackedStatusByKinopoiskKey: Map<String, WatchStatus> = emptyMap(),
) {
    fun trackedStatusFor(item: RemoteCatalogItem): WatchStatus? {
        trackedStatusById[item.id]?.let { return it }
        item.tmdbId?.let { tmdbId ->
            trackedStatusByTmdbKey["${item.mediaType.name}:$tmdbId"]?.let { return it }
        }
        item.kinopoiskId?.let { kpId ->
            trackedStatusByKinopoiskKey["${item.mediaType.name}:$kpId"]?.let { return it }
        }
        return null
    }
}

private data class DiscoverContentState(
    val query: String = "",
    val typeFilter: MediaType? = null,
    val popularMovies: List<RemoteCatalogItem> = emptyList(),
    val popularSeries: List<RemoteCatalogItem> = emptyList(),
    val searchResults: List<RemoteCatalogItem> = emptyList(),
    val isLoadingPopular: Boolean = false,
    val isRefreshing: Boolean = false,
    val isSearching: Boolean = false,
    val popularErrorMessage: String? = null,
    val searchErrorMessage: String? = null,
    val usedFallback: Boolean = false,
)

class DiscoverViewModel(
    private val catalogRepository: CatalogRepository,
    private val libraryRepository: LibraryRepository,
    private val preferencesStore: PreferencesStore,
    private val searchDebounceMs: Long = 350L,
) : ViewModel() {

    private val contentState = MutableStateFlow(DiscoverContentState(isLoadingPopular = true))
    private var searchJob: Job? = null

    val uiState: StateFlow<DiscoverUiState> = combine(
        contentState,
        libraryRepository.observeAllItems(),
        preferencesStore.preferencesFlow,
    ) { content, libraryItems, prefs ->
        val byId = HashMap<String, WatchStatus>(libraryItems.size)
        val byTmdb = HashMap<String, WatchStatus>(libraryItems.size)
        val byKp = HashMap<String, WatchStatus>(libraryItems.size)
        for (item in libraryItems) {
            byId[item.id] = item.watchStatus
            item.tmdbId?.let { tmdbId ->
                byTmdb["${item.mediaType.name}:$tmdbId"] = item.watchStatus
            }
            item.kinopoiskId?.let { kpId ->
                byKp["${item.mediaType.name}:$kpId"] = item.watchStatus
            }
        }
        DiscoverUiState(
            query = content.query,
            typeFilter = content.typeFilter,
            popularMovies = content.popularMovies,
            popularSeries = content.popularSeries,
            searchResults = content.searchResults,
            isLoadingPopular = content.isLoadingPopular,
            isRefreshing = content.isRefreshing,
            isSearching = content.isSearching,
            errorMessage = if (content.query.trim().isNotEmpty()) content.searchErrorMessage else content.popularErrorMessage,
            usedFallback = content.usedFallback,
            recentSearches = prefs.recentSearches,
            trackedStatusById = byId,
            trackedStatusByTmdbKey = byTmdb,
            trackedStatusByKinopoiskKey = byKp,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DiscoverUiState(isLoadingPopular = true),
    )

    init {
        loadPopular(isRefresh = false)
        viewModelScope.launch {
            preferencesStore.preferencesFlow
                .map { Triple(it.catalogProvider, it.kinopoiskApiKey, it.tmdbApiKey) }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    loadPopular(isRefresh = true)
                }
        }
    }

    fun refreshPopular() {
        loadPopular(isRefresh = true)
    }

    fun onQueryChange(newQuery: String) {
        contentState.update { it.copy(query = newQuery, searchErrorMessage = null) }
        val trimmed = newQuery.trim()
        searchJob?.cancel()
        if (trimmed.isEmpty()) {
            contentState.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            if (searchDebounceMs > 0L) delay(searchDebounceMs)
            executeSearch(trimmed, contentState.value.typeFilter, recordRecent = false)
        }
    }

    fun submitSearch() {
        val trimmed = contentState.value.query.trim()
        if (trimmed.isEmpty()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            executeSearch(trimmed, contentState.value.typeFilter, recordRecent = true)
        }
    }

    fun onTypeFilterChange(filter: MediaType?) {
        contentState.update { it.copy(typeFilter = filter) }
        val trimmed = contentState.value.query.trim()
        if (trimmed.isNotEmpty()) {
            searchJob?.cancel()
            searchJob = viewModelScope.launch {
                executeSearch(trimmed, filter, recordRecent = false)
            }
        }
    }

    fun clearQuery() {
        searchJob?.cancel()
        contentState.update {
            it.copy(query = "", searchResults = emptyList(), isSearching = false, searchErrorMessage = null)
        }
    }

    fun selectRecentSearch(query: String) {
        contentState.update { it.copy(query = query, searchErrorMessage = null) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            executeSearch(query.trim(), contentState.value.typeFilter, recordRecent = true)
        }
    }

    fun removeRecentSearch(query: String) {
        viewModelScope.launch {
            preferencesStore.removeRecentSearch(query)
        }
    }

    private fun loadPopular(isRefresh: Boolean) {
        viewModelScope.launch {
            contentState.update {
                it.copy(
                    isLoadingPopular = !isRefresh && it.popularMovies.isEmpty() && it.popularSeries.isEmpty(),
                    isRefreshing = isRefresh,
                    popularErrorMessage = null,
                )
            }
            val (moviesRes, seriesRes) = coroutineScope {
                val moviesDeferred = async { catalogRepository.getPopular(MediaType.MOVIE) }
                val seriesDeferred = async { catalogRepository.getPopular(MediaType.SERIES) }
                moviesDeferred.await() to seriesDeferred.await()
            }

            val movies = (moviesRes as? CatalogResult.Success)?.data
            val series = (seriesRes as? CatalogResult.Success)?.data
            val usedFallback = ((moviesRes as? CatalogResult.Success)?.usedFallback == true) ||
                ((seriesRes as? CatalogResult.Success)?.usedFallback == true)
            val error = if (movies == null && series == null) {
                (moviesRes as? CatalogResult.Error)?.message ?: "Offline"
            } else {
                null
            }

            contentState.update {
                it.copy(
                    popularMovies = movies ?: it.popularMovies,
                    popularSeries = series ?: it.popularSeries,
                    isLoadingPopular = false,
                    isRefreshing = false,
                    popularErrorMessage = error,
                    usedFallback = usedFallback,
                )
            }
        }
    }

    private suspend fun executeSearch(
        query: String,
        typeFilter: MediaType?,
        recordRecent: Boolean,
    ) {
        contentState.update { it.copy(isSearching = true, searchErrorMessage = null) }
        if (recordRecent) {
            preferencesStore.addRecentSearch(query)
        }
        when (val result = catalogRepository.search(query, typeFilter)) {
            is CatalogResult.Success -> {
                contentState.update {
                    it.copy(
                        searchResults = result.data,
                        isSearching = false,
                        searchErrorMessage = null,
                        usedFallback = result.usedFallback,
                    )
                }
            }
            is CatalogResult.Error -> {
                contentState.update {
                    it.copy(
                        searchResults = emptyList(),
                        isSearching = false,
                        searchErrorMessage = result.message,
                    )
                }
            }
        }
    }
}
