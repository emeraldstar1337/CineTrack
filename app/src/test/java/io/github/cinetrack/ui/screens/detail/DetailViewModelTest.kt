package io.github.cinetrack.ui.screens.detail

import io.github.cinetrack.data.remote.MetadataDataSource
import io.github.cinetrack.data.remote.TmdbMetadataSource
import io.github.cinetrack.data.repository.CatalogRepository
import io.github.cinetrack.data.repository.InMemoryDiaryEntryDao
import io.github.cinetrack.data.repository.InMemoryMediaItemDao
import io.github.cinetrack.data.repository.LibraryRepository
import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.RemoteCatalogItem
import io.github.cinetrack.domain.RemoteMediaDetail
import io.github.cinetrack.domain.WatchStatus
import io.github.cinetrack.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun loadsRemoteDetailAutoPromotesOnRatingSupportsEditAndRewatchAndLazyRefreshesTrackedSeries() = runTest {
        val remoteSeries = RemoteMediaDetail(
            id = "tt0458290",
            tmdbId = 4194,
            mediaType = MediaType.SERIES,
            title = "Star Wars: The Clone Wars",
            year = 2008,
            overview = "Jedi Knights lead the Republic.",
            totalSeasons = 2,
            totalEpisodes = 4,
            seasonEpisodeCounts = mapOf(1 to 2, 2 to 2),
            metadataProvider = MediaItem.PROVIDER_CINEMETA,
            metadataLanguage = "en",
        )

        val cinemeta = object : MetadataDataSource {
            override suspend fun getPopular(type: MediaType) = emptyList<RemoteCatalogItem>()
            override suspend fun search(type: MediaType, query: String) = emptyList<RemoteCatalogItem>()
            override suspend fun getDetails(type: MediaType, id: String) = remoteSeries
        }
        val tmdb = object : TmdbMetadataSource {
            override suspend fun getPopular(type: MediaType, apiKey: String, language: String) = emptyList<RemoteCatalogItem>()
            override suspend fun search(type: MediaType, query: String, apiKey: String, language: String) = emptyList<RemoteCatalogItem>()
            override suspend fun getDetails(id: String, type: MediaType, cachedTmdbId: Int?, apiKey: String, language: String) = remoteSeries
            override suspend fun validateApiKey(apiKey: String) = false
        }

        val diaryDao = InMemoryDiaryEntryDao()
        val mediaDao = InMemoryMediaItemDao(onCascadeDeleteMedia = diaryDao::deleteByMediaId)
        val libraryRepo = LibraryRepository(mediaDao, diaryDao)
        val catalogRepo = CatalogRepository(
            cinemetaSource = cinemeta,
            tmdbSource = tmdb,
            apiKeyProvider = { "" },
            languageCodeProvider = { "en" },
        )

        val vm = DetailViewModel(
            mediaId = "tt0458290",
            mediaType = MediaType.SERIES,
            tmdbIdHint = 4194,
            titleHint = "Clone Wars",
            posterUrlHint = null,
            libraryRepository = libraryRepo,
            catalogRepository = catalogRepo,
            preferredLanguageProvider = { "en" },
        )
        val job = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertNull(vm.uiState.value.trackedItem)
        assertEquals("Star Wars: The Clone Wars", vm.uiState.value.detail?.title)

        // Rating untracked series -> auto-promotes to WATCHING S1 E0
        vm.setPersonalRating(4.5f)
        advanceUntilIdle()
        assertEquals(WatchStatus.WATCHING, vm.uiState.value.trackedItem?.watchStatus)
        assertEquals(4.5f, vm.uiState.value.trackedItem?.personalRating)
        assertEquals(0, vm.uiState.value.trackedItem?.currentEpisode)

        // Update season/episode -> advances progress
        vm.setSeasonEpisode(season = 2, episode = 1)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.trackedItem?.currentSeason)
        assertEquals(1, vm.uiState.value.trackedItem?.currentEpisode)
        assertEquals(3, vm.uiState.value.watchedEpisodesCount)

        // Log initial watch + rewatch
        vm.saveLog(
            entryId = null,
            watchedDateEpochDay = 20_700L,
            rating = 4.5f,
            isRewatch = false,
            isLiked = true,
            note = "Great arc",
        )
        vm.saveLog(
            entryId = null,
            watchedDateEpochDay = 20_780L,
            rating = 5.0f,
            isRewatch = true,
            isLiked = true,
            note = "Even better on rewatch",
        )
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.diaryEntries.size)
        assertNotNull(vm.uiState.value.trackedItem?.reviewText)

        // Delete latest entry
        vm.deleteDiaryEntry(vm.uiState.value.diaryEntries.first().id)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.diaryEntries.size)
        assertEquals("Great arc", vm.uiState.value.trackedItem?.reviewText)

        // Remove from library
        vm.removeFromLibrary()
        advanceUntilIdle()
        assertNull(vm.uiState.value.trackedItem)
        assertTrue(vm.uiState.value.diaryEntries.isEmpty())

        job.cancel()
    }

    @Test
    fun lazyRefresh_doesNotLeakEnglishCinemetaFallbackIntoUiStateOverLocalizedTmdbMetadata() = runTest {
        val diaryDao = InMemoryDiaryEntryDao()
        val mediaDao = InMemoryMediaItemDao(onCascadeDeleteMedia = diaryDao::deleteByMediaId)
        val libraryRepo = LibraryRepository(mediaDao, diaryDao)

        // Track item with localized Russian TMDB metadata
        libraryRepo.setWatchStatus(
            RemoteMediaDetail(
                id = "tt0816692",
                tmdbId = 157336,
                mediaType = MediaType.MOVIE,
                title = "Интерстеллар",
                overview = "Русское описание",
                posterUrl = "https://image.tmdb.org/t/p/w500/ru.jpg",
                metadataProvider = MediaItem.PROVIDER_TMDB,
                metadataLanguage = "ru",
            ),
            WatchStatus.WATCHED,
        )

        val cinemetaFallback = RemoteMediaDetail(
            id = "tt0816692",
            tmdbId = 157336,
            mediaType = MediaType.MOVIE,
            title = "Interstellar",
            overview = "English fallback overview",
            posterUrl = "https://images.metahub.space/poster/medium/tt0816692/img",
            metadataProvider = MediaItem.PROVIDER_CINEMETA,
            metadataLanguage = "en",
        )

        val catalogRepo = CatalogRepository(
            cinemetaSource = object : MetadataDataSource {
                override suspend fun getPopular(type: MediaType) = emptyList<RemoteCatalogItem>()
                override suspend fun search(type: MediaType, query: String) = emptyList<RemoteCatalogItem>()
                override suspend fun getDetails(type: MediaType, id: String) = cinemetaFallback
            },
            tmdbSource = object : TmdbMetadataSource {
                override suspend fun getPopular(type: MediaType, apiKey: String, language: String) = emptyList<RemoteCatalogItem>()
                override suspend fun search(type: MediaType, query: String, apiKey: String, language: String) = emptyList<RemoteCatalogItem>()
                override suspend fun getDetails(id: String, type: MediaType, cachedTmdbId: Int?, apiKey: String, language: String) =
                    throw java.io.IOException("transient TMDB outage")
                override suspend fun validateApiKey(apiKey: String) = false
            },
            apiKeyProvider = { "user_key" },
            languageCodeProvider = { "ru" },
        )

        val vm = DetailViewModel(
            mediaId = "tt0816692",
            mediaType = MediaType.MOVIE,
            tmdbIdHint = 157336,
            titleHint = "Интерстеллар",
            posterUrlHint = "https://image.tmdb.org/t/p/w500/ru.jpg",
            libraryRepository = libraryRepo,
            catalogRepository = catalogRepo,
            preferredLanguageProvider = { "ru" },
        )
        val job = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals("Интерстеллар", vm.uiState.value.detail?.title)
        assertEquals("Русское описание", vm.uiState.value.detail?.overview)
        assertEquals("https://image.tmdb.org/t/p/w500/ru.jpg", vm.uiState.value.detail?.posterUrl)

        job.cancel()
    }
}
