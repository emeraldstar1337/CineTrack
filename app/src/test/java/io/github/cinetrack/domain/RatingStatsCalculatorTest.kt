package io.github.cinetrack.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RatingStatsCalculatorTest {

    @Test
    fun computeStats_emptyListReturnsZeroedHistogramAndNullAverage() {
        val stats = RatingStatsCalculator.computeStats(emptyList())
        assertEquals(0, stats.moviesWatched)
        assertEquals(0, stats.seriesTracked)
        assertEquals(0, stats.episodesWatched)
        assertEquals(0, stats.favoritesCount)
        assertEquals(0, stats.ratedCount)
        assertNull(stats.averageRating)
        assertEquals(10, stats.ratingDistribution.size)
        assertEquals(0.5f, stats.ratingDistribution.first().rating, 0.001f)
        assertEquals(5.0f, stats.ratingDistribution.last().rating, 0.001f)
        assertEquals(0, stats.ratingDistribution.sumOf { it.count })
    }

    @Test
    fun computeStats_aggregatesMoviesSeriesEpisodesFavoritesAndHalfStarHistogram() {
        val items = listOf(
            MediaItem(
                id = "tt0076759",
                mediaType = MediaType.MOVIE,
                title = "Star Wars",
                watchStatus = WatchStatus.WATCHED,
                personalRating = 4.5f,
                isFavorite = true,
            ),
            MediaItem(
                id = "tt0816692",
                mediaType = MediaType.MOVIE,
                title = "Interstellar",
                watchStatus = WatchStatus.WATCHED,
                personalRating = 5.0f,
                isFavorite = true,
            ),
            MediaItem(
                id = "tt0133093",
                mediaType = MediaType.MOVIE,
                title = "The Matrix",
                watchStatus = WatchStatus.WATCHLIST,
                personalRating = null,
            ),
            MediaItem(
                id = "tt0458290",
                mediaType = MediaType.SERIES,
                title = "The Clone Wars",
                watchStatus = WatchStatus.WATCHING,
                personalRating = 4.5f,
                currentSeason = 5,
                currentEpisode = 6,
                totalSeasons = 7,
                totalEpisodes = 133,
                seasonEpisodeCounts = mapOf(1 to 22, 2 to 22, 3 to 22, 4 to 22, 5 to 20, 6 to 13, 7 to 12),
            ),
            MediaItem(
                id = "tt0903747",
                mediaType = MediaType.SERIES,
                title = "Breaking Bad",
                watchStatus = WatchStatus.WATCHED,
                personalRating = 5.0f,
                isFavorite = true,
                currentSeason = 5,
                currentEpisode = 16,
                totalSeasons = 5,
                totalEpisodes = 62,
                seasonEpisodeCounts = mapOf(1 to 7, 2 to 13, 3 to 13, 4 to 13, 5 to 16),
            ),
        )

        val stats = RatingStatsCalculator.computeStats(items)
        assertEquals(2, stats.moviesWatched)
        assertEquals(2, stats.seriesTracked)
        assertEquals(94 + 62, stats.episodesWatched)
        assertEquals(3, stats.favoritesCount)
        assertEquals(4, stats.ratedCount)
        assertEquals(4.75f, stats.averageRating!!, 0.001f)

        val bucket45 = stats.ratingDistribution.first { it.rating == 4.5f }
        val bucket50 = stats.ratingDistribution.first { it.rating == 5.0f }
        assertEquals(2, bucket45.count)
        assertEquals(2, bucket50.count)
    }
}
