package io.github.cinetrack.ui.screens.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.cinetrack.R
import io.github.cinetrack.domain.EpisodeProgressCalculator
import io.github.cinetrack.domain.LibraryStats
import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.RatingBucket
import io.github.cinetrack.domain.ThemeMode
import io.github.cinetrack.ui.components.CompactStarStrip
import io.github.cinetrack.ui.components.ExpressiveAvatar
import io.github.cinetrack.ui.components.PosterArtwork
import io.github.cinetrack.ui.components.WavyEpisodeProgress
import io.github.cinetrack.ui.components.formatHalfStar
import io.github.cinetrack.ui.theme.CineTrackEmphasizedType
import io.github.cinetrack.ui.theme.CineTrackRadii
import io.github.cinetrack.ui.theme.CineTrackShapeTokens
import io.github.cinetrack.ui.theme.favoriteColorsFor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    contentPadding: PaddingValues,
    snackbarHostState: SnackbarHostState,
    onOpenDetail: (MediaItem) -> Unit,
    onExploreClick: () -> Unit,
    onRatingBarClick: (Float) -> Unit,
    onOpenStats: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var showProfileDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel, resources) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeEvent.EpisodeRollover -> {
                    val result = snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.snackbar_episode_rollover, event.season, event.episode),
                        actionLabel = resources.getString(R.string.action_undo),
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoEpisodeAdvance(event.previousSnapshot)
                    }
                }
                is HomeEvent.SeriesCompleted -> {
                    val result = snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.snackbar_series_completed, event.title),
                        actionLabel = resources.getString(R.string.action_undo),
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoEpisodeAdvance(event.previousSnapshot, event.createdDiaryEntryId)
                    }
                }
            }
        }
    }

    val effectiveName = state.displayName.ifBlank { stringResource(R.string.default_profile_name) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
    ) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.nav_home),
                    style = CineTrackEmphasizedType.headlineMedium,
                )
            },
            actions = {
                IconButton(onClick = viewModel::cycleThemeMode) {
                    Icon(
                        imageVector = when (state.themeMode) {
                            ThemeMode.DARK -> Icons.Rounded.DarkMode
                            ThemeMode.LIGHT -> Icons.Rounded.LightMode
                            ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                        },
                        contentDescription = stringResource(R.string.home_toggle_theme),
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .clip(CircleShape)
                        .clickable { showProfileDialog = true },
                ) {
                    Row(
                        modifier = Modifier.padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ExpressiveAvatar(initial = effectiveName, size = 30.dp)
                        Text(
                            text = effectiveName,
                            style = CineTrackEmphasizedType.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
            scrollBehavior = scrollBehavior,
        )

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 108.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "stats_bento", contentType = "bento", span = { GridItemSpan(maxLineSpan) }) {
                StatsBentoSection(stats = state.stats)
            }

            if (!state.isEmptyLibrary) {
                item(key = "year_in_review_cta", contentType = "stats_cta", span = { GridItemSpan(maxLineSpan) }) {
                    Surface(
                        shape = CineTrackShapeTokens.CardContainer,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CineTrackShapeTokens.CardContainer)
                            .clickable(onClick = onOpenStats),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(CineTrackRadii.Medium))
                                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BarChart,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.home_stats_cta),
                                    style = CineTrackEmphasizedType.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.home_stats_cta_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (state.stats.ratedCount > 0) {
                item(key = "rating_histogram", contentType = "histogram", span = { GridItemSpan(maxLineSpan) }) {
                    RatingDistributionCard(
                        stats = state.stats,
                        onBarClick = onRatingBarClick,
                    )
                }
            }

            if (state.continueWatching.isNotEmpty()) {
                item(key = "continue_header", contentType = "header", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = stringResource(R.string.home_continue_watching),
                        style = CineTrackEmphasizedType.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                item(key = "continue_carousel", contentType = "carousel", span = { GridItemSpan(maxLineSpan) }) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(
                            items = state.continueWatching,
                            key = { "cw_${it.id}" },
                            contentType = { "continue_card" },
                        ) { series ->
                            ContinueWatchingCard(
                                item = series,
                                onOpen = { onOpenDetail(series) },
                                onAdvanceEpisode = { viewModel.advanceEpisode(series.id) },
                            )
                        }
                    }
                }
            }

            if (state.isEmptyLibrary) {
                item(key = "empty_home", contentType = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    HomeEmptyCard(onExploreClick = onExploreClick)
                }
            } else if (state.recentlyLogged.isNotEmpty()) {
                item(key = "recent_header", contentType = "header", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = stringResource(R.string.home_recently_logged),
                        style = CineTrackEmphasizedType.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                items(
                    items = state.recentlyLogged,
                    key = { "recent_${it.id}" },
                    contentType = { "poster_tile" },
                ) { item ->
                    LetterboxdPosterTile(
                        item = item,
                        onClick = { onOpenDetail(item) },
                    )
                }
            }
        }
    }

    if (showProfileDialog) {
        EditDisplayNameDialog(
            initialName = state.displayName,
            onDismiss = { showProfileDialog = false },
            onSave = { name ->
                viewModel.updateDisplayName(name)
                showProfileDialog = false
            },
        )
    }
}

@Composable
private fun StatsBentoSection(stats: LibraryStats) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            shape = CineTrackShapeTokens.CardContainer,
            color = colors.primaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(CineTrackRadii.Medium))
                            .background(colors.onPrimaryContainer.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = colors.onPrimaryContainer,
                        )
                    }
                    Column {
                        Text(
                            text = stats.moviesWatched.toString(),
                            style = CineTrackEmphasizedType.displaySmall,
                            color = colors.onPrimaryContainer,
                        )
                        Text(
                            text = stringResource(R.string.home_stat_movies),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                    }
                }

                if (stats.favoritesCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = colors.onPrimaryContainer.copy(alpha = 0.14f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = colors.onPrimaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stats.favoritesCount.toString(),
                                style = CineTrackEmphasizedType.labelLarge,
                                color = colors.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CompactStatCard(
                value = stats.seriesTracked.toString(),
                label = stringResource(R.string.home_stat_series),
                icon = Icons.Rounded.Tv,
                containerColor = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            CompactStatCard(
                value = stats.episodesWatched.toString(),
                label = stringResource(R.string.home_stat_episodes),
                icon = Icons.Rounded.Timer,
                containerColor = colors.tertiaryContainer,
                contentColor = colors.onTertiaryContainer,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CompactStatCard(
    value: String,
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CineTrackShapeTokens.CardContainer,
        color = containerColor,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = value,
                style = CineTrackEmphasizedType.headlineMedium,
                color = contentColor,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RatingDistributionCard(
    stats: LibraryStats,
    onBarClick: (Float) -> Unit,
) {
    val maxCount = remember(stats.ratingDistribution) {
        stats.ratingDistribution.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
    }
    Surface(
        shape = CineTrackShapeTokens.CardContainer,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_rating_distribution),
                    style = CineTrackEmphasizedType.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                stats.averageRating?.let { avg ->
                    Text(
                        text = stringResource(R.string.home_avg_rating, avg, stats.ratedCount),
                        style = CineTrackEmphasizedType.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(76.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                stats.ratingDistribution.forEach { bucket: RatingBucket ->
                    val fraction by animateFloatAsState(
                        targetValue = if (bucket.count == 0) 0.08f else (bucket.count.toFloat() / maxCount).coerceIn(0.14f, 1f),
                        animationSpec = spring(dampingRatio = 0.8f, stiffness = 380f),
                        label = "histBar_${bucket.rating}",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = bucket.count > 0) { onBarClick(bucket.rating) },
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
                                        if (bucket.count > 0) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHighest
                                        },
                                    ),
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (bucket.rating % 1f == 0f) formatHalfStar(bucket.rating) else "·",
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
private fun ContinueWatchingCard(
    item: MediaItem,
    onOpen: () -> Unit,
    onAdvanceEpisode: () -> Unit,
) {
    val watched = remember(item.currentSeason, item.currentEpisode, item.seasonEpisodeCounts, item.watchedEpisodes) {
        EpisodeProgressCalculator.watchedEpisodesCount(item)
    }
    val progress = remember(watched, item.totalEpisodes) {
        EpisodeProgressCalculator.progressFraction(watched, item.totalEpisodes)
    }
    val innerRadius = CineTrackRadii.opticalInner(CineTrackRadii.LargeIncreased, 12.dp)

    Surface(
        shape = CineTrackShapeTokens.CardContainer,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .width(280.dp)
            .clip(CineTrackShapeTokens.CardContainer)
            .clickable(onClick = onOpen),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PosterArtwork(
                posterUrl = item.posterUrl,
                title = item.title,
                mediaType = item.mediaType,
                shape = RoundedCornerShape(innerRadius),
                modifier = Modifier.width(80.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = item.title,
                    style = CineTrackEmphasizedType.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.home_season_ep_short, item.currentSeason, item.currentEpisode),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (item.totalEpisodes > 0) {
                    WavyEpisodeProgress(progress = progress)
                }
                FilledTonalButton(
                    onClick = onAdvanceEpisode,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.height(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.home_episode_plus_one),
                        style = CineTrackEmphasizedType.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun LetterboxdPosterTile(
    item: MediaItem,
    onClick: () -> Unit,
) {
    val favoriteColors = favoriteColorsFor(MaterialTheme.colorScheme.surface.luminance() < 0.5f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CineTrackShapeTokens.PosterTileTouch)
            .clickable(onClick = onClick)
            .padding(bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PosterArtwork(
            posterUrl = item.posterUrl,
            title = item.title,
            mediaType = item.mediaType,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (item.personalRating != null) {
                CompactStarStrip(rating = item.personalRating)
            } else {
                Text(
                    text = item.year?.toString().orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (item.isFavorite) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = favoriteColors.iconTint,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

@Composable
private fun HomeEmptyCard(onExploreClick: () -> Unit) {
    Surface(
        shape = CineTrackShapeTokens.CardContainer,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = stringResource(R.string.home_empty_title),
                style = CineTrackEmphasizedType.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.home_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onExploreClick,
                modifier = Modifier.padding(top = 4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Explore,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.home_explore_cta),
                    style = CineTrackEmphasizedType.labelLarge,
                )
            }
        }
    }
}

@Composable
fun EditDisplayNameDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by rememberSaveable(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_profile_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= 28) text = it },
                singleLine = true,
                label = { Text(stringResource(R.string.edit_profile_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(text) }) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
