package io.github.cinetrack.data.remote

import io.github.cinetrack.domain.CreditPerson
import io.github.cinetrack.domain.EpisodeInfo
import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.RemoteCatalogItem
import io.github.cinetrack.domain.RemoteMediaDetail
import java.io.IOException
import java.net.URLEncoder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

interface MetadataDataSource {
    suspend fun getPopular(type: MediaType): List<RemoteCatalogItem>
    suspend fun search(type: MediaType, query: String): List<RemoteCatalogItem>
    suspend fun getDetails(type: MediaType, id: String): RemoteMediaDetail
}

object CinemetaMapper {

    fun toCatalogItem(dto: CinemetaCatalogItemDto, fallbackType: MediaType): RemoteCatalogItem? {
        val canonicalId = dto.imdbId?.takeIf { it.isNotBlank() } ?: dto.id.takeIf { it.isNotBlank() } ?: return null
        val name = dto.name.trim()
        if (name.isEmpty()) return null
        val mediaType = when (dto.type.lowercase()) {
            "series", "tv" -> MediaType.SERIES
            "movie" -> MediaType.MOVIE
            else -> fallbackType
        }
        val poster = dto.poster?.takeIf { it.isNotBlank() }
            ?: canonicalId.takeIf { it.startsWith("tt") }
                ?.let { "https://images.metahub.space/poster/medium/$it/img" }

        return RemoteCatalogItem(
            id = canonicalId,
            mediaType = mediaType,
            title = name,
            year = parseYear(dto.releaseInfo, dto.year),
            posterUrl = poster,
            externalRating = dto.imdbRating?.trim()?.toDoubleOrNull()?.takeIf { it > 0.0 },
        )
    }

    fun toDetail(dto: CinemetaMetaDto): RemoteMediaDetail {
        val canonicalId = dto.imdbId?.takeIf { it.isNotBlank() } ?: dto.id
        val mediaType = when (dto.type.lowercase()) {
            "series", "tv" -> MediaType.SERIES
            else -> MediaType.MOVIE
        }
        val poster = dto.poster?.takeIf { it.isNotBlank() }
            ?: canonicalId.takeIf { it.startsWith("tt") }
                ?.let { "https://images.metahub.space/poster/medium/$it/img" }
        val backdrop = dto.background?.takeIf { it.isNotBlank() }
            ?: canonicalId.takeIf { it.startsWith("tt") }
                ?.let { "https://images.metahub.space/background/medium/$it/img" }

        val seasonMap = if (mediaType == MediaType.SERIES) {
            extractSeasonEpisodeCounts(dto.videos)
        } else {
            emptyMap()
        }
        val episodesBySeason = if (mediaType == MediaType.SERIES) {
            extractEpisodesBySeason(dto.videos)
        } else {
            emptyMap()
        }
        val totalEpisodes = seasonMap.values.sum()
        val directorNames = parseDirectorNames(dto.director)
        val castNames = dto.cast.orEmpty().map { it.trim() }.filter { it.isNotEmpty() }.take(8)

        return RemoteMediaDetail(
            id = canonicalId,
            tmdbId = dto.moviedbId,
            mediaType = mediaType,
            title = dto.name.trim(),
            originalTitle = null,
            year = parseYear(dto.releaseInfo, dto.year),
            overview = dto.description?.trim()?.takeIf { it.isNotEmpty() },
            posterUrl = poster,
            backdropUrl = backdrop,
            genres = (dto.genres ?: dto.genre).orEmpty().filter { it.isNotBlank() }.distinct(),
            cast = castNames,
            director = directorNames.joinToString(", ").takeIf { it.isNotEmpty() },
            directorPeople = directorNames.map {
                CreditPerson(name = it, role = "DIRECTOR", provider = MediaItem.PROVIDER_CINEMETA)
            },
            castPeople = castNames.map {
                CreditPerson(name = it, provider = MediaItem.PROVIDER_CINEMETA)
            },
            runtimeMinutes = parseRuntimeMinutes(dto.runtime),
            externalRating = dto.imdbRating?.trim()?.toDoubleOrNull()?.takeIf { it > 0.0 },
            totalSeasons = seasonMap.size,
            totalEpisodes = totalEpisodes,
            seasonEpisodeCounts = seasonMap,
            episodesBySeason = episodesBySeason,
            metadataProvider = MediaItem.PROVIDER_CINEMETA,
            metadataLanguage = "en",
        )
    }

    private fun extractSeasonEpisodeCounts(videos: List<CinemetaVideoDto>): Map<Int, Int> {
        if (videos.isEmpty()) return emptyMap()
        val positiveSeasonVideos = videos.filter { (it.season ?: 0) > 0 }
        if (positiveSeasonVideos.isNotEmpty()) {
            return positiveSeasonVideos
                .groupBy { it.season!! }
                .toSortedMap()
                .mapValues { (_, list) ->
                    val distinctNumbers = list.mapNotNull { it.episode ?: it.number }.distinct()
                    if (distinctNumbers.isNotEmpty()) distinctNumbers.size else list.size
                }
        }
        val zeroSeasonVideos = videos.filter { (it.season ?: 0) == 0 }
        return if (zeroSeasonVideos.isNotEmpty()) mapOf(1 to zeroSeasonVideos.size) else emptyMap()
    }

    private fun extractEpisodesBySeason(videos: List<CinemetaVideoDto>): Map<Int, List<EpisodeInfo>> {
        if (videos.isEmpty()) return emptyMap()
        val positiveSeasonVideos = videos.filter { (it.season ?: 0) > 0 }
        if (positiveSeasonVideos.isEmpty()) return emptyMap()

        return positiveSeasonVideos
            .groupBy { it.season!! }
            .toSortedMap()
            .mapValues { (season, list) ->
                list.mapIndexedNotNull { idx, video ->
                    val epNum = (video.episode ?: video.number ?: (idx + 1)).takeIf { it > 0 } ?: return@mapIndexedNotNull null
                    EpisodeInfo(
                        seasonNumber = season,
                        episodeNumber = epNum,
                        title = (video.title ?: video.name)?.trim()?.takeIf { it.isNotEmpty() },
                        releaseDate = video.released?.take(10)?.takeIf { it.isNotBlank() },
                    )
                }
                    .distinctBy { it.episodeNumber }
                    .sortedBy { it.episodeNumber }
            }
            .filterValues { it.isNotEmpty() }
    }

    private fun parseYear(releaseInfo: String?, yearElement: JsonElement?): Int? {
        val fromRelease = releaseInfo?.let { Regex("""\d{4}""").find(it)?.value?.toIntOrNull() }
        if (fromRelease != null) return fromRelease
        val raw = (yearElement as? JsonPrimitive)?.contentOrNull ?: return null
        return Regex("""\d{4}""").find(raw)?.value?.toIntOrNull()
    }

    private fun parseDirectorNames(element: JsonElement?): List<String> = when (element) {
        is JsonPrimitive -> element.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }?.let { listOf(it) }.orEmpty()
        is JsonArray -> element.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }
            .filter { it.isNotEmpty() }
            .take(2)
        else -> emptyList()
    }

    private fun parseRuntimeMinutes(runtime: String?): Int? {
        val raw = runtime?.trim() ?: return null
        return Regex("""\d+""").find(raw)?.value?.toIntOrNull()?.takeIf { it > 0 }
    }
}

class CinemetaApi(
    private val client: OkHttpClient,
    private val json: Json = Json { ignoreUnknownKeys = true },
    private val baseUrl: String = DEFAULT_BASE_URL,
) : MetadataDataSource {

    override suspend fun getPopular(type: MediaType): List<RemoteCatalogItem> {
        val pathType = type.toCinemetaType()
        val body = client.fetchBody("$baseUrl/catalog/$pathType/top.json")
        val response = json.decodeFromString<CinemetaCatalogResponse>(body)
        return response.metas.mapNotNull { CinemetaMapper.toCatalogItem(it, type) }
    }

    override suspend fun search(type: MediaType, query: String): List<RemoteCatalogItem> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val pathType = type.toCinemetaType()
        val encoded = URLEncoder.encode(trimmed, Charsets.UTF_8.name()).replace("+", "%20")
        val body = client.fetchBody("$baseUrl/catalog/$pathType/top/search=$encoded.json")
        val response = json.decodeFromString<CinemetaCatalogResponse>(body)
        return response.metas.mapNotNull { CinemetaMapper.toCatalogItem(it, type) }
    }

    override suspend fun getDetails(type: MediaType, id: String): RemoteMediaDetail {
        val pathType = type.toCinemetaType()
        val body = client.fetchBody("$baseUrl/meta/$pathType/$id.json")
        val response = json.decodeFromString<CinemetaMetaResponse>(body)
        val meta = response.meta ?: throw IOException("Empty metadata for $id")
        return CinemetaMapper.toDetail(meta)
    }

    private fun MediaType.toCinemetaType(): String =
        if (this == MediaType.MOVIE) "movie" else "series"

    companion object {
        const val DEFAULT_BASE_URL = "https://v3-cinemeta.strem.io"
    }
}

internal suspend fun OkHttpClient.fetchBody(
    url: String,
    bearerToken: String? = null,
    headers: Map<String, String> = emptyMap(),
): String = suspendCancellableCoroutine { cont ->
    val requestBuilder = Request.Builder()
        .url(url)
        .header("User-Agent", "CineTrack-Android/1.1")
        .header("Accept", "application/json")
    if (!bearerToken.isNullOrBlank()) {
        requestBuilder.header("Authorization", "Bearer $bearerToken")
    }
    headers.forEach { (key, value) ->
        requestBuilder.header(key, value)
    }
    val call = newCall(requestBuilder.build())
    cont.invokeOnCancellation { call.cancel() }
    call.enqueue(
        object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { res ->
                    if (!res.isSuccessful) {
                        if (cont.isActive) {
                            cont.resumeWithException(IOException("HTTP ${res.code}: ${res.message}"))
                        }
                        return
                    }
                    val body = res.body.string()
                    if (cont.isActive) cont.resume(body)
                }
            }
        },
    )
}
