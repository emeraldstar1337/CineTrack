package io.github.cinetrack.data.remote

import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RemoteMappersTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun cinemetaMapper_parsesSeriesVideosExcludingSeasonZeroSpecialsAndParsesYearRange() {
        val raw = """
            {
              "meta": {
                "id": "tt0458290",
                "moviedb_id": 4194,
                "type": "series",
                "name": "Star Wars: The Clone Wars",
                "releaseInfo": "2008-2020",
                "description": "Jedi Knights lead the Grand Army of the Republic.",
                "poster": "https://images.metahub.space/poster/medium/tt0458290/img",
                "background": "https://images.metahub.space/background/medium/tt0458290/img",
                "genres": ["Animation", "Sci-Fi"],
                "cast": ["Matt Lanter", "Ashley Eckstein"],
                "director": ["Dave Filoni"],
                "runtime": "23 min",
                "imdbRating": "8.5",
                "videos": [
                  {"season": 0, "episode": 1},
                  {"season": 1, "episode": 1},
                  {"season": 1, "episode": 2},
                  {"season": 2, "episode": 1}
                ]
              }
            }
        """.trimIndent()
        val response = json.decodeFromString<CinemetaMetaResponse>(raw)
        val detail = CinemetaMapper.toDetail(response.meta!!)

        assertEquals("tt0458290", detail.id)
        assertEquals(4194, detail.tmdbId)
        assertEquals(MediaType.SERIES, detail.mediaType)
        assertEquals(2008, detail.year)
        assertEquals(23, detail.runtimeMinutes)
        assertEquals(8.5, detail.externalRating!!, 0.001)
        assertEquals("Dave Filoni", detail.director)
        assertEquals(2, detail.totalSeasons)
        assertEquals(3, detail.totalEpisodes)
        assertEquals(mapOf(1 to 2, 2 to 1), detail.seasonEpisodeCounts)
        assertEquals(MediaItem.PROVIDER_CINEMETA, detail.metadataProvider)
    }

    @Test
    fun cinemetaMapper_handlesSeasonZeroOnlySeriesAndBlankRatingGracefully() {
        val raw = """
            {
              "meta": {
                "id": "tt1234567",
                "type": "series",
                "name": "Special Miniseries",
                "imdbRating": "",
                "director": "Single Director",
                "videos": [
                  {"season": 0, "episode": 1},
                  {"season": 0, "episode": 2}
                ]
              }
            }
        """.trimIndent()
        val detail = CinemetaMapper.toDetail(json.decodeFromString<CinemetaMetaResponse>(raw).meta!!)
        assertNull(detail.externalRating)
        assertEquals("Single Director", detail.director)
        assertEquals(1, detail.totalSeasons)
        assertEquals(2, detail.totalEpisodes)
        assertEquals(mapOf(1 to 2), detail.seasonEpisodeCounts)
        assertEquals("https://images.metahub.space/poster/medium/tt1234567/img", detail.posterUrl)
    }

    @Test
    fun tmdbMapper_canonicalizesToImdbIdWhenPresentAndKeepsTmdbId() {
        val raw = """
            {
              "id": 157336,
              "title": "Интерстеллар",
              "original_title": "Interstellar",
              "release_date": "2014-11-05",
              "overview": "Фантастический эпос.",
              "poster_path": "/poster.jpg",
              "backdrop_path": "/backdrop.jpg",
              "runtime": 169,
              "vote_average": 8.4,
              "genres": [{"id": 878, "name": "Фантастика"}],
              "external_ids": {"imdb_id": "tt0816692"},
              "credits": {
                "cast": [{"name": "Matthew McConaughey"}],
                "crew": [{"name": "Christopher Nolan", "job": "Director"}]
              }
            }
        """.trimIndent()
        val dto = json.decodeFromString<TmdbDetailDto>(raw)
        val detail = TmdbMapper.toDetail(dto, MediaType.MOVIE, languageCode = "ru")

        assertEquals("tt0816692", detail.id)
        assertEquals(157336, detail.tmdbId)
        assertEquals("Интерстеллар", detail.title)
        assertEquals("Interstellar", detail.originalTitle)
        assertEquals(2014, detail.year)
        assertEquals("Christopher Nolan", detail.director)
        assertEquals("https://image.tmdb.org/t/p/w500/poster.jpg", detail.posterUrl)
        assertEquals("https://image.tmdb.org/t/p/w1280/backdrop.jpg", detail.backdropUrl)
        assertEquals(MediaItem.PROVIDER_TMDB, detail.metadataProvider)
        assertEquals("ru", detail.metadataLanguage)
    }

    @Test
    fun tmdbMapper_fallsBackToTmdbPrefixedIdWhenImdbIdMissing() {
        val dto = TmdbDetailDto(
            id = 42,
            name = "Localized Show",
            firstAirDate = "2025-02-01",
            seasons = listOf(
                TmdbSeasonDto(seasonNumber = 0, episodeCount = 3),
                TmdbSeasonDto(seasonNumber = 1, episodeCount = 10),
            ),
        )
        val detail = TmdbMapper.toDetail(dto, MediaType.SERIES, languageCode = "ru")
        assertEquals("tmdb:series:42", detail.id)
        assertEquals(42, detail.tmdbId)
        assertEquals(1, detail.totalSeasons)
        assertEquals(10, detail.totalEpisodes)
        assertEquals(mapOf(1 to 10), detail.seasonEpisodeCounts)
    }
}
