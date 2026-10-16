@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.debugly.paperfox.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.outlined.DynamicFeed
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.debugly.paperfox.R
import com.debugly.paperfox.reader.ReaderScreen
import com.debugly.paperfox.latest.LatestScreen
import com.debugly.paperfox.reader.ReaderViewModel
import com.debugly.paperfox.ui.components.AppSnackbarHost
import com.debugly.paperfox.ui.explore.ExploreScreen
import com.debugly.paperfox.ui.favorites.FavoritesScreen
import com.debugly.paperfox.ui.settings.DnsGuideScreen
import com.debugly.paperfox.ui.settings.LicensesScreen
import com.debugly.paperfox.ui.settings.PrivacyNoticeScreen
import com.debugly.paperfox.ui.settings.SettingsScreen
import com.debugly.paperfox.ui.settings.SiteExceptionsScreen

@Composable
fun PaperFoxNavigation(backStack: NavBackStack<NavKey>, isExpanded: Boolean) {
    val openReader: (String, String?) -> Unit = { url, sourceId -> backStack.add(ReaderRoute(url, sourceId)) }
    val navigate: (NavKey) -> Unit = { backStack.add(it) }
    val pop: () -> Unit = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }

    NavDisplay(
        backStack = backStack,
        onBack = pop,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<HomeRoute> {
                AppShell(isExpanded = isExpanded, onOpenReader = openReader, onNavigate = navigate)
            }
            entry<ReaderRoute> { route ->
                val viewModel = hiltViewModel<ReaderViewModel, ReaderViewModel.Factory>(
                    creationCallback = { factory -> factory.create(route) }
                )
                ReaderScreen(
                    viewModel = viewModel,
                    onClose = pop,
                    onOpenDnsGuide = { navigate(DnsGuideRoute) },
                )
            }
            entry<DnsGuideRoute> { DnsGuideScreen(onBack = pop) }
            entry<SiteExceptionsRoute> { SiteExceptionsScreen(onBack = pop) }
            entry<PrivacyNoticeRoute> { PrivacyNoticeScreen(onBack = pop) }
            entry<LicensesRoute> { LicensesScreen(onBack = pop) }
        },
    )
}

private enum class Tab(@param:StringRes val label: Int, val icon: ImageVector, val selectedIcon: ImageVector) {
    Explore(R.string.tab_explore, Icons.Outlined.Newspaper, Icons.Rounded.Newspaper),
    Latest(R.string.tab_latest, Icons.Outlined.DynamicFeed, Icons.Rounded.DynamicFeed),
    Favorites(R.string.tab_favorites, Icons.Rounded.FavoriteBorder, Icons.Rounded.Favorite),
    Settings(R.string.tab_settings, Icons.Outlined.Settings, Icons.Rounded.Settings),
}

/** Explore | Latest | Favorites | Settings: short nav bar on phones, wide rail on large screens. */
@Composable
private fun AppShell(
    isExpanded: Boolean,
    onOpenReader: (String, String?) -> Unit,
    onNavigate: (NavKey) -> Unit,
) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    BackHandler(enabled = selected != 0) { selected = 0 }

    Row(Modifier.fillMaxSize()) {
        if (isExpanded) {
            val railState = rememberWideNavigationRailState(initialValue = WideNavigationRailValue.Expanded)
            WideNavigationRail(state = railState, modifier = Modifier.width(IntrinsicSize.Max)) {
                val railExpanded = railState.targetValue == WideNavigationRailValue.Expanded
                Tab.entries.forEachIndexed { index, tab ->
                    WideNavigationRailItem(
                        railExpanded = railExpanded,
                        selected = selected == index,
                        onClick = { selected = index },
                        icon = { Icon(if (selected == index) tab.selectedIcon else tab.icon, contentDescription = null) },
                        label = { Text(stringResource(tab.label)) },
                    )
                }
            }
        }
        Scaffold(
            modifier = Modifier.weight(1f),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0),
            snackbarHost = { AppSnackbarHost(snackbarHostState, Modifier.navigationBarsPadding()) },
            bottomBar = {
                if (!isExpanded) {
                    ShortNavigationBar {
                        Tab.entries.forEachIndexed { index, tab ->
                            ShortNavigationBarItem(
                                selected = selected == index,
                                onClick = { selected = index },
                                icon = { Icon(if (selected == index) tab.selectedIcon else tab.icon, contentDescription = null) },
                                label = { Text(stringResource(tab.label)) },
                            )
                        }
                    }
                }
            },
        ) { padding ->
            AnimatedContent(
                targetState = Tab.entries[selected],
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(200)) },
                label = "tabs",
            ) { tab ->
                val contentPadding = PaddingValues(bottom = padding.calculateBottomPadding())
                Box(Modifier.fillMaxSize().padding(contentPadding)) {
                    when (tab) {
                        Tab.Explore -> ExploreScreen(
                            isExpanded = isExpanded,
                            snackbarHostState = snackbarHostState,
                            onOpenReader = onOpenReader,
                            onOpenDnsGuide = { onNavigate(DnsGuideRoute) },
                        )
                        Tab.Latest -> LatestScreen(
                            isExpanded = isExpanded,
                            onOpenArticle = onOpenReader,
                        )
                        Tab.Favorites -> FavoritesScreen(
                            isExpanded = isExpanded,
                            snackbarHostState = snackbarHostState,
                            onOpenReader = onOpenReader,
                            onBrowse = { selected = 0 },
                        )
                        Tab.Settings -> SettingsScreen(
                            snackbarHostState = snackbarHostState,
                            onNavigate = onNavigate,
                        )
                    }
                }
            }
        }
    }
}

/** Bottom padding that keeps the last list item clear of gesture navigation. */
val ListEndPadding = 48.dp
