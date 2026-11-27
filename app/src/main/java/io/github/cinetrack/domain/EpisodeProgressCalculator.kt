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
