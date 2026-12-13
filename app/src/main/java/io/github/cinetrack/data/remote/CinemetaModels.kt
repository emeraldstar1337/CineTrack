package io.github.cinetrack.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class CinemetaCatalogResponse(
    val metas: List<CinemetaCatalogItemDto> = emptyList(),
)

@Serializable
data class CinemetaCatalogItemDto(
    val id: String = "",
    @SerialName("imdb_id") val imdbId: String? = null,
    val type: String = "movie",
    val name: String = "",
    val releaseInfo: String? = null,
    val year: JsonElement? = null,
    val poster: String? = null,
    val imdbRating: String? = null,
)

@Serializable
data class CinemetaMetaResponse(
    val meta: CinemetaMetaDto? = null,
)

@Serializable
data class CinemetaMetaDto(
    val id: String = "",
    @SerialName("imdb_id") val imdbId: String? = null,
    @SerialName("moviedb_id") val moviedbId: Int? = null,
    val type: String = "movie",
    val name: String = "",
    val releaseInfo: String? = null,
    val year: JsonElement? = null,
    val description: String? = null,
    val poster: String? = null,
    val background: String? = null,
    val genres: List<String>? = null,
    val genre: List<String>? = null,
    val cast: List<String>? = null,
    val director: JsonElement? = null,
    val runtime: String? = null,
    val imdbRating: String? = null,
    val videos: List<CinemetaVideoDto> = emptyList(),
)

@Serializable
data class CinemetaVideoDto(
    val id: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val number: Int? = null,
    val title: String? = null,
    val name: String? = null,
    val released: String? = null,
)
