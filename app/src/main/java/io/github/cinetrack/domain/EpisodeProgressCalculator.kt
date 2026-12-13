package io.github.cinetrack.domain

import kotlin.math.max

object EpisodeProgressCalculator {

    fun watchedEpisodesCount(
        currentSeason: Int,
        currentEpisode: Int,
        seasonEpisodeCounts: Map<Int, Int>,
    ): Int {
        val safeSeason = max(1, currentSeason)
        val safeEpisode = max(0, currentEpisode)
        if (seasonEpisodeCounts.isEmpty()) {
            return safeEpisode
        }
        val priorEpisodes = seasonEpisodeCounts
            .filterKeys { it in 1 until safeSeason }
            .values
            .sumOf { max(0, it) }
        val maxInCurrent = seasonEpisodeCounts[safeSeason]?.takeIf { it > 0 }
        val clampedCurrent = if (maxInCurrent != null) {
            safeEpisode.coerceIn(0, maxInCurrent)
        } else {
            safeEpisode
        }
        return priorEpisodes + clampedCurrent
    }

    fun watchedEpisodesCount(item: MediaItem): Int {
        if (item.watchedEpisodes.isNotEmpty()) {
            return item.watchedEpisodes.size
        }
        return watchedEpisodesCount(
            currentSeason = item.currentSeason,
            currentEpisode = item.currentEpisode,
            seasonEpisodeCounts = item.seasonEpisodeCounts,
        )
    }

    fun effectiveWatchedEpisodeKeys(item: MediaItem): Set<String> {
        if (item.watchedEpisodes.isNotEmpty()) {
            return item.watchedEpisodes
        }
        val safeSeason = max(1, item.currentSeason)
        val safeEpisode = max(0, item.currentEpisode)
        val result = LinkedHashSet<String>()
        if (item.seasonEpisodeCounts.isNotEmpty()) {
            for ((season, count) in item.seasonEpisodeCounts.entries.sortedBy { it.key }) {
                if (season <= 0 || count <= 0) continue
                when {
                    season < safeSeason -> {
                        for (ep in 1..count) result.add(MediaItem.episodeKey(season, ep))
                    }
                    season == safeSeason -> {
                        val limit = safeEpisode.coerceIn(0, count)
                        for (ep in 1..limit) result.add(MediaItem.episodeKey(season, ep))
                    }
                }
            }
        } else if (safeEpisode > 0) {
            for (ep in 1..safeEpisode) {
                result.add(MediaItem.episodeKey(safeSeason, ep))
            }
        }
        return result
    }

    fun deriveCursorFromWatchedKeys(keys: Set<String>): Pair<Int, Int> {
        val highest = keys
            .mapNotNull { MediaItem.parseEpisodeKey(it) }
            .maxWithOrNull(compareBy<Pair<Int, Int>> { it.first }.thenBy { it.second })
        return highest ?: (1 to 0)
    }

    fun allEpisodeKeys(seasonEpisodeCounts: Map<Int, Int>): Set<String> {
        val result = LinkedHashSet<String>()
        for ((season, count) in seasonEpisodeCounts.entries.sortedBy { it.key }) {
            if (season <= 0 || count <= 0) continue
            for (ep in 1..count) {
                result.add(MediaItem.episodeKey(season, ep))
            }
        }
        return result
    }

    fun progressFraction(watchedCount: Int, totalEpisodes: Int): Float {
        if (totalEpisodes <= 0) return 0f
        return (watchedCount.toFloat() / totalEpisodes.toFloat()).coerceIn(0f, 1f)
    }

    fun advanceOneEpisode(
        currentSeason: Int,
        currentEpisode: Int,
        totalSeasons: Int,
        totalEpisodes: Int,
        seasonEpisodeCounts: Map<Int, Int>,
    ): EpisodeAdvanceResult {
        val safeSeason = max(1, currentSeason)
        val safeEpisode = max(0, currentEpisode)
        val effectiveTotalSeasons = max(
            totalSeasons,
            seasonEpisodeCounts.keys.filter { it > 0 }.maxOrNull() ?: safeSeason,
        )
        val effectiveTotalEpisodes = if (totalEpisodes > 0) {
            totalEpisodes
        } else {
            seasonEpisodeCounts.filterKeys { it > 0 }.values.sumOf { max(0, it) }
        }

        val currentSeasonMax = seasonEpisodeCounts[safeSeason]?.takeIf { it > 0 }
        var newSeason = safeSeason
        var newEpisode = safeEpisode
        var rolledOver = false

        if (currentSeasonMax != null) {
            if (safeEpisode < currentSeasonMax) {
                newEpisode = safeEpisode + 1
            } else {
                val nextSeason = seasonEpisodeCounts.keys
                    .filter { it > safeSeason && (seasonEpisodeCounts[it] ?: 0) > 0 }
                    .minOrNull()
                    ?: (if (safeSeason < effectiveTotalSeasons && seasonEpisodeCounts.isEmpty()) safeSeason + 1 else null)
                if (nextSeason != null) {
                    newSeason = nextSeason
                    newEpisode = 1
                    rolledOver = true
                } else {
                    newEpisode = currentSeasonMax
                }
            }
        } else {
            val currentWatched = watchedEpisodesCount(safeSeason, safeEpisode, seasonEpisodeCounts)
            newEpisode = if (effectiveTotalEpisodes > 0 && currentWatched >= effectiveTotalEpisodes) {
                safeEpisode
            } else {
                safeEpisode + 1
            }
        }

        val watchedCount = watchedEpisodesCount(newSeason, newEpisode, seasonEpisodeCounts)
        val completed = effectiveTotalEpisodes > 0 && watchedCount >= effectiveTotalEpisodes

        return EpisodeAdvanceResult(
            newSeason = newSeason,
            newEpisode = newEpisode,
            watchedEpisodesCount = watchedCount,
            rolledOverSeason = rolledOver,
            completedSeries = completed,
        )
    }

    fun hasNewEpisodesAvailable(
        status: WatchStatus,
        watchedCount: Int,
        totalEpisodes: Int,
    ): Boolean = status == WatchStatus.WATCHED && totalEpisodes > 0 && watchedCount < totalEpisodes
}
