package io.github.cinetrack.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import io.github.cinetrack.domain.DiaryEntry
import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.WatchStatus
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val entityJson = Json { ignoreUnknownKeys = true }

@Entity(
    tableName = "media_items",
    indices = [Index(value = ["tmdbId"])],
)
data class MediaItemEntity(
    @PrimaryKey val id: String,
    val tmdbId: Int? = null,
    val mediaType: String,
    val title: String,
    val originalTitle: String? = null,
    val year: Int? = null,
    val overview: String? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val genresJson: String = "[]",
    val castJson: String = "[]",
    val director: String? = null,
    val runtimeMinutes: Int? = null,
    val externalRating: Double? = null,
    val metadataProvider: String = MediaItem.PROVIDER_CINEMETA,
    val metadataLanguage: String = "en",
    val watchStatus: String,
    val personalRating: Float? = null,
    val isFavorite: Boolean = false,
    val reviewText: String? = null,
    val watchedDateEpochDay: Long? = null,
    val currentSeason: Int = 1,
    val currentEpisode: Int = 0,
    val totalSeasons: Int = 0,
    val totalEpisodes: Int = 0,
    val seasonEpisodeCountsJson: String = "{}",
    val addedAtEpochMillis: Long = 0L,
    val updatedAtEpochMillis: Long = 0L,
)

@Entity(
    tableName = "diary_entries",
    foreignKeys = [
        ForeignKey(
            entity = MediaItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["mediaId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["mediaId"]),
        Index(value = ["watchedDateEpochDay"]),
    ],
)
data class DiaryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaId: String,
    val watchedDateEpochDay: Long,
    val rating: Float? = null,
    val isRewatch: Boolean = false,
    val isLiked: Boolean = false,
    val note: String? = null,
    val createdAtEpochMillis: Long = 0L,
)

fun MediaItemEntity.toDomain(): MediaItem = MediaItem(
    id = id,
    tmdbId = tmdbId,
    mediaType = runCatching { MediaType.valueOf(mediaType) }.getOrDefault(MediaType.MOVIE),
    title = title,
    originalTitle = originalTitle,
    year = year,
    overview = overview,
    posterUrl = posterUrl,
    backdropUrl = backdropUrl,
    genres = runCatching { entityJson.decodeFromString<List<String>>(genresJson) }.getOrDefault(emptyList()),
    cast = runCatching { entityJson.decodeFromString<List<String>>(castJson) }.getOrDefault(emptyList()),
    director = director,
    runtimeMinutes = runtimeMinutes,
    externalRating = externalRating,
    metadataProvider = metadataProvider,
    metadataLanguage = metadataLanguage,
    watchStatus = runCatching { WatchStatus.valueOf(watchStatus) }.getOrDefault(WatchStatus.WATCHLIST),
    personalRating = personalRating,
    isFavorite = isFavorite,
    reviewText = reviewText,
    watchedDateEpochDay = watchedDateEpochDay,
    currentSeason = currentSeason,
    currentEpisode = currentEpisode,
    totalSeasons = totalSeasons,
    totalEpisodes = totalEpisodes,
    seasonEpisodeCounts = runCatching {
        entityJson.decodeFromString<Map<String, Int>>(seasonEpisodeCountsJson)
            .mapNotNull { (k, v) -> k.toIntOrNull()?.let { it to v } }
            .toMap()
    }.getOrDefault(emptyMap()),
    addedAtEpochMillis = addedAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis,
)

fun MediaItem.toEntity(): MediaItemEntity = MediaItemEntity(
    id = id,
    tmdbId = tmdbId,
    mediaType = mediaType.name,
    title = title,
    originalTitle = originalTitle,
    year = year,
    overview = overview,
    posterUrl = posterUrl,
    backdropUrl = backdropUrl,
    genresJson = entityJson.encodeToString(genres),
    castJson = entityJson.encodeToString(cast),
    director = director,
    runtimeMinutes = runtimeMinutes,
    externalRating = externalRating,
    metadataProvider = metadataProvider,
    metadataLanguage = metadataLanguage,
    watchStatus = watchStatus.name,
    personalRating = personalRating,
    isFavorite = isFavorite,
    reviewText = reviewText,
    watchedDateEpochDay = watchedDateEpochDay,
    currentSeason = currentSeason,
    currentEpisode = currentEpisode,
    totalSeasons = totalSeasons,
    totalEpisodes = totalEpisodes,
    seasonEpisodeCountsJson = entityJson.encodeToString(seasonEpisodeCounts.mapKeys { it.key.toString() }),
    addedAtEpochMillis = addedAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis,
)

fun DiaryEntryEntity.toDomain(): DiaryEntry = DiaryEntry(
    id = id,
    mediaId = mediaId,
    watchedDateEpochDay = watchedDateEpochDay,
    rating = rating,
    isRewatch = isRewatch,
    isLiked = isLiked,
    note = note,
    createdAtEpochMillis = createdAtEpochMillis,
)

fun DiaryEntry.toEntity(): DiaryEntryEntity = DiaryEntryEntity(
    id = id,
    mediaId = mediaId,
    watchedDateEpochDay = watchedDateEpochDay,
    rating = rating,
    isRewatch = isRewatch,
    isLiked = isLiked,
    note = note,
    createdAtEpochMillis = createdAtEpochMillis,
)

fun encodeStringList(items: List<String>): String = entityJson.encodeToString(items)

fun encodeSeasonMap(map: Map<Int, Int>): String =
    entityJson.encodeToString(map.mapKeys { it.key.toString() })
