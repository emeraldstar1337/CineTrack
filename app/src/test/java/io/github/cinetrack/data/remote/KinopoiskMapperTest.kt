package io.github.cinetrack.data.remote

import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KinopoiskMapperTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun toCatalogItem_prefersImdbIdAndLocalizedTitle() {
        val raw = """
            {
              "kinopoiskId": 258687,
              "imdbId": "tt0816692",
              "nameRu": "Интерстеллар",
              "nameEn": "Interstellar",
              "nameOriginal": "Interstellar",
              "year": 2014,
              "ratingKinopoisk": 8.6,
              "type": "FILM",
              "posterUrlPreview": "https://kinopoiskapiunofficial.tech/images/posters/kp_small/258687.jpg"
            }
        """.trimIndent()
        val dto = json.decodeFromString<KpFilmSummaryDto>(raw)

        val ruItem = KinopoiskMapper.toCatalogItem(dto, MediaType.MOVIE, "ru")!!
        assertEquals("tt0816692", ruItem.id)
        assertEquals(258687, ruItem.kinopoiskId)
        assertEquals("Интерстеллар", ruItem.title)
        assertEquals(2014, ruItem.year)
        assertEquals(8.6, ruItem.externalRating!!, 0.01)

        val enItem = KinopoiskMapper.toCatalogItem(dto, MediaType.MOVIE, "en")!!
        assertEquals("Interstellar", enItem.title)
    }

    @Test
    fun toSearchCatalogItem_handlesExpectationPercentAndNullYearStrings() {
        val raw = """
            {
              "filmId": 999111,
              "nameRu": "Новый сериал",
              "nameEn": "New Show",
              "type": "TV_SERIES",
              "year": "null",
              "rating": "99%",
              "posterUrlPreview": "https://kinopoiskapiunofficial.tech/images/posters/kp_small/999111.jpg"
            }
        """.trimIndent()
        val dto = json.decodeFromString<KpSearchFilmDto>(raw)
        val item = KinopoiskMapper.toSearchCatalogItem(dto, "ru")!!

        assertEquals("kp:series:999111", item.id)
        assertEquals(MediaType.SERIES, item.mediaType)
        assertNull(item.year)
        assertNull(item.externalRating)
    }

    @Test
    fun toDetail_mapsStaffSeasonsEpisodesAndSimilars() {
        val detailDto = KpFilmDetailDto(
            kinopoiskId = 404900,
            imdbId = "tt0903747",
            nameRu = "Во все тяжкие",
            nameOriginal = "Breaking Bad",
            year = 2008,
            filmLength = 47,
            ratingKinopoisk = 8.9,
            description = "Школьный учитель химии...",
            type = "TV_SERIES",
            serial = true,
            genres = listOf(KpGenreDto(genre = "криминал"), KpGenreDto(genre = "драма")),
        )
        val staff = listOf(
            KpStaffItemDto(staffId = 10, nameRu = "Винс Гиллиган", nameEn = "Vince Gilligan", professionKey = "DIRECTOR"),
            KpStaffItemDto(staffId = 20, nameRu = "Брайан Крэнстон", nameEn = "Bryan Cranston", professionKey = "ACTOR"),
        )
        val seasons = listOf(
            KpSeasonDto(
                number = 1,
                episodes = listOf(
                    KpEpisodeDto(seasonNumber = 1, episodeNumber = 1, nameRu = "Пилот", nameEn = "Pilot", releaseDate = "2008-01-20"),
                    KpEpisodeDto(seasonNumber = 1, episodeNumber = 2, nameRu = "Кот в мешке", nameEn = "Cat's in the Bag...", releaseDate = "2008-01-27"),
                ),
            ),
        )
        val similars = listOf(
            KpSimilarItemDto(filmId = 796660, nameRu = "Лучше звоните Солу", nameOriginal = "Better Call Saul"),
        )

        val result = KinopoiskMapper.toDetail(
            dto = detailDto,
            staff = staff,
            seasons = seasons,
            similars = similars,
            fallbackType = MediaType.SERIES,
            languageCode = "ru",
        )

        assertEquals("tt0903747", result.id)
        assertEquals(404900, result.kinopoiskId)
        assertEquals(MediaType.SERIES, result.mediaType)
        assertEquals(MediaItem.PROVIDER_KINOPOISK, result.metadataProvider)
        assertEquals("Винс Гиллиган", result.director)
        assertEquals(10, result.directorPeople.first().personId)
        assertEquals(listOf("Брайан Крэнстон"), result.cast)
        assertEquals(1, result.totalSeasons)
        assertEquals(2, result.totalEpisodes)
        assertEquals("Пилот", result.episodesBySeason[1]?.first()?.title)
        assertEquals(1, result.similarItems.size)
        assertEquals("Лучше звоните Солу", result.similarItems.first().title)
    }
}
