package io.github.cinetrack.data.repository

import io.github.cinetrack.data.remote.KinopoiskMetadataSource
import io.github.cinetrack.data.remote.MetadataDataSource
import io.github.cinetrack.data.remote.TmdbMetadataSource
import io.github.cinetrack.domain.CatalogProvider
import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.RemoteCatalogItem
import io.github.cinetrack.domain.RemoteMediaDetail
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

private class FakeCinemetaSource(
    var popularMovies: List<RemoteCatalogItem> = emptyList(),
    var popularSeries: List<RemoteCatalogItem> = emptyList(),
    var searchResults: List<RemoteCatalogItem> = emptyList(),
    var detail: RemoteMediaDetail? = null,
    var shouldFail: Boolean = false,
) : MetadataDataSource {
    override suspend fun getPopular(type: MediaType): List<RemoteCatalogItem> {
        if (shouldFail) throw IOException("offline")
        return if (type == MediaType.MOVIE) popularMovies else popularSeries
    }

    override suspend fun search(type: MediaType, query: String): List<RemoteCatalogItem> {
        if (shouldFail) throw IOException("offline")
        return searchResults.filter { it.mediaType == type }
    }

    override suspend fun getDetails(type: MediaType, id: String): RemoteMediaDetail {
        if (shouldFail) throw IOException("offline")
        return detail ?: throw IOException("not found")
    }
}

private class FakeTmdbSource(
    var popularMovies: List<RemoteCatalogItem> = emptyList(),
    var searchResults: List<RemoteCatalogItem> = emptyList(),
    var detail: RemoteMediaDetail? = null,
    var shouldFail: Boolean = false,
    var keyValid: Boolean = true,
) : TmdbMetadataSource {
    override suspend fun getPopular(type: MediaType, apiKey: String, language: String): List<RemoteCatalogItem> {
        if (shouldFail) throw IOException("tmdb 401")
        return popularMovies
    }

    override suspend fun search(type: MediaType, query: String, apiKey: String, language: String): List<RemoteCatalogItem> {
        if (shouldFail) throw IOException("tmdb error")
        return searchResults.filter { it.mediaType == type }
    }

    override suspend fun getDetails(
        id: String,
        type: MediaType,
        cachedTmdbId: Int?,
        apiKey: String,
        language: String,
    ): RemoteMediaDetail {
        if (shouldFail) throw IOException("tmdb timeout")
        return detail ?: throw IOException("missing")
    }

    override suspend fun validateApiKey(apiKey: String): Boolean = keyValid
}

class CatalogRepositoryTest {

    private val cinemetaItem = RemoteCatalogItem(
        id = "tt0816692",
        mediaType = MediaType.MOVIE,
        title = "Interstellar",
        year = 2014,
    )

    private val tmdbItem = RemoteCatalogItem(
        id = "tmdb:movie:157336",
        tmdbId = 157336,
        mediaType = MediaType.MOVIE,
        title = "Интерстеллар",
        year = 2014,
    )

    @Test
    fun getPopular_usesCinemetaWhenTmdbKeyBlank() = runTest {
        val cinemeta = FakeCinemetaSource(popularMovies = listOf(cinemetaItem))
        val tmdb = FakeTmdbSource(popularMovies = listOf(tmdbItem))
        val repo = CatalogRepository(
            cinemetaSource = cinemeta,
            tmdbSource = tmdb,
            apiKeyProvider = { "" },
            languageCodeProvider = { "ru" },
        )

        val result = repo.getPopular(MediaType.MOVIE)
        assertTrue(result is CatalogResult.Success)
        assertEquals("Interstellar", (result as CatalogResult.Success).data.first().title)
        assertFalse(result.usedFallback)
    }

    @Test
    fun getPopular_usesTmdbWhenKeyProvidedAndFallsBackToCinemetaOnTmdbError() = runTest {
        val cinemeta = FakeCinemetaSource(popularMovies = listOf(cinemetaItem))
        val tmdb = FakeTmdbSource(popularMovies = listOf(tmdbItem))
        val repo = CatalogRepository(
            cinemetaSource = cinemeta,
            tmdbSource = tmdb,
            apiKeyProvider = { "valid_key" },
            languageCodeProvider = { "ru" },
        )

        val ok = repo.getPopular(MediaType.MOVIE) as CatalogResult.Success
        assertEquals("Интерстеллар", ok.data.first().title)
        assertFalse(ok.usedFallback)

        // Simulate transient TMDB outage -> automatic fallback to Cinemeta
        tmdb.shouldFail = true
        val fallback = repo.getPopular(MediaType.MOVIE) as CatalogResult.Success
        assertEquals("Interstellar", fallback.data.first().title)
        assertTrue(fallback.usedFallback)
    }

    @Test
    fun search_combinesMoviesAndSeriesWhenTypeFilterIsNull() = runTest {
        val cinemeta = FakeCinemetaSource(
            searchResults = listOf(
                cinemetaItem,
                RemoteCatalogItem(
                    id = "tt0458290",
                    mediaType = MediaType.SERIES,
                    title = "Star Wars: The Clone Wars",
                    year = 2008,
                ),
            ),
        )
        val repo = CatalogRepository(
            cinemetaSource = cinemeta,
            tmdbSource = FakeTmdbSource(),
            apiKeyProvider = { "" },
            languageCodeProvider = { "en" },
        )

        val all = repo.search("star", typeFilter = null) as CatalogResult.Success
        assertEquals(2, all.data.size)

        val moviesOnly = repo.search("star", typeFilter = MediaType.MOVIE) as CatalogResult.Success
        assertEquals(1, moviesOnly.data.size)
        assertEquals(MediaType.MOVIE, moviesOnly.data.first().mediaType)
    }

    @Test
    fun getDetails_returnsErrorWhenBothProvidersFail() = runTest {
        val repo = CatalogRepository(
            cinemetaSource = FakeCinemetaSource(shouldFail = true),
            tmdbSource = FakeTmdbSource(shouldFail = true),
            apiKeyProvider = { "some_key" },
            languageCodeProvider = { "en" },
        )

        val result = repo.getDetails("tt0816692", MediaType.MOVIE)
        assertTrue(result is CatalogResult.Error)
    }

    @Test
    fun getDetails_usesTmdbDetailWhenAvailable() = runTest {
        val tmdbDetail = RemoteMediaDetail(
            id = "tt0816692",
            tmdbId = 157336,
            mediaType = MediaType.MOVIE,
            title = "Интерстеллар",
            metadataProvider = MediaItem.PROVIDER_TMDB,
            metadataLanguage = "ru",
        )
        val repo = CatalogRepository(
            cinemetaSource = FakeCinemetaSource(),
            tmdbSource = FakeTmdbSource(detail = tmdbDetail),
            apiKeyProvider = { "key" },
            languageCodeProvider = { "ru" },
        )

        val result = repo.getDetails("tt0816692", MediaType.MOVIE) as CatalogResult.Success
        assertEquals("Интерстеллар", result.data.title)
        assertEquals(MediaItem.PROVIDER_TMDB, result.data.metadataProvider)
    }

    @Test
    fun getPopular_prefersKinopoiskInAutoModeWhenKeyConfiguredAndFallsBackOnError() = runTest {
        val kpItem = RemoteCatalogItem(
            id = "tt0816692",
            kinopoiskId = 258687,
            mediaType = MediaType.MOVIE,
            title = "Интерстеллар (КП)",
            year = 2014,
        )
        var kpFail = false
        val kpSource = object : KinopoiskMetadataSource {
            override suspend fun getPopular(type: MediaType, apiKey: String, language: String): List<RemoteCatalogItem> {
                if (kpFail) throw IOException("kp 402")
                return listOf(kpItem)
            }
            override suspend fun search(type: MediaType?, query: String, apiKey: String, language: String) = listOf(kpItem)
            override suspend fun getDetails(id: String, type: MediaType, cachedKinopoiskId: Int?, apiKey: String, language: String) = error("unused")
            override suspend fun getPersonFilmography(personId: Int?, personName: String, apiKey: String, language: String) = listOf(kpItem)
            override suspend fun searchByGenre(genreName: String, type: MediaType?, apiKey: String, language: String) = listOf(kpItem)
            override suspend fun validateApiKey(apiKey: String) = true
        }

        val repo = CatalogRepository(
            cinemetaSource = FakeCinemetaSource(popularMovies = listOf(cinemetaItem)),
            tmdbSource = FakeTmdbSource(popularMovies = listOf(tmdbItem)),
            apiKeyProvider = { "tmdb_key" },
            languageCodeProvider = { "ru" },
            kinopoiskSource = kpSource,
            kinopoiskApiKeyProvider = { "kp_key" },
            catalogProviderSelector = { CatalogProvider.AUTO },
        )

        val kpOk = repo.getPopular(MediaType.MOVIE) as CatalogResult.Success
        assertEquals("Интерстеллар (КП)", kpOk.data.first().title)
        assertFalse(kpOk.usedFallback)

        kpFail = true
        val fallbackToTmdb = repo.getPopular(MediaType.MOVIE) as CatalogResult.Success
        assertEquals("Интерстеллар", fallbackToTmdb.data.first().title)
        assertTrue(fallbackToTmdb.usedFallback)
    }
}
