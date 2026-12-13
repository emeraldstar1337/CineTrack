package io.github.cinetrack.ui.screens.library

import io.github.cinetrack.data.repository.InMemoryDiaryEntryDao
import io.github.cinetrack.data.repository.InMemoryMediaItemDao
import io.github.cinetrack.data.repository.LibraryRepository
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.RemoteMediaDetail
import io.github.cinetrack.domain.WatchStatus
import io.github.cinetrack.testing.MainDispatcherRule
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun filtersByTypeStatusRatingSortsAndGroupsDiaryByYearMonth() = runTest {
        val diaryDao = InMemoryDiaryEntryDao()
        val mediaDao = InMemoryMediaItemDao(onCascadeDeleteMedia = diaryDao::deleteByMediaId)
        var now = 1000L
        val repository = LibraryRepository(mediaDao, diaryDao, nowMillis = { now += 10; now })

        val filmA = RemoteMediaDetail(id = "tt1", mediaType = MediaType.MOVIE, title = "Alien", year = 1979)
        val filmB = RemoteMediaDetail(id = "tt2", mediaType = MediaType.MOVIE, title = "Dune", year = 2021)
        val seriesC = RemoteMediaDetail(id = "tt3", mediaType = MediaType.SERIES, title = "Andor", year = 2022)

        repository.saveLog(
            detail = filmA,
            entryId = null,
            watchedDateEpochDay = LocalDate.of(2026, 10, 15).toEpochDay(),
            rating = 5.0f,
            isRewatch = false,
            isLiked = true,
            note = "Classic",
        )
        repository.saveLog(
            detail = filmB,
            entryId = null,
            watchedDateEpochDay = LocalDate.of(2026, 11, 20).toEpochDay(),
            rating = 4.5f,
            isRewatch = false,
            isLiked = false,
            note = "Epic",
        )
        repository.setWatchStatus(seriesC, WatchStatus.WATCHLIST)

        val vm = LibraryViewModel(repository, initialRatingFilter = null)
        val job = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(3, vm.uiState.value.filteredItems.size)
        assertEquals(2, vm.uiState.value.diarySections.size)
        assertEquals(YearMonth.of(2026, 11), vm.uiState.value.diarySections.first().yearMonth)

        vm.setTypeFilter(MediaType.MOVIE)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.filteredItems.size)

        vm.setStatusFilter(LibraryStatusFilter.FAVORITES)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.filteredItems.size)
        assertEquals("Alien", vm.uiState.value.filteredItems.first().title)

        vm.setStatusFilter(LibraryStatusFilter.ALL)
        vm.setRatingFilter(4.5f)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.filteredItems.size)
        assertEquals("Dune", vm.uiState.value.filteredItems.first().title)

        vm.setRatingFilter(null)
        vm.setSortOrder(LibrarySortOrder.TITLE)
        advanceUntilIdle()
        assertEquals(listOf("Alien", "Dune"), vm.uiState.value.filteredItems.map { it.title })

        // Status filter chips must also filter Diary Timeline entries
        vm.setTypeFilter(null)
        vm.setStatusFilter(LibraryStatusFilter.WATCHING)
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.diarySections.size)

        vm.setStatusFilter(LibraryStatusFilter.WATCHED)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.diarySections.size)

        job.cancel()
    }

    @Test
    fun localSearchAndTagFilteringWorkAcrossGridAndDiary() = runTest {
        val diaryDao = InMemoryDiaryEntryDao()
        val mediaDao = InMemoryMediaItemDao(onCascadeDeleteMedia = diaryDao::deleteByMediaId)
        val repository = LibraryRepository(mediaDao, diaryDao)

        repository.saveLog(
            detail = RemoteMediaDetail(
                id = "tt1",
                mediaType = MediaType.MOVIE,
                title = "Interstellar",
                director = "Christopher Nolan",
                year = 2014,
            ),
            entryId = null,
            watchedDateEpochDay = LocalDate.of(2026, 4, 10).toEpochDay(),
            rating = 5.0f,
            isRewatch = false,
            isLiked = true,
            note = "Amazing soundtrack",
            tags = listOf("IMAX", "cinema"),
        )
        repository.saveLog(
            detail = RemoteMediaDetail(
                id = "tt2",
                mediaType = MediaType.MOVIE,
                title = "Arrival",
                director = "Denis Villeneuve",
                year = 2016,
            ),
            entryId = null,
            watchedDateEpochDay = LocalDate.of(2026, 4, 12).toEpochDay(),
            rating = 4.5f,
            isRewatch = false,
            isLiked = false,
            note = "Thoughtful sci-fi",
            tags = listOf("home"),
        )

        val vm = LibraryViewModel(repository)
        val job = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(listOf("cinema", "home", "IMAX"), vm.uiState.value.availableTags)

        vm.setSearchQuery("Nolan")
        advanceUntilIdle()
        assertEquals(listOf("Interstellar"), vm.uiState.value.filteredItems.map { it.title })

        vm.setSearchQuery("")
        vm.setTagFilter("IMAX")
        advanceUntilIdle()
        assertEquals(listOf("Interstellar"), vm.uiState.value.filteredItems.map { it.title })
        assertEquals(1, vm.uiState.value.diarySections.size)

        job.cancel()
    }
}
