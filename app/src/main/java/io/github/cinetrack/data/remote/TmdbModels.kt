package io.github.cinetrack.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TmdbPagedResponse(
    val results: List<TmdbListItemDto> = emptyList(),
)

@Serializable
data class TmdbListItemDto(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("media_type") val mediaType: String? = null,
)

@Serializable
data class TmdbFindResponse(
    @SerialName("movie_results") val movieResults: List<TmdbListItemDto> = emptyList(),
    @SerialName("tv_results") val tvResults: List<TmdbListItemDto> = emptyList(),
)

@Serializable
data class TmdbDetailDto(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    val overview: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    val genres: List<TmdbGenreDto> = emptyList(),
    val runtime: Int? = null,
    @SerialName("episode_run_time") val episodeRunTime: List<Int> = emptyList(),
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("number_of_seasons") val numberOfSeasons: Int? = null,
    @SerialName("number_of_episodes") val numberOfEpisodes: Int? = null,
    val seasons: List<TmdbSeasonDto> = emptyList(),
    @SerialName("external_ids") val externalIds: TmdbExternalIdsDto? = null,
    val credits: TmdbCreditsDto? = null,
    @SerialName("created_by") val createdBy: List<TmdbPersonDto> = emptyList(),
    val similar: TmdbPagedResponse? = null,
)

@Serializable
data class TmdbGenreDto(
    val id: Int = 0,
    val name: String = "",
)

@Serializable
data class TmdbGenreListResponse(
    val genres: List<TmdbGenreDto> = emptyList(),
)

@Serializable
data class TmdbSeasonDto(
    @SerialName("season_number") val seasonNumber: Int = 0,
    @SerialName("episode_count") val episodeCount: Int = 0,
)

@Serializable
data class TmdbSeasonDetailDto(
    @SerialName("season_number") val seasonNumber: Int = 0,
    val episodes: List<TmdbEpisodeDto> = emptyList(),
)

@Serializable
data class TmdbEpisodeDto(
    @SerialName("episode_number") val episodeNumber: Int = 0,
    val name: String? = null,
    @SerialName("air_date") val airDate: String? = null,
)

@Serializable
data class TmdbExternalIdsDto(
    @SerialName("imdb_id") val imdbId: String? = null,
)

@Serializable
data class TmdbCreditsDto(
    val cast: List<TmdbPersonDto> = emptyList(),
    val crew: List<TmdbCrewDto> = emptyList(),
)

@Serializable
data class TmdbPersonDto(
    val id: Int? = null,
    val name: String = "",
    val character: String? = null,
)

@Serializable
data class TmdbCrewDto(
    val id: Int? = null,
    val name: String = "",
    val job: String = "",
)

@Serializable
data class TmdbPersonSearchResponse(
    val results: List<TmdbPersonDto> = emptyList(),
)

@Serializable
data class TmdbPersonCombinedCreditsResponse(
    val cast: List<TmdbListItemDto> = emptyList(),
    val crew: List<TmdbListItemDto> = emptyList(),
)
