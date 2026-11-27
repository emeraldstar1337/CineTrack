package io.github.cinetrack.domain

import androidx.compose.runtime.Immutable

enum class MediaType {
    MOVIE,
    SERIES,
}

enum class WatchStatus {
    WATCHLIST,
    WATCHING,
    WATCHED,
    DROPPED,
}

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT,
}

enum class AppLanguage(val tag: String?) {
    SYSTEM(null),
    EN("en"),
    RU("ru"),
}

@Immutable
data class MediaItem(
    val id: String,
    val tmdbId: Int? = null,
    val mediaType: MediaType,
    val title: String,
    val originalTitle: String? = null,
    val year: Int? = null,
    val overview: String? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val genres: List<String> = emptyList(),
    val cast: List<String> = emptyList(),
    val director: String? = null,
    val runtimeMinutes: Int? = null,
    val externalRating: Double? = null,
    val metadataProvider: String = PROVIDER_CINEMETA,
    val metadataLanguage: String = "en",
    val watchStatus: WatchStatus,
    val personalRating: Float? = null,
    val isFavorite: Boolean = false,
    val reviewText: String? = null,
    val watchedDateEpochDay: Long? = null,
    val currentSeason: Int = 1,
    val currentEpisode: Int = 0,
    val totalSeasons: Int = 0,
    val totalEpisodes: Int = 0,
    val seasonEpisodeCounts: Map<Int, Int> = emptyMap(),
    val addedAtEpochMillis: Long = 0L,
    val updatedAtEpochMillis: Long = 0L,
) {
    companion object {
        const val PROVIDER_CINEMETA = "cinemeta"
        const val PROVIDER_TMDB = "tmdb"
    }
}

@Immutable
data class DiaryEntry(
    val id: Long = 0L,
    val mediaId: String,
    val watchedDateEpochDay: Long,
    val rating: Float? = null,
    val isRewatch: Boolean = false,
    val isLiked: Boolean = false,
    val note: String? = null,
    val createdAtEpochMillis: Long = 0L,
)

@Immutable
data class DiaryEntryWithMedia(
    val entry: DiaryEntry,
    val media: MediaItem,
)

@Immutable
data class RemoteCatalogItem(
    val id: String,
    val tmdbId: Int? = null,
    val mediaType: MediaType,
    val title: String,
    val year: Int? = null,
    val posterUrl: String? = null,
    val externalRating: Double? = null,
)

@Immutable
data class RemoteMediaDetail(
    val id: String,
    val tmdbId: Int? = null,
    val mediaType: MediaType,
    val title: String,
    val originalTitle: String? = null,
    val year: Int? = null,
    val overview: String? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val genres: List<String> = emptyList(),
    val cast: List<String> = emptyList(),
    val director: String? = null,
    val runtimeMinutes: Int? = null,
    val externalRating: Double? = null,
    val totalSeasons: Int = 0,
    val totalEpisodes: Int = 0,
    val seasonEpisodeCounts: Map<Int, Int> = emptyMap(),
    val metadataProvider: String = MediaItem.PROVIDER_CINEMETA,
    val metadataLanguage: String = "en",
)

@Immutable
data class UserPreferences(
    val displayName: String = "",
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dynamicColorEnabled: Boolean = true,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val tmdbApiKey: String = "",
    val recentSearches: List<String> = emptyList(),
)

@Immutable
data class RatingBucket(
    val rating: Float,
    val count: Int,
)

@Immutable
data class LibraryStats(
    val moviesWatched: Int,
    val seriesTracked: Int,
    val episodesWatched: Int,
    val favoritesCount: Int,
    val ratedCount: Int,
    val averageRating: Float?,
    val ratingDistribution: List<RatingBucket>,
)

@Immutable
data class EpisodeAdvanceResult(
    val newSeason: Int,
    val newEpisode: Int,
    val watchedEpisodesCount: Int,
    val rolledOverSeason: Boolean,
    val completedSeries: Boolean,
)
