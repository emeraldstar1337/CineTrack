package io.github.cinetrack.data.local

import io.github.cinetrack.data.repository.InMemoryCustomListDao
import io.github.cinetrack.data.repository.InMemoryDiaryEntryDao
import io.github.cinetrack.data.repository.InMemoryMediaItemDao
import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.WatchStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class BackupManagerTest {

    private lateinit var diaryDao: InMemoryDiaryEntryDao
    private lateinit var customListDao: InMemoryCustomListDao
    private lateinit var mediaDao: InMemoryMediaItemDao
    private lateinit var backupManager: BackupManager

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
        backupManager = BackupManager(
            mediaItemDao = mediaDao,
            diaryEntryDao = diaryDao,
            customListDao = customListDao,
        )
    }

    @Test
    fun exportJson_includesItemsDiaryTagsListsAndNeverIncludesApiKeys() = runTest {
        val item = MediaItem(
            id = "tt0816692",
            kinopoiskId = 258687,
            mediaType = MediaType.MOVIE,
            title = "Interstellar",
            year = 2014,
            watchStatus = WatchStatus.WATCHED,
            personalRating = 5.0f,
            isFavorite = true,
            watchedDateEpochDay = 20_780L,
            updatedAtEpochMillis = 1000L,
        )
        mediaDao.upsert(item.toEntity())
        diaryDao.insert(
            DiaryEntryEntity(
                mediaId = "tt0816692",
                watchedDateEpochDay = 20_780L,
                rating = 5.0f,
                isLiked = true,
                note = "Great!",
                tagsJson = encodeStringList(listOf("IMAX", "cinema")),
                createdAtEpochMillis = 1000L,
            ),
        )
        val listId = customListDao.insertList(
            CustomListEntity(
                name = "Favorites",
                isRanked = true,
                createdAtEpochMillis = 1000L,
                updatedAtEpochMillis = 1000L,
            ),
        )
        customListDao.upsertListItem(CustomListItemEntity(listId = listId, mediaId = "tt0816692", position = 0))

        val exported = backupManager.exportJson(profileName = "Cinephile")
        assertFalse(exported.contains("tmdbApiKey", ignoreCase = true))
        assertFalse(exported.contains("kinopoiskApiKey", ignoreCase = true))

        val parsed = backupManager.parseAndValidate(exported)
        assertTrue(parsed is BackupParseResult.Success)
        val backup = (parsed as BackupParseResult.Success).backup
        assertEquals(2, backup.schemaVersion)
        assertEquals("CineTrack", backup.app)
        assertEquals(1, backup.items.size)
        assertEquals(258687, backup.items.first().kinopoiskId)
        assertEquals(1, backup.diaryEntries.size)
        assertEquals(listOf("IMAX", "cinema"), backup.diaryEntries.first().tags)
        assertEquals(1, backup.customLists.size)
        assertEquals(listOf("tt0816692"), backup.customLists.first().mediaIds)
        assertEquals("Interstellar", backup.items.first().title)
    }

    @Test
    fun parseAndValidate_acceptsLegacySchemaVersion1Backups() {
        val v1Json = """
            {
              "schemaVersion": 1,
              "app": "CineTrack",
              "items": [
                {
                  "id": "tt0816692",
                  "mediaType": "MOVIE",
                  "title": "Interstellar",
                  "watchStatus": "WATCHED"
                }
              ],
              "diaryEntries": []
            }
        """.trimIndent()
        val parsed = backupManager.parseAndValidate(v1Json)
        assertTrue(parsed is BackupParseResult.Success)
    }

    @Test
    fun parseAndValidate_rejectsCorruptUnsupportedAndOrphanBackups() {
        assertEquals(
            BackupParseResult.Failure(BackupErrorReason.EMPTY_INPUT),
            backupManager.parseAndValidate("   "),
        )
        assertEquals(
            BackupParseResult.Failure(BackupErrorReason.INVALID_JSON),
            backupManager.parseAndValidate("{broken json"),
        )
        assertEquals(
            BackupParseResult.Failure(BackupErrorReason.UNSUPPORTED_SCHEMA_VERSION),
            backupManager.parseAndValidate("""{"schemaVersion":99,"app":"CineTrack","items":[]}"""),
        )
        assertEquals(
            BackupParseResult.Failure(BackupErrorReason.UNKNOWN_APP),
            backupManager.parseAndValidate("""{"schemaVersion":1,"app":"OtherApp","items":[]}"""),
        )
        assertEquals(
            BackupParseResult.Failure(BackupErrorReason.ORPHAN_DIARY_ENTRIES),
            backupManager.parseAndValidate(
                """{"schemaVersion":1,"app":"CineTrack","items":[],"diaryEntries":[{"mediaId":"tt999","watchedDateEpochDay":20000}]}""",
            ),
        )
        // Missing required header fields must NOT silently pass with default values
        assertEquals(
            BackupParseResult.Failure(BackupErrorReason.UNKNOWN_APP),
            backupManager.parseAndValidate("{}"),
        )
        assertEquals(
            BackupParseResult.Failure(BackupErrorReason.UNKNOWN_APP),
            backupManager.parseAndValidate("""{"foo":"bar"}"""),
        )
        assertEquals(
            BackupParseResult.Failure(BackupErrorReason.UNSUPPORTED_SCHEMA_VERSION),
            backupManager.parseAndValidate("""{"app":"CineTrack","items":[]}"""),
        )
        // Out-of-bounds epoch day or rating must be rejected cleanly
        assertEquals(
            BackupParseResult.Failure(BackupErrorReason.INVALID_ITEMS),
            backupManager.parseAndValidate(
                """{"schemaVersion":1,"app":"CineTrack","items":[{"id":"tt1","mediaType":"MOVIE","title":"Bad Rating","watchStatus":"WATCHED","personalRating":99.0}]}""",
            ),
        )
        assertEquals(
            BackupParseResult.Failure(BackupErrorReason.INVALID_ITEMS),
            backupManager.parseAndValidate(
                """{"schemaVersion":1,"app":"CineTrack","items":[{"id":"tt1","mediaType":"MOVIE","title":"Bad Date","watchStatus":"WATCHED","watchedDateEpochDay":999999999999999}]}""",
            ),
        )
    }

    @Test
    fun importBackup_executesInsideProvidedTransaction() = runTest {
        var txCalls = 0
        val transactionalManager = BackupManager(
            mediaItemDao = mediaDao,
            diaryEntryDao = diaryDao,
            inTransaction = { block ->
                txCalls++
                block()
            },
        )
        val backup = CineTrackBackup(
            schemaVersion = CineTrackBackup.CURRENT_SCHEMA_VERSION,
            app = CineTrackBackup.APP_IDENTIFIER,
            items = listOf(
                BackupMediaItem(
                    id = "tt_tx",
                    mediaType = "MOVIE",
                    title = "Tx Movie",
                    watchStatus = "WATCHED",
                    updatedAtEpochMillis = 100L,
                ),
            ),
        )
        transactionalManager.importBackup(backup, ImportMode.REPLACE_ALL)
        assertEquals(1, txCalls)
    }

    @Test
    fun importBackup_mergeKeepsNewerItemAndDeduplicatesDiaryEntries() = runTest {
        // Existing item is newer (updatedAt = 2000)
        mediaDao.upsert(
            MediaItem(
                id = "tt0816692",
                mediaType = MediaType.MOVIE,
                title = "Interstellar Local",
                watchStatus = WatchStatus.WATCHED,
                personalRating = 5.0f,
                updatedAtEpochMillis = 2000L,
            ).toEntity(),
        )
        diaryDao.insert(
            DiaryEntryEntity(
                mediaId = "tt0816692",
                watchedDateEpochDay = 20_780L,
                rating = 5.0f,
                createdAtEpochMillis = 1500L,
            ),
        )

        val backup = CineTrackBackup(
            schemaVersion = CineTrackBackup.CURRENT_SCHEMA_VERSION,
            app = CineTrackBackup.APP_IDENTIFIER,
            items = listOf(
                BackupMediaItem(
                    id = "tt0816692",
                    mediaType = "MOVIE",
                    title = "Interstellar Older Backup",
                    watchStatus = "WATCHLIST",
                    updatedAtEpochMillis = 1000L,
                ),
                BackupMediaItem(
                    id = "tt0133093",
                    mediaType = "MOVIE",
                    title = "The Matrix",
                    watchStatus = "WATCHED",
                    personalRating = 4.5f,
                    updatedAtEpochMillis = 1500L,
                ),
            ),
            diaryEntries = listOf(
                // Duplicate of existing entry -> must be deduplicated
                BackupDiaryEntry(
                    mediaId = "tt0816692",
                    watchedDateEpochDay = 20_780L,
                    rating = 5.0f,
                    createdAtEpochMillis = 1500L,
                ),
                // Brand new entry for The Matrix -> imported
                BackupDiaryEntry(
                    mediaId = "tt0133093",
                    watchedDateEpochDay = 20_700L,
                    rating = 4.5f,
                    createdAtEpochMillis = 1600L,
                ),
            ),
        )

        val summary = backupManager.importBackup(backup, ImportMode.MERGE)
        assertEquals(1, summary.importedItems)
        assertEquals(1, summary.skippedOlderItems)
        assertEquals(1, summary.importedDiaryEntries)

        assertEquals("Interstellar Local", mediaDao.getById("tt0816692")!!.title)
        assertEquals("The Matrix", mediaDao.getById("tt0133093")!!.title)
        assertEquals(2, diaryDao.getAll().size)
    }

    @Test
    fun importBackup_replaceAllClearsExistingLibraryFirst() = runTest {
        mediaDao.upsert(
            MediaItem(
                id = "tt_old",
                mediaType = MediaType.MOVIE,
                title = "Old Movie",
                watchStatus = WatchStatus.WATCHLIST,
                updatedAtEpochMillis = 9999L,
            ).toEntity(),
        )
        val backup = CineTrackBackup(
            schemaVersion = CineTrackBackup.CURRENT_SCHEMA_VERSION,
            app = CineTrackBackup.APP_IDENTIFIER,
            items = listOf(
                BackupMediaItem(
                    id = "tt_new",
                    mediaType = "MOVIE",
                    title = "New Movie",
                    watchStatus = "WATCHED",
                    updatedAtEpochMillis = 100L,
                ),
            ),
            diaryEntries = emptyList(),
        )

        val summary = backupManager.importBackup(backup, ImportMode.REPLACE_ALL)
        assertEquals(1, summary.importedItems)
        assertEquals(0, summary.skippedOlderItems)
        assertEquals(1, mediaDao.getAll().size)
        assertEquals("tt_new", mediaDao.getAll().first().id)
    }
}
