package io.github.cinetrack.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationItemIconPosition
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.cinetrack.ui.theme.CineTrackEmphasizedType

private val NavBarContentHeight = 64.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AdaptiveAppScaffold(
    currentDestination: TopLevelDestination?,
    showNavigation: Boolean,
    snackbarHostState: SnackbarHostState,
    onSelectDestination: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) {
    val density = LocalDensity.current
    val containerWidthDp = with(density) { LocalWindowInfo.current.containerSize.width.toDp() }
    val isExpanded = containerWidthDp >= 840.dp
    val useHorizontalBarItems = containerWidthDp >= 600.dp
    val navBarBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    if (isExpanded) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface),
        ) {
            AnimatedVisibility(
                visible = showNavigation,
                enter = slideInHorizontally(spring(dampingRatio = 0.9f, stiffness = 500f)) { -it } + fadeIn(tween(150)),
                exit = slideOutHorizontally(spring(dampingRatio = 0.95f, stiffness = 600f)) { -it } + fadeOut(tween(120)),
            ) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                ) {
                    Spacer(modifier = Modifier.weight(1f))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TopLevelDestination.entries.forEach { destination ->
                            val selected = destination == currentDestination
                            val label = stringResource(destination.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { onSelectDestination(destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = if (selected) {
                                            CineTrackEmphasizedType.labelMedium
                                        } else {
                                            MaterialTheme.typography.labelMedium
                                        },
                                        maxLines = 1,
                                    )
                                },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                }
            }

            val railContentPadding = remember(navBarBottomInset) {
                PaddingValues(bottom = navBarBottomInset)
            }
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                content(railContentPadding)
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 12.dp),
                )
            }
        }
    } else {
        val stableBottomPadding = remember(navBarBottomInset) {
            PaddingValues(bottom = NavBarContentHeight + navBarBottomInset)
        }
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface),
        ) {
            content(stableBottomPadding)

            BottomNavigationOverlay(
                currentDestination = currentDestination,
                showNavigation = showNavigation,
                useHorizontalBarItems = useHorizontalBarItems,
                snackbarHostState = snackbarHostState,
                onSelectDestination = onSelectDestination,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BottomNavigationOverlay(
    currentDestination: TopLevelDestination?,
    showNavigation: Boolean,
    useHorizontalBarItems: Boolean,
    snackbarHostState: SnackbarHostState,
    onSelectDestination: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .then(if (!showNavigation) Modifier.navigationBarsPadding() else Modifier)
                .padding(bottom = 8.dp),
        )

        AnimatedVisibility(
            visible = showNavigation,
            enter = slideInVertically(
                animationSpec = spring(dampingRatio = 0.92f, stiffness = 520f),
                initialOffsetY = { it },
            ) + fadeIn(tween(150)),
            exit = slideOutVertically(
                animationSpec = spring<IntOffset>(dampingRatio = 0.95f, stiffness = 620f),
                targetOffsetY = { it },
            ) + fadeOut(tween(120)),
        ) {
            ShortNavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                TopLevelDestination.entries.forEach { destination ->
                    val selected = destination == currentDestination
                    val label = stringResource(destination.labelRes)
                    ShortNavigationBarItem(
                        selected = selected,
                        onClick = { onSelectDestination(destination) },
                        iconPosition = if (useHorizontalBarItems) {
                            NavigationItemIconPosition.Start
                        } else {
                            NavigationItemIconPosition.Top
                        },
                        icon = {
                            Icon(
                                imageVector = if (selected) {
                                    destination.selectedIcon
                                } else {
                                    destination.unselectedIcon
                                },
                                contentDescription = label,
                            )
                        },
                        label = {
                            Text(
                                text = label,
                                style = if (selected) {
                                    CineTrackEmphasizedType.labelMedium
                                } else {
                                    MaterialTheme.typography.labelMedium
                                },
                                maxLines = 1,
                            )
                        },
                    )
                }
            }
        }
    }
}
