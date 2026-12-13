package io.github.cinetrack.ui.screens.stats

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.cinetrack.R
import io.github.cinetrack.domain.MonthlyWatchCount
import io.github.cinetrack.domain.NamedStatCount
import io.github.cinetrack.ui.theme.CineTrackEmphasizedType
import io.github.cinetrack.ui.theme.CineTrackShapeTokens
import java.time.Month
import java.time.format.TextStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    viewModel: StatsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val stats = state.stats
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
    ) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.stats_title),
                    style = CineTrackEmphasizedType.headlineMedium,
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
            scrollBehavior = scrollBehavior,
        )

        if (stats.availableYears.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 8.dp),
            ) {
                item(key = "year_all") {
                    val selected = stats.selectedYear == null
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.selectYear(null) },
                        label = { Text(stringResource(R.string.stats_all_time)) },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        } else {
                            null
                        },
                    )
                }
                items(stats.availableYears, key = { "year_$it" }) { year ->
                    val selected = stats.selectedYear == year
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.selectYear(year) },
                        label = { Text(year.toString()) },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        } else {
                            null
                        },
                    )
                }
            }
        }

        if (stats.totalTitlesWatched == 0) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(R.string.stats_empty_title),
                    style = CineTrackEmphasizedType.titleLarge,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.stats_empty_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "watch_time_hero") {
                    WatchTimeHeroCard(
                        totalMinutes = stats.totalWatchMinutes,
                        titlesWatched = stats.totalTitlesWatched,
                        episodesWatched = stats.episodesWatched,
                        rewatches = stats.rewatchesCount,
                    )
                }

                item(key = "monthly_chart") {
                    MonthlyActivityCard(monthly = stats.monthlyWatches)
                }

                if (stats.topGenres.isNotEmpty()) {
                    item(key = "top_genres") {
                        RankedBreakdownCard(
                            title = stringResource(R.string.stats_top_genres),
                            rows = stats.topGenres,
                        )
                    }
                }

                if (stats.topDirectors.isNotEmpty()) {
                    item(key = "top_directors") {
                        RankedBreakdownCard(
                            title = stringResource(R.string.stats_top_directors),
                            rows = stats.topDirectors,
                        )
                    }
                }

                if (stats.topActors.isNotEmpty()) {
                    item(key = "top_actors") {
                        RankedBreakdownCard(
                            title = stringResource(R.string.stats_top_actors),
                            rows = stats.topActors,
                        )
                    }
                }

                if (stats.topDecades.isNotEmpty()) {
                    item(key = "top_decades") {
                        RankedBreakdownCard(
                            title = stringResource(R.string.stats_top_decades),
                            rows = stats.topDecades,
                        )
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun WatchTimeHeroCard(
    totalMinutes: Long,
    titlesWatched: Int,
    episodesWatched: Int,
    rewatches: Int,
) {
    val totalHours = (totalMinutes / 60L).toInt()
    val totalDays = totalMinutes / 1440.0
    val colors = MaterialTheme.colorScheme

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            shape = CineTrackShapeTokens.CardContainer,
            color = colors.primaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.stats_watch_time),
                        style = CineTrackEmphasizedType.labelLarge,
                        color = colors.onPrimaryContainer.copy(alpha = 0.85f),
                    )
                }
                Text(
                    text = if (totalDays >= 1.0) {
                        stringResource(R.string.stats_hours_days_value, totalHours, totalDays)
                    } else {
                        stringResource(R.string.stats_hours_value, totalHours)
                    },
                    style = CineTrackEmphasizedType.displaySmall,
                    color = colors.onPrimaryContainer,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MiniStatTile(
                value = titlesWatched.toString(),
                label = stringResource(R.string.stats_titles_watched),
                modifier = Modifier.weight(1f),
            )
            MiniStatTile(
                value = episodesWatched.toString(),
                label = stringResource(R.string.home_stat_episodes),
                modifier = Modifier.weight(1f),
            )
            MiniStatTile(
                value = rewatches.toString(),
                label = stringResource(R.string.stats_rewatches),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MiniStatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CineTrackShapeTokens.CardContainer,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = value,
                style = CineTrackEmphasizedType.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MonthlyActivityCard(monthly: List<MonthlyWatchCount>) {
    val locale = LocalLocale.current.platformLocale
    val maxCount = remember(monthly) { monthly.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1 }

    Surface(
        shape = CineTrackShapeTokens.CardContainer,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_monthly_activity),
                style = CineTrackEmphasizedType.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                monthly.forEach { entry ->
                    val fraction by animateFloatAsState(
                        targetValue = if (entry.count == 0) 0.08f else (entry.count.toFloat() / maxCount).coerceIn(0.16f, 1f),
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f),
                        label = "monthBar_${entry.month}",
                    )
                    val monthLabel = remember(entry.month, locale) {
                        Month.of(entry.month).getDisplayName(TextStyle.NARROW, locale)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(fraction)
                                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                                    .background(
                                        if (entry.count > 0) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHighest
                                        },
                                    ),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = monthLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RankedBreakdownCard(
    title: String,
    rows: List<NamedStatCount>,
) {
    val maxCount = remember(rows) { rows.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1 }
    Surface(
        shape = CineTrackShapeTokens.CardContainer,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = CineTrackEmphasizedType.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            rows.forEach { row ->
                val ratio = (row.count.toFloat() / maxCount).coerceIn(0.08f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = row.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = row.count.toString(),
                            style = CineTrackEmphasizedType.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(ratio)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                }
            }
        }
    }
}
