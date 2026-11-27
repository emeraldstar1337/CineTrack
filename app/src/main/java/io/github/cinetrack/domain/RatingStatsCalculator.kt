package io.github.cinetrack.domain

import kotlin.math.roundToInt

object RatingStatsCalculator {

    private val halfStarSteps: List<Float> = (1..10).map { it * 0.5f }

    fun computeStats(items: List<MediaItem>): LibraryStats {
        var moviesWatched = 0
        var seriesTracked = 0
        var episodesWatched = 0
        var favoritesCount = 0

        val bucketCounts = LinkedHashMap<Float, Int>(10).apply {
            halfStarSteps.forEach { put(it, 0) }
        }
        var ratingSum = 0.0
        var ratedCount = 0

        for (item in items) {
            if (item.isFavorite) favoritesCount++

            when (item.mediaType) {
                MediaType.MOVIE -> {
                    if (item.watchStatus == WatchStatus.WATCHED) {
                        moviesWatched++
                    }
                }
                MediaType.SERIES -> {
                    if (item.watchStatus == WatchStatus.WATCHING || item.watchStatus == WatchStatus.WATCHED) {
                        seriesTracked++
                        val count = EpisodeProgressCalculator.watchedEpisodesCount(
                            currentSeason = item.currentSeason,
                            currentEpisode = item.currentEpisode,
                            seasonEpisodeCounts = item.seasonEpisodeCounts,
                        )
                        episodesWatched += if (item.watchStatus == WatchStatus.WATCHED && count == 0 && item.totalEpisodes > 0) {
                            item.totalEpisodes
                        } else {
                            count
                        }
                    }
                }
            }

            val rawRating = item.personalRating
            if (rawRating != null && rawRating > 0f) {
                val snapped = ((rawRating * 2f).roundToInt().coerceIn(1, 10)) / 2f
                bucketCounts[snapped] = (bucketCounts[snapped] ?: 0) + 1
                ratingSum += snapped
                ratedCount++
            }
        }

        val average = if (ratedCount > 0) (ratingSum / ratedCount).toFloat() else null
        val distribution = halfStarSteps.map { step ->
            RatingBucket(rating = step, count = bucketCounts[step] ?: 0)
        }

        return LibraryStats(
            moviesWatched = moviesWatched,
            seriesTracked = seriesTracked,
            episodesWatched = episodesWatched,
            favoritesCount = favoritesCount,
            ratedCount = ratedCount,
            averageRating = average,
            ratingDistribution = distribution,
        )
    }
}
