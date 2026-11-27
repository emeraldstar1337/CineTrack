package io.github.cinetrack.ui.screens.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.cinetrack.data.local.PreferencesStore
import io.github.cinetrack.data.repository.LibraryRepository
import io.github.cinetrack.domain.LibraryStats
import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.RatingStatsCalculator
import io.github.cinetrack.domain.ThemeMode
import io.github.cinetrack.domain.WatchStatus
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class HomeUiState(
    val stats: LibraryStats = RatingStatsCalculator.computeStats(emptyList()),
    val continueWatching: List<MediaItem> = emptyList(),
    val recentlyLogged: List<MediaItem> = emptyList(),
    val displayName: String = "",
    val themeMode: ThemeMode = ThemeMode.DARK,
    val isEmptyLibrary: Boolean = true,
)

sealed interface HomeEvent {
    data class EpisodeRollover(
        val season: Int,
        val episode: Int,
        val previousSnapshot: MediaItem,
    ) : HomeEvent

    data class SeriesCompleted(
        val title: String,
        val previousSnapshot: MediaItem,
        val createdDiaryEntryId: Long?,
    ) : HomeEvent
}

class HomeViewModel(
    private val libraryRepository: LibraryRepository,
    private val preferencesStore: PreferencesStore,
) : ViewModel() {

    private val _events = MutableSharedFlow<HomeEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<HomeEvent> = _events.asSharedFlow()

    val uiState: StateFlow<HomeUiState> = combine(
        libraryRepository.observeAllItems(),
        preferencesStore.preferencesFlow,
    ) { items, prefs ->
        val stats = RatingStatsCalculator.computeStats(items)
        val continueWatching = items
            .filter { it.mediaType == MediaType.SERIES && it.watchStatus == WatchStatus.WATCHING }
            .sortedByDescending { it.updatedAtEpochMillis }
        val recentlyLogged = items
            .filter { it.watchStatus == WatchStatus.WATCHED || it.personalRating != null }
            .sortedByDescending { it.updatedAtEpochMillis }
            .take(18)

        HomeUiState(
            stats = stats,
            continueWatching = continueWatching,
            recentlyLogged = recentlyLogged,
            displayName = prefs.displayName,
            themeMode = prefs.themeMode,
            isEmptyLibrary = items.isEmpty(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState(),
    )

    fun advanceEpisode(mediaId: String) {
        viewModelScope.launch {
            val result = libraryRepository.advanceEpisode(mediaId) ?: return@launch
            when {
                result.advanceResult.completedSeries -> {
                    _events.tryEmit(
                        HomeEvent.SeriesCompleted(
                            title = result.updatedItem.title,
                            previousSnapshot = result.previousSnapshot,
                            createdDiaryEntryId = result.createdDiaryEntryId,
                        ),
                    )
                }
                result.advanceResult.rolledOverSeason -> {
                    _events.tryEmit(
                        HomeEvent.EpisodeRollover(
                            season = result.updatedItem.currentSeason,
                            episode = result.updatedItem.currentEpisode,
                            previousSnapshot = result.previousSnapshot,
                        ),
                    )
                }
            }
        }
    }

    fun undoEpisodeAdvance(previousSnapshot: MediaItem, createdDiaryEntryId: Long? = null) {
        viewModelScope.launch {
            libraryRepository.restoreProgressSnapshot(previousSnapshot, createdDiaryEntryId)
        }
    }

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            preferencesStore.setDisplayName(name)
        }
    }

    fun cycleThemeMode() {
        viewModelScope.launch {
            val current = preferencesStore.preferencesFlow.first().themeMode
            val next = when (current) {
                ThemeMode.DARK -> ThemeMode.LIGHT
                ThemeMode.LIGHT -> ThemeMode.SYSTEM
                ThemeMode.SYSTEM -> ThemeMode.DARK
            }
            preferencesStore.setThemeMode(next)
        }
    }
}
