package io.github.cinetrack.domain

import java.time.LocalDate
import kotlin.math.roundToInt

object ExtendedStatsCalculator {

    private const val DEFAULT_EPISODE_MINUTES = 45

    fun compute(
        items: List<MediaItem>,
        diaryEntries: List<DiaryEntry>,
        selectedYear: Int? = null,
    ): ExtendedStats {
        val itemsById = items.associateBy { it.id }

        val years = LinkedHashSet<Int>()
        for (entry in diaryEntries) {
            years.add(LocalDate.ofEpochDay(entry.watchedDateEpochDay).year)
        }
        for (item in items) {
            val day = item.watchedDateEpochDay ?: continue
            if (item.watchStatus == WatchStatus.WATCHED || item.watchStatus == WatchStatus.WATCHING) {
                years.add(LocalDate.ofEpochDay(day).year)
            }
        }
        val availableYears = years.sortedDescending()

        val entriesInScope = if (selectedYear == null) {
            diaryEntries
        } else {
            diaryEntries.filter { LocalDate.ofEpochDay(it.watchedDateEpochDay).year == selectedYear }
        }

        val entryMediaIdsInScope = entriesInScope.map { it.mediaId }.toHashSet()
        val scopedItems = if (selectedYear == null) {
            items.filter { it.watchStatus == WatchStatus.WATCHED || it.watchStatus == WatchStatus.WATCHING }
        } else {
            items.filter { item ->
                item.id in entryMediaIdsInScope || (
                    (item.watchStatus == WatchStatus.WATCHED || item.watchStatus == WatchStatus.WATCHING) &&
                        item.watchedDateEpochDay?.let { LocalDate.ofEpochDay(it).year == selectedYear } == true
                    )
            }
        }

        var moviesWatched = 0
        var seriesTracked = 0
        var episodesWatched = 0
        var totalWatchMinutes = 0L

        val entriesCountByMedia = entriesInScope.groupingBy { it.mediaId }.eachCount()

        for (item in scopedItems) {
            when (item.mediaType) {
                MediaType.MOVIE -> {
                    val isMovieWatched = item.watchStatus == WatchStatus.WATCHED || item.id in entryMediaIdsInScope
                    if (isMovieWatched) {
                        moviesWatched++
                        val watchMultiplier = maxOf(1, entriesCountByMedia[item.id] ?: 1)
                        val runtime = item.runtimeMinutes?.takeIf { it > 0 } ?: 0
                        totalWatchMinutes += runtime.toLong() * watchMultiplier.toLong()
                    }
                }
                MediaType.SERIES -> {
                    if (item.watchStatus == WatchStatus.WATCHING || item.watchStatus == WatchStatus.WATCHED || item.id in entryMediaIdsInScope) {
                        seriesTracked++
                        val epCount = EpisodeProgressCalculator.watchedEpisodesCount(item).let { count ->
                            if (item.watchStatus == WatchStatus.WATCHED && count == 0 && item.totalEpisodes > 0) {
                                item.totalEpisodes
                            } else {
                                count
                            }
                        }
                        episodesWatched += epCount
                        val epRuntime = item.runtimeMinutes?.takeIf { it > 0 } ?: DEFAULT_EPISODE_MINUTES
                        totalWatchMinutes += epRuntime.toLong() * epCount.toLong()
                    }
                }
            }
        }

        val monthBuckets = IntArray(12)
        val countedItemIdsInMonths = HashSet<String>()
        for (entry in entriesInScope) {
            val monthIndex = LocalDate.ofEpochDay(entry.watchedDateEpochDay).monthValue - 1
            if (monthIndex in 0..11) {
                monthBuckets[monthIndex]++
            }
            countedItemIdsInMonths.add(entry.mediaId)
        }
        // Include watched items that have a watchedDateEpochDay but no diary entry in scope
        for (item in scopedItems) {
            if (item.id in countedItemIdsInMonths) continue
            val day = item.watchedDateEpochDay ?: continue
            val date = LocalDate.ofEpochDay(day)
            if (selectedYear == null || date.year == selectedYear) {
                monthBuckets[date.monthValue - 1]++
            }
        }

        val monthlyWatches = (1..12).map { month ->
            MonthlyWatchCount(month = month, count = monthBuckets[month - 1])
        }

        val genreCounts = LinkedHashMap<String, Int>()
        val directorCounts = LinkedHashMap<String, Int>()
        val actorCounts = LinkedHashMap<String, Int>()
        val decadeCounts = LinkedHashMap<Int, Int>()

        var ratingSum = 0.0
        var ratedCount = 0

        for (item in scopedItems) {
            for (genre in item.genres) {
                val cleaned = genre.trim()
                if (cleaned.isNotEmpty()) {
                    genreCounts[cleaned] = (genreCounts[cleaned] ?: 0) + 1
                }
            }
            item.director
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.forEach { director ->
                    directorCounts[director] = (directorCounts[director] ?: 0) + 1
                }
            for (actor in item.cast) {
                val cleaned = actor.trim()
                if (cleaned.isNotEmpty()) {
                    actorCounts[cleaned] = (actorCounts[cleaned] ?: 0) + 1
                }
            }
            item.year?.takeIf { it in 1880..2100 }?.let { y ->
                val decade = (y / 10) * 10
                decadeCounts[decade] = (decadeCounts[decade] ?: 0) + 1
            }

            val rating = if (selectedYear == null) {
                item.personalRating
            } else {
                entriesInScope.firstOrNull { it.mediaId == item.id && it.rating != null }?.rating
                    ?: item.personalRating
            }
            if (rating != null && rating > 0f) {
                val snapped = ((rating * 2f).roundToInt().coerceIn(1, 10)) / 2f
                ratingSum += snapped
                ratedCount++
            }
        }

        val rewatchesCount = entriesInScope.count { it.isRewatch && it.mediaId in itemsById }
        val avgRating = if (ratedCount > 0) (ratingSum / ratedCount).toFloat() else null

        val topGenres = genreCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(6)
            .map { NamedStatCount(it.key, it.value) }

        val topDirectors = directorCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(5)
            .map { NamedStatCount(it.key, it.value) }

        val topActors = actorCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(5)
            .map { NamedStatCount(it.key, it.value) }

        val topDecades = decadeCounts.entries
            .sortedWith(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenByDescending { it.key })
            .take(5)
            .map { NamedStatCount("${it.key}s", it.value) }

        return ExtendedStats(
            selectedYear = selectedYear,
            availableYears = availableYears,
            totalTitlesWatched = moviesWatched + seriesTracked,
            moviesWatched = moviesWatched,
            seriesTracked = seriesTracked,
            episodesWatched = episodesWatched,
            totalWatchMinutes = totalWatchMinutes,
            averageRating = avgRating,
            ratedCount = ratedCount,
            rewatchesCount = rewatchesCount,
            monthlyWatches = monthlyWatches,
            topGenres = topGenres,
            topDirectors = topDirectors,
            topActors = topActors,
            topDecades = topDecades,
        )
    }
}
