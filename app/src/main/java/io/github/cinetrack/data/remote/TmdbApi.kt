package io.github.cinetrack.data.remote

import io.github.cinetrack.domain.CreditPerson
import io.github.cinetrack.domain.EpisodeInfo
import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.RemoteCatalogItem
import io.github.cinetrack.domain.RemoteMediaDetail
import java.io.IOException
import java.net.URLEncoder
import java.util.Locale
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

interface TmdbMetadataSource {
    suspend fun getPopular(type: MediaType, apiKey: String, language: String): List<RemoteCatalogItem>
    suspend fun search(type: MediaType, query: String, apiKey: String, language: String): List<RemoteCatalogItem>
    suspend fun getDetails(
        id: String,
        type: MediaType,
        cachedTmdbId: Int?,
        apiKey: String,
        language: String,
    ): RemoteMediaDetail
    suspend fun getSeasonEpisodes(
        tmdbId: Int,
        seasonNumber: Int,
        apiKey: String,
        language: String,
    ): List<EpisodeInfo> = emptyList()
    suspend fun getPersonFilmography(
        personId: Int?,
        personName: String,
        apiKey: String,
        language: String,
    ): List<RemoteCatalogItem> = emptyList()
    suspend fun searchByGenre(
        genreName: String,
        type: MediaType?,
        apiKey: String,
        language: String,
    ): List<RemoteCatalogItem> = emptyList()
    suspend fun validateApiKey(apiKey: String): Boolean
}

object TmdbMapper {
    private const val POSTER_BASE = "https://image.tmdb.org/t/p/w500"
    private const val BACKDROP_BASE = "https://image.tmdb.org/t/p/w1280"

    fun toCatalogItem(dto: TmdbListItemDto, fallbackType: MediaType): RemoteCatalogItem? {
        val type = when (dto.mediaType?.lowercase(Locale.ROOT)) {
            "tv" -> MediaType.SERIES
            "movie" -> MediaType.MOVIE
            else -> fallbackType
        }
        val title = (if (type == MediaType.MOVIE) dto.title else dto.name)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: (if (type == MediaType.MOVIE) dto.originalTitle else dto.originalName)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            ?: return null
        val typeSlug = if (type == MediaType.MOVIE) "movie" else "series"
        val dateStr = if (type == MediaType.MOVIE) dto.releaseDate else dto.firstAirDate
        return RemoteCatalogItem(
            id = "tmdb:$typeSlug:${dto.id}",
            tmdbId = dto.id,
            mediaType = type,
            title = title,
            year = dateStr?.take(4)?.toIntOrNull(),
            posterUrl = dto.posterPath?.takeIf { it.isNotBlank() }?.let { "$POSTER_BASE$it" },
            externalRating = dto.voteAverage?.takeIf { it > 0.0 },
        )
    }

    fun toDetail(
        dto: TmdbDetailDto,
        type: MediaType,
        languageCode: String,
    ): RemoteMediaDetail {
        val typeSlug = if (type == MediaType.MOVIE) "movie" else "series"
        val imdbId = dto.externalIds?.imdbId?.trim()?.takeIf { it.startsWith("tt") }
        val canonicalId = imdbId ?: "tmdb:$typeSlug:${dto.id}"

        val displayTitle = (if (type == MediaType.MOVIE) dto.title else dto.name)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: (if (type == MediaType.MOVIE) dto.originalTitle else dto.originalName).orEmpty().trim()
        val originalTitle = (if (type == MediaType.MOVIE) dto.originalTitle else dto.originalName)
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals(displayTitle, ignoreCase = true) }

        val dateStr = if (type == MediaType.MOVIE) dto.releaseDate else dto.firstAirDate
        val seasonMap = if (type == MediaType.SERIES) {
            dto.seasons
                .filter { it.seasonNumber > 0 && it.episodeCount > 0 }
                .sortedBy { it.seasonNumber }
                .associate { it.seasonNumber to it.episodeCount }
        } else {
            emptyMap()
        }
        val totalEpisodes = seasonMap.values.sum().takeIf { it > 0 } ?: (dto.numberOfEpisodes ?: 0)
        val totalSeasons = seasonMap.size.takeIf { it > 0 } ?: (dto.numberOfSeasons ?: 0)

        val directorPeople = if (type == MediaType.MOVIE) {
            dto.credits?.crew
                ?.filter { it.job.equals("Director", ignoreCase = true) }
                ?.mapNotNull { crew ->
                    val name = crew.name.trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                    CreditPerson(
                        name = name,
                        role = "DIRECTOR",
                        personId = crew.id,
                        provider = MediaItem.PROVIDER_TMDB,
                    )
                }
                ?.distinctBy { it.name.lowercase(Locale.ROOT) }
                ?.take(3)
                .orEmpty()
        } else {
            dto.createdBy.mapNotNull { creator ->
                val name = creator.name.trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                CreditPerson(
                    name = name,
                    role = "CREATOR",
                    personId = creator.id,
                    provider = MediaItem.PROVIDER_TMDB,
                )
            }
                .distinctBy { it.name.lowercase(Locale.ROOT) }
                .take(3)
        }

        val castPeople = dto.credits?.cast.orEmpty()
            .mapNotNull { member ->
                val name = member.name.trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                CreditPerson(
                    name = name,
                    role = member.character?.trim()?.takeIf { it.isNotEmpty() },
                    personId = member.id,
                    provider = MediaItem.PROVIDER_TMDB,
                )
            }
            .distinctBy { it.name.lowercase(Locale.ROOT) }
            .take(10)

        val runtime = if (type == MediaType.MOVIE) {
            dto.runtime?.takeIf { it > 0 }
        } else {
            dto.episodeRunTime.firstOrNull { it > 0 }
        }

        val similarItems = dto.similar?.results.orEmpty()
            .mapNotNull { toCatalogItem(it, type) }
            .distinctBy { it.id }
            .take(12)

        return RemoteMediaDetail(
            id = canonicalId,
            tmdbId = dto.id,
            mediaType = type,
            title = displayTitle,
            originalTitle = originalTitle,
            year = dateStr?.take(4)?.toIntOrNull(),
            overview = dto.overview?.trim()?.takeIf { it.isNotEmpty() },
            posterUrl = dto.posterPath?.takeIf { it.isNotBlank() }?.let { "$POSTER_BASE$it" },
            backdropUrl = dto.backdropPath?.takeIf { it.isNotBlank() }?.let { "$BACKDROP_BASE$it" },
            genres = dto.genres.map { it.name.trim() }.filter { it.isNotEmpty() }.distinct(),
            cast = castPeople.map { it.name },
            director = directorPeople.take(2).joinToString(", ") { it.name }.takeIf { it.isNotEmpty() },
            directorPeople = directorPeople,
            castPeople = castPeople,
            runtimeMinutes = runtime,
            externalRating = dto.voteAverage?.takeIf { it > 0.0 },
            totalSeasons = totalSeasons,
            totalEpisodes = totalEpisodes,
            seasonEpisodeCounts = seasonMap,
            similarItems = similarItems,
            metadataProvider = MediaItem.PROVIDER_TMDB,
            metadataLanguage = languageCode.lowercase().take(2),
        )
    }
}

class TmdbApi(
    private val client: OkHttpClient,
    private val json: Json = Json { ignoreUnknownKeys = true },
    private val baseUrl: String = DEFAULT_BASE_URL,
) : TmdbMetadataSource {

    override suspend fun getPopular(type: MediaType, apiKey: String, language: String): List<RemoteCatalogItem> {
        val endpoint = if (type == MediaType.MOVIE) "movie/popular" else "tv/popular"
        val body = requestTmdb("$baseUrl/$endpoint?language=${toTmdbLocale(language)}", apiKey)
        val response = json.decodeFromString<TmdbPagedResponse>(body)
        return response.results.mapNotNull { TmdbMapper.toCatalogItem(it, type) }
    }

    override suspend fun search(
        type: MediaType,
        query: String,
        apiKey: String,
        language: String,
    ): List<RemoteCatalogItem> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val endpoint = if (type == MediaType.MOVIE) "search/movie" else "search/tv"
        val encoded = URLEncoder.encode(trimmed, Charsets.UTF_8.name())
        val body = requestTmdb("$baseUrl/$endpoint?query=$encoded&language=${toTmdbLocale(language)}", apiKey)
        val response = json.decodeFromString<TmdbPagedResponse>(body)
        return response.results.mapNotNull { TmdbMapper.toCatalogItem(it, type) }
    }

    override suspend fun getDetails(
        id: String,
        type: MediaType,
        cachedTmdbId: Int?,
        apiKey: String,
        language: String,
    ): RemoteMediaDetail {
        val tmdbId = cachedTmdbId
            ?: extractNumericTmdbId(id)
            ?: findTmdbIdByImdb(id, type, apiKey, language)
            ?: throw IOException("Unable to resolve TMDB ID for $id")

        val endpoint = if (type == MediaType.MOVIE) "movie/$tmdbId" else "tv/$tmdbId"
        val url = "$baseUrl/$endpoint?append_to_response=external_ids,credits,similar&language=${toTmdbLocale(language)}"
        val body = requestTmdb(url, apiKey)
        val dto = json.decodeFromString<TmdbDetailDto>(body)
        return TmdbMapper.toDetail(dto, type, language)
    }

    override suspend fun getSeasonEpisodes(
        tmdbId: Int,
        seasonNumber: Int,
        apiKey: String,
        language: String,
    ): List<EpisodeInfo> {
        val url = "$baseUrl/tv/$tmdbId/season/$seasonNumber?language=${toTmdbLocale(language)}"
        val body = requestTmdb(url, apiKey)
        val dto = json.decodeFromString<TmdbSeasonDetailDto>(body)
        return dto.episodes
            .filter { it.episodeNumber > 0 }
            .sortedBy { it.episodeNumber }
            .map { ep ->
                EpisodeInfo(
                    seasonNumber = seasonNumber,
                    episodeNumber = ep.episodeNumber,
                    title = ep.name?.trim()?.takeIf { it.isNotEmpty() },
                    releaseDate = ep.airDate?.trim()?.takeIf { it.isNotEmpty() },
                )
            }
    }

    override suspend fun getPersonFilmography(
        personId: Int?,
        personName: String,
        apiKey: String,
        language: String,
    ): List<RemoteCatalogItem> {
        val locale = toTmdbLocale(language)
        val resolvedId = personId ?: run {
            val encoded = URLEncoder.encode(personName.trim(), Charsets.UTF_8.name())
            val searchBody = requestTmdb("$baseUrl/search/person?query=$encoded&language=$locale", apiKey)
            json.decodeFromString<TmdbPersonSearchResponse>(searchBody).results.firstOrNull()?.id
        } ?: return emptyList()

        val body = requestTmdb("$baseUrl/person/$resolvedId/combined_credits?language=$locale", apiKey)
        val response = json.decodeFromString<TmdbPersonCombinedCreditsResponse>(body)
        return (response.cast + response.crew)
            .filter { it.mediaType == "movie" || it.mediaType == "tv" }
            .sortedByDescending { it.voteAverage ?: 0.0 }
            .mapNotNull { TmdbMapper.toCatalogItem(it, MediaType.MOVIE) }
            .distinctBy { it.id }
            .take(24)
    }

    override suspend fun searchByGenre(
        genreName: String,
        type: MediaType?,
        apiKey: String,
        language: String,
    ): List<RemoteCatalogItem> {
        val targetType = type ?: MediaType.MOVIE
        val path = if (targetType == MediaType.MOVIE) "movie" else "tv"
        val locale = toTmdbLocale(language)
        val genreBody = requestTmdb("$baseUrl/genre/$path/list?language=$locale", apiKey)
        val genres = json.decodeFromString<TmdbGenreListResponse>(genreBody).genres
        val normalized = genreName.trim().lowercase(Locale.ROOT)
        val genreId = genres.firstOrNull { it.name.trim().lowercase(Locale.ROOT) == normalized }?.id
            ?: genres.firstOrNull {
                val lower = it.name.trim().lowercase(Locale.ROOT)
                lower.contains(normalized) || normalized.contains(lower)
            }?.id
            ?: return emptyList()

        val body = requestTmdb(
            "$baseUrl/discover/$path?with_genres=$genreId&sort_by=popularity.desc&language=$locale",
            apiKey,
        )
        val response = json.decodeFromString<TmdbPagedResponse>(body)
        return response.results.mapNotNull { TmdbMapper.toCatalogItem(it, targetType) }
    }

    override suspend fun validateApiKey(apiKey: String): Boolean {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) return false
        return runCatching {
            requestTmdb("$baseUrl/configuration", trimmed)
            true
        }.getOrDefault(false)
    }

    private suspend fun findTmdbIdByImdb(
        imdbId: String,
        type: MediaType,
        apiKey: String,
        language: String,
    ): Int? {
        if (!imdbId.startsWith("tt")) return null
        val url = "$baseUrl/find/$imdbId?external_source=imdb_id&language=${toTmdbLocale(language)}"
        val body = requestTmdb(url, apiKey)
        val response = json.decodeFromString<TmdbFindResponse>(body)
        return if (type == MediaType.MOVIE) {
            response.movieResults.firstOrNull()?.id
        } else {
            response.tvResults.firstOrNull()?.id
        }
    }

    private fun extractNumericTmdbId(id: String): Int? =
        if (id.startsWith("tmdb:")) id.substringAfterLast(':').toIntOrNull() else null

    private suspend fun requestTmdb(urlWithoutAuth: String, apiKey: String): String {
        val trimmed = apiKey.trim()
        val isBearer = trimmed.startsWith("eyJ")
        return if (isBearer) {
            client.fetchBody(urlWithoutAuth, bearerToken = trimmed)
        } else {
            val separator = if ('?' in urlWithoutAuth) '&' else '?'
            client.fetchBody("$urlWithoutAuth${separator}api_key=${URLEncoder.encode(trimmed, Charsets.UTF_8.name())}")
        }
    }

    private fun toTmdbLocale(language: String): String =
        if (language.lowercase().startsWith("ru")) "ru-RU" else "en-US"

    companion object {
        const val DEFAULT_BASE_URL = "https://api.themoviedb.org/3"
    }
}
