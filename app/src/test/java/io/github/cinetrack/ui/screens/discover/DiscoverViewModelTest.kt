package io.github.cinetrack.ui.screens.discover

import io.github.cinetrack.data.remote.MetadataDataSource
import io.github.cinetrack.data.remote.TmdbMetadataSource
import io.github.cinetrack.data.repository.CatalogRepository
import io.github.cinetrack.data.repository.InMemoryDiaryEntryDao
import io.github.cinetrack.data.repository.InMemoryMediaItemDao
import io.github.cinetrack.data.repository.LibraryRepository
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.RemoteCatalogItem
import io.github.cinetrack.domain.RemoteMediaDetail
import io.github.cinetrack.domain.WatchStatus
import io.github.cinetrack.testing.FakePreferencesStore
import io.github.cinetrack.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DiscoverViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun loadsPopularFeedsDebouncesSearchAndMatchesTrackedBadgesByIdAndTmdbId() = runTest {
        val movie = RemoteCatalogItem(
            id = "tmdb:movie:157336",
            tmdbId = 157336,
            mediaType = MediaType.MOVIE,
            title = "Interstellar",
            year = 2014,
        )
        val series = RemoteCatalogItem(
            id = "tt0458290",
            tmdbId = 4194,
            mediaType = MediaType.SERIES,
            title = "The Clone Wars",
            year = 2008,
        )

        val cinemeta = object : MetadataDataSource {
            override suspend fun getPopular(type: MediaType) =
                if (type == MediaType.MOVIE) listOf(movie) else listOf(series)

            override suspend fun search(type: MediaType, query: String) =
                if (type == MediaType.MOVIE) listOf(movie) else listOf(series)

            override suspend fun getDetails(type: MediaType, id: String) = error("unused")
        }
        val tmdb = object : TmdbMetadataSource {
            override suspend fun getPopular(type: MediaType, apiKey: String, language: String) = emptyList<RemoteCatalogItem>()
            override suspend fun search(type: MediaType, query: String, apiKey: String, language: String) = emptyList<RemoteCatalogItem>()
            override suspend fun getDetails(id: String, type: MediaType, cachedTmdbId: Int?, apiKey: String, language: String) = error("unused")
            override suspend fun validateApiKey(apiKey: String) = false
        }

        val diaryDao = InMemoryDiaryEntryDao()
        val mediaDao = InMemoryMediaItemDao(onCascadeDeleteMedia = diaryDao::deleteByMediaId)
        val libraryRepo = LibraryRepository(mediaDao, diaryDao)
        // Save Interstellar under canonical IMDb id with cached tmdbId = 157336
        libraryRepo.setWatchStatus(
            RemoteMediaDetail(
                id = "tt0816692",
                tmdbId = 157336,
                mediaType = MediaType.MOVIE,
                title = "Interstellar",
            ),
            WatchStatus.WATCHED,
        )

        val catalogRepo = CatalogRepository(
            cinemetaSource = cinemeta,
            tmdbSource = tmdb,
            apiKeyProvider = { "" },
            languageCodeProvider = { "en" },
        )
        val prefs = FakePreferencesStore()
        val vm = DiscoverViewModel(
            catalogRepository = catalogRepo,
            libraryRepository = libraryRepo,
            preferencesStore = prefs,
            searchDebounceMs = 0L,
        )
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.popularMovies.size)
        assertEquals(1, vm.uiState.value.popularSeries.size)
        assertEquals(WatchStatus.WATCHED, vm.uiState.value.trackedStatusFor(movie))
        assertNull(vm.uiState.value.trackedStatusFor(series))

        vm.onQueryChange("Interstellar")
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.searchResults.size)

        vm.onTypeFilterChange(MediaType.MOVIE)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.searchResults.size)
        assertEquals(MediaType.MOVIE, vm.uiState.value.searchResults.first().mediaType)

        collectJob.cancel()
    }

    @Test
    fun offlineClearQuery_preservesOfflineErrorInsteadOfBlankScreen() = runTest {
        val offlineSource = object : MetadataDataSource {
            override suspend fun getPopular(type: MediaType) = throw java.io.IOException("offline")
            override suspend fun search(type: MediaType, query: String) = throw java.io.IOException("offline")
            override suspend fun getDetails(type: MediaType, id: String) = error("unused")
        }
        val tmdb = object : TmdbMetadataSource {
            override suspend fun getPopular(type: MediaType, apiKey: String, language: String) = emptyList<RemoteCatalogItem>()
            override suspend fun search(type: MediaType, query: String, apiKey: String, language: String) = emptyList<RemoteCatalogItem>()
            override suspend fun getDetails(id: String, type: MediaType, cachedTmdbId: Int?, apiKey: String, language: String) = error("unused")
            override suspend fun validateApiKey(apiKey: String) = false
        }
        val diaryDao = InMemoryDiaryEntryDao()
        val mediaDao = InMemoryMediaItemDao(onCascadeDeleteMedia = diaryDao::deleteByMediaId)
        val vm = DiscoverViewModel(
            catalogRepository = CatalogRepository(offlineSource, tmdb, { "" }, { "en" }),
            libraryRepository = LibraryRepository(mediaDao, diaryDao),
            preferencesStore = FakePreferencesStore(),
            searchDebounceMs = 0L,
        )
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertNotNull(vm.uiState.value.errorMessage)
        vm.onQueryChange("dune")
        advanceUntilIdle()
        vm.clearQuery()
        advanceUntilIdle()
        assertNotNull(
            "Clearing query while offline with empty popular lists must keep offline error visible for Retry",
            vm.uiState.value.errorMessage,
        )

        collectJob.cancel()
    }
}
