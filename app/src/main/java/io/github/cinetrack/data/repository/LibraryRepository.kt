package io.github.cinetrack.data.repository

import io.github.cinetrack.data.local.CustomListDao
import io.github.cinetrack.data.local.CustomListEntity
import io.github.cinetrack.data.local.CustomListItemEntity
import io.github.cinetrack.data.local.DiaryEntryDao
import io.github.cinetrack.data.local.DiaryEntryEntity
import io.github.cinetrack.data.local.MediaItemDao
import io.github.cinetrack.data.local.encodeSeasonMap
import io.github.cinetrack.data.local.encodeStringList
import io.github.cinetrack.data.local.toDomain
import io.github.cinetrack.data.local.toEntity
import io.github.cinetrack.domain.CustomList
import io.github.cinetrack.domain.CustomListWithItems
import io.github.cinetrack.domain.DiaryEntry
import io.github.cinetrack.domain.DiaryEntryWithMedia
import io.github.cinetrack.domain.EpisodeAdvanceResult
import io.github.cinetrack.domain.EpisodeProgressCalculator
import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.RemoteMediaDetail
import io.github.cinetrack.domain.WatchStatus
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

data class SeriesProgressUpdateResult(
    val previousSnapshot: MediaItem,
    val updatedItem: MediaItem,
    val advanceResult: EpisodeAdvanceResult,
    val createdDiaryEntryId: Long? = null,
)

data class RemovedItemSnapshot(
    val item: MediaItem,
    val diaryEntries: List<DiaryEntry>,
)

class LibraryRepository(
    private val mediaItemDao: MediaItemDao,
    private val diaryEntryDao: DiaryEntryDao,
    private val customListDao: CustomListDao? = null,
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
    private val todayEpochDay: () -> Long = { LocalDate.now().toEpochDay() },
) {

    fun observeAllItems(): Flow<List<MediaItem>> =
        mediaItemDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    fun observeItem(id: String): Flow<MediaItem?> =
        mediaItemDao.observeById(id).map { it?.toDomain() }

    suspend fun getItem(id: String): MediaItem? = mediaItemDao.getById(id)?.toDomain()

    suspend fun findByTmdbId(tmdbId: Int, mediaType: MediaType): MediaItem? =
        mediaItemDao.getByTmdbId(tmdbId, mediaType.name)?.toDomain()

    suspend fun findByKinopoiskId(kinopoiskId: Int, mediaType: MediaType): MediaItem? =
        mediaItemDao.getByKinopoiskId(kinopoiskId, mediaType.name)?.toDomain()

    fun observeDiaryEntriesForMedia(mediaId: String): Flow<List<DiaryEntry>> =
        diaryEntryDao.observeByMediaId(mediaId).map { list -> list.map { it.toDomain() } }

    fun observeAllDiaryEntries(): Flow<List<DiaryEntry>> =
        diaryEntryDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeAllDiaryWithMedia(): Flow<List<DiaryEntryWithMedia>> =
        combine(
            diaryEntryDao.observeAll(),
            mediaItemDao.observeAll(),
        ) { entries, mediaList ->
            val byId = mediaList.associateBy({ it.id }, { it.toDomain() })
            entries.mapNotNull { entry ->
                val media = byId[entry.mediaId] ?: return@mapNotNull null
                DiaryEntryWithMedia(entry = entry.toDomain(), media = media)
            }
        }

    fun observeListsWithItems(): Flow<List<CustomListWithItems>> {
        val dao = customListDao ?: return flowOf(emptyList())
        return combine(
            dao.observeAllLists(),
            dao.observeAllListItems(),
            mediaItemDao.observeAll(),
        ) { lists, listItems, mediaEntities ->
            val mediaById = mediaEntities.associateBy({ it.id }, { it.toDomain() })
            val itemsByList = listItems.groupBy { it.listId }
            lists.map { listEntity ->
                val orderedItems = itemsByList[listEntity.id]
                    .orEmpty()
                    .sortedBy { it.position }
                    .mapNotNull { mediaById[it.mediaId] }
                CustomListWithItems(
                    list = listEntity.toDomain(),
                    items = orderedItems,
                )
            }
        }
    }

    fun observeListWithItems(listId: Long): Flow<CustomListWithItems?> {
        val dao = customListDao ?: return flowOf(null)
        return combine(
            dao.observeListById(listId),
            dao.observeItemsForList(listId),
            mediaItemDao.observeAll(),
        ) { listEntity, listItems, mediaEntities ->
            if (listEntity == null) return@combine null
            val mediaById = mediaEntities.associateBy({ it.id }, { it.toDomain() })
            val orderedItems = listItems
                .sortedBy { it.position }
                .mapNotNull { mediaById[it.mediaId] }
            CustomListWithItems(
                list = listEntity.toDomain(),
                items = orderedItems,
            )
        }
    }

    fun observeListIdsForMedia(mediaId: String): Flow<Set<Long>> {
        val dao = customListDao ?: return flowOf(emptySet())
        return dao.observeListIdsForMedia(mediaId).map { it.toSet() }
    }

    suspend fun createList(
        name: String,
        description: String? = null,
        isRanked: Boolean = false,
    ): CustomList? {
        val dao = customListDao ?: return null
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return null
        val now = nowMillis()
        val entity = CustomListEntity(
            name = cleanName,
            description = description?.trim()?.takeIf { it.isNotEmpty() },
            isRanked = isRanked,
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now,
        )
        val id = dao.insertList(entity)
        return entity.copy(id = id).toDomain()
    }

    suspend fun updateList(
        listId: Long,
        name: String,
        description: String?,
        isRanked: Boolean,
    ): CustomList? {
        val dao = customListDao ?: return null
        val existing = dao.getListById(listId) ?: return null
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return null
        val updated = existing.copy(
            name = cleanName,
            description = description?.trim()?.takeIf { it.isNotEmpty() },
            isRanked = isRanked,
            updatedAtEpochMillis = nowMillis(),
        )
        dao.updateList(updated)
        return updated.toDomain()
    }

    suspend fun deleteList(listId: Long) {
        customListDao?.deleteListById(listId)
    }

    suspend fun toggleItemInList(
        listId: Long,
        detail: RemoteMediaDetail,
    ): Boolean {
        val dao = customListDao ?: return false
        val listEntity = dao.getListById(listId) ?: return false
        val now = nowMillis()
        val existingMedia = resolveExisting(detail)
        val targetMedia = existingMedia ?: detail.toNewMediaItem(status = WatchStatus.WATCHLIST, now = now).also {
            mediaItemDao.upsert(it.toEntity())
        }

        val currentItems = dao.getItemsForList(listId)
        val alreadyInList = currentItems.any { it.mediaId == targetMedia.id }
        if (alreadyInList) {
            dao.deleteListItem(listId, targetMedia.id)
            reindexListItems(dao, listId)
            dao.updateList(listEntity.copy(updatedAtEpochMillis = now))
            return false
        } else {
            val nextPosition = (currentItems.maxOfOrNull { it.position } ?: -1) + 1
            dao.upsertListItem(
                CustomListItemEntity(
                    listId = listId,
                    mediaId = targetMedia.id,
                    position = nextPosition,
                    addedAtEpochMillis = now,
                ),
            )
            dao.updateList(listEntity.copy(updatedAtEpochMillis = now))
            return true
        }
    }

    suspend fun removeItemFromList(listId: Long, mediaId: String) {
        val dao = customListDao ?: return
        val listEntity = dao.getListById(listId) ?: return
        dao.deleteListItem(listId, mediaId)
        reindexListItems(dao, listId)
        dao.updateList(listEntity.copy(updatedAtEpochMillis = nowMillis()))
    }

    suspend fun moveListItem(listId: Long, mediaId: String, moveUp: Boolean) {
        val dao = customListDao ?: return
        val listEntity = dao.getListById(listId) ?: return
        val items = dao.getItemsForList(listId).sortedBy { it.position }.toMutableList()
        val index = items.indexOfFirst { it.mediaId == mediaId }
        if (index < 0) return
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex !in items.indices) return

        val moved = items.removeAt(index)
        items.add(targetIndex, moved)
        val updated = items.mapIndexed { idx, item -> item.copy(position = idx) }
        dao.upsertListItems(updated)
        dao.updateList(listEntity.copy(updatedAtEpochMillis = nowMillis()))
    }

    private suspend fun reindexListItems(dao: CustomListDao, listId: Long) {
        val remaining = dao.getItemsForList(listId).sortedBy { it.position }
        val reindexed = remaining.mapIndexed { idx, item -> item.copy(position = idx) }
        if (reindexed.isNotEmpty()) {
            dao.upsertListItems(reindexed)
        }
    }

    suspend fun setWatchStatus(detail: RemoteMediaDetail, status: WatchStatus): MediaItem {
        val now = nowMillis()
        val existing = resolveExisting(detail)
        val today = todayEpochDay()
        val existingEntries = existing?.let { diaryEntryDao.getByMediaId(it.id) }.orEmpty()

        val base = existing ?: detail.toNewMediaItem(status = status, now = now)
        val shouldMarkCompleteEpisodes =
            status == WatchStatus.WATCHED && base.mediaType == MediaType.SERIES && base.totalEpisodes > 0 &&
                (existing == null || base.watchStatus != WatchStatus.WATCHED)
        val finalSeason = if (shouldMarkCompleteEpisodes) {
            base.seasonEpisodeCounts.keys.filter { it > 0 }.maxOrNull() ?: max(1, base.totalSeasons)
        } else {
            base.currentSeason
        }
        val finalEpisode = if (shouldMarkCompleteEpisodes) {
            base.seasonEpisodeCounts[finalSeason] ?: base.totalEpisodes
        } else {
            base.currentEpisode
        }
        val finalWatchedEpisodes = if (shouldMarkCompleteEpisodes && base.watchedEpisodes.isNotEmpty() && base.seasonEpisodeCounts.isNotEmpty()) {
            EpisodeProgressCalculator.allEpisodeKeys(base.seasonEpisodeCounts)
        } else {
            base.watchedEpisodes
        }

        val updated = base.copy(
            watchStatus = status,
            watchedDateEpochDay = if (status == WatchStatus.WATCHED && base.watchedDateEpochDay == null) today else base.watchedDateEpochDay,
            currentSeason = finalSeason,
            currentEpisode = finalEpisode,
            watchedEpisodes = finalWatchedEpisodes,
            updatedAtEpochMillis = now,
        )
        mediaItemDao.upsert(updated.toEntity())

        if (status == WatchStatus.WATCHED && existingEntries.isEmpty()) {
            diaryEntryDao.insert(
                DiaryEntryEntity(
                    mediaId = updated.id,
                    watchedDateEpochDay = updated.watchedDateEpochDay ?: today,
                    rating = updated.personalRating,
                    isRewatch = false,
                    isLiked = updated.isFavorite,
                    note = updated.reviewText,
                    createdAtEpochMillis = now,
                ),
            )
        }
        return updated
    }

    suspend fun setPersonalRating(detail: RemoteMediaDetail, rating: Float?): MediaItem {
        val snapped = snapHalfStar(rating)
        val now = nowMillis()
        val today = todayEpochDay()
        val existing = resolveExisting(detail)

        if (existing == null) {
            val autoStatus = if (detail.mediaType == MediaType.MOVIE) WatchStatus.WATCHED else WatchStatus.WATCHING
            val created = detail.toNewMediaItem(status = autoStatus, now = now).copy(
                personalRating = snapped,
                watchedDateEpochDay = if (autoStatus == WatchStatus.WATCHED) today else null,
            )
            mediaItemDao.upsert(created.toEntity())
            if (autoStatus == WatchStatus.WATCHED) {
                diaryEntryDao.insert(
                    DiaryEntryEntity(
                        mediaId = created.id,
                        watchedDateEpochDay = today,
                        rating = snapped,
                        isRewatch = false,
                        isLiked = false,
                        note = null,
                        createdAtEpochMillis = now,
                    ),
                )
            }
            return created
        }

        val updated = existing.copy(
            personalRating = snapped,
            updatedAtEpochMillis = now,
        )
        mediaItemDao.upsert(updated.toEntity())

        val latestEntry = diaryEntryDao.getByMediaId(existing.id).firstOrNull()
        if (latestEntry != null) {
            diaryEntryDao.update(latestEntry.copy(rating = snapped))
        }
        return updated
    }

    suspend fun toggleFavorite(detail: RemoteMediaDetail): MediaItem {
        val now = nowMillis()
        val today = todayEpochDay()
        val existing = resolveExisting(detail)

        if (existing == null) {
            val autoStatus = if (detail.mediaType == MediaType.MOVIE) WatchStatus.WATCHED else WatchStatus.WATCHING
            val created = detail.toNewMediaItem(status = autoStatus, now = now).copy(
                isFavorite = true,
                watchedDateEpochDay = if (autoStatus == WatchStatus.WATCHED) today else null,
            )
            mediaItemDao.upsert(created.toEntity())
            if (autoStatus == WatchStatus.WATCHED) {
                diaryEntryDao.insert(
                    DiaryEntryEntity(
                        mediaId = created.id,
                        watchedDateEpochDay = today,
                        rating = null,
                        isRewatch = false,
                        isLiked = true,
                        note = null,
                        createdAtEpochMillis = now,
                    ),
                )
            }
            return created
        }

        val updated = existing.copy(
            isFavorite = !existing.isFavorite,
            updatedAtEpochMillis = now,
        )
        mediaItemDao.upsert(updated.toEntity())

        val latestEntry = diaryEntryDao.getByMediaId(existing.id).firstOrNull()
        if (latestEntry != null) {
            diaryEntryDao.update(latestEntry.copy(isLiked = updated.isFavorite))
        }
        return updated
    }

    suspend fun saveLog(
        detail: RemoteMediaDetail,
        entryId: Long?,
        watchedDateEpochDay: Long,
        rating: Float?,
        isRewatch: Boolean,
        isLiked: Boolean,
        note: String?,
        tags: List<String> = emptyList(),
    ): MediaItem {
        val now = nowMillis()
        val snapped = snapHalfStar(rating)
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
        val cleanTags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val existing = resolveExisting(detail)

        val base = existing ?: detail.toNewMediaItem(
            status = if (detail.mediaType == MediaType.MOVIE) WatchStatus.WATCHED else WatchStatus.WATCHING,
            now = now,
        )
        if (existing == null) {
            mediaItemDao.upsert(base.toEntity())
        }

        val existingEntry = entryId?.let { diaryEntryDao.getById(it) }
        if (existingEntry != null) {
            diaryEntryDao.update(
                existingEntry.copy(
                    watchedDateEpochDay = watchedDateEpochDay,
                    rating = snapped,
                    isRewatch = isRewatch,
                    isLiked = isLiked,
                    note = cleanNote,
                    tagsJson = encodeStringList(cleanTags),
                ),
            )
        } else {
            diaryEntryDao.insert(
                DiaryEntryEntity(
                    mediaId = base.id,
                    watchedDateEpochDay = watchedDateEpochDay,
                    rating = snapped,
                    isRewatch = isRewatch,
                    isLiked = isLiked,
                    note = cleanNote,
                    tagsJson = encodeStringList(cleanTags),
                    createdAtEpochMillis = now,
                ),
            )
        }

        return resyncMediaFromDiary(
            mediaId = base.id,
            fallbackRating = snapped,
            fallbackFavorite = isLiked,
            overrideStatus = if (base.mediaType == MediaType.MOVIE && base.watchStatus == WatchStatus.WATCHLIST) {
                WatchStatus.WATCHED
            } else {
                base.watchStatus
            },
            now = now,
        ) ?: base
    }

    suspend fun deleteDiaryEntry(entryId: Long, mediaId: String) {
        val existing = mediaItemDao.getById(mediaId)?.toDomain() ?: return
        diaryEntryDao.deleteById(entryId)
        val remaining = diaryEntryDao.getByMediaId(mediaId)
        val latest = remaining.firstOrNull()
        val updated = existing.copy(
            watchedDateEpochDay = latest?.watchedDateEpochDay,
            reviewText = latest?.note,
            updatedAtEpochMillis = nowMillis(),
        )
        mediaItemDao.upsert(updated.toEntity())
    }

    suspend fun updateSeriesProgress(
        mediaId: String,
        season: Int,
        episode: Int,
    ): SeriesProgressUpdateResult? {
        val existing = mediaItemDao.getById(mediaId)?.toDomain() ?: return null
        val safeSeason = max(1, season)
        val safeEpisode = max(0, episode)
        val watchedCount = EpisodeProgressCalculator.watchedEpisodesCount(
            currentSeason = safeSeason,
            currentEpisode = safeEpisode,
            seasonEpisodeCounts = existing.seasonEpisodeCounts,
        )
        val completed = existing.totalEpisodes > 0 && watchedCount >= existing.totalEpisodes
        val now = nowMillis()
        val today = todayEpochDay()
        val nextStatus = when {
            completed -> WatchStatus.WATCHED
            safeEpisode > 0 || safeSeason > 1 -> WatchStatus.WATCHING
            else -> existing.watchStatus
        }

        val updated = existing.copy(
            currentSeason = safeSeason,
            currentEpisode = safeEpisode,
            watchedEpisodes = emptySet(),
            watchStatus = nextStatus,
            watchedDateEpochDay = if (completed && existing.watchedDateEpochDay == null) today else existing.watchedDateEpochDay,
            updatedAtEpochMillis = now,
        )
        mediaItemDao.upsert(updated.toEntity())

        var createdDiaryId: Long? = null
        if (completed && existing.watchStatus != WatchStatus.WATCHED && diaryEntryDao.getByMediaId(mediaId).isEmpty()) {
            createdDiaryId = diaryEntryDao.insert(
                DiaryEntryEntity(
                    mediaId = mediaId,
                    watchedDateEpochDay = today,
                    rating = updated.personalRating,
                    isRewatch = false,
                    isLiked = updated.isFavorite,
                    note = updated.reviewText,
                    createdAtEpochMillis = now,
                ),
            )
        }

        return SeriesProgressUpdateResult(
            previousSnapshot = existing,
            updatedItem = updated,
            advanceResult = EpisodeAdvanceResult(
                newSeason = safeSeason,
                newEpisode = safeEpisode,
                watchedEpisodesCount = watchedCount,
                rolledOverSeason = safeSeason > existing.currentSeason,
                completedSeries = completed,
            ),
            createdDiaryEntryId = createdDiaryId,
        )
    }

    suspend fun toggleEpisodeWatched(
        detail: RemoteMediaDetail,
        season: Int,
        episode: Int,
    ): SeriesProgressUpdateResult? {
        val now = nowMillis()
        val existing = resolveExisting(detail) ?: detail.toNewMediaItem(
            status = WatchStatus.WATCHING,
            now = now,
        ).also { mediaItemDao.upsert(it.toEntity()) }

        val currentKeys = EpisodeProgressCalculator.effectiveWatchedEpisodeKeys(existing).toMutableSet()
        val key = MediaItem.episodeKey(season, episode)
        if (!currentKeys.add(key)) {
            currentKeys.remove(key)
        }
        return applyWatchedEpisodeKeys(existing, currentKeys, now)
    }

    suspend fun markSeasonWatched(
        detail: RemoteMediaDetail,
        season: Int,
        episodeNumbers: List<Int>,
        markWatched: Boolean,
    ): SeriesProgressUpdateResult? {
        if (episodeNumbers.isEmpty()) return null
        val now = nowMillis()
        val existing = resolveExisting(detail) ?: detail.toNewMediaItem(
            status = WatchStatus.WATCHING,
            now = now,
        ).also { mediaItemDao.upsert(it.toEntity()) }

        val currentKeys = EpisodeProgressCalculator.effectiveWatchedEpisodeKeys(existing).toMutableSet()
        val seasonKeys = episodeNumbers.filter { it > 0 }.map { MediaItem.episodeKey(season, it) }
        if (markWatched) {
            currentKeys.addAll(seasonKeys)
        } else {
            currentKeys.removeAll(seasonKeys.toSet())
        }
        return applyWatchedEpisodeKeys(existing, currentKeys, now)
    }

    private suspend fun applyWatchedEpisodeKeys(
        existing: MediaItem,
        nextKeys: Set<String>,
        now: Long,
    ): SeriesProgressUpdateResult {
        val (cursorSeason, cursorEpisode) = EpisodeProgressCalculator.deriveCursorFromWatchedKeys(nextKeys)
        val watchedCount = nextKeys.size
        val effectiveTotal = if (existing.totalEpisodes > 0) {
            existing.totalEpisodes
        } else {
            existing.seasonEpisodeCounts.filterKeys { it > 0 }.values.sum()
        }
        val completed = effectiveTotal > 0 && watchedCount >= effectiveTotal
        val today = todayEpochDay()
        val nextStatus = when {
            completed -> WatchStatus.WATCHED
            watchedCount > 0 -> WatchStatus.WATCHING
            existing.watchStatus == WatchStatus.WATCHED || existing.watchStatus == WatchStatus.WATCHING -> WatchStatus.WATCHLIST
            else -> existing.watchStatus
        }

        val updated = existing.copy(
            currentSeason = cursorSeason,
            currentEpisode = cursorEpisode,
            watchedEpisodes = nextKeys,
            watchStatus = nextStatus,
            watchedDateEpochDay = if (completed && existing.watchedDateEpochDay == null) today else existing.watchedDateEpochDay,
            updatedAtEpochMillis = now,
        )
        mediaItemDao.upsert(updated.toEntity())

        var createdDiaryId: Long? = null
        if (completed && existing.watchStatus != WatchStatus.WATCHED && diaryEntryDao.getByMediaId(existing.id).isEmpty()) {
            createdDiaryId = diaryEntryDao.insert(
                DiaryEntryEntity(
                    mediaId = existing.id,
                    watchedDateEpochDay = today,
                    rating = updated.personalRating,
                    isRewatch = false,
                    isLiked = updated.isFavorite,
                    note = updated.reviewText,
                    createdAtEpochMillis = now,
                ),
            )
        }

        return SeriesProgressUpdateResult(
            previousSnapshot = existing,
            updatedItem = updated,
            advanceResult = EpisodeAdvanceResult(
                newSeason = cursorSeason,
                newEpisode = cursorEpisode,
                watchedEpisodesCount = watchedCount,
                rolledOverSeason = cursorSeason > existing.currentSeason,
                completedSeries = completed,
            ),
            createdDiaryEntryId = createdDiaryId,
        )
    }

    suspend fun advanceEpisode(mediaId: String): SeriesProgressUpdateResult? {
        val existing = mediaItemDao.getById(mediaId)?.toDomain() ?: return null
        val advance = EpisodeProgressCalculator.advanceOneEpisode(
            currentSeason = existing.currentSeason,
            currentEpisode = existing.currentEpisode,
            totalSeasons = existing.totalSeasons,
            totalEpisodes = existing.totalEpisodes,
            seasonEpisodeCounts = existing.seasonEpisodeCounts,
        )
        val now = nowMillis()
        val today = todayEpochDay()
        val nextStatus = if (advance.completedSeries) WatchStatus.WATCHED else WatchStatus.WATCHING
        val nextWatchedEpisodes = if (existing.watchedEpisodes.isNotEmpty()) {
            existing.watchedEpisodes + MediaItem.episodeKey(advance.newSeason, advance.newEpisode)
        } else {
            emptySet()
        }
        val updated = existing.copy(
            currentSeason = advance.newSeason,
            currentEpisode = advance.newEpisode,
            watchedEpisodes = nextWatchedEpisodes,
            watchStatus = nextStatus,
            watchedDateEpochDay = if (advance.completedSeries && existing.watchedDateEpochDay == null) today else existing.watchedDateEpochDay,
            updatedAtEpochMillis = now,
        )
        mediaItemDao.upsert(updated.toEntity())

        var createdDiaryId: Long? = null
        if (advance.completedSeries && existing.watchStatus != WatchStatus.WATCHED && diaryEntryDao.getByMediaId(mediaId).isEmpty()) {
            createdDiaryId = diaryEntryDao.insert(
                DiaryEntryEntity(
                    mediaId = mediaId,
                    watchedDateEpochDay = today,
                    rating = updated.personalRating,
                    isRewatch = false,
                    isLiked = updated.isFavorite,
                    note = updated.reviewText,
                    createdAtEpochMillis = now,
                ),
            )
        }

        return SeriesProgressUpdateResult(
            previousSnapshot = existing,
            updatedItem = updated,
            advanceResult = advance,
            createdDiaryEntryId = createdDiaryId,
        )
    }

    suspend fun restoreProgressSnapshot(
        snapshot: MediaItem,
        createdDiaryEntryId: Long? = null,
    ) {
        mediaItemDao.upsert(snapshot.toEntity())
        if (createdDiaryEntryId != null) {
            diaryEntryDao.deleteById(createdDiaryEntryId)
        }
    }

    suspend fun removeFromLibrary(mediaId: String): RemovedItemSnapshot? {
        val existing = mediaItemDao.getById(mediaId)?.toDomain() ?: return null
        val entries = diaryEntryDao.getByMediaId(mediaId).map { it.toDomain() }
        mediaItemDao.deleteById(mediaId)
        return RemovedItemSnapshot(item = existing, diaryEntries = entries)
    }

    suspend fun restoreRemovedItem(snapshot: RemovedItemSnapshot) {
        mediaItemDao.upsert(snapshot.item.toEntity())
        if (snapshot.diaryEntries.isNotEmpty()) {
            diaryEntryDao.insertAll(snapshot.diaryEntries.map { it.toEntity() })
        }
    }

    suspend fun refreshMetadataIfTracked(
        detail: RemoteMediaDetail,
        preferredLanguage: String = detail.metadataLanguage,
    ): MediaItem? {
        val existing = resolveExisting(detail) ?: return null
        val isLocalizedRichExisting = existing.metadataProvider in setOf(
            MediaItem.PROVIDER_TMDB,
            MediaItem.PROVIDER_KINOPOISK,
        ) && existing.metadataLanguage.equals(preferredLanguage, ignoreCase = true)

        val preventDowngrade = isLocalizedRichExisting &&
            detail.metadataProvider == MediaItem.PROVIDER_CINEMETA &&
            !detail.metadataLanguage.equals(preferredLanguage, ignoreCase = true)

        val mergedSeasons = if (detail.seasonEpisodeCounts.isNotEmpty()) {
            detail.seasonEpisodeCounts
        } else {
            existing.seasonEpisodeCounts
        }
        val mergedTotalSeasons = max(existing.totalSeasons, detail.totalSeasons)
        val mergedTotalEpisodes = max(existing.totalEpisodes, detail.totalEpisodes)

        mediaItemDao.updateMetadataOnly(
            id = existing.id,
            tmdbId = detail.tmdbId ?: existing.tmdbId,
            kinopoiskId = detail.kinopoiskId ?: existing.kinopoiskId,
            title = if (preventDowngrade) existing.title else detail.title.ifBlank { existing.title },
            originalTitle = if (preventDowngrade) existing.originalTitle else detail.originalTitle ?: existing.originalTitle,
            year = detail.year ?: existing.year,
            overview = if (preventDowngrade) existing.overview else detail.overview?.takeIf { it.isNotBlank() } ?: existing.overview,
            posterUrl = if (preventDowngrade) existing.posterUrl else detail.posterUrl ?: existing.posterUrl,
            backdropUrl = if (preventDowngrade) existing.backdropUrl else detail.backdropUrl ?: existing.backdropUrl,
            genresJson = encodeStringList(
                if (preventDowngrade || detail.genres.isEmpty()) existing.genres else detail.genres,
            ),
            castJson = encodeStringList(
                if (detail.cast.isEmpty()) existing.cast else detail.cast,
            ),
            director = detail.director ?: existing.director,
            runtimeMinutes = detail.runtimeMinutes ?: existing.runtimeMinutes,
            externalRating = detail.externalRating ?: existing.externalRating,
            totalSeasons = mergedTotalSeasons,
            totalEpisodes = mergedTotalEpisodes,
            seasonEpisodeCountsJson = encodeSeasonMap(mergedSeasons),
            metadataProvider = if (preventDowngrade) existing.metadataProvider else detail.metadataProvider,
            metadataLanguage = if (preventDowngrade) existing.metadataLanguage else detail.metadataLanguage,
        )
        return mediaItemDao.getById(existing.id)?.toDomain()
    }

    suspend fun clearAll() {
        customListDao?.deleteAllListItems()
        customListDao?.deleteAllLists()
        diaryEntryDao.deleteAll()
        mediaItemDao.deleteAll()
    }

    private suspend fun resolveExisting(detail: RemoteMediaDetail): MediaItem? {
        mediaItemDao.getById(detail.id)?.let { return it.toDomain() }
        val tmdbId = detail.tmdbId
        if (tmdbId != null) {
            mediaItemDao.getByTmdbId(tmdbId, detail.mediaType.name)?.let { return it.toDomain() }
        }
        val kinopoiskId = detail.kinopoiskId
        if (kinopoiskId != null) {
            mediaItemDao.getByKinopoiskId(kinopoiskId, detail.mediaType.name)?.let { return it.toDomain() }
        }
        return null
    }

    private suspend fun resyncMediaFromDiary(
        mediaId: String,
        fallbackRating: Float?,
        fallbackFavorite: Boolean,
        overrideStatus: WatchStatus,
        now: Long,
    ): MediaItem? {
        val current = mediaItemDao.getById(mediaId)?.toDomain() ?: return null
        val latest = diaryEntryDao.getByMediaId(mediaId).firstOrNull()
        val updated = current.copy(
            watchStatus = overrideStatus,
            watchedDateEpochDay = latest?.watchedDateEpochDay,
            reviewText = latest?.note,
            personalRating = latest?.rating ?: fallbackRating,
            isFavorite = latest?.isLiked ?: fallbackFavorite,
            updatedAtEpochMillis = now,
        )
        mediaItemDao.upsert(updated.toEntity())
        return updated
    }

    private fun RemoteMediaDetail.toNewMediaItem(status: WatchStatus, now: Long): MediaItem = MediaItem(
        id = id,
        tmdbId = tmdbId,
        kinopoiskId = kinopoiskId,
        mediaType = mediaType,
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
        watchStatus = status,
        totalSeasons = totalSeasons,
        totalEpisodes = totalEpisodes,
        seasonEpisodeCounts = seasonEpisodeCounts,
        addedAtEpochMillis = now,
        updatedAtEpochMillis = now,
    )

    companion object {
        fun snapHalfStar(rating: Float?): Float? {
            if (rating == null || rating <= 0f) return null
            return ((rating * 2f).roundToInt().coerceIn(1, 10)) / 2f
        }
    }
}
