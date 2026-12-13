package io.github.cinetrack.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class KpCollectionsResponse(
    val total: Int = 0,
    val totalPages: Int = 0,
    val items: List<KpFilmSummaryDto> = emptyList(),
)

@Serializable
data class KpFilmSummaryDto(
    val kinopoiskId: Int? = null,
    val filmId: Int? = null,
    val imdbId: String? = null,
    val nameRu: String? = null,
    val nameEn: String? = null,
    val nameOriginal: String? = null,
    val year: JsonElement? = null,
    val posterUrl: String? = null,
    val posterUrlPreview: String? = null,
    val ratingKinopoisk: Double? = null,
    val ratingImdb: Double? = null,
    val type: String? = null,
    val genres: List<KpGenreDto> = emptyList(),
)

@Serializable
data class KpSearchResponse(
    val keyword: String = "",
    val pagesCount: Int = 0,
    val films: List<KpSearchFilmDto> = emptyList(),
)

@Serializable
data class KpSearchFilmDto(
    val filmId: Int,
    val nameRu: String? = null,
    val nameEn: String? = null,
    val type: String? = null,
    val year: String? = null,
    val description: String? = null,
    val filmLength: String? = null,
    val genres: List<KpGenreDto> = emptyList(),
    val rating: String? = null,
    val posterUrl: String? = null,
    val posterUrlPreview: String? = null,
)

@Serializable
data class KpFilmDetailDto(
    val kinopoiskId: Int,
    val imdbId: String? = null,
    val nameRu: String? = null,
    val nameEn: String? = null,
    val nameOriginal: String? = null,
    val posterUrl: String? = null,
    val posterUrlPreview: String? = null,
    val coverUrl: String? = null,
    val ratingKinopoisk: Double? = null,
    val ratingImdb: Double? = null,
    val year: Int? = null,
    val filmLength: Int? = null,
    val description: String? = null,
    val shortDescription: String? = null,
    val type: String? = null,
    val genres: List<KpGenreDto> = emptyList(),
    val serial: Boolean? = null,
)

@Serializable
data class KpGenreDto(
    val id: Int? = null,
    val genre: String = "",
)

@Serializable
data class KpFiltersResponse(
    val genres: List<KpGenreDto> = emptyList(),
)

@Serializable
data class KpStaffItemDto(
    val staffId: Int? = null,
    val personId: Int? = null,
    val nameRu: String? = null,
    val nameEn: String? = null,
    val description: String? = null,
    val professionKey: String? = null,
    val posterUrl: String? = null,
)

@Serializable
data class KpSimilarsResponse(
    val total: Int = 0,
    val items: List<KpSimilarItemDto> = emptyList(),
)

@Serializable
data class KpSimilarItemDto(
    val filmId: Int,
    val nameRu: String? = null,
    val nameEn: String? = null,
    val nameOriginal: String? = null,
    val posterUrl: String? = null,
    val posterUrlPreview: String? = null,
)

@Serializable
data class KpSeasonsResponse(
    val total: Int = 0,
    val items: List<KpSeasonDto> = emptyList(),
)

@Serializable
data class KpSeasonDto(
    val number: Int = 0,
    val episodes: List<KpEpisodeDto> = emptyList(),
)

@Serializable
data class KpEpisodeDto(
    val seasonNumber: Int = 0,
    val episodeNumber: Int = 0,
    val nameRu: String? = null,
    val nameEn: String? = null,
    val synopsis: String? = null,
    val releaseDate: String? = null,
)

@Serializable
data class KpPersonDetailDto(
    val personId: Int = 0,
    val nameRu: String? = null,
    val nameEn: String? = null,
    val films: List<KpPersonFilmDto> = emptyList(),
)

@Serializable
data class KpPersonFilmDto(
    val filmId: Int,
    val nameRu: String? = null,
    val nameEn: String? = null,
    val rating: String? = null,
    val professionKey: String? = null,
    val description: String? = null,
)

@Serializable
data class KpPersonSearchResponse(
    val total: Int = 0,
    val items: List<KpPersonSearchItemDto> = emptyList(),
)

@Serializable
data class KpPersonSearchItemDto(
    val kinopoiskId: Int,
    val nameRu: String? = null,
    val nameEn: String? = null,
    val posterUrl: String? = null,
)
