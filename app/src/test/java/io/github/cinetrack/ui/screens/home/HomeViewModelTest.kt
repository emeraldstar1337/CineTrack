package io.github.cinetrack.ui.screens.home

import io.github.cinetrack.data.repository.InMemoryDiaryEntryDao
import io.github.cinetrack.data.repository.InMemoryMediaItemDao
import io.github.cinetrack.data.repository.LibraryRepository
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.RemoteMediaDetail
import io.github.cinetrack.domain.ThemeMode
import io.github.cinetrack.domain.UserPreferences
import io.github.cinetrack.domain.WatchStatus
import io.github.cinetrack.testing.FakePreferencesStore
import io.github.cinetrack.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun uiState_computesStatsContinueWatchingAndRecentlyLoggedAndHandlesEpisodeUndo() = runTest {
        val diaryDao = InMemoryDiaryEntryDao()
        val mediaDao = InMemoryMediaItemDao(onCascadeDeleteMedia = diaryDao::deleteByMediaId)
        val repository = LibraryRepository(mediaDao, diaryDao)
        val prefs = FakePreferencesStore(UserPreferences(displayName = "Alex", themeMode = ThemeMode.DARK))

        val movie = RemoteMediaDetail(
            id = "tt0816692",
            mediaType = MediaType.MOVIE,
            title = "Interstellar",
            year = 2014,
        )
        val series = RemoteMediaDetail(
            id = "tt0458290",
            mediaType = MediaType.SERIES,
            title = "The Clone Wars",
            year = 2008,
            totalSeasons = 2,
            totalEpisodes = 3,
            seasonEpisodeCounts = mapOf(1 to 2, 2 to 1),
        )

        repository.setPersonalRating(movie, 5.0f)
        repository.setWatchStatus(series, WatchStatus.WATCHING)
        repository.updateSeriesProgress(series.id, season = 1, episode = 2)

        val vm = HomeViewModel(repository, prefs)
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }
        val events = mutableListOf<HomeEvent>()
        val eventJob = backgroundScope.launch { vm.events.collect { events.add(it) } }
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isEmptyLibrary)
        assertEquals("Alex", state.displayName)
        assertEquals(1, state.stats.moviesWatched)
        assertEquals(1, state.stats.seriesTracked)
        assertEquals(2, state.stats.episodesWatched)
        assertEquals(1, state.continueWatching.size)
        assertEquals(1, state.recentlyLogged.size)

        // Advance episode triggers season rollover event
        vm.advanceEpisode(series.id)
        advanceUntilIdle()
        assertEquals(1, events.size)
        assertTrue(events.first() is HomeEvent.SeriesCompleted)
        assertEquals(WatchStatus.WATCHED, repository.observeItem(series.id).first()!!.watchStatus)

        // Undo restores back to S1 E2 WATCHING
        val completedEvent = events.first() as HomeEvent.SeriesCompleted
        vm.undoEpisodeAdvance(completedEvent.previousSnapshot, completedEvent.createdDiaryEntryId)
        advanceUntilIdle()
        val restored = repository.observeItem(series.id).first()!!
        assertEquals(WatchStatus.WATCHING, restored.watchStatus)
        assertEquals(1, restored.currentSeason)
        assertEquals(2, restored.currentEpisode)

        // Cycle theme DARK -> LIGHT -> SYSTEM
        vm.cycleThemeMode()
        advanceUntilIdle()
        assertEquals(ThemeMode.LIGHT, vm.uiState.value.themeMode)

        collectJob.cancel()
        eventJob.cancel()
    }
}
