package io.github.cinetrack.ui.screens.detail

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.cinetrack.data.repository.CatalogRepository
import io.github.cinetrack.data.repository.CatalogResult
import io.github.cinetrack.data.repository.LibraryRepository
import io.github.cinetrack.data.repository.RemovedItemSnapshot
import io.github.cinetrack.domain.DiaryEntry
import io.github.cinetrack.domain.EpisodeProgressCalculator
import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.RemoteMediaDetail
import io.github.cinetrack.domain.WatchStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class DetailUiState(
    val detail: RemoteMediaDetail? = null,
    val trackedItem: MediaItem? = null,
    val diaryEntries: List<DiaryEntry> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
) {
    val watchedEpisodesCount: Int
        get() {
            val item = trackedItem ?: return 0
            return EpisodeProgressCalculator.watchedEpisodesCount(
                currentSeason = item.currentSeason,
                currentEpisode = item.currentEpisode,
                seasonEpisodeCounts = item.seasonEpisodeCounts.ifEmpty { detail?.seasonEpisodeCounts.orEmpty() },
            )
        }

    val totalEpisodes: Int
        get() = maxOf(trackedItem?.totalEpisodes ?: 0, detail?.totalEpisodes ?: 0)

    val progressFraction: Float
        get() = EpisodeProgressCalculator.progressFraction(watchedEpisodesCount, totalEpisodes)

    val hasNewEpisodesAvailable: Boolean
        get() {
            val item = trackedItem ?: return false
            return EpisodeProgressCalculator.hasNewEpisodesAvailable(
                status = item.watchStatus,
                watchedCount = watchedEpisodesCount,
                totalEpisodes = totalEpisodes,
            )
        }

    val seasonEpisodeMap: Map<Int, Int>
        get() {
            val fromItem = trackedItem?.seasonEpisodeCounts.orEmpty()
            val fromDetail = detail?.seasonEpisodeCounts.orEmpty()
            return if (fromDetail.size >= fromItem.size && fromDetail.isNotEmpty()) fromDetail else fromItem
        }
}

sealed interface DetailEvent {
    data class ItemRemoved(val title: String, val snapshot: RemovedItemSnapshot) : DetailEvent
    data class EpisodeCompleted(val title: String, val previousSnapshot: MediaItem, val createdDiaryEntryId: Long?) : DetailEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class DetailViewModel(
    private val mediaId: String,
    private val mediaType: MediaType,
    private val tmdbIdHint: Int?,
    titleHint: String,
    posterUrlHint: String?,
    private val libraryRepository: LibraryRepository,
    private val catalogRepository: CatalogRepository,
    private val preferredLanguageProvider: suspend () -> String,
) : ViewModel() {

    private val canonicalIdFlow = MutableStateFlow(mediaId)
    private val remoteDetailFlow = MutableStateFlow<RemoteMediaDetail?>(
        if (titleHint.isNotBlank()) {
            RemoteMediaDetail(
                id = mediaId,
                tmdbId = tmdbIdHint,
                mediaType = mediaType,
                title = titleHint,
                posterUrl = posterUrlHint,
            )
        } else {
            null
        },
    )
    private val loadingState = MutableStateFlow(true to null as String?)

    private val _events = MutableSharedFlow<DetailEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<DetailEvent> = _events.asSharedFlow()

    val uiState: StateFlow<DetailUiState> = canonicalIdFlow.flatMapLatest { resolvedId ->
        combine(
            libraryRepository.observeItem(resolvedId),
            libraryRepository.observeDiaryEntriesForMedia(resolvedId),
            remoteDetailFlow,
            loadingState,
        ) { tracked, diary, remote, (loading, error) ->
            val effectiveDetail = remote ?: tracked?.toRemoteDetail()
            DetailUiState(
                detail = effectiveDetail,
                trackedItem = tracked,
                diaryEntries = diary,
                isLoading = loading && effectiveDetail == null,
                errorMessage = if (effectiveDetail == null) error else null,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DetailUiState(detail = remoteDetailFlow.value, isLoading = true),
    )

    init {
        loadAndRefresh()
    }

    fun retryLoad() {
        loadAndRefresh()
    }

    private fun loadAndRefresh() {
        viewModelScope.launch {
            loadingState.value = true to null

            // Check if already stored locally under canonical ID or tmdbId
            val localExisting = libraryRepository.getItem(mediaId)
                ?: tmdbIdHint?.let { libraryRepository.findByTmdbId(it, mediaType) }
            if (localExisting != null) {
                canonicalIdFlow.value = localExisting.id
                if (remoteDetailFlow.value == null || remoteDetailFlow.value?.overview == null) {
                    remoteDetailFlow.value = localExisting.toRemoteDetail()
                }
            }

            val lookupId = localExisting?.id ?: mediaId
            val lookupTmdbId = localExisting?.tmdbId ?: tmdbIdHint
            when (val result = catalogRepository.getDetails(lookupId, mediaType, lookupTmdbId)) {
                is CatalogResult.Success -> {
                    val fresh = result.data
                    // Re-align canonical ID if TMDB resolved an IMDb ID matching a tracked item
                    val resolvedExisting = libraryRepository.getItem(fresh.id)
                        ?: fresh.tmdbId?.let { libraryRepository.findByTmdbId(it, fresh.mediaType) }
                    if (resolvedExisting != null) {
                        canonicalIdFlow.value = resolvedExisting.id
                        val refreshed = libraryRepository.refreshMetadataIfTracked(
                            detail = fresh,
                            preferredLanguage = preferredLanguageProvider(),
                        )
                        remoteDetailFlow.value = refreshed?.toRemoteDetail() ?: resolvedExisting.toRemoteDetail()
                    } else {
                        remoteDetailFlow.value = fresh
                        canonicalIdFlow.value = fresh.id
                    }
                    loadingState.value = false to null
                }
                is CatalogResult.Error -> {
                    loadingState.value = false to result.message
                }
            }
        }
    }

    fun setWatchStatus(status: WatchStatus) {
        val detail = currentDetailOrFallback() ?: return
        viewModelScope.launch {
            val saved = libraryRepository.setWatchStatus(detail, status)
            canonicalIdFlow.value = saved.id
        }
    }

    fun setPersonalRating(rating: Float?) {
        val detail = currentDetailOrFallback() ?: return
        viewModelScope.launch {
            val saved = libraryRepository.setPersonalRating(detail, rating)
            canonicalIdFlow.value = saved.id
        }
    }

    fun toggleFavorite() {
        val detail = currentDetailOrFallback() ?: return
        viewModelScope.launch {
            val saved = libraryRepository.toggleFavorite(detail)
            canonicalIdFlow.value = saved.id
        }
    }

    fun saveLog(
        entryId: Long?,
        watchedDateEpochDay: Long,
        rating: Float?,
        isRewatch: Boolean,
        isLiked: Boolean,
        note: String?,
    ) {
        val detail = currentDetailOrFallback() ?: return
        viewModelScope.launch {
            val saved = libraryRepository.saveLog(
                detail = detail,
                entryId = entryId,
                watchedDateEpochDay = watchedDateEpochDay,
                rating = rating,
                isRewatch = isRewatch,
                isLiked = isLiked,
                note = note,
            )
            canonicalIdFlow.value = saved.id
        }
    }

    fun deleteDiaryEntry(entryId: Long) {
        val id = uiState.value.trackedItem?.id ?: canonicalIdFlow.value
        viewModelScope.launch {
            libraryRepository.deleteDiaryEntry(entryId, id)
        }
    }

    fun setSeasonEpisode(season: Int, episode: Int) {
        viewModelScope.launch {
            val id = ensureTrackedForSeries() ?: return@launch
            val result = libraryRepository.updateSeriesProgress(id, season, episode) ?: return@launch
            if (result.advanceResult.completedSeries && result.previousSnapshot.watchStatus != WatchStatus.WATCHED) {
                _events.tryEmit(
                    DetailEvent.EpisodeCompleted(
                        title = result.updatedItem.title,
                        previousSnapshot = result.previousSnapshot,
                        createdDiaryEntryId = result.createdDiaryEntryId,
                    ),
                )
            }
        }
    }

    fun advanceEpisode() {
        viewModelScope.launch {
            val id = ensureTrackedForSeries() ?: return@launch
            val result = libraryRepository.advanceEpisode(id) ?: return@launch
            if (result.advanceResult.completedSeries && result.previousSnapshot.watchStatus != WatchStatus.WATCHED) {
                _events.tryEmit(
                    DetailEvent.EpisodeCompleted(
                        title = result.updatedItem.title,
                        previousSnapshot = result.previousSnapshot,
                        createdDiaryEntryId = result.createdDiaryEntryId,
                    ),
                )
            }
        }
    }

    fun undoEpisodeAdvance(previousSnapshot: MediaItem, createdDiaryEntryId: Long?) {
        viewModelScope.launch {
            libraryRepository.restoreProgressSnapshot(previousSnapshot, createdDiaryEntryId)
        }
    }

    fun removeFromLibrary() {
        val tracked = uiState.value.trackedItem ?: return
        viewModelScope.launch {
            val snapshot = libraryRepository.removeFromLibrary(tracked.id) ?: return@launch
            _events.tryEmit(DetailEvent.ItemRemoved(title = tracked.title, snapshot = snapshot))
        }
    }

    fun restoreRemovedItem(snapshot: RemovedItemSnapshot) {
        viewModelScope.launch {
            libraryRepository.restoreRemovedItem(snapshot)
            canonicalIdFlow.value = snapshot.item.id
        }
    }

    private suspend fun ensureTrackedForSeries(): String? {
        uiState.value.trackedItem?.let { return it.id }
        val detail = currentDetailOrFallback() ?: return null
        val saved = libraryRepository.setWatchStatus(detail, WatchStatus.WATCHING)
        canonicalIdFlow.value = saved.id
        return saved.id
    }

    private fun currentDetailOrFallback(): RemoteMediaDetail? =
        uiState.value.detail ?: uiState.value.trackedItem?.toRemoteDetail()

    private fun MediaItem.toRemoteDetail(): RemoteMediaDetail = RemoteMediaDetail(
        id = id,
        tmdbId = tmdbId,
        mediaType = mediaType,
        title = title,
        originalTitle = originalTitle,
        year = year,
        overview = overview,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        genres = genres,
        cast = cast,
        director = director,
        runtimeMinutes = runtimeMinutes,
        externalRating = externalRating,
        totalSeasons = totalSeasons,
        totalEpisodes = totalEpisodes,
        seasonEpisodeCounts = seasonEpisodeCounts,
        metadataProvider = metadataProvider,
        metadataLanguage = metadataLanguage,
    )
}
