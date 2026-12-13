package io.github.cinetrack.ui.screens.library

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.cinetrack.data.repository.LibraryRepository
import io.github.cinetrack.domain.CustomListWithItems
import io.github.cinetrack.domain.DiaryEntryWithMedia
import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.WatchStatus
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LibraryViewMode {
    GRID,
    DIARY,
    LISTS,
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
    val tagFilter: String? = null,
    val searchQuery: String = "",
    val sortOrder: LibrarySortOrder = LibrarySortOrder.RECENT,
    val availableTags: List<String> = emptyList(),
    val filteredItems: List<MediaItem> = emptyList(),
    val diarySections: List<DiaryMonthSection> = emptyList(),
    val customLists: List<CustomListWithItems> = emptyList(),
    val totalLibraryCount: Int = 0,
)

private data class LibraryFilters(
    val viewMode: LibraryViewMode = LibraryViewMode.GRID,
    val typeFilter: MediaType? = null,
    val statusFilter: LibraryStatusFilter = LibraryStatusFilter.ALL,
    val ratingFilter: Float? = null,
    val tagFilter: String? = null,
    val searchQuery: String = "",
    val sortOrder: LibrarySortOrder = LibrarySortOrder.RECENT,
)

class LibraryViewModel(
    private val libraryRepository: LibraryRepository,
    initialRatingFilter: Float? = null,
) : ViewModel() {

    private val filters = MutableStateFlow(LibraryFilters(ratingFilter = initialRatingFilter))

    val uiState: StateFlow<LibraryUiState> = combine(
        filters,
        libraryRepository.observeAllItems(),
        libraryRepository.observeAllDiaryWithMedia(),
        libraryRepository.observeListsWithItems(),
    ) { f, allItems, allDiary, allLists ->
        val query = f.searchQuery.trim().lowercase(Locale.ROOT)
        val cleanTagQuery = query.removePrefix("#")

        // Map mediaId -> all tags from its diary entries
        val tagsByMediaId = HashMap<String, MutableSet<String>>()
        val tagFrequency = LinkedHashMap<String, Int>()
        for (row in allDiary) {
            for (tag in row.entry.tags) {
                val trimmed = tag.trim()
                if (trimmed.isEmpty()) continue
                tagsByMediaId.getOrPut(row.media.id) { LinkedHashSet() }.add(trimmed)
                tagFrequency[trimmed] = (tagFrequency[trimmed] ?: 0) + 1
            }
        }
        val availableTags = tagFrequency.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key.lowercase(Locale.ROOT) })
            .map { it.key }
            .take(15)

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
            .filter { item ->
                val selectedTag = f.tagFilter ?: return@filter true
                tagsByMediaId[item.id]?.any { it.equals(selectedTag, ignoreCase = true) } == true
            }
            .filter { item ->
                if (query.isEmpty()) return@filter true
                val itemTags = tagsByMediaId[item.id].orEmpty()
                item.title.lowercase(Locale.ROOT).contains(query) ||
                    (item.originalTitle?.lowercase(Locale.ROOT)?.contains(query) == true) ||
                    (item.director?.lowercase(Locale.ROOT)?.contains(query) == true) ||
                    (item.reviewText?.lowercase(Locale.ROOT)?.contains(query) == true) ||
                    item.cast.any { it.lowercase(Locale.ROOT).contains(query) } ||
                    item.genres.any { it.lowercase(Locale.ROOT).contains(query) } ||
                    itemTags.any { it.lowercase(Locale.ROOT).contains(cleanTagQuery) }
            }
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
                            .thenBy { it.title.lowercase(Locale.ROOT) },
                    )
                    LibrarySortOrder.TITLE -> list.sortedBy { it.title.lowercase(Locale.ROOT) }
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
            val matchesTag = f.tagFilter == null ||
                row.entry.tags.any { it.equals(f.tagFilter, ignoreCase = true) }
            val matchesQuery = query.isEmpty() ||
                row.media.title.lowercase(Locale.ROOT).contains(query) ||
                (row.media.originalTitle?.lowercase(Locale.ROOT)?.contains(query) == true) ||
                (row.media.director?.lowercase(Locale.ROOT)?.contains(query) == true) ||
                (row.entry.note?.lowercase(Locale.ROOT)?.contains(query) == true) ||
                row.entry.tags.any { it.lowercase(Locale.ROOT).contains(cleanTagQuery) }
            matchesType && matchesRating && matchesStatus && matchesTag && matchesQuery
        }

        val diarySections = filteredDiary
            .groupBy { YearMonth.from(LocalDate.ofEpochDay(it.entry.watchedDateEpochDay)) }
            .entries
            .sortedByDescending { it.key }
            .map { (ym, entries) -> DiaryMonthSection(yearMonth = ym, entries = entries) }

        val filteredLists = if (query.isEmpty()) {
            allLists
        } else {
            allLists.filter { listWithItems ->
                listWithItems.list.name.lowercase(Locale.ROOT).contains(query) ||
                    (listWithItems.list.description?.lowercase(Locale.ROOT)?.contains(query) == true) ||
                    listWithItems.items.any { it.title.lowercase(Locale.ROOT).contains(query) }
            }
        }

        LibraryUiState(
            viewMode = f.viewMode,
            typeFilter = f.typeFilter,
            statusFilter = f.statusFilter,
            ratingFilter = f.ratingFilter,
            tagFilter = f.tagFilter,
            searchQuery = f.searchQuery,
            sortOrder = f.sortOrder,
            availableTags = availableTags,
            filteredItems = filtered,
            diarySections = diarySections,
            customLists = filteredLists,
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
            val next = when (it.viewMode) {
                LibraryViewMode.GRID -> LibraryViewMode.DIARY
                LibraryViewMode.DIARY -> LibraryViewMode.GRID
                LibraryViewMode.LISTS -> LibraryViewMode.GRID
            }
            it.copy(viewMode = next)
        }
    }

    fun setSearchQuery(query: String) {
        filters.update { it.copy(searchQuery = query) }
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

    fun setTagFilter(tag: String?) {
        filters.update { current ->
            val next = if (current.tagFilter.equals(tag, ignoreCase = true)) null else tag
            current.copy(tagFilter = next)
        }
    }

    fun setSortOrder(order: LibrarySortOrder) {
        filters.update { it.copy(sortOrder = order) }
    }

    fun createList(name: String, description: String?, isRanked: Boolean) {
        viewModelScope.launch {
            libraryRepository.createList(name = name, description = description, isRanked = isRanked)
        }
    }
}
