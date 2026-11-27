package io.github.cinetrack.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeProgressCalculatorTest {

    private val cloneWarsSeasons = mapOf(
        1 to 22,
        2 to 22,
        3 to 22,
        4 to 22,
        5 to 20,
        6 to 13,
        7 to 12,
    )

    @Test
    fun watchedEpisodesCount_sumsEarlierSeasonsPlusCurrentEpisode() {
        val count = EpisodeProgressCalculator.watchedEpisodesCount(
            currentSeason = 5,
            currentEpisode = 6,
            seasonEpisodeCounts = cloneWarsSeasons,
        )
        assertEquals(94, count)
    }

    @Test
    fun watchedEpisodesCount_handlesEmptySeasonMapGracefully() {
        val count = EpisodeProgressCalculator.watchedEpisodesCount(
            currentSeason = 1,
            currentEpisode = 4,
            seasonEpisodeCounts = emptyMap(),
        )
        assertEquals(4, count)
    }

    @Test
    fun progressFraction_guardsZeroTotalEpisodes() {
        assertEquals(0f, EpisodeProgressCalculator.progressFraction(5, 0), 0.0001f)
        assertEquals(0.7067f, EpisodeProgressCalculator.progressFraction(94, 133), 0.001f)
        assertEquals(1f, EpisodeProgressCalculator.progressFraction(150, 133), 0.0001f)
    }

    @Test
    fun advanceOneEpisode_incrementsWithinSameSeason() {
        val result = EpisodeProgressCalculator.advanceOneEpisode(
            currentSeason = 5,
            currentEpisode = 6,
            totalSeasons = 7,
            totalEpisodes = 133,
            seasonEpisodeCounts = cloneWarsSeasons,
        )
        assertEquals(5, result.newSeason)
        assertEquals(7, result.newEpisode)
        assertEquals(95, result.watchedEpisodesCount)
        assertFalse(result.rolledOverSeason)
        assertFalse(result.completedSeries)
    }

    @Test
    fun advanceOneEpisode_rollsOverToNextSeasonAtEndOfSeason() {
        val result = EpisodeProgressCalculator.advanceOneEpisode(
            currentSeason = 5,
            currentEpisode = 20,
            totalSeasons = 7,
            totalEpisodes = 133,
            seasonEpisodeCounts = cloneWarsSeasons,
        )
        assertEquals(6, result.newSeason)
        assertEquals(1, result.newEpisode)
        assertEquals(109, result.watchedEpisodesCount)
        assertTrue(result.rolledOverSeason)
        assertFalse(result.completedSeries)
    }

    @Test
    fun advanceOneEpisode_completesSeriesOnFinalEpisodeAndDoesNotOverflowOnRepeat() {
        val finish = EpisodeProgressCalculator.advanceOneEpisode(
            currentSeason = 7,
            currentEpisode = 11,
            totalSeasons = 7,
            totalEpisodes = 133,
            seasonEpisodeCounts = cloneWarsSeasons,
        )
        assertEquals(7, finish.newSeason)
        assertEquals(12, finish.newEpisode)
        assertEquals(133, finish.watchedEpisodesCount)
        assertFalse(finish.rolledOverSeason)
        assertTrue(finish.completedSeries)

        val repeat = EpisodeProgressCalculator.advanceOneEpisode(
            currentSeason = 7,
            currentEpisode = 12,
            totalSeasons = 7,
            totalEpisodes = 133,
            seasonEpisodeCounts = cloneWarsSeasons,
        )
        assertEquals(7, repeat.newSeason)
        assertEquals(12, repeat.newEpisode)
        assertEquals(133, repeat.watchedEpisodesCount)
        assertTrue(repeat.completedSeries)
    }

    @Test
    fun advanceOneEpisode_handlesUnknownTotalEpisodesWithoutCrash() {
        val result = EpisodeProgressCalculator.advanceOneEpisode(
            currentSeason = 1,
            currentEpisode = 3,
            totalSeasons = 1,
            totalEpisodes = 0,
            seasonEpisodeCounts = emptyMap(),
        )
        assertEquals(1, result.newSeason)
        assertEquals(4, result.newEpisode)
        assertEquals(4, result.watchedEpisodesCount)
        assertFalse(result.completedSeries)
    }

    @Test
    fun hasNewEpisodesAvailable_onlyTrueForWatchedSeriesWithUnwatchedEpisodes() {
        assertTrue(
            EpisodeProgressCalculator.hasNewEpisodesAvailable(
                status = WatchStatus.WATCHED,
                watchedCount = 133,
                totalEpisodes = 140,
            )
        )
        assertFalse(
            EpisodeProgressCalculator.hasNewEpisodesAvailable(
                status = WatchStatus.WATCHED,
                watchedCount = 133,
                totalEpisodes = 133,
            )
        )
        assertFalse(
            EpisodeProgressCalculator.hasNewEpisodesAvailable(
                status = WatchStatus.WATCHING,
                watchedCount = 50,
                totalEpisodes = 140,
            )
        )
    }

    @Test
    fun advanceOneEpisode_capsAtTotalEpisodesWhenSeasonMapIsEmpty() {
        val capped = EpisodeProgressCalculator.advanceOneEpisode(
            currentSeason = 1,
            currentEpisode = 10,
            totalSeasons = 1,
            totalEpisodes = 10,
            seasonEpisodeCounts = emptyMap(),
        )
        assertEquals(1, capped.newSeason)
        assertEquals(10, capped.newEpisode)
        assertEquals(10, capped.watchedEpisodesCount)
        assertTrue(capped.completedSeries)
    }
}
