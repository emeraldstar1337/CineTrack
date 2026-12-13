package io.github.cinetrack.ui.screens.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import io.github.cinetrack.domain.CustomListWithItems
import io.github.cinetrack.domain.DiaryEntryWithMedia
import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.WatchStatus
import io.github.cinetrack.ui.components.CompactStarStrip
import io.github.cinetrack.ui.components.ConnectedOptionGroup
import io.github.cinetrack.ui.components.PosterArtwork
import io.github.cinetrack.ui.components.formatHalfStar
import io.github.cinetrack.ui.theme.CineTrackEmphasizedType
import io.github.cinetrack.ui.theme.CineTrackRadii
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
    onOpenListDetail: (Long) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var showSortMenu by remember { mutableStateOf(false) }
    var searchVisible by rememberSaveable { mutableStateOf(false) }
    var showCreateListDialog by rememberSaveable { mutableStateOf(false) }

    val gridLabel = stringResource(R.string.library_view_grid)
    val diaryLabel = stringResource(R.string.library_view_diary)
    val listsLabel = stringResource(R.string.library_view_lists)
    val modeOptions = remember(gridLabel, diaryLabel, listsLabel) {
        listOf(
            LibraryViewMode.GRID to gridLabel,
            LibraryViewMode.DIARY to diaryLabel,
            LibraryViewMode.LISTS to listsLabel,
        )
    }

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
                    text = stringResource(R.string.library_title),
                    style = CineTrackEmphasizedType.headlineMedium,
                )
            },
            actions = {
                IconButton(
                    onClick = {
                        searchVisible = !searchVisible
                        if (!searchVisible && state.searchQuery.isNotEmpty()) {
                            viewModel.setSearchQuery("")
                        }
                    },
                ) {
                    Icon(
                        imageVector = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.library_search_hint),
                    )
                }

                if (state.viewMode == LibraryViewMode.LISTS) {
                    IconButton(onClick = { showCreateListDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.lists_new),
                        )
                    }
                } else if (state.viewMode == LibraryViewMode.GRID) {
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

        AnimatedVisibility(visible = searchVisible || state.searchQuery.isNotEmpty()) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::setSearchQuery,
                singleLine = true,
                shape = CircleShape,
                placeholder = { Text(stringResource(R.string.library_search_hint)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = if (state.searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_clear))
                        }
                    }
                } else {
                    null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        ConnectedOptionGroup(
            options = modeOptions,
            selected = state.viewMode,
            onSelect = viewModel::setViewMode,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )

        if (state.viewMode != LibraryViewMode.LISTS) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 4.dp),
            ) {
                items(
                    items = typeOptions,
                    key = { "type_${it.first?.name ?: "ALL"}" },
                ) { (type, label) ->
                    val selected = state.typeFilter == type
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.setTypeFilter(type) },
                        label = { Text(label) },
                    )
                }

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
                    key = { "status_${it.first.name}" },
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

            if (state.availableTags.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 4.dp),
                ) {
                    items(
                        items = state.availableTags,
                        key = { "tag_$it" },
                    ) { tag ->
                        val selected = state.tagFilter.equals(tag, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.setTagFilter(tag) },
                            label = { Text(stringResource(R.string.library_tag_filter_chip, tag)) },
                        )
                    }
                }
            }
        }

        when (state.viewMode) {
            LibraryViewMode.GRID -> {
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
            }

            LibraryViewMode.DIARY -> {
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

            LibraryViewMode.LISTS -> {
                if (state.customLists.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.lists_empty_title),
                            style = CineTrackEmphasizedType.titleMedium,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.lists_empty_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { showCreateListDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.lists_new))
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = contentPadding.calculateBottomPadding() + 24.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(
                            items = state.customLists,
                            key = { "list_${it.list.id}" },
                            contentType = { "custom_list_card" },
                        ) { listWithItems ->
                            CustomListCard(
                                item = listWithItems,
                                onClick = { onOpenListDetail(listWithItems.list.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateListDialog) {
        ListEditorDialog(
            title = stringResource(R.string.list_editor_create_title),
            initialName = "",
            initialDescription = "",
            initialIsRanked = false,
            onDismiss = { showCreateListDialog = false },
            onSave = { name, desc, ranked ->
                viewModel.createList(name, desc, ranked)
                showCreateListDialog = false
            },
        )
    }
}

@Composable
private fun CustomListCard(
    item: CustomListWithItems,
    onClick: () -> Unit,
) {
    Surface(
        shape = CineTrackShapeTokens.CardContainer,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(CineTrackShapeTokens.CardContainer)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FourPosterCollage(
                items = item.items,
                modifier = Modifier.size(width = 76.dp, height = 104.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.list.name,
                        style = CineTrackEmphasizedType.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.list.isRanked) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FormatListNumbered,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = stringResource(R.string.lists_ranked_badge),
                                    style = CineTrackEmphasizedType.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                    }
                }
                if (!item.list.description.isNullOrBlank()) {
                    Text(
                        text = item.list.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = stringResource(R.string.lists_count_items, item.items.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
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

@Composable
private fun FourPosterCollage(
    items: List<MediaItem>,
    modifier: Modifier = Modifier,
) {
    val outerShape = RoundedCornerShape(CineTrackRadii.opticalInner(CineTrackRadii.LargeIncreased, 10.dp))
    val preview = items.take(4)

    Surface(
        shape = outerShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        if (preview.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                )
            }
        } else if (preview.size == 1) {
            PosterArtwork(
                posterUrl = preview[0].posterUrl,
                title = preview[0].title,
                mediaType = preview[0].mediaType,
                shape = outerShape,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    CollageCell(item = preview.getOrNull(0), modifier = Modifier.weight(1f))
                    CollageCell(item = preview.getOrNull(1), modifier = Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    CollageCell(item = preview.getOrNull(2), modifier = Modifier.weight(1f))
                    CollageCell(item = preview.getOrNull(3), modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CollageCell(
    item: MediaItem?,
    modifier: Modifier = Modifier,
) {
    if (item != null) {
        PosterArtwork(
            posterUrl = item.posterUrl,
            title = item.title,
            mediaType = item.mediaType,
            shape = RoundedCornerShape(2.dp),
            modifier = modifier.aspectRatio(2f / 3f),
        )
    } else {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
    }
}

@Composable
fun ListEditorDialog(
    title: String,
    initialName: String,
    initialDescription: String,
    initialIsRanked: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, description: String?, isRanked: Boolean) -> Unit,
) {
    var name by rememberSaveable(initialName) { mutableStateOf(initialName) }
    var description by rememberSaveable(initialDescription) { mutableStateOf(initialDescription) }
    var isRanked by rememberSaveable(initialIsRanked) { mutableStateOf(initialIsRanked) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.list_editor_name)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 240) description = it },
                    minLines = 2,
                    maxLines = 4,
                    label = { Text(stringResource(R.string.list_editor_desc)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isRanked = !isRanked },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.list_editor_ranked),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = isRanked,
                        onCheckedChange = { isRanked = it },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, description, isRanked) },
                enabled = name.isNotBlank(),
            ) {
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

@OptIn(ExperimentalLayoutApi::class)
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
                if (row.entry.tags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        row.entry.tags.take(4).forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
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
