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
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient

interface KinopoiskMetadataSource {
    suspend fun getPopular(type: MediaType, apiKey: String, language: String): List<RemoteCatalogItem>
    suspend fun search(type: MediaType?, query: String, apiKey: String, language: String): List<RemoteCatalogItem>
    suspend fun getDetails(
        id: String,
        type: MediaType,
        cachedKinopoiskId: Int?,
        apiKey: String,
        language: String,
    ): RemoteMediaDetail
    suspend fun getPersonFilmography(
        personId: Int?,
        personName: String,
        apiKey: String,
        language: String,
    ): List<RemoteCatalogItem>
    suspend fun searchByGenre(
        genreName: String,
        type: MediaType?,
        apiKey: String,
        language: String,
    ): List<RemoteCatalogItem>
    suspend fun validateApiKey(apiKey: String): Boolean
}

object KinopoiskMapper {

    fun toCatalogItem(
        dto: KpFilmSummaryDto,
        fallbackType: MediaType,
        languageCode: String,
    ): RemoteCatalogItem? {
        val kpId = dto.kinopoiskId ?: dto.filmId ?: return null
        val type = mapKpType(dto.type, fallbackType)
        val title = pickTitle(dto.nameRu, dto.nameEn, dto.nameOriginal, languageCode) ?: return null
        val imdb = dto.imdbId?.trim()?.takeIf { it.startsWith("tt") }
        val typeSlug = if (type == MediaType.MOVIE) "movie" else "series"
        val canonicalId = imdb ?: "kp:$typeSlug:$kpId"
        val poster = dto.posterUrlPreview?.takeIf { it.isNotBlank() }
            ?: dto.posterUrl?.takeIf { it.isNotBlank() }
        val rating = dto.ratingKinopoisk?.takeIf { it > 0.0 }
            ?: dto.ratingImdb?.takeIf { it > 0.0 }

        return RemoteCatalogItem(
            id = canonicalId,
            kinopoiskId = kpId,
            mediaType = type,
            title = title,
            year = parseYear(dto.year),
            posterUrl = poster,
            externalRating = rating,
        )
    }

    fun toSearchCatalogItem(
        dto: KpSearchFilmDto,
        languageCode: String,
    ): RemoteCatalogItem? {
        val type = mapKpType(dto.type, MediaType.MOVIE)
        val title = pickTitle(dto.nameRu, dto.nameEn, null, languageCode) ?: return null
        val typeSlug = if (type == MediaType.MOVIE) "movie" else "series"
        val poster = dto.posterUrlPreview?.takeIf { it.isNotBlank() }
            ?: dto.posterUrl?.takeIf { it.isNotBlank() }

        return RemoteCatalogItem(
            id = "kp:$typeSlug:${dto.filmId}",
            kinopoiskId = dto.filmId,
            mediaType = type,
            title = title,
            year = dto.year?.let { Regex("""\d{4}""").find(it)?.value?.toIntOrNull() },
            posterUrl = poster,
            externalRating = parseKpRatingString(dto.rating),
        )
    }

    fun toSimilarCatalogItem(
        dto: KpSimilarItemDto,
        fallbackType: MediaType,
        languageCode: String,
    ): RemoteCatalogItem? {
        val title = pickTitle(dto.nameRu, dto.nameEn, dto.nameOriginal, languageCode) ?: return null
        val typeSlug = if (fallbackType == MediaType.MOVIE) "movie" else "series"
        val poster = dto.posterUrlPreview?.takeIf { it.isNotBlank() }
            ?: dto.posterUrl?.takeIf { it.isNotBlank() }
        return RemoteCatalogItem(
            id = "kp:$typeSlug:${dto.filmId}",
            kinopoiskId = dto.filmId,
            mediaType = fallbackType,
            title = title,
            posterUrl = poster,
        )
    }

    fun toPersonFilmCatalogItem(
        dto: KpPersonFilmDto,
        languageCode: String,
    ): RemoteCatalogItem? {
        val title = pickTitle(dto.nameRu, dto.nameEn, null, languageCode) ?: return null
        return RemoteCatalogItem(
            id = "kp:movie:${dto.filmId}",
            kinopoiskId = dto.filmId,
            mediaType = MediaType.MOVIE,
            title = title,
            posterUrl = "https://kinopoiskapiunofficial.tech/images/posters/kp_small/${dto.filmId}.jpg",
            externalRating = parseKpRatingString(dto.rating),
        )
    }

    fun toDetail(
        dto: KpFilmDetailDto,
        staff: List<KpStaffItemDto>,
        seasons: List<KpSeasonDto>,
        similars: List<KpSimilarItemDto>,
        fallbackType: MediaType,
        languageCode: String,
    ): RemoteMediaDetail {
        val isSeries = dto.serial == true || isSeriesType(dto.type)
        val mediaType = when {
            isSeries -> MediaType.SERIES
            dto.type != null -> MediaType.MOVIE
            else -> fallbackType
        }
        val typeSlug = if (mediaType == MediaType.MOVIE) "movie" else "series"
        val imdbId = dto.imdbId?.trim()?.takeIf { it.startsWith("tt") }
        val canonicalId = imdbId ?: "kp:$typeSlug:${dto.kinopoiskId}"

        val displayTitle = pickTitle(dto.nameRu, dto.nameEn, dto.nameOriginal, languageCode)
            ?: dto.nameOriginal.orEmpty().trim()
        val originalTitle = (dto.nameOriginal ?: dto.nameEn)
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals(displayTitle, ignoreCase = true) }

        val directors = staff
            .filter { it.professionKey.equals("DIRECTOR", ignoreCase = true) }
            .mapNotNull { person ->
                val name = pickPersonName(person.nameRu, person.nameEn, languageCode) ?: return@mapNotNull null
                CreditPerson(
                    name = name,
                    role = "DIRECTOR",
                    personId = person.staffId ?: person.personId,
                    provider = MediaItem.PROVIDER_KINOPOISK,
                )
            }
            .distinctBy { it.name.lowercase(Locale.ROOT) }
            .take(3)

        val actors = staff
            .filter { it.professionKey.equals("ACTOR", ignoreCase = true) }
            .mapNotNull { person ->
                val name = pickPersonName(person.nameRu, person.nameEn, languageCode) ?: return@mapNotNull null
                CreditPerson(
                    name = name,
                    role = person.description?.trim()?.takeIf { it.isNotEmpty() },
                    personId = person.staffId ?: person.personId,
                    provider = MediaItem.PROVIDER_KINOPOISK,
                )
            }
            .distinctBy { it.name.lowercase(Locale.ROOT) }
            .take(10)

        val episodesBySeason = if (mediaType == MediaType.SERIES) {
            seasons
                .filter { it.number > 0 && it.episodes.isNotEmpty() }
                .sortedBy { it.number }
                .associate { season ->
                    val eps = season.episodes
                        .filter { it.episodeNumber > 0 }
                        .sortedBy { it.episodeNumber }
                        .map { ep ->
                            EpisodeInfo(
                                seasonNumber = season.number,
                                episodeNumber = ep.episodeNumber,
                                title = pickTitle(ep.nameRu, ep.nameEn, null, languageCode),
                                releaseDate = ep.releaseDate?.trim()?.takeIf { it.isNotEmpty() },
                            )
                        }
                    season.number to eps
                }
                .filterValues { it.isNotEmpty() }
        } else {
            emptyMap()
        }

        val seasonCounts = episodesBySeason.mapValues { (_, list) -> list.size }
        val totalEpisodes = seasonCounts.values.sum()
        val totalSeasons = seasonCounts.size

        val genres = dto.genres
            .map { it.genre.trim().replaceFirstChar { ch -> ch.titlecase(Locale.getDefault()) } }
            .filter { it.isNotEmpty() }
            .distinct()

        val similarItems = similars
            .mapNotNull { toSimilarCatalogItem(it, mediaType, languageCode) }
            .distinctBy { it.id }
            .take(12)

        val rating = dto.ratingKinopoisk?.takeIf { it > 0.0 }
            ?: dto.ratingImdb?.takeIf { it > 0.0 }

        return RemoteMediaDetail(
            id = canonicalId,
            kinopoiskId = dto.kinopoiskId,
            mediaType = mediaType,
            title = displayTitle,
            originalTitle = originalTitle,
            year = dto.year,
            overview = (dto.description ?: dto.shortDescription)?.trim()?.takeIf { it.isNotEmpty() },
            posterUrl = dto.posterUrl?.takeIf { it.isNotBlank() } ?: dto.posterUrlPreview?.takeIf { it.isNotBlank() },
            backdropUrl = dto.coverUrl?.takeIf { it.isNotBlank() } ?: dto.posterUrl?.takeIf { it.isNotBlank() },
            genres = genres,
            cast = actors.map { it.name },
            director = directors.take(2).joinToString(", ") { it.name }.takeIf { it.isNotEmpty() },
            directorPeople = directors,
            castPeople = actors,
            runtimeMinutes = dto.filmLength?.takeIf { it > 0 },
            externalRating = rating,
            totalSeasons = totalSeasons,
            totalEpisodes = totalEpisodes,
            seasonEpisodeCounts = seasonCounts,
            episodesBySeason = episodesBySeason,
            similarItems = similarItems,
            metadataProvider = MediaItem.PROVIDER_KINOPOISK,
            metadataLanguage = if (dto.nameRu.isNullOrBlank()) "en" else "ru",
        )
    }

    internal fun mapKpType(rawType: String?, fallback: MediaType): MediaType = when {
        isSeriesType(rawType) -> MediaType.SERIES
        rawType.equals("FILM", ignoreCase = true) || rawType.equals("VIDEO", ignoreCase = true) -> MediaType.MOVIE
        else -> fallback
    }

    private fun isSeriesType(rawType: String?): Boolean {
        val upper = rawType?.uppercase(Locale.ROOT) ?: return false
        return upper == "TV_SERIES" || upper == "MINI_SERIES" || upper == "TV_SHOW"
    }

    private fun pickTitle(
        nameRu: String?,
        nameEn: String?,
        nameOriginal: String?,
        languageCode: String,
    ): String? {
        val ru = nameRu?.trim()?.takeIf { it.isNotEmpty() }
        val en = nameEn?.trim()?.takeIf { it.isNotEmpty() }
        val orig = nameOriginal?.trim()?.takeIf { it.isNotEmpty() }
        return if (languageCode.lowercase(Locale.ROOT).startsWith("en")) {
            en ?: orig ?: ru
        } else {
            ru ?: orig ?: en
        }
    }

    private fun pickPersonName(nameRu: String?, nameEn: String?, languageCode: String): String? {
        val ru = nameRu?.trim()?.takeIf { it.isNotEmpty() }
        val en = nameEn?.trim()?.takeIf { it.isNotEmpty() }
        return if (languageCode.lowercase(Locale.ROOT).startsWith("en")) {
            en ?: ru
        } else {
            ru ?: en
        }
    }

    private fun parseYear(element: JsonElement?): Int? {
        val raw = (element as? JsonPrimitive)?.contentOrNull ?: return null
        return Regex("""\d{4}""").find(raw)?.value?.toIntOrNull()
    }

    internal fun parseKpRatingString(raw: String?): Double? {
        val cleaned = raw?.trim() ?: return null
        if (cleaned.isEmpty() || cleaned.equals("null", ignoreCase = true) || cleaned.contains('%')) {
            return null
        }
        return cleaned.toDoubleOrNull()?.takeIf { it > 0.0 && it <= 10.0 }
    }
}

class KinopoiskApi(
    private val client: OkHttpClient,
    private val json: Json = Json { ignoreUnknownKeys = true },
    private val baseUrl: String = DEFAULT_BASE_URL,
) : KinopoiskMetadataSource {

    @Volatile
    private var cachedGenreIds: Map<String, Int>? = null

    override suspend fun getPopular(
        type: MediaType,
        apiKey: String,
        language: String,
    ): List<RemoteCatalogItem> {
        val collectionType = if (type == MediaType.MOVIE) "TOP_POPULAR_MOVIES" else "POPULAR_SERIES"
        val body = requestKp("$baseUrl/api/v2.2/films/collections?type=$collectionType&page=1", apiKey)
        val response = json.decodeFromString<KpCollectionsResponse>(body)
        return response.items.mapNotNull { KinopoiskMapper.toCatalogItem(it, type, language) }
    }

    override suspend fun search(
        type: MediaType?,
        query: String,
        apiKey: String,
        language: String,
    ): List<RemoteCatalogItem> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val encoded = URLEncoder.encode(trimmed, Charsets.UTF_8.name())
        val body = requestKp("$baseUrl/api/v2.1/films/search-by-keyword?keyword=$encoded&page=1", apiKey)
        val response = json.decodeFromString<KpSearchResponse>(body)
        return response.films
            .mapNotNull { KinopoiskMapper.toSearchCatalogItem(it, language) }
            .filter { type == null || it.mediaType == type }
            .distinctBy { it.id }
    }

    override suspend fun getDetails(
        id: String,
        type: MediaType,
        cachedKinopoiskId: Int?,
        apiKey: String,
        language: String,
    ): RemoteMediaDetail = coroutineScope {
        val kpId = cachedKinopoiskId
            ?: extractNumericKpId(id)
            ?: findKpIdByImdb(id, apiKey)
            ?: throw IOException("Unable to resolve Kinopoisk ID for $id")

        val detailDeferred = async {
            val body = requestKp("$baseUrl/api/v2.2/films/$kpId", apiKey)
            json.decodeFromString<KpFilmDetailDto>(body)
        }
        val staffDeferred = async {
            runCatching {
                val body = requestKp("$baseUrl/api/v1/staff?filmId=$kpId", apiKey)
                json.decodeFromString<List<KpStaffItemDto>>(body)
            }.getOrDefault(emptyList())
        }
        val similarsDeferred = async {
            runCatching {
                val body = requestKp("$baseUrl/api/v2.2/films/$kpId/similars", apiKey)
                json.decodeFromString<KpSimilarsResponse>(body).items
            }.getOrDefault(emptyList())
        }

        val detailDto = detailDeferred.await()
        val isSeries = detailDto.serial == true ||
            KinopoiskMapper.mapKpType(detailDto.type, type) == MediaType.SERIES
        val seasons = if (isSeries) {
            runCatching {
                val body = requestKp("$baseUrl/api/v2.2/films/$kpId/seasons", apiKey)
                json.decodeFromString<KpSeasonsResponse>(body).items
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        KinopoiskMapper.toDetail(
            dto = detailDto,
            staff = staffDeferred.await(),
            seasons = seasons,
            similars = similarsDeferred.await(),
            fallbackType = type,
            languageCode = language,
        )
    }

    override suspend fun getPersonFilmography(
        personId: Int?,
        personName: String,
        apiKey: String,
        language: String,
    ): List<RemoteCatalogItem> {
        val resolvedId = personId ?: findPersonIdByName(personName, apiKey) ?: return emptyList()
        val body = requestKp("$baseUrl/api/v1/staff/$resolvedId", apiKey)
        val detail = json.decodeFromString<KpPersonDetailDto>(body)
        return detail.films
            .distinctBy { it.filmId }
            .sortedByDescending { KinopoiskMapper.parseKpRatingString(it.rating) ?: 0.0 }
            .mapNotNull { KinopoiskMapper.toPersonFilmCatalogItem(it, language) }
            .take(24)
    }

    override suspend fun searchByGenre(
        genreName: String,
        type: MediaType?,
        apiKey: String,
        language: String,
    ): List<RemoteCatalogItem> {
        val genreMap = loadGenreIds(apiKey)
        val normalized = genreName.trim().lowercase(Locale.ROOT)
        val resolvedName = EN_TO_RU_GENRE_ALIASES[normalized] ?: normalized
        val genreId = genreMap[normalized]
            ?: genreMap[resolvedName]
            ?: genreMap.entries.firstOrNull { it.key.contains(resolvedName) || resolvedName.contains(it.key) }?.value
            ?: return emptyList()

        val typeParam = when (type) {
            MediaType.MOVIE -> "FILM"
            MediaType.SERIES -> "TV_SERIES"
            null -> "ALL"
        }
        val body = requestKp(
            "$baseUrl/api/v2.2/films?genres=$genreId&order=NUM_VOTE&type=$typeParam&page=1",
            apiKey,
        )
        val response = json.decodeFromString<KpCollectionsResponse>(body)
        val fallbackType = type ?: MediaType.MOVIE
        return response.items.mapNotNull { KinopoiskMapper.toCatalogItem(it, fallbackType, language) }
    }

    override suspend fun validateApiKey(apiKey: String): Boolean {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) return false
        return runCatching {
            requestKp("$baseUrl/api/v2.2/films/collections?type=TOP_POPULAR_MOVIES&page=1", trimmed)
            true
        }.getOrDefault(false)
    }

    private suspend fun findKpIdByImdb(imdbId: String, apiKey: String): Int? {
        if (!imdbId.startsWith("tt")) return null
        val encoded = URLEncoder.encode(imdbId, Charsets.UTF_8.name())
        val body = requestKp("$baseUrl/api/v2.2/films?imdbId=$encoded&page=1", apiKey)
        val response = json.decodeFromString<KpCollectionsResponse>(body)
        val item = response.items.firstOrNull() ?: return null
        return item.kinopoiskId ?: item.filmId
    }

    private suspend fun findPersonIdByName(name: String, apiKey: String): Int? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val encoded = URLEncoder.encode(trimmed, Charsets.UTF_8.name())
        val body = requestKp("$baseUrl/api/v1/persons?name=$encoded&page=1", apiKey)
        val response = json.decodeFromString<KpPersonSearchResponse>(body)
        return response.items.firstOrNull()?.kinopoiskId
    }

    private suspend fun loadGenreIds(apiKey: String): Map<String, Int> {
        cachedGenreIds?.let { return it }
        val body = requestKp("$baseUrl/api/v2.2/films/filters", apiKey)
        val response = json.decodeFromString<KpFiltersResponse>(body)
        val map = response.genres
            .mapNotNull { dto ->
                val id = dto.id ?: return@mapNotNull null
                val name = dto.genre.trim().lowercase(Locale.ROOT)
                if (name.isEmpty()) null else name to id
            }
            .toMap()
        cachedGenreIds = map
        return map
    }

    private fun extractNumericKpId(id: String): Int? =
        if (id.startsWith("kp:")) id.substringAfterLast(':').toIntOrNull() else null

    private suspend fun requestKp(url: String, apiKey: String): String =
        client.fetchBody(
            url = url,
            headers = mapOf("X-API-KEY" to apiKey.trim()),
        )

    companion object {
        const val DEFAULT_BASE_URL = "https://kinopoiskapiunofficial.tech"

        private val EN_TO_RU_GENRE_ALIASES = mapOf(
            "sci-fi" to "фантастика",
            "science fiction" to "фантастика",
            "drama" to "драма",
            "comedy" to "комедия",
            "action" to "боевик",
            "thriller" to "триллер",
            "horror" to "ужасы",
            "animation" to "мультфильм",
            "adventure" to "приключения",
            "fantasy" to "фэнтези",
            "crime" to "криминал",
            "mystery" to "детектив",
            "romance" to "мелодрама",
            "documentary" to "документальный",
            "family" to "семейный",
            "biography" to "биография",
            "history" to "история",
            "war" to "военный",
            "music" to "музыка",
            "western" to "вестерн",
            "anime" to "аниме",
            "sport" to "спорт",
        )
    }
}
