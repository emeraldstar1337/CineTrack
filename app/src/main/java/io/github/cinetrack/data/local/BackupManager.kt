package io.github.cinetrack.data.local

import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.WatchStatus
import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class BackupManager(
    private val mediaItemDao: MediaItemDao,
    private val diaryEntryDao: DiaryEntryDao,
    private val nowIso: () -> String = { Instant.now().toString() },
    private val inTransaction: suspend (suspend () -> Unit) -> Unit = { it() },
) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportJson(profileName: String): String {
        val items = mediaItemDao.getAll().map { it.toDomain().toBackup() }
        val diary = diaryEntryDao.getAll().map { entity ->
            BackupDiaryEntry(
                mediaId = entity.mediaId,
                watchedDateEpochDay = entity.watchedDateEpochDay,
                rating = entity.rating,
                isRewatch = entity.isRewatch,
                isLiked = entity.isLiked,
                note = entity.note,
                createdAtEpochMillis = entity.createdAtEpochMillis,
            )
        }
        val payload = CineTrackBackup(
            schemaVersion = CineTrackBackup.CURRENT_SCHEMA_VERSION,
            app = CineTrackBackup.APP_IDENTIFIER,
            exportedAt = nowIso(),
            profileName = profileName.trim(),
            items = items,
            diaryEntries = diary,
        )
        return json.encodeToString(payload)
    }

    fun parseAndValidate(jsonText: String): BackupParseResult {
        if (jsonText.isBlank()) {
            return BackupParseResult.Failure(BackupErrorReason.EMPTY_INPUT)
        }
        val backup = runCatching { json.decodeFromString<CineTrackBackup>(jsonText) }
            .getOrElse { return BackupParseResult.Failure(BackupErrorReason.INVALID_JSON) }

        if (backup.app != CineTrackBackup.APP_IDENTIFIER) {
            return BackupParseResult.Failure(BackupErrorReason.UNKNOWN_APP)
        }
        if (backup.schemaVersion != CineTrackBackup.CURRENT_SCHEMA_VERSION) {
            return BackupParseResult.Failure(BackupErrorReason.UNSUPPORTED_SCHEMA_VERSION)
        }

        val minEpochDay = LocalDate.of(1880, 1, 1).toEpochDay()
        val maxEpochDay = LocalDate.of(2200, 12, 31).toEpochDay()

        val itemIds = HashSet<String>(backup.items.size)
        for (item in backup.items) {
            if (item.id.isBlank() || item.title.isBlank()) {
                return BackupParseResult.Failure(BackupErrorReason.INVALID_ITEMS)
            }
            if (runCatching { MediaType.valueOf(item.mediaType) }.isFailure) {
                return BackupParseResult.Failure(BackupErrorReason.INVALID_ITEMS)
            }
            if (runCatching { WatchStatus.valueOf(item.watchStatus) }.isFailure) {
                return BackupParseResult.Failure(BackupErrorReason.INVALID_ITEMS)
            }
            val rating = item.personalRating
            if (rating != null && (rating.isNaN() || rating < 0.5f || rating > 5.0f)) {
                return BackupParseResult.Failure(BackupErrorReason.INVALID_ITEMS)
            }
            val watchedDay = item.watchedDateEpochDay
            if (watchedDay != null && watchedDay !in minEpochDay..maxEpochDay) {
                return BackupParseResult.Failure(BackupErrorReason.INVALID_ITEMS)
            }
            if (item.currentSeason < 1 || item.currentEpisode < 0 || item.totalSeasons < 0 || item.totalEpisodes < 0) {
                return BackupParseResult.Failure(BackupErrorReason.INVALID_ITEMS)
            }
            itemIds.add(item.id)
        }

        for (entry in backup.diaryEntries) {
            if (entry.mediaId !in itemIds) {
                return BackupParseResult.Failure(BackupErrorReason.ORPHAN_DIARY_ENTRIES)
            }
            if (entry.watchedDateEpochDay !in minEpochDay..maxEpochDay) {
                return BackupParseResult.Failure(BackupErrorReason.INVALID_ITEMS)
            }
            val r = entry.rating
            if (r != null && (r.isNaN() || r < 0.5f || r > 5.0f)) {
                return BackupParseResult.Failure(BackupErrorReason.INVALID_ITEMS)
            }
        }

        return BackupParseResult.Success(backup)
    }

    suspend fun importBackup(backup: CineTrackBackup, mode: ImportMode): ImportSummary {
        var summary = ImportSummary(0, 0, 0)
        inTransaction {
            if (mode == ImportMode.REPLACE_ALL) {
                diaryEntryDao.deleteAll()
                mediaItemDao.deleteAll()
                val entities = backup.items.map { it.toDomain().toEntity() }
                mediaItemDao.upsertAll(entities)
                val diaryEntities = backup.diaryEntries.map { entry ->
                    DiaryEntryEntity(
                        mediaId = entry.mediaId,
                        watchedDateEpochDay = entry.watchedDateEpochDay,
                        rating = entry.rating,
                        isRewatch = entry.isRewatch,
                        isLiked = entry.isLiked,
                        note = entry.note,
                        createdAtEpochMillis = entry.createdAtEpochMillis,
                    )
                }
                diaryEntryDao.insertAll(diaryEntities)
                summary = ImportSummary(
                    importedItems = entities.size,
                    importedDiaryEntries = diaryEntities.size,
                    skippedOlderItems = 0,
                )
            } else {
                // MERGE mode: keep newer updatedAtEpochMillis, deduplicate diary entries
                val existingById = mediaItemDao.getAll().associateBy { it.id }
                val toUpsert = mutableListOf<MediaItemEntity>()
                var skippedOlder = 0

                for (backupItem in backup.items) {
                    val current = existingById[backupItem.id]
                    if (current != null && current.updatedAtEpochMillis >= backupItem.updatedAtEpochMillis) {
                        skippedOlder++
                    } else {
                        toUpsert.add(backupItem.toDomain().toEntity())
                    }
                }
                if (toUpsert.isNotEmpty()) {
                    mediaItemDao.upsertAll(toUpsert)
                }

                val existingKeys = diaryEntryDao.getAll()
                    .map { Triple(it.mediaId, it.watchedDateEpochDay, it.createdAtEpochMillis) }
                    .toHashSet()
                val newDiaryEntries = backup.diaryEntries
                    .filter { entry ->
                        Triple(entry.mediaId, entry.watchedDateEpochDay, entry.createdAtEpochMillis) !in existingKeys
                    }
                    .map { entry ->
                        DiaryEntryEntity(
                            mediaId = entry.mediaId,
                            watchedDateEpochDay = entry.watchedDateEpochDay,
                            rating = entry.rating,
                            isRewatch = entry.isRewatch,
                            isLiked = entry.isLiked,
                            note = entry.note,
                            createdAtEpochMillis = entry.createdAtEpochMillis,
                        )
                    }
                if (newDiaryEntries.isNotEmpty()) {
                    diaryEntryDao.insertAll(newDiaryEntries)
                }

                summary = ImportSummary(
                    importedItems = toUpsert.size,
                    importedDiaryEntries = newDiaryEntries.size,
                    skippedOlderItems = skippedOlder,
                )
            }
        }
        return summary
    }

    private fun MediaItem.toBackup(): BackupMediaItem = BackupMediaItem(
        id = id,
        tmdbId = tmdbId,
        mediaType = mediaType.name,
        title = title,
        originalTitle = originalTitle,
        year = year,
        overview = overview,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        genres = genres,
        cast = cast,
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
        seasonEpisodeCounts = seasonEpisodeCounts,
        addedAtEpochMillis = addedAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
    )

    private fun BackupMediaItem.toDomain(): MediaItem = MediaItem(
        id = id,
        tmdbId = tmdbId,
        mediaType = MediaType.valueOf(mediaType),
        title = title,
        originalTitle = originalTitle,
        year = year,
        overview = overview,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        genres = genres,
        cast = cast,
        director = director,
        runtimeMinutes = runtimeMinutes,
        externalRating = externalRating,
        metadataProvider = metadataProvider,
        metadataLanguage = metadataLanguage,
        watchStatus = WatchStatus.valueOf(watchStatus),
        personalRating = personalRating,
        isFavorite = isFavorite,
        reviewText = reviewText,
        watchedDateEpochDay = watchedDateEpochDay,
        currentSeason = currentSeason,
        currentEpisode = currentEpisode,
        totalSeasons = totalSeasons,
        totalEpisodes = totalEpisodes,
        seasonEpisodeCounts = seasonEpisodeCounts,
        addedAtEpochMillis = addedAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
    )
}
