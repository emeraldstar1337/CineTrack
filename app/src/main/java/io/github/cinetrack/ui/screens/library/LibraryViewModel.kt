package io.github.cinetrack.ui.screens.library

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.cinetrack.data.repository.LibraryRepository
import io.github.cinetrack.domain.DiaryEntryWithMedia
import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.WatchStatus
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

enum class LibraryViewMode {
    GRID,
    DIARY,
}

enum class LibraryStatusFilter {
    ALL,
    WATCHING,
    WATCHLIST,
    WATCHED,
    FAVORITES,
    DROPPED,
}

enum class LibrarySortOrder {
    RECENT,
    RATING,
    YEAR,
    TITLE,
}

@Immutable
data class DiaryMonthSection(
    val yearMonth: YearMonth,
    val entries: List<DiaryEntryWithMedia>,
)

@Immutable
data class LibraryUiState(
    val viewMode: LibraryViewMode = LibraryViewMode.GRID,
    val typeFilter: MediaType? = null,
    val statusFilter: LibraryStatusFilter = LibraryStatusFilter.ALL,
    val ratingFilter: Float? = null,
    val sortOrder: LibrarySortOrder = LibrarySortOrder.RECENT,
    val filteredItems: List<MediaItem> = emptyList(),
    val diarySections: List<DiaryMonthSection> = emptyList(),
    val totalLibraryCount: Int = 0,
)

private data class LibraryFilters(
    val viewMode: LibraryViewMode = LibraryViewMode.GRID,
    val typeFilter: MediaType? = null,
    val statusFilter: LibraryStatusFilter = LibraryStatusFilter.ALL,
    val ratingFilter: Float? = null,
    val sortOrder: LibrarySortOrder = LibrarySortOrder.RECENT,
)

class LibraryViewModel(
    libraryRepository: LibraryRepository,
    initialRatingFilter: Float? = null,
) : ViewModel() {

    private val filters = MutableStateFlow(LibraryFilters(ratingFilter = initialRatingFilter))

    val uiState: StateFlow<LibraryUiState> = combine(
        filters,
        libraryRepository.observeAllItems(),
        libraryRepository.observeAllDiaryWithMedia(),
    ) { f, allItems, allDiary ->
        val filtered = allItems
            .asSequence()
            .filter { item -> f.typeFilter == null || item.mediaType == f.typeFilter }
            .filter { item ->
                when (f.statusFilter) {
                    LibraryStatusFilter.ALL -> true
                    LibraryStatusFilter.WATCHING -> item.watchStatus == WatchStatus.WATCHING
                    LibraryStatusFilter.WATCHLIST -> item.watchStatus == WatchStatus.WATCHLIST
                    LibraryStatusFilter.WATCHED -> item.watchStatus == WatchStatus.WATCHED
                    LibraryStatusFilter.FAVORITES -> item.isFavorite
                    LibraryStatusFilter.DROPPED -> item.watchStatus == WatchStatus.DROPPED
                }
            }
            .filter { item -> f.ratingFilter == null || item.personalRating == f.ratingFilter }
            .toList()
            .let { list ->
                when (f.sortOrder) {
                    LibrarySortOrder.RECENT -> list.sortedByDescending { it.updatedAtEpochMillis }
                    LibrarySortOrder.RATING -> list.sortedWith(
                        compareByDescending<MediaItem> { it.personalRating ?: -1f }
                            .thenByDescending { it.updatedAtEpochMillis },
                    )
                    LibrarySortOrder.YEAR -> list.sortedWith(
                        compareByDescending<MediaItem> { it.year ?: 0 }
                            .thenBy { it.title.lowercase() },
                    )
                    LibrarySortOrder.TITLE -> list.sortedBy { it.title.lowercase() }
                }
            }

        val filteredDiary = allDiary.filter { row ->
            val matchesType = f.typeFilter == null || row.media.mediaType == f.typeFilter
            val matchesRating = f.ratingFilter == null || row.entry.rating == f.ratingFilter
            val matchesStatus = when (f.statusFilter) {
                LibraryStatusFilter.ALL -> true
                LibraryStatusFilter.WATCHING -> row.media.watchStatus == WatchStatus.WATCHING
                LibraryStatusFilter.WATCHLIST -> row.media.watchStatus == WatchStatus.WATCHLIST
                LibraryStatusFilter.WATCHED -> row.media.watchStatus == WatchStatus.WATCHED
                LibraryStatusFilter.FAVORITES -> row.entry.isLiked || row.media.isFavorite
                LibraryStatusFilter.DROPPED -> row.media.watchStatus == WatchStatus.DROPPED
            }
            matchesType && matchesRating && matchesStatus
        }

        val diarySections = filteredDiary
            .groupBy { YearMonth.from(LocalDate.ofEpochDay(it.entry.watchedDateEpochDay)) }
            .entries
            .sortedByDescending { it.key }
            .map { (ym, entries) -> DiaryMonthSection(yearMonth = ym, entries = entries) }

        LibraryUiState(
            viewMode = f.viewMode,
            typeFilter = f.typeFilter,
            statusFilter = f.statusFilter,
            ratingFilter = f.ratingFilter,
            sortOrder = f.sortOrder,
            filteredItems = filtered,
            diarySections = diarySections,
            totalLibraryCount = allItems.size,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibraryUiState(ratingFilter = initialRatingFilter),
    )

    fun setViewMode(mode: LibraryViewMode) {
        filters.update { it.copy(viewMode = mode) }
    }

    fun toggleViewMode() {
        filters.update {
            it.copy(
                viewMode = if (it.viewMode == LibraryViewMode.GRID) {
                    LibraryViewMode.DIARY
                } else {
                    LibraryViewMode.GRID
                },
            )
        }
    }

    fun setTypeFilter(type: MediaType?) {
        filters.update { it.copy(typeFilter = type) }
    }

    fun setStatusFilter(status: LibraryStatusFilter) {
        filters.update { it.copy(statusFilter = status) }
    }

    fun setRatingFilter(rating: Float?) {
        filters.update { it.copy(ratingFilter = rating) }
    }

    fun setSortOrder(order: LibrarySortOrder) {
        filters.update { it.copy(sortOrder = order) }
    }
}
