package io.github.cinetrack.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.cinetrack.R
import io.github.cinetrack.domain.DiaryEntryWithMedia
import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.WatchStatus
import io.github.cinetrack.ui.components.CompactStarStrip
import io.github.cinetrack.ui.components.ConnectedOptionGroup
import io.github.cinetrack.ui.components.PosterArtwork
import io.github.cinetrack.ui.components.formatHalfStar
import io.github.cinetrack.ui.theme.CineTrackEmphasizedType
import io.github.cinetrack.ui.theme.CineTrackShapeTokens
import io.github.cinetrack.ui.theme.favoriteColorsFor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    contentPadding: PaddingValues,
    onOpenDetail: (MediaItem) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var showSortMenu by remember { mutableStateOf(false) }

    val allLabel = stringResource(R.string.filter_all)
    val moviesLabel = stringResource(R.string.filter_movies)
    val seriesLabel = stringResource(R.string.filter_series)
    val typeOptions = remember(allLabel, moviesLabel, seriesLabel) {
        listOf(
            null to allLabel,
            MediaType.MOVIE to moviesLabel,
            MediaType.SERIES to seriesLabel,
        )
    }

    val statusAllLabel = stringResource(R.string.filter_all)
    val statusWatchingLabel = stringResource(R.string.status_watching)
    val statusWatchlistLabel = stringResource(R.string.status_watchlist)
    val statusWatchedLabel = stringResource(R.string.status_watched)
    val statusFavoritesLabel = stringResource(R.string.status_favorites)
    val statusDroppedLabel = stringResource(R.string.status_dropped)
    val statusChips = remember(
        statusAllLabel,
        statusWatchingLabel,
        statusWatchlistLabel,
        statusWatchedLabel,
        statusFavoritesLabel,
        statusDroppedLabel,
    ) {
        listOf(
            LibraryStatusFilter.ALL to statusAllLabel,
            LibraryStatusFilter.WATCHING to statusWatchingLabel,
            LibraryStatusFilter.WATCHLIST to statusWatchlistLabel,
            LibraryStatusFilter.WATCHED to statusWatchedLabel,
            LibraryStatusFilter.FAVORITES to statusFavoritesLabel,
            LibraryStatusFilter.DROPPED to statusDroppedLabel,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
    ) {
        TopAppBar(
            title = {
                Text(
                    text = if (state.viewMode == LibraryViewMode.DIARY) {
                        stringResource(R.string.library_view_diary)
                    } else {
                        stringResource(R.string.library_title)
                    },
                    style = CineTrackEmphasizedType.headlineMedium,
                )
            },
            actions = {
                IconButton(onClick = viewModel::toggleViewMode) {
                    Icon(
                        imageVector = if (state.viewMode == LibraryViewMode.GRID) {
                            Icons.Rounded.CalendarMonth
                        } else {
                            Icons.Rounded.GridView
                        },
                        contentDescription = if (state.viewMode == LibraryViewMode.GRID) {
                            stringResource(R.string.library_view_diary)
                        } else {
                            stringResource(R.string.library_view_grid)
                        },
                    )
                }
                if (state.viewMode == LibraryViewMode.GRID) {
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = stringResource(R.string.library_sort),
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                        ) {
                            val sortOptions = listOf(
                                LibrarySortOrder.RECENT to R.string.sort_recent,
                                LibrarySortOrder.RATING to R.string.sort_rating,
                                LibrarySortOrder.YEAR to R.string.sort_year,
                                LibrarySortOrder.TITLE to R.string.sort_title,
                            )
                            sortOptions.forEach { (order, labelRes) ->
                                val selected = state.sortOrder == order
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(labelRes),
                                            style = if (selected) {
                                                CineTrackEmphasizedType.labelLarge
                                            } else {
                                                MaterialTheme.typography.bodyLarge
                                            },
                                        )
                                    },
                                    trailingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        viewModel.setSortOrder(order)
                                        showSortMenu = false
                                    },
                                )
                            }
                        }
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
            scrollBehavior = scrollBehavior,
        )

        ConnectedOptionGroup(
            options = typeOptions,
            selected = state.typeFilter,
            onSelect = viewModel::setTypeFilter,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 4.dp),
        ) {
            state.ratingFilter?.let { rf ->
                item(key = "rating_filter_chip") {
                    InputChip(
                        selected = true,
                        onClick = { viewModel.setRatingFilter(null) },
                        label = { Text(stringResource(R.string.library_rating_filter_chip, formatHalfStar(rf))) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_clear),
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
            }
            items(
                items = statusChips,
                key = { it.first.name },
            ) { (filter, label) ->
                val selected = state.statusFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.setStatusFilter(filter) },
                    label = {
                        Text(
                            text = label,
                            style = if (selected) CineTrackEmphasizedType.labelLarge else MaterialTheme.typography.labelLarge,
                        )
                    },
                    leadingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        null
                    },
                )
            }
        }

        if (state.viewMode == LibraryViewMode.GRID) {
            if (state.filteredItems.isEmpty()) {
                LibraryEmptyMessage(
                    title = stringResource(R.string.library_empty_filtered),
                    subtitle = null,
                )
            } else {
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
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(
                        items = state.filteredItems,
                        key = { "lib_${it.id}" },
                        contentType = { "library_poster" },
                    ) { item ->
                        LibraryPosterCard(
                            item = item,
                            onClick = { onOpenDetail(item) },
                        )
                    }
                }
            }
        } else {
            if (state.diarySections.isEmpty()) {
                LibraryEmptyMessage(
                    title = stringResource(R.string.library_diary_empty),
                    subtitle = stringResource(R.string.library_diary_empty_hint),
                )
            } else {
                val platformLocale = LocalLocale.current.platformLocale
                val monthFormatter = remember(platformLocale) {
                    DateTimeFormatter.ofPattern("LLLL yyyy", platformLocale)
                }
                val dayMonthFormatter = remember(platformLocale) {
                    DateTimeFormatter.ofPattern("MMM", platformLocale)
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = contentPadding.calculateBottomPadding() + 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    state.diarySections.forEach { section ->
                        item(key = "hdr_${section.yearMonth}", contentType = "month_header") {
                            val title = section.yearMonth.atDay(1).format(monthFormatter)
                                .replaceFirstChar { it.titlecase(platformLocale) }
                            Text(
                                text = title,
                                style = CineTrackEmphasizedType.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 12.dp, bottom = 6.dp, start = 4.dp),
                            )
                        }
                        itemsIndexed(
                            items = section.entries,
                            key = { _, row -> "diary_${row.entry.id}" },
                            contentType = { _, _ -> "diary_row" },
                        ) { index, row ->
                            val shape = when {
                                section.entries.size == 1 -> CineTrackShapeTokens.SegmentedSingle
                                index == 0 -> CineTrackShapeTokens.SegmentedTop
                                index == section.entries.lastIndex -> CineTrackShapeTokens.SegmentedBottom
                                else -> CineTrackShapeTokens.SegmentedMiddle
                            }
                            DiaryRowItem(
                                row = row,
                                shape = shape,
                                monthShortFormatter = dayMonthFormatter,
                                locale = platformLocale,
                                onClick = { onOpenDetail(row.media) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryPosterCard(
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
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            PosterArtwork(
                posterUrl = item.posterUrl,
                title = item.title,
                mediaType = item.mediaType,
                modifier = Modifier.fillMaxWidth(),
            )
            if (item.mediaType == MediaType.SERIES && item.watchStatus == WatchStatus.WATCHING && item.currentEpisode > 0) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_season_ep_short, item.currentSeason, item.currentEpisode),
                        style = CineTrackEmphasizedType.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            } else if (item.mediaType == MediaType.SERIES) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.badge_series),
                        style = CineTrackEmphasizedType.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }

        Text(
            text = item.title,
            style = CineTrackEmphasizedType.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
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
private fun DiaryRowItem(
    row: DiaryEntryWithMedia,
    shape: androidx.compose.ui.graphics.Shape,
    monthShortFormatter: DateTimeFormatter,
    locale: Locale,
    onClick: () -> Unit,
) {
    val date = remember(row.entry.watchedDateEpochDay) {
        LocalDate.ofEpochDay(row.entry.watchedDateEpochDay)
    }
    val favoriteColors = favoriteColorsFor(MaterialTheme.colorScheme.surface.luminance() < 0.5f)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.width(44.dp),
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = date.dayOfMonth.toString(),
                        style = CineTrackEmphasizedType.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        text = date.format(monthShortFormatter).uppercase(locale),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                    )
                }
            }

            PosterArtwork(
                posterUrl = row.media.posterUrl,
                title = row.media.title,
                mediaType = row.media.mediaType,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.width(42.dp),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = row.media.title,
                        style = CineTrackEmphasizedType.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    row.media.year?.let { year ->
                        Text(
                            text = year.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.entry.rating?.let { rating ->
                        CompactStarStrip(rating = rating, starSize = 14.dp)
                    }
                    if (row.entry.isLiked) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = favoriteColors.iconTint,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    if (row.entry.isRewatch) {
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = stringResource(R.string.library_rewatch_badge),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                if (!row.entry.note.isNullOrBlank()) {
                    Text(
                        text = row.entry.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryEmptyMessage(
    title: String,
    subtitle: String?,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = title,
            style = CineTrackEmphasizedType.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
