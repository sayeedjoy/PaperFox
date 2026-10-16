@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.debugly.paperfox.latest

import android.text.format.DateUtils
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.debugly.paperfox.R
import com.debugly.paperfox.data.favicon.SourceIcon
import com.debugly.paperfox.ui.components.EmptyState
import com.debugly.paperfox.ui.components.ExpressiveIconButton
import com.debugly.paperfox.ui.components.ExpressiveLargeTopAppBar
import com.debugly.paperfox.ui.components.ExpressiveTonalButton
import com.debugly.paperfox.ui.components.GroupedCard
import com.debugly.paperfox.ui.components.OptionDialog
import com.debugly.paperfox.ui.components.SourceAvatar
import com.debugly.paperfox.ui.components.TonalFilterChip
import com.debugly.paperfox.ui.explore.languageLabel
import androidx.compose.material.icons.rounded.Check
import com.debugly.paperfox.ui.explore.countryLabel
import com.debugly.paperfox.ui.navigation.ListEndPadding

/** "Latest" tab: newest headlines from the selected region. Tapping one opens it in the reader. */
@Composable
fun LatestScreen(
    isExpanded: Boolean,
    onOpenArticle: (url: String, sourceId: String) -> Unit,
    viewModel: LatestViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val pullState = rememberPullToRefreshState()
    var showRegions by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            ExpressiveLargeTopAppBar(
                title = stringResource(R.string.tab_latest),
                scrollBehavior = scrollBehavior,
                actions = {
                    ExpressiveIconButton(
                        onClick = viewModel::refresh,
                        icon = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.latest_refresh),
                        enabled = !state.isRefreshing,
                    )
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = viewModel::refresh,
            state = pullState,
            modifier = Modifier.fillMaxSize().padding(padding),
            indicator = {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    PullToRefreshDefaults.LoadingIndicator(state = pullState, isRefreshing = state.isRefreshing)
                }
            },
        ) {
            val open: (HeadlineItem) -> Unit = { onOpenArticle(it.item.url, it.source.id) }
            LazyVerticalGrid(
                columns = if (isExpanded) GridCells.Adaptive(340.dp) else GridCells.Fixed(1),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = ListEndPadding),
                verticalArrangement = Arrangement.spacedBy(if (isExpanded) 12.dp else ListItemDefaults.SegmentedGap),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                fullWidth("chips") {
                    FilterRow(
                        state,
                        onRegionClick = { showRegions = true },
                        onLanguageChange = viewModel::setLanguage,
                        onSelect = viewModel::select,
                    )
                }
                when {
                    state.sources.isEmpty() -> fullWidth("no-feeds") {
                        EmptyState(
                            icon = Icons.Rounded.RssFeed,
                            message = stringResource(R.string.latest_no_feeds, countryLabel(state.region)),
                            modifier = Modifier.height(320.dp),
                        )
                    }
                    state.headlines.isEmpty() && (state.isRefreshing || !state.hasRefreshed) -> fullWidth("loading") {
                        Box(Modifier.fillMaxWidth().height(320.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
                    }
                    state.headlines.isEmpty() -> fullWidth("empty") {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            EmptyState(
                                icon = Icons.Rounded.CloudOff,
                                message = stringResource(R.string.latest_empty),
                                modifier = Modifier.height(280.dp),
                            )
                            ExpressiveTonalButton(
                                onClick = viewModel::refresh,
                                text = stringResource(R.string.action_retry),
                                icon = Icons.Rounded.Refresh,
                            )
                        }
                    }
                    else -> {
                        val hero = state.headlines.first()
                        fullWidth("hero-" + hero.item.url) {
                            HeroCard(hero, state.icons[hero.source.id], state.showImages, onClick = { open(hero) })
                        }
                        val rest = state.headlines.drop(1)
                        itemsIndexed(rest, key = { _, h -> h.item.url }) { index, headline ->
                            HeadlineCard(
                                headline = headline,
                                icon = state.icons[headline.source.id],
                                showImage = state.showImages,
                                isFirst = index == 0,
                                isLast = index == rest.lastIndex,
                                standalone = isExpanded,
                                onClick = { open(headline) },
                                modifier = Modifier.animateItem(
                                    placementSpec = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold),
                                    fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    fadeOutSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                ),
                            )
                        }
                    }
                }
                fullWidth("footnote") {
                    Text(
                        stringResource(R.string.latest_footnote),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 24.dp, start = 16.dp, end = 16.dp),
                    )
                }
            }
        }
    }

    if (showRegions) {
        val options = listOf("") + state.regions
        OptionDialog(
            icon = Icons.Rounded.Public,
            title = stringResource(R.string.settings_default_region),
            options = options.map { countryLabel(it) },
            selectedIndex = options.indexOf(state.region).coerceAtLeast(0),
            onSelected = { viewModel.setRegion(options[it]); showRegions = false },
            onDismiss = { showRegions = false },
        )
    }
}

private fun LazyGridScope.fullWidth(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

/** Region and language (All papers / বাংলা / English) on one row; the papers in that language below. */
@Composable
private fun FilterRow(
    state: LatestUiState,
    onRegionClick: () -> Unit,
    onLanguageChange: (String) -> Unit,
    onSelect: (String?) -> Unit,
) {
    Column(Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "region") {
                // A dropdown, not an on/off choice: neutral, so only the language pick stands out.
                TonalFilterChip(
                    selected = false,
                    onClick = onRegionClick,
                    label = countryLabel(state.region),
                    leadingIcon = Icons.Rounded.Public,
                    trailingIcon = Icons.Rounded.ArrowDropDown,
                )
            }
            if (state.languages.size > 1) {
                item(key = "divider") {
                    Box(
                        Modifier
                            .padding(horizontal = 4.dp, vertical = 8.dp)
                            .size(width = 1.dp, height = 24.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                }
                item(key = "all") {
                    val selected = state.language.isEmpty()
                    TonalFilterChip(
                        selected = selected,
                        onClick = { onLanguageChange("") },
                        label = stringResource(R.string.latest_all_papers),
                        leadingIcon = if (selected) Icons.Rounded.Check else Icons.Rounded.DynamicFeed,
                    )
                }
                items(state.languages, key = { "lang-$it" }) { code ->
                    val selected = state.language == code
                    TonalFilterChip(
                        selected = selected,
                        onClick = { onLanguageChange(code) },
                        label = languageLabel(listOf(code)),
                        leadingIcon = if (selected) Icons.Rounded.Check else null,
                    )
                }
            }
        }
        if (state.sources.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.sources, key = { it.id }) { source ->
                    TonalFilterChip(
                        selected = state.selectedSourceId == source.id,
                        onClick = { onSelect(if (state.selectedSourceId == source.id) null else source.id) },
                        label = source.localName ?: source.name,
                        leadingContent = { SourceAvatar(source, state.icons[source.id], size = 20.dp) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceLine(headline: HeadlineItem, icon: SourceIcon?, avatarSize: Dp = 20.dp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        SourceAvatar(headline.source, icon, size = avatarSize)
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(
                R.string.latest_source_time,
                headline.source.localName ?: headline.source.name,
                relativeTime(headline.item.publishedAt),
            ),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HeroCard(headline: HeadlineItem, icon: SourceIcon?, showImage: Boolean, onClick: () -> Unit) {
    GroupedCard(isFirst = true, isLast = true, standalone = true, onClick = onClick, modifier = Modifier.padding(bottom = 16.dp)) {
        headline.item.imageUrl?.takeIf { showImage }?.let { image ->
            AsyncImage(
                model = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            )
        }
        Column(Modifier.padding(20.dp)) {
            SourceLine(headline, icon, avatarSize = 24.dp)
            Spacer(Modifier.height(12.dp))
            Text(
                headline.item.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HeadlineCard(
    headline: HeadlineItem,
    icon: SourceIcon?,
    showImage: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    standalone: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GroupedCard(isFirst = isFirst, isLast = isLast, standalone = standalone, onClick = onClick, modifier = modifier) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                SourceLine(headline, icon)
                Spacer(Modifier.height(8.dp))
                Text(
                    headline.item.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            headline.item.imageUrl?.takeIf { showImage }?.let { image ->
                Spacer(Modifier.width(16.dp))
                AsyncImage(
                    model = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                )
            }
        }
    }
}

/** "5 min. ago", localized by the platform (Bangla digits in Bangla). */
private fun relativeTime(time: Long): String =
    DateUtils.getRelativeTimeSpanString(time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
