package io.github.cinetrack.data.local

import kotlinx.serialization.Serializable

@Serializable
data class CineTrackBackup(
    val schemaVersion: Int = -1,
    val app: String = "",
    val exportedAt: String = "",
    val profileName: String = "",
    val items: List<BackupMediaItem> = emptyList(),
    val diaryEntries: List<BackupDiaryEntry> = emptyList(),
    val customLists: List<BackupCustomList> = emptyList(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
        const val APP_IDENTIFIER = "CineTrack"
    }
}

@Serializable
data class BackupMediaItem(
    val id: String,
    val tmdbId: Int? = null,
    val kinopoiskId: Int? = null,
    val mediaType: String,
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
    val metadataProvider: String = "cinemeta",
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
    val seasonEpisodeCounts: Map<Int, Int> = emptyMap(),
    val watchedEpisodes: List<String> = emptyList(),
    val addedAtEpochMillis: Long = 0L,
    val updatedAtEpochMillis: Long = 0L,
)

@Serializable
data class BackupDiaryEntry(
    val mediaId: String,
    val watchedDateEpochDay: Long,
    val rating: Float? = null,
    val isRewatch: Boolean = false,
    val isLiked: Boolean = false,
    val note: String? = null,
    val tags: List<String> = emptyList(),
    val createdAtEpochMillis: Long = 0L,
)

@Serializable
data class BackupCustomList(
    val name: String,
    val description: String? = null,
    val isRanked: Boolean = false,
    val createdAtEpochMillis: Long = 0L,
    val updatedAtEpochMillis: Long = 0L,
    val mediaIds: List<String> = emptyList(),
)

enum class ImportMode {
    MERGE,
    REPLACE_ALL,
}

enum class BackupErrorReason {
    EMPTY_INPUT,
    INVALID_JSON,
    UNKNOWN_APP,
    UNSUPPORTED_SCHEMA_VERSION,
    INVALID_ITEMS,
    ORPHAN_DIARY_ENTRIES,
}

sealed interface BackupParseResult {
    data class Success(val backup: CineTrackBackup) : BackupParseResult
    data class Failure(val reason: BackupErrorReason) : BackupParseResult
}

data class ImportSummary(
    val importedItems: Int,
    val importedDiaryEntries: Int,
    val skippedOlderItems: Int,
    val importedLists: Int = 0,
)
