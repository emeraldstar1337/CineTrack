package io.github.cinetrack.data.remote

import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.RemoteCatalogItem
import io.github.cinetrack.domain.RemoteMediaDetail
import java.io.IOException
import java.net.URLEncoder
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
    suspend fun validateApiKey(apiKey: String): Boolean
}

object TmdbMapper {
    private const val POSTER_BASE = "https://image.tmdb.org/t/p/w500"
    private const val BACKDROP_BASE = "https://image.tmdb.org/t/p/w1280"

    fun toCatalogItem(dto: TmdbListItemDto, type: MediaType): RemoteCatalogItem? {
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

        val director = if (type == MediaType.MOVIE) {
            dto.credits?.crew
                ?.filter { it.job.equals("Director", ignoreCase = true) }
                ?.map { it.name.trim() }
                ?.filter { it.isNotEmpty() }
                ?.take(2)
                ?.joinToString(", ")
                ?.takeIf { it.isNotEmpty() }
        } else {
            dto.createdBy.map { it.name.trim() }
                .filter { it.isNotEmpty() }
                .take(2)
                .joinToString(", ")
                .takeIf { it.isNotEmpty() }
        }

        val runtime = if (type == MediaType.MOVIE) {
            dto.runtime?.takeIf { it > 0 }
        } else {
            dto.episodeRunTime.firstOrNull { it > 0 }
        }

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
            cast = dto.credits?.cast.orEmpty().map { it.name.trim() }.filter { it.isNotEmpty() }.take(8),
            director = director,
            runtimeMinutes = runtime,
            externalRating = dto.voteAverage?.takeIf { it > 0.0 },
            totalSeasons = totalSeasons,
            totalEpisodes = totalEpisodes,
            seasonEpisodeCounts = seasonMap,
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
        val url = "$baseUrl/$endpoint?append_to_response=external_ids,credits&language=${toTmdbLocale(language)}"
        val body = requestTmdb(url, apiKey)
        val dto = json.decodeFromString<TmdbDetailDto>(body)
        return TmdbMapper.toDetail(dto, type, language)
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
