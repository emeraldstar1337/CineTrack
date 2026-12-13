package io.github.cinetrack.ui.screens.detail

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.cinetrack.data.local.PreferencesStore
import io.github.cinetrack.data.repository.CatalogRepository
import io.github.cinetrack.data.repository.CatalogResult
import io.github.cinetrack.data.repository.LibraryRepository
import io.github.cinetrack.data.repository.RemovedItemSnapshot
import io.github.cinetrack.domain.CreditPerson
import io.github.cinetrack.domain.CustomListWithItems
import io.github.cinetrack.domain.DiaryEntry
import io.github.cinetrack.domain.EpisodeInfo
import io.github.cinetrack.domain.EpisodeProgressCalculator
import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.RemoteCatalogItem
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class RelatedLookupState(
    val title: String,
    val isGenre: Boolean,
    val isLoading: Boolean = true,
    val items: List<RemoteCatalogItem> = emptyList(),
)

@Immutable
data class DetailUiState(
    val detail: RemoteMediaDetail? = null,
    val trackedItem: MediaItem? = null,
    val diaryEntries: List<DiaryEntry> = emptyList(),
    val allCustomLists: List<CustomListWithItems> = emptyList(),
    val memberListIds: Set<Long> = emptySet(),
    val loadedSeasonEpisodes: Map<Int, List<EpisodeInfo>> = emptyMap(),
    val loadingSeasons: Set<Int> = emptySet(),
    val relatedLookup: RelatedLookupState? = null,
    val profileName: String = "",
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
) {
    val watchedEpisodesCount: Int
        get() {
            val item = trackedItem ?: return 0
            if (item.watchedEpisodes.isNotEmpty()) {
                return item.watchedEpisodes.size
            }
            return EpisodeProgressCalculator.watchedEpisodesCount(
                currentSeason = item.currentSeason,
                currentEpisode = item.currentEpisode,
                seasonEpisodeCounts = item.seasonEpisodeCounts.ifEmpty { detail?.seasonEpisodeCounts.orEmpty() },
            )
        }

    val effectiveWatchedEpisodeKeys: Set<String>
        get() {
            val item = trackedItem ?: return emptySet()
            val mergedItem = if (item.seasonEpisodeCounts.isEmpty() && detail != null) {
                item.copy(seasonEpisodeCounts = detail.seasonEpisodeCounts)
            } else {
                item
            }
            return EpisodeProgressCalculator.effectiveWatchedEpisodeKeys(mergedItem)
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

    fun episodesForSeason(season: Int): List<EpisodeInfo> {
        val fromDetail = detail?.episodesBySeason?.get(season)
        if (!fromDetail.isNullOrEmpty()) return fromDetail
        val fromExtra = loadedSeasonEpisodes[season]
        if (!fromExtra.isNullOrEmpty()) return fromExtra
        val count = seasonEpisodeMap[season] ?: 0
        return if (count > 0) {
            (1..count).map { ep -> EpisodeInfo(seasonNumber = season, episodeNumber = ep) }
        } else {
            emptyList()
        }
    }
}

sealed interface DetailEvent {
    data class ItemRemoved(val title: String, val snapshot: RemovedItemSnapshot) : DetailEvent
    data class EpisodeCompleted(val title: String, val previousSnapshot: MediaItem, val createdDiaryEntryId: Long?) : DetailEvent
}

private data class DetailExtrasState(
    val loadedSeasonEpisodes: Map<Int, List<EpisodeInfo>> = emptyMap(),
    val loadingSeasons: Set<Int> = emptySet(),
    val relatedLookup: RelatedLookupState? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class DetailViewModel(
    private val mediaId: String,
    private val mediaType: MediaType,
    private val tmdbIdHint: Int?,
    private val kinopoiskIdHint: Int? = null,
    titleHint: String,
    posterUrlHint: String?,
    private val libraryRepository: LibraryRepository,
    private val catalogRepository: CatalogRepository,
    private val preferredLanguageProvider: suspend () -> String,
    preferencesStore: PreferencesStore? = null,
) : ViewModel() {

    private val canonicalIdFlow = MutableStateFlow(mediaId)
    private val remoteDetailFlow = MutableStateFlow<RemoteMediaDetail?>(
        if (titleHint.isNotBlank()) {
            RemoteMediaDetail(
                id = mediaId,
                tmdbId = tmdbIdHint,
                kinopoiskId = kinopoiskIdHint,
                mediaType = mediaType,
                title = titleHint,
                posterUrl = posterUrlHint,
            )
        } else {
            null
        },
    )
    private val loadingState = MutableStateFlow(true to null as String?)
    private val extrasState = MutableStateFlow(DetailExtrasState())

    private val _events = MutableSharedFlow<DetailEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<DetailEvent> = _events.asSharedFlow()

    private val profileNameFlow = preferencesStore?.preferencesFlow?.map { it.displayName } ?: flowOf("")

    val uiState: StateFlow<DetailUiState> = canonicalIdFlow.flatMapLatest { resolvedId ->
        val localFlow = combine(
            libraryRepository.observeItem(resolvedId),
            libraryRepository.observeDiaryEntriesForMedia(resolvedId),
            libraryRepository.observeListsWithItems(),
            libraryRepository.observeListIdsForMedia(resolvedId),
        ) { tracked, diary, allLists, memberIds ->
            LocalBundle(tracked, diary, allLists, memberIds)
        }
        combine(
            localFlow,
            remoteDetailFlow,
            loadingState,
            extrasState,
            profileNameFlow,
        ) { local, remote, (loading, error), extras, profileName ->
            val effectiveDetail = remote ?: local.tracked?.toRemoteDetail()
            DetailUiState(
                detail = effectiveDetail,
                trackedItem = local.tracked,
                diaryEntries = local.diary,
                allCustomLists = local.allLists,
                memberListIds = local.memberIds,
                loadedSeasonEpisodes = extras.loadedSeasonEpisodes,
                loadingSeasons = extras.loadingSeasons,
                relatedLookup = extras.relatedLookup,
                profileName = profileName,
                isLoading = loading && effectiveDetail == null,
                errorMessage = if (effectiveDetail == null) error else null,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DetailUiState(detail = remoteDetailFlow.value, isLoading = true),
    )

    private data class LocalBundle(
        val tracked: MediaItem?,
        val diary: List<DiaryEntry>,
        val allLists: List<CustomListWithItems>,
        val memberIds: Set<Long>,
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

            val localExisting = libraryRepository.getItem(mediaId)
                ?: tmdbIdHint?.let { libraryRepository.findByTmdbId(it, mediaType) }
                ?: kinopoiskIdHint?.let { libraryRepository.findByKinopoiskId(it, mediaType) }
            if (localExisting != null) {
                canonicalIdFlow.value = localExisting.id
                if (remoteDetailFlow.value == null || remoteDetailFlow.value?.overview == null) {
                    remoteDetailFlow.value = localExisting.toRemoteDetail()
                }
            }

            val lookupId = localExisting?.id ?: mediaId
            val lookupTmdbId = localExisting?.tmdbId ?: tmdbIdHint
            val lookupKpId = localExisting?.kinopoiskId ?: kinopoiskIdHint
            when (val result = catalogRepository.getDetails(lookupId, mediaType, lookupTmdbId, lookupKpId)) {
                is CatalogResult.Success -> {
                    val fresh = result.data
                    val resolvedExisting = libraryRepository.getItem(fresh.id)
                        ?: fresh.tmdbId?.let { libraryRepository.findByTmdbId(it, fresh.mediaType) }
                        ?: fresh.kinopoiskId?.let { libraryRepository.findByKinopoiskId(it, fresh.mediaType) }
                    if (resolvedExisting != null) {
                        canonicalIdFlow.value = resolvedExisting.id
                        val refreshed = libraryRepository.refreshMetadataIfTracked(
                            detail = fresh,
                            preferredLanguage = preferredLanguageProvider(),
                        )
                        val merged = (refreshed ?: resolvedExisting).toRemoteDetail().copy(
                            directorPeople = fresh.directorPeople,
                            castPeople = fresh.castPeople,
                            episodesBySeason = fresh.episodesBySeason,
                            similarItems = fresh.similarItems,
                        )
                        remoteDetailFlow.value = merged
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

    fun loadSeasonEpisodesIfNeeded(season: Int) {
        val current = uiState.value
        if (season <= 0) return
        if (!current.detail?.episodesBySeason?.get(season).isNullOrEmpty()) return
        if (!current.loadedSeasonEpisodes[season].isNullOrEmpty()) return
        if (season in current.loadingSeasons) return
        val tmdbId = current.detail?.tmdbId ?: current.trackedItem?.tmdbId ?: return

        viewModelScope.launch {
            extrasState.value = extrasState.value.copy(
                loadingSeasons = extrasState.value.loadingSeasons + season,
            )
            val result = catalogRepository.getSeasonEpisodes(tmdbId, season)
            val loaded = (result as? CatalogResult.Success)?.data.orEmpty()
            extrasState.value = extrasState.value.copy(
                loadingSeasons = extrasState.value.loadingSeasons - season,
                loadedSeasonEpisodes = if (loaded.isNotEmpty()) {
                    extrasState.value.loadedSeasonEpisodes + (season to loaded)
                } else {
                    extrasState.value.loadedSeasonEpisodes
                },
            )
        }
    }

    fun toggleEpisodeWatched(season: Int, episode: Int) {
        val detail = currentDetailOrFallback() ?: return
        viewModelScope.launch {
            val result = libraryRepository.toggleEpisodeWatched(detail, season, episode) ?: return@launch
            canonicalIdFlow.value = result.updatedItem.id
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

    fun markSeasonWatched(season: Int, markWatched: Boolean) {
        val detail = currentDetailOrFallback() ?: return
        val episodeNumbers = uiState.value.episodesForSeason(season).map { it.episodeNumber }
        if (episodeNumbers.isEmpty()) return
        viewModelScope.launch {
            val result = libraryRepository.markSeasonWatched(
                detail = detail,
                season = season,
                episodeNumbers = episodeNumbers,
                markWatched = markWatched,
            ) ?: return@launch
            canonicalIdFlow.value = result.updatedItem.id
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

    fun openGenreLookup(genre: String) {
        val currentType = uiState.value.detail?.mediaType ?: mediaType
        extrasState.value = extrasState.value.copy(
            relatedLookup = RelatedLookupState(title = genre, isGenre = true, isLoading = true),
        )
        viewModelScope.launch {
            val result = catalogRepository.getRelatedByGenre(genre, currentType)
            val items = (result as? CatalogResult.Success)?.data
                .orEmpty()
                .filterNot { it.id == canonicalIdFlow.value }
            extrasState.value = extrasState.value.copy(
                relatedLookup = RelatedLookupState(
                    title = genre,
                    isGenre = true,
                    isLoading = false,
                    items = items,
                ),
            )
        }
    }

    fun openPersonLookup(person: CreditPerson) {
        extrasState.value = extrasState.value.copy(
            relatedLookup = RelatedLookupState(title = person.name, isGenre = false, isLoading = true),
        )
        viewModelScope.launch {
            val result = catalogRepository.getRelatedByPerson(person)
            val items = (result as? CatalogResult.Success)?.data
                .orEmpty()
                .filterNot { it.id == canonicalIdFlow.value }
            extrasState.value = extrasState.value.copy(
                relatedLookup = RelatedLookupState(
                    title = person.name,
                    isGenre = false,
                    isLoading = false,
                    items = items,
                ),
            )
        }
    }

    fun dismissRelatedLookup() {
        extrasState.value = extrasState.value.copy(relatedLookup = null)
    }

    fun toggleInList(listId: Long) {
        val detail = currentDetailOrFallback() ?: return
        viewModelScope.launch {
            libraryRepository.toggleItemInList(listId, detail)
            val tracked = libraryRepository.getItem(detail.id)
                ?: detail.tmdbId?.let { libraryRepository.findByTmdbId(it, detail.mediaType) }
                ?: detail.kinopoiskId?.let { libraryRepository.findByKinopoiskId(it, detail.mediaType) }
            if (tracked != null) {
                canonicalIdFlow.value = tracked.id
            }
        }
    }

    fun createListAndAddCurrent(name: String, description: String?, isRanked: Boolean) {
        val detail = currentDetailOrFallback() ?: return
        viewModelScope.launch {
            val created = libraryRepository.createList(name, description, isRanked) ?: return@launch
            libraryRepository.toggleItemInList(created.id, detail)
            val tracked = libraryRepository.getItem(detail.id)
                ?: detail.tmdbId?.let { libraryRepository.findByTmdbId(it, detail.mediaType) }
                ?: detail.kinopoiskId?.let { libraryRepository.findByKinopoiskId(it, detail.mediaType) }
            if (tracked != null) {
                canonicalIdFlow.value = tracked.id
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
        tags: List<String> = emptyList(),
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
                tags = tags,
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
        kinopoiskId = kinopoiskId,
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
        directorPeople = director?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }
            ?.map { CreditPerson(name = it, role = "DIRECTOR", provider = metadataProvider) }
            .orEmpty(),
        castPeople = cast.map { CreditPerson(name = it, provider = metadataProvider) },
        runtimeMinutes = runtimeMinutes,
        externalRating = externalRating,
        totalSeasons = totalSeasons,
        totalEpisodes = totalEpisodes,
        seasonEpisodeCounts = seasonEpisodeCounts,
        metadataProvider = metadataProvider,
        metadataLanguage = metadataLanguage,
    )
}
