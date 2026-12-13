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

enum class CatalogProvider {
    AUTO,
    KINOPOISK,
    TMDB,
    CINEMETA,
}

@Immutable
data class MediaItem(
    val id: String,
    val tmdbId: Int? = null,
    val kinopoiskId: Int? = null,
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
    val watchedEpisodes: Set<String> = emptySet(),
    val addedAtEpochMillis: Long = 0L,
    val updatedAtEpochMillis: Long = 0L,
) {
    companion object {
        const val PROVIDER_CINEMETA = "cinemeta"
        const val PROVIDER_TMDB = "tmdb"
        const val PROVIDER_KINOPOISK = "kinopoisk"
        const val PROVIDER_LETTERBOXD = "letterboxd"

        fun episodeKey(season: Int, episode: Int): String = "$season:$episode"

        fun parseEpisodeKey(key: String): Pair<Int, Int>? {
            val parts = key.split(':')
            if (parts.size != 2) return null
            val season = parts[0].toIntOrNull()?.takeIf { it > 0 } ?: return null
            val episode = parts[1].toIntOrNull()?.takeIf { it > 0 } ?: return null
            return season to episode
        }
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
    val tags: List<String> = emptyList(),
    val createdAtEpochMillis: Long = 0L,
)

@Immutable
data class DiaryEntryWithMedia(
    val entry: DiaryEntry,
    val media: MediaItem,
)

@Immutable
data class CustomList(
    val id: Long = 0L,
    val name: String,
    val description: String? = null,
    val isRanked: Boolean = false,
    val createdAtEpochMillis: Long = 0L,
    val updatedAtEpochMillis: Long = 0L,
)

@Immutable
data class CustomListWithItems(
    val list: CustomList,
    val items: List<MediaItem>,
)

@Immutable
data class CreditPerson(
    val name: String,
    val role: String? = null,
    val personId: Int? = null,
    val provider: String? = null,
)

@Immutable
data class EpisodeInfo(
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String? = null,
    val releaseDate: String? = null,
)

@Immutable
data class RemoteCatalogItem(
    val id: String,
    val tmdbId: Int? = null,
    val kinopoiskId: Int? = null,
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
    val kinopoiskId: Int? = null,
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
    val directorPeople: List<CreditPerson> = emptyList(),
    val castPeople: List<CreditPerson> = emptyList(),
    val runtimeMinutes: Int? = null,
    val externalRating: Double? = null,
    val totalSeasons: Int = 0,
    val totalEpisodes: Int = 0,
    val seasonEpisodeCounts: Map<Int, Int> = emptyMap(),
    val episodesBySeason: Map<Int, List<EpisodeInfo>> = emptyMap(),
    val similarItems: List<RemoteCatalogItem> = emptyList(),
    val metadataProvider: String = MediaItem.PROVIDER_CINEMETA,
    val metadataLanguage: String = "en",
)

@Immutable
data class UserPreferences(
    val displayName: String = "",
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dynamicColorEnabled: Boolean = true,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val catalogProvider: CatalogProvider = CatalogProvider.AUTO,
    val kinopoiskApiKey: String = "",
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
data class NamedStatCount(
    val name: String,
    val count: Int,
)

@Immutable
data class MonthlyWatchCount(
    val month: Int,
    val count: Int,
)

@Immutable
data class ExtendedStats(
    val selectedYear: Int?,
    val availableYears: List<Int>,
    val totalTitlesWatched: Int,
    val moviesWatched: Int,
    val seriesTracked: Int,
    val episodesWatched: Int,
    val totalWatchMinutes: Long,
    val averageRating: Float?,
    val ratedCount: Int,
    val rewatchesCount: Int,
    val monthlyWatches: List<MonthlyWatchCount>,
    val topGenres: List<NamedStatCount>,
    val topDirectors: List<NamedStatCount>,
    val topActors: List<NamedStatCount>,
    val topDecades: List<NamedStatCount>,
)

@Immutable
data class EpisodeAdvanceResult(
    val newSeason: Int,
    val newEpisode: Int,
    val watchedEpisodesCount: Int,
    val rolledOverSeason: Boolean,
    val completedSeries: Boolean,
)
