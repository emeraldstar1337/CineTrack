package io.github.cinetrack.data.repository

import androidx.room.EntityInsertAdapter
import androidx.room.EntityUpsertAdapter
import io.github.cinetrack.data.local.CustomListDao
import io.github.cinetrack.data.local.CustomListEntity
import io.github.cinetrack.data.local.CustomListItemEntity
import io.github.cinetrack.data.local.DiaryEntryDao
import io.github.cinetrack.data.local.DiaryEntryEntity
import io.github.cinetrack.data.local.MediaItemDao
import io.github.cinetrack.data.local.MediaItemEntity
import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.RemoteMediaDetail
import io.github.cinetrack.domain.WatchStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class InMemoryMediaItemDao(
    private val onCascadeDeleteMedia: (String) -> Unit = {},
) : MediaItemDao {
    private val items = MutableStateFlow<Map<String, MediaItemEntity>>(emptyMap())

    override fun observeAll(): Flow<List<MediaItemEntity>> =
        items.map { map -> map.values.sortedByDescending { it.updatedAtEpochMillis } }

    override suspend fun getAll(): List<MediaItemEntity> =
        items.value.values.sortedByDescending { it.updatedAtEpochMillis }

    override fun observeById(id: String): Flow<MediaItemEntity?> =
        items.map { it[id] }

    override suspend fun getById(id: String): MediaItemEntity? = items.value[id]

    override suspend fun getByTmdbId(tmdbId: Int, mediaType: String): MediaItemEntity? =
        items.value.values.firstOrNull { it.tmdbId == tmdbId && it.mediaType == mediaType }

    override suspend fun getByKinopoiskId(kinopoiskId: Int, mediaType: String): MediaItemEntity? =
        items.value.values.firstOrNull { it.kinopoiskId == kinopoiskId && it.mediaType == mediaType }

    override suspend fun upsert(entity: MediaItemEntity) {
        items.value = items.value + (entity.id to entity)
    }

    override suspend fun upsertAll(entities: List<MediaItemEntity>) {
        items.value = items.value + entities.associateBy { it.id }
    }

    override suspend fun updateMetadataOnly(
        id: String,
        tmdbId: Int?,
        kinopoiskId: Int?,
        title: String,
        originalTitle: String?,
        year: Int?,
        overview: String?,
        posterUrl: String?,
        backdropUrl: String?,
        genresJson: String,
        castJson: String,
        director: String?,
        runtimeMinutes: Int?,
        externalRating: Double?,
        totalSeasons: Int,
        totalEpisodes: Int,
        seasonEpisodeCountsJson: String,
        metadataProvider: String,
        metadataLanguage: String,
    ) {
        val current = items.value[id] ?: return
        items.value = items.value + (
            id to current.copy(
                tmdbId = tmdbId,
                kinopoiskId = kinopoiskId,
                title = title,
                originalTitle = originalTitle,
                year = year,
                overview = overview,
                posterUrl = posterUrl,
                backdropUrl = backdropUrl,
                genresJson = genresJson,
                castJson = castJson,
                director = director,
                runtimeMinutes = runtimeMinutes,
                externalRating = externalRating,
                totalSeasons = totalSeasons,
                totalEpisodes = totalEpisodes,
                seasonEpisodeCountsJson = seasonEpisodeCountsJson,
                metadataProvider = metadataProvider,
                metadataLanguage = metadataLanguage,
            )
        )
    }

    override suspend fun deleteById(id: String) {
        items.value = items.value - id
        onCascadeDeleteMedia(id)
    }

    override suspend fun deleteAll() {
        val keys = items.value.keys.toList()
        items.value = emptyMap()
        keys.forEach(onCascadeDeleteMedia)
    }
}

class InMemoryDiaryEntryDao : DiaryEntryDao {
    private var nextId = 1L
    private val entries = MutableStateFlow<List<DiaryEntryEntity>>(emptyList())

    fun deleteByMediaId(mediaId: String) {
        entries.value = entries.value.filterNot { it.mediaId == mediaId }
    }

    private fun List<DiaryEntryEntity>.sortedDiary(): List<DiaryEntryEntity> =
        sortedWith(
            compareByDescending<DiaryEntryEntity> { it.watchedDateEpochDay }
                .thenByDescending { it.createdAtEpochMillis },
        )

    override fun observeByMediaId(mediaId: String): Flow<List<DiaryEntryEntity>> =
        entries.map { list -> list.filter { it.mediaId == mediaId }.sortedDiary() }

    override suspend fun getByMediaId(mediaId: String): List<DiaryEntryEntity> =
        entries.value.filter { it.mediaId == mediaId }.sortedDiary()

    override fun observeAll(): Flow<List<DiaryEntryEntity>> =
        entries.map { it.sortedDiary() }

    override suspend fun getAll(): List<DiaryEntryEntity> = entries.value.sortedDiary()

    override suspend fun getById(id: Long): DiaryEntryEntity? =
        entries.value.firstOrNull { it.id == id }

    override suspend fun insert(entity: DiaryEntryEntity): Long {
        val id = if (entity.id == 0L) nextId++ else {
            if (entity.id >= nextId) nextId = entity.id + 1
            entity.id
        }
        val stored = entity.copy(id = id)
        entries.value = entries.value.filterNot { it.id == id } + stored
        return id
    }

    override suspend fun insertAll(entities: List<DiaryEntryEntity>) {
        entities.forEach { insert(it) }
    }

    override suspend fun update(entity: DiaryEntryEntity) {
        entries.value = entries.value.map { if (it.id == entity.id) entity else it }
    }

    override suspend fun deleteById(id: Long) {
        entries.value = entries.value.filterNot { it.id == id }
    }

    override suspend fun deleteAll() {
        entries.value = emptyList()
    }
}

class InMemoryCustomListDao : CustomListDao {
    private var nextListId = 1L
    private val lists = MutableStateFlow<List<CustomListEntity>>(emptyList())
    private val listItems = MutableStateFlow<List<CustomListItemEntity>>(emptyList())

    fun deleteItemsByMediaId(mediaId: String) {
        listItems.value = listItems.value.filterNot { it.mediaId == mediaId }
    }

    private fun List<CustomListEntity>.sortedLists() =
        sortedWith(compareByDescending<CustomListEntity> { it.updatedAtEpochMillis }.thenByDescending { it.id })

    override fun observeAllLists(): Flow<List<CustomListEntity>> = lists.map { it.sortedLists() }
    override suspend fun getAllLists(): List<CustomListEntity> = lists.value.sortedLists()
    override fun observeListById(listId: Long): Flow<CustomListEntity?> = lists.map { l -> l.firstOrNull { it.id == listId } }
    override suspend fun getListById(listId: Long): CustomListEntity? = lists.value.firstOrNull { it.id == listId }
    override fun observeAllListItems(): Flow<List<CustomListItemEntity>> =
        listItems.map { it.sortedWith(compareBy<CustomListItemEntity> { e -> e.listId }.thenBy { e -> e.position }) }
    override suspend fun getAllListItems(): List<CustomListItemEntity> =
        listItems.value.sortedWith(compareBy<CustomListItemEntity> { it.listId }.thenBy { it.position })
    override fun observeItemsForList(listId: Long): Flow<List<CustomListItemEntity>> =
        listItems.map { l -> l.filter { it.listId == listId }.sortedBy { it.position } }
    override suspend fun getItemsForList(listId: Long): List<CustomListItemEntity> =
        listItems.value.filter { it.listId == listId }.sortedBy { it.position }
    override fun observeListIdsForMedia(mediaId: String): Flow<List<Long>> =
        listItems.map { l -> l.filter { it.mediaId == mediaId }.map { it.listId } }
    override suspend fun getListIdsForMedia(mediaId: String): List<Long> =
        listItems.value.filter { it.mediaId == mediaId }.map { it.listId }

    override suspend fun insertList(entity: CustomListEntity): Long {
        val id = if (entity.id == 0L) nextListId++ else {
            if (entity.id >= nextListId) nextListId = entity.id + 1
            entity.id
        }
        val stored = entity.copy(id = id)
        lists.value = lists.value.filterNot { it.id == id } + stored
        return id
    }

    override suspend fun updateList(entity: CustomListEntity) {
        lists.value = lists.value.map { if (it.id == entity.id) entity else it }
    }

    override suspend fun deleteListById(listId: Long) {
        lists.value = lists.value.filterNot { it.id == listId }
        listItems.value = listItems.value.filterNot { it.listId == listId }
    }

    override suspend fun upsertListItem(entity: CustomListItemEntity) {
        listItems.value = listItems.value.filterNot { it.listId == entity.listId && it.mediaId == entity.mediaId } + entity
    }

    override suspend fun upsertListItems(entities: List<CustomListItemEntity>) {
        entities.forEach { upsertListItem(it) }
    }

    override suspend fun deleteListItem(listId: Long, mediaId: String) {
        listItems.value = listItems.value.filterNot { it.listId == listId && it.mediaId == mediaId }
    }

    override suspend fun deleteAllListItems() {
        listItems.value = emptyList()
    }

    override suspend fun deleteAllLists() {
        lists.value = emptyList()
        listItems.value = emptyList()
    }
}

class LibraryRepositoryTest {

    private lateinit var diaryDao: InMemoryDiaryEntryDao
    private lateinit var customListDao: InMemoryCustomListDao
    private lateinit var mediaDao: InMemoryMediaItemDao
    private lateinit var repository: LibraryRepository
    private var fakeNowMillis = 1_700_000_000_000L
    private var fakeTodayEpochDay = 20_780L

    private val interstellar = RemoteMediaDetail(
        id = "tt0816692",
        tmdbId = 157336,
        mediaType = MediaType.MOVIE,
        title = "Interstellar",
        originalTitle = "Interstellar",
        year = 2014,
        overview = "Explorers travel through a wormhole in space.",
        posterUrl = "https://images.metahub.space/poster/medium/tt0816692/img",
        externalRating = 8.7,
        metadataProvider = MediaItem.PROVIDER_CINEMETA,
        metadataLanguage = "en",
    )

    private val cloneWars = RemoteMediaDetail(
        id = "tt0458290",
        tmdbId = 4194,
        mediaType = MediaType.SERIES,
        title = "Star Wars: The Clone Wars",
        year = 2008,
        totalSeasons = 2,
        totalEpisodes = 4,
        seasonEpisodeCounts = mapOf(1 to 2, 2 to 2),
        metadataProvider = MediaItem.PROVIDER_CINEMETA,
        metadataLanguage = "en",
    )

    @Before
    fun setup() {
        diaryDao = InMemoryDiaryEntryDao()
        customListDao = InMemoryCustomListDao()
        mediaDao = InMemoryMediaItemDao(
            onCascadeDeleteMedia = { id ->
                diaryDao.deleteByMediaId(id)
                customListDao.deleteItemsByMediaId(id)
            },
        )
        repository = LibraryRepository(
            mediaItemDao = mediaDao,
            diaryEntryDao = diaryDao,
            customListDao = customListDao,
            nowMillis = { fakeNowMillis++ },
            todayEpochDay = { fakeTodayEpochDay },
        )
    }

    @Test
    fun ratingUntrackedMovie_autoPromotesToWatchedAndCreatesInitialDiaryEntry() = runTest {
        val saved = repository.setPersonalRating(interstellar, 4.5f)
        assertEquals(WatchStatus.WATCHED, saved.watchStatus)
        assertEquals(4.5f, saved.personalRating)
        assertEquals(fakeTodayEpochDay, saved.watchedDateEpochDay)

        val entries = repository.observeDiaryEntriesForMedia(interstellar.id).first()
        assertEquals(1, entries.size)
        assertEquals(4.5f, entries.first().rating)
        assertFalse(entries.first().isRewatch)
    }

    @Test
    fun ratingUntrackedSeries_autoPromotesToWatchingAtSeason1Episode0WithoutMarkingAllWatched() = runTest {
        val saved = repository.setPersonalRating(cloneWars, 4.0f)
        assertEquals(WatchStatus.WATCHING, saved.watchStatus)
        assertEquals(1, saved.currentSeason)
        assertEquals(0, saved.currentEpisode)
        assertEquals(4.0f, saved.personalRating)
    }

    @Test
    fun ratingOrFavoritingAlreadyTrackedWatchlistItem_preservesWatchlistStatus() = runTest {
        repository.setWatchStatus(interstellar, WatchStatus.WATCHLIST)
        val afterFav = repository.toggleFavorite(interstellar)
        assertEquals(WatchStatus.WATCHLIST, afterFav.watchStatus)
        assertTrue(afterFav.isFavorite)

        val afterRate = repository.setPersonalRating(interstellar, 3.5f)
        assertEquals(WatchStatus.WATCHLIST, afterRate.watchStatus)
        assertEquals(3.5f, afterRate.personalRating)
    }

    @Test
    fun saveLog_editVsRewatchAndBackdateDeleteResyncsMediaProjection() = runTest {
        repository.saveLog(
            detail = interstellar,
            entryId = null,
            watchedDateEpochDay = 20_500L,
            rating = 4.0f,
            isRewatch = false,
            isLiked = false,
            note = "First watch",
        )
        repository.saveLog(
            detail = interstellar,
            entryId = null,
            watchedDateEpochDay = 20_700L,
            rating = 5.0f,
            isRewatch = true,
            isLiked = true,
            note = "IMAX rewatch!",
        )

        val entries = repository.observeDiaryEntriesForMedia(interstellar.id).first()
        assertEquals(2, entries.size)
        val latestMedia = repository.observeItem(interstellar.id).first()!!
        assertEquals(20_700L, latestMedia.watchedDateEpochDay)
        assertEquals("IMAX rewatch!", latestMedia.reviewText)
        assertEquals(5.0f, latestMedia.personalRating)

        // Delete latest rewatch -> projection must fall back to earlier entry
        repository.deleteDiaryEntry(entries.first().id, interstellar.id)
        val afterDeleteLatest = repository.observeItem(interstellar.id).first()!!
        assertEquals(20_500L, afterDeleteLatest.watchedDateEpochDay)
        assertEquals("First watch", afterDeleteLatest.reviewText)

        // Delete last remaining diary entry -> clears watchedDate & reviewText but keeps media item
        val remaining = repository.observeDiaryEntriesForMedia(interstellar.id).first()
        repository.deleteDiaryEntry(remaining.first().id, interstellar.id)
        val afterDeleteLast = repository.observeItem(interstellar.id).first()
        assertNotNull(afterDeleteLast)
        assertNull(afterDeleteLast!!.watchedDateEpochDay)
        assertNull(afterDeleteLast.reviewText)
    }

    @Test
    fun advanceEpisode_rollsOverSeasonAndCompletesSeriesWithDiaryEntry() = runTest {
        repository.setWatchStatus(cloneWars, WatchStatus.WATCHING)
        repository.updateSeriesProgress(cloneWars.id, season = 1, episode = 2)

        val rollover = repository.advanceEpisode(cloneWars.id)!!
        assertEquals(2, rollover.updatedItem.currentSeason)
        assertEquals(1, rollover.updatedItem.currentEpisode)
        assertTrue(rollover.advanceResult.rolledOverSeason)
        assertEquals(WatchStatus.WATCHING, rollover.updatedItem.watchStatus)

        val completed = repository.advanceEpisode(cloneWars.id)!!
        assertEquals(2, completed.updatedItem.currentSeason)
        assertEquals(2, completed.updatedItem.currentEpisode)
        assertTrue(completed.advanceResult.completedSeries)
        assertEquals(WatchStatus.WATCHED, completed.updatedItem.watchStatus)
        assertEquals(1, repository.observeDiaryEntriesForMedia(cloneWars.id).first().size)

        // Restore undo snapshot reverts progress and status cleanly
        repository.restoreProgressSnapshot(completed.previousSnapshot)
        val undone = repository.observeItem(cloneWars.id).first()!!
        assertEquals(WatchStatus.WATCHING, undone.watchStatus)
        assertEquals(1, undone.currentEpisode)
    }

    @Test
    fun refreshMetadataIfTracked_preservesUpdatedAtBlocksLocalizationDowngradeAndKeepsWatchedStatus() = runTest {
        val tmdbRussian = cloneWars.copy(
            title = "Звёздные Войны: Войны Клонов",
            overview = "Русское описание",
            posterUrl = "https://image.tmdb.org/t/p/w500/ru_poster.jpg",
            metadataProvider = MediaItem.PROVIDER_TMDB,
            metadataLanguage = "ru",
        )
        repository.setWatchStatus(tmdbRussian, WatchStatus.WATCHED)
        val originalUpdatedAt = repository.observeItem(cloneWars.id).first()!!.updatedAtEpochMillis

        // Advance clock significantly
        fakeNowMillis += 999_999L

        // Transient Cinemeta English fallback with more episodes must NOT overwrite Russian TMDB text/poster
        // and must NOT revert WATCHED status or bump updatedAtEpochMillis
        val englishFallbackWithNewEpisodes = cloneWars.copy(
            title = "Star Wars: The Clone Wars",
            overview = "English fallback overview",
            posterUrl = "https://images.metahub.space/poster/medium/tt0458290/img",
            totalEpisodes = 6,
            seasonEpisodeCounts = mapOf(1 to 2, 2 to 4),
            metadataProvider = MediaItem.PROVIDER_CINEMETA,
            metadataLanguage = "en",
        )
        repository.refreshMetadataIfTracked(englishFallbackWithNewEpisodes, preferredLanguage = "ru")

        val refreshed = repository.observeItem(cloneWars.id).first()!!
        assertEquals(originalUpdatedAt, refreshed.updatedAtEpochMillis)
        assertEquals("Звёздные Войны: Войны Клонов", refreshed.title)
        assertEquals("Русское описание", refreshed.overview)
        assertEquals("https://image.tmdb.org/t/p/w500/ru_poster.jpg", refreshed.posterUrl)
        assertEquals(WatchStatus.WATCHED, refreshed.watchStatus)
        assertEquals(6, refreshed.totalEpisodes)
    }

    @Test
    fun removeFromLibrary_deletesItemAndCascadesDiaryAndCanUndoRestore() = runTest {
        repository.saveLog(
            detail = interstellar,
            entryId = null,
            watchedDateEpochDay = 20_780L,
            rating = 5.0f,
            isRewatch = false,
            isLiked = true,
            note = "Masterpiece",
        )
        val snapshot = repository.removeFromLibrary(interstellar.id)
        assertNotNull(snapshot)
        assertNull(repository.observeItem(interstellar.id).first())
        assertTrue(repository.observeDiaryEntriesForMedia(interstellar.id).first().isEmpty())

        repository.restoreRemovedItem(snapshot!!)
        assertNotNull(repository.observeItem(interstellar.id).first())
        assertEquals(1, repository.observeDiaryEntriesForMedia(interstellar.id).first().size)
    }

    @Test
    fun mediaItemDaoUpsert_usesRoomUpsertNotInsertReplaceToPreserveCascadeDiaryEntries() {
        val daoImplClass = Class.forName("io.github.cinetrack.data.local.MediaItemDao_Impl")
        val fieldTypes = daoImplClass.declaredFields.map { it.type }
        assertTrue(
            "Room-generated MediaItemDao_Impl must use EntityUpsertAdapter (@Upsert) so SQLite ON DELETE CASCADE does not wipe diary_entries",
            EntityUpsertAdapter::class.java in fieldTypes,
        )
        assertFalse(
            "Room-generated MediaItemDao_Impl must not generate EntityInsertAdapter (@Insert(REPLACE)) on MediaItemDao",
            EntityInsertAdapter::class.java in fieldTypes,
        )
    }

    @Test
    fun toggleFavorite_onUntrackedMovieCreatesInitialDiaryEntryAndSyncsLatestEntryLikeOnTrackedItem() = runTest {
        val favMovie = repository.toggleFavorite(interstellar)
        assertEquals(WatchStatus.WATCHED, favMovie.watchStatus)
        assertTrue(favMovie.isFavorite)
        val entriesAfterCreate = repository.observeDiaryEntriesForMedia(interstellar.id).first()
        assertEquals(1, entriesAfterCreate.size)
        assertTrue(entriesAfterCreate.first().isLiked)

        // Toggling favorite off must also sync latestEntry.isLiked so editing the log does not revert favorite
        val unfavMovie = repository.toggleFavorite(interstellar)
        assertFalse(unfavMovie.isFavorite)
        val entriesAfterUnfav = repository.observeDiaryEntriesForMedia(interstellar.id).first()
        assertFalse(entriesAfterUnfav.first().isLiked)
    }

    @Test
    fun setWatchStatusWatched_completesPartiallyWatchedSeriesToFinalEpisode() = runTest {
        repository.setWatchStatus(cloneWars, WatchStatus.WATCHING)
        repository.updateSeriesProgress(cloneWars.id, season = 1, episode = 1)

        val watched = repository.setWatchStatus(cloneWars, WatchStatus.WATCHED)
        assertEquals(WatchStatus.WATCHED, watched.watchStatus)
        assertEquals(2, watched.currentSeason)
        assertEquals(2, watched.currentEpisode)
    }

    @Test
    fun episodeChecklist_togglesIndividualEpisodesAndMarksEntireSeason() = runTest {
        val afterS1E2 = repository.toggleEpisodeWatched(cloneWars, season = 1, episode = 2)!!
        assertEquals(WatchStatus.WATCHING, afterS1E2.updatedItem.watchStatus)
        assertEquals(setOf("1:2"), afterS1E2.updatedItem.watchedEpisodes)
        assertEquals(1, afterS1E2.updatedItem.currentSeason)
        assertEquals(2, afterS1E2.updatedItem.currentEpisode)

        repository.markSeasonWatched(cloneWars, season = 1, episodeNumbers = listOf(1, 2), markWatched = true)
        val afterS2 = repository.markSeasonWatched(cloneWars, season = 2, episodeNumbers = listOf(1, 2), markWatched = true)!!
        assertEquals(WatchStatus.WATCHED, afterS2.updatedItem.watchStatus)
        assertEquals(4, afterS2.updatedItem.watchedEpisodes.size)
        assertTrue(afterS2.advanceResult.completedSeries)
    }

    @Test
    fun customLists_createToggleReorderAndRemoveItems() = runTest {
        val list = repository.createList("Sci-Fi Top", "Best space films", isRanked = true)!!
        assertTrue(repository.toggleItemInList(list.id, interstellar))
        assertTrue(repository.toggleItemInList(list.id, cloneWars))

        val initial = repository.observeListWithItems(list.id).first()!!
        assertEquals(listOf(interstellar.id, cloneWars.id), initial.items.map { it.id })

        repository.moveListItem(list.id, cloneWars.id, moveUp = true)
        val reordered = repository.observeListWithItems(list.id).first()!!
        assertEquals(listOf(cloneWars.id, interstellar.id), reordered.items.map { it.id })

        repository.removeItemFromList(list.id, cloneWars.id)
        val afterRemove = repository.observeListWithItems(list.id).first()!!
        assertEquals(listOf(interstellar.id), afterRemove.items.map { it.id })
    }
}
