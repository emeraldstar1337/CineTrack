package io.github.cinetrack.data.local

import io.github.cinetrack.data.repository.InMemoryDiaryEntryDao
import io.github.cinetrack.data.repository.InMemoryMediaItemDao
import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.WatchStatus
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LetterboxdCsvImporterTest {

    private lateinit var diaryDao: InMemoryDiaryEntryDao
    private lateinit var mediaDao: InMemoryMediaItemDao
    private lateinit var importer: LetterboxdCsvImporter

    @Before
    fun setup() {
        diaryDao = InMemoryDiaryEntryDao()
        mediaDao = InMemoryMediaItemDao(onCascadeDeleteMedia = diaryDao::deleteByMediaId)
        var now = 10_000L
        importer = LetterboxdCsvImporter(
            mediaItemDao = mediaDao,
            diaryEntryDao = diaryDao,
            nowMillis = { now += 10; now },
        )
    }

    @Test
    fun parseAndImport_diaryCsvWithQuotedReviewTagsAndRewatch() = runTest {
        val csv = """
            Date,Name,Year,Letterboxd URI,Rating,Rewatch,Tags,Watched Date,Review
            2026-03-10,"Dune: Part Two",2024,https://boxd.it/xYz1,4.5,Yes,"IMAX, with friends",2026-03-09,"Incredible sound, ""epic"" scale"
            2026-04-01,Interstellar,2014,https://boxd.it/4VZ8,5,,cinema,2026-04-01,Masterpiece
        """.trimIndent()

        val parsed = importer.parse(csv, "diary.csv")
        assertTrue(parsed is LetterboxdParseResult.Success)
        val preview = (parsed as LetterboxdParseResult.Success).preview
        assertEquals(LetterboxdCsvKind.DIARY, preview.detectedKind)
        assertEquals(2, preview.rows.size)
        assertEquals(listOf("IMAX", "with friends"), preview.rows[0].tags)
        assertTrue(preview.rows[0].isRewatch)
        assertEquals("Incredible sound, \"epic\" scale", preview.rows[0].review)

        val summary = importer.importRows(preview.rows, WatchStatus.WATCHED)
        assertEquals(2, summary.importedItems)
        assertEquals(0, summary.updatedItems)
        assertEquals(2, summary.importedDiaryEntries)

        val dune = mediaDao.getById("lb:xYz1")!!
        assertEquals("Dune: Part Two", dune.title)
        assertEquals(4.5f, dune.personalRating)
        assertEquals(LocalDate.of(2026, 3, 9).toEpochDay(), dune.watchedDateEpochDay)

        // Re-importing same CSV merges cleanly without duplicating items or diary entries
        val secondRun = importer.importRows(preview.rows, WatchStatus.WATCHED)
        assertEquals(0, secondRun.importedItems)
        assertEquals(2, secondRun.updatedItems)
        assertEquals(0, secondRun.importedDiaryEntries)
        assertEquals(2, mediaDao.getAll().size)
        assertEquals(2, diaryDao.getAll().size)
    }

    @Test
    fun parseAndImport_watchlistMatchesExistingLocalItemByTitleAndYear() = runTest {
        mediaDao.upsert(
            MediaItem(
                id = "tt0816692",
                mediaType = MediaType.MOVIE,
                title = "Interstellar",
                year = 2014,
                watchStatus = WatchStatus.WATCHED,
                personalRating = 5.0f,
                updatedAtEpochMillis = 500L,
            ).toEntity(),
        )

        val csv = """
            Date,Name,Year,Letterboxd URI
            2026-01-01,Interstellar,2014,https://boxd.it/4VZ8
            2026-01-02,Arrival,2016,https://boxd.it/aBC9
        """.trimIndent()

        val parsed = importer.parse(csv, "watchlist.csv") as LetterboxdParseResult.Success
        assertEquals(LetterboxdCsvKind.WATCHLIST, parsed.preview.detectedKind)

        val summary = importer.importRows(parsed.preview.rows, WatchStatus.WATCHLIST)
        assertEquals(1, summary.importedItems)
        assertEquals(1, summary.updatedItems)
        // Existing WATCHED status on Interstellar must not be downgraded to WATCHLIST
        assertEquals(WatchStatus.WATCHED.name, mediaDao.getById("tt0816692")!!.watchStatus)
        assertEquals(WatchStatus.WATCHLIST.name, mediaDao.getById("lb:aBC9")!!.watchStatus)
    }
}
