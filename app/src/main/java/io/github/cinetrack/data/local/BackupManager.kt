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
    private val customListDao: CustomListDao? = null,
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
            val domain = entity.toDomain()
            BackupDiaryEntry(
                mediaId = domain.mediaId,
                watchedDateEpochDay = domain.watchedDateEpochDay,
                rating = domain.rating,
                isRewatch = domain.isRewatch,
                isLiked = domain.isLiked,
                note = domain.note,
                tags = domain.tags,
                createdAtEpochMillis = domain.createdAtEpochMillis,
            )
        }
        val lists = customListDao?.let { dao ->
            val listItemsByList = dao.getAllListItems().groupBy { it.listId }
            dao.getAllLists().map { list ->
                BackupCustomList(
                    name = list.name,
                    description = list.description,
                    isRanked = list.isRanked,
                    createdAtEpochMillis = list.createdAtEpochMillis,
                    updatedAtEpochMillis = list.updatedAtEpochMillis,
                    mediaIds = listItemsByList[list.id]
                        .orEmpty()
                        .sortedBy { it.position }
                        .map { it.mediaId },
                )
            }
        }.orEmpty()

        val payload = CineTrackBackup(
            schemaVersion = CineTrackBackup.CURRENT_SCHEMA_VERSION,
            app = CineTrackBackup.APP_IDENTIFIER,
            exportedAt = nowIso(),
            profileName = profileName.trim(),
            items = items,
            diaryEntries = diary,
            customLists = lists,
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
        if (backup.schemaVersion !in 1..CineTrackBackup.CURRENT_SCHEMA_VERSION) {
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

        for (list in backup.customLists) {
            if (list.name.isBlank()) {
                return BackupParseResult.Failure(BackupErrorReason.INVALID_ITEMS)
            }
        }

        return BackupParseResult.Success(backup)
    }

    suspend fun importBackup(backup: CineTrackBackup, mode: ImportMode): ImportSummary {
        var summary = ImportSummary(0, 0, 0, 0)
        inTransaction {
            if (mode == ImportMode.REPLACE_ALL) {
                customListDao?.deleteAllListItems()
                customListDao?.deleteAllLists()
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
                        tagsJson = encodeStringList(entry.tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()),
                        createdAtEpochMillis = entry.createdAtEpochMillis,
                    )
                }
                diaryEntryDao.insertAll(diaryEntities)

                val validIds = entities.map { it.id }.toHashSet()
                var importedLists = 0
                if (customListDao != null) {
                    for (backupList in backup.customLists) {
                        val listId = customListDao.insertList(
                            CustomListEntity(
                                name = backupList.name.trim(),
                                description = backupList.description?.trim()?.takeIf { it.isNotEmpty() },
                                isRanked = backupList.isRanked,
                                createdAtEpochMillis = backupList.createdAtEpochMillis,
                                updatedAtEpochMillis = backupList.updatedAtEpochMillis,
                            ),
                        )
                        val listItems = backupList.mediaIds
                            .distinct()
                            .filter { it in validIds }
                            .mapIndexed { idx, mediaId ->
                                CustomListItemEntity(
                                    listId = listId,
                                    mediaId = mediaId,
                                    position = idx,
                                    addedAtEpochMillis = backupList.updatedAtEpochMillis,
                                )
                            }
                        if (listItems.isNotEmpty()) {
                            customListDao.upsertListItems(listItems)
                        }
                        importedLists++
                    }
                }

                summary = ImportSummary(
                    importedItems = entities.size,
                    importedDiaryEntries = diaryEntities.size,
                    skippedOlderItems = 0,
                    importedLists = importedLists,
                )
            } else {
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
                            tagsJson = encodeStringList(entry.tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()),
                            createdAtEpochMillis = entry.createdAtEpochMillis,
                        )
                    }
                if (newDiaryEntries.isNotEmpty()) {
                    diaryEntryDao.insertAll(newDiaryEntries)
                }

                var importedLists = 0
                if (customListDao != null && backup.customLists.isNotEmpty()) {
                    val allKnownMediaIds = mediaItemDao.getAll().map { it.id }.toHashSet()
                    val existingListsByName = customListDao.getAllLists()
                        .associateBy { it.name.trim().lowercase() }
                    for (backupList in backup.customLists) {
                        val cleanedName = backupList.name.trim()
                        val existingList = existingListsByName[cleanedName.lowercase()]
                        val targetListId = if (existingList != null) {
                            existingList.id
                        } else {
                            importedLists++
                            customListDao.insertList(
                                CustomListEntity(
                                    name = cleanedName,
                                    description = backupList.description?.trim()?.takeIf { it.isNotEmpty() },
                                    isRanked = backupList.isRanked,
                                    createdAtEpochMillis = backupList.createdAtEpochMillis,
                                    updatedAtEpochMillis = backupList.updatedAtEpochMillis,
                                ),
                            )
                        }
                        val existingItems = customListDao.getItemsForList(targetListId)
                        val existingMediaIds = existingItems.map { it.mediaId }.toHashSet()
                        var nextPos = (existingItems.maxOfOrNull { it.position } ?: -1) + 1
                        val newItems = backupList.mediaIds
                            .distinct()
                            .filter { it in allKnownMediaIds && it !in existingMediaIds }
                            .map { mediaId ->
                                CustomListItemEntity(
                                    listId = targetListId,
                                    mediaId = mediaId,
                                    position = nextPos++,
                                    addedAtEpochMillis = backupList.updatedAtEpochMillis,
                                )
                            }
                        if (newItems.isNotEmpty()) {
                            customListDao.upsertListItems(newItems)
                        }
                    }
                }

                summary = ImportSummary(
                    importedItems = toUpsert.size,
                    importedDiaryEntries = newDiaryEntries.size,
                    skippedOlderItems = skippedOlder,
                    importedLists = importedLists,
                )
            }
        }
        return summary
    }

    private fun MediaItem.toBackup(): BackupMediaItem = BackupMediaItem(
        id = id,
        tmdbId = tmdbId,
        kinopoiskId = kinopoiskId,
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
        watchedEpisodes = watchedEpisodes.sorted(),
        addedAtEpochMillis = addedAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
    )

    private fun BackupMediaItem.toDomain(): MediaItem = MediaItem(
        id = id,
        tmdbId = tmdbId,
        kinopoiskId = kinopoiskId,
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
        watchedEpisodes = watchedEpisodes.toSet(),
        addedAtEpochMillis = addedAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
    )
}
