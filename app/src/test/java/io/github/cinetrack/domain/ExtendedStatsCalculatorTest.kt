package io.github.cinetrack.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class ExtendedStatsCalculatorTest {

    @Test
    fun computesWatchTimeMonthlyActivityGenresDirectorsActorsAndYearFiltering() {
        val items = listOf(
            MediaItem(
                id = "tt1",
                mediaType = MediaType.MOVIE,
                title = "Interstellar",
                year = 2014,
                genres = listOf("Sci-Fi", "Drama"),
                director = "Christopher Nolan",
                cast = listOf("Matthew McConaughey", "Anne Hathaway"),
                runtimeMinutes = 169,
                watchStatus = WatchStatus.WATCHED,
                personalRating = 5.0f,
                watchedDateEpochDay = LocalDate.of(2026, 2, 10).toEpochDay(),
            ),
            MediaItem(
                id = "tt2",
                mediaType = MediaType.MOVIE,
                title = "Inception",
                year = 2010,
                genres = listOf("Sci-Fi", "Action"),
                director = "Christopher Nolan",
                cast = listOf("Leonardo DiCaprio"),
                runtimeMinutes = 148,
                watchStatus = WatchStatus.WATCHED,
                personalRating = 4.5f,
                watchedDateEpochDay = LocalDate.of(2025, 11, 5).toEpochDay(),
            ),
            MediaItem(
                id = "tt3",
                mediaType = MediaType.SERIES,
                title = "Andor",
                year = 2022,
                genres = listOf("Sci-Fi", "Drama"),
                director = "Tony Gilroy",
                cast = listOf("Diego Luna"),
                runtimeMinutes = 50,
                watchStatus = WatchStatus.WATCHING,
                currentSeason = 1,
                currentEpisode = 4,
                totalEpisodes = 12,
                seasonEpisodeCounts = mapOf(1 to 12),
                watchedDateEpochDay = LocalDate.of(2026, 2, 20).toEpochDay(),
            ),
        )

        val diary = listOf(
            DiaryEntry(id = 1, mediaId = "tt1", watchedDateEpochDay = LocalDate.of(2026, 2, 10).toEpochDay(), rating = 5.0f),
            DiaryEntry(id = 2, mediaId = "tt1", watchedDateEpochDay = LocalDate.of(2026, 5, 1).toEpochDay(), rating = 5.0f, isRewatch = true),
            DiaryEntry(id = 3, mediaId = "tt2", watchedDateEpochDay = LocalDate.of(2025, 11, 5).toEpochDay(), rating = 4.5f),
        )

        val allTime = ExtendedStatsCalculator.compute(items, diary, selectedYear = null)
        assertEquals(listOf(2026, 2025), allTime.availableYears)
        assertEquals(3, allTime.totalTitlesWatched)
        assertEquals(2, allTime.moviesWatched)
        assertEquals(1, allTime.seriesTracked)
        assertEquals(4, allTime.episodesWatched)
        // Interstellar x2 watches (338) + Inception (148) + Andor 4*50 (200) = 686
        assertEquals(686L, allTime.totalWatchMinutes)
        assertEquals(1, allTime.rewatchesCount)
        assertEquals("Sci-Fi", allTime.topGenres.first().name)
        assertEquals(3, allTime.topGenres.first().count)
        assertEquals("Christopher Nolan", allTime.topDirectors.first().name)
        assertEquals(2, allTime.topDirectors.first().count)
        assertEquals("2010s", allTime.topDecades.first().name)

        val only2026 = ExtendedStatsCalculator.compute(items, diary, selectedYear = 2026)
        assertEquals(2, only2026.totalTitlesWatched)
        assertEquals(1, only2026.moviesWatched)
        assertEquals(2, only2026.monthlyWatches.first { it.month == 2 }.count) // tt1 diary + tt3 watchedDate
        assertEquals(1, only2026.monthlyWatches.first { it.month == 5 }.count) // tt1 rewatch
    }
}
