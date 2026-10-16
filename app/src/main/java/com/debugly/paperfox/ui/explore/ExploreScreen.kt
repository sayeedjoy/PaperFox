@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.debugly.paperfox.ui.explore

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.background
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.debugly.paperfox.R
import com.debugly.paperfox.domain.model.NewspaperSource
import com.debugly.paperfox.ui.ExploreUiState
import com.debugly.paperfox.ui.ExploreViewModel
import com.debugly.paperfox.ui.SourceItem
import com.debugly.paperfox.ui.components.EmptyState
import com.debugly.paperfox.ui.components.ExpressiveIconButton
import com.debugly.paperfox.ui.components.ExpressiveTonalButton
import com.debugly.paperfox.ui.components.GroupedCard
import com.debugly.paperfox.ui.components.SourceAvatar
import com.debugly.paperfox.data.favicon.SourceIcon
import com.debugly.paperfox.ui.components.OptionDialog
import com.debugly.paperfox.ui.components.SectionHeader
import com.debugly.paperfox.ui.components.expressiveSpring
import com.debugly.paperfox.ui.navigation.ListEndPadding
import com.debugly.paperfox.ui.theme.BadgeColors
import java.util.Locale

@Composable
fun ExploreScreen(
    isExpanded: Boolean,
    snackbarHostState: SnackbarHostState,
    onOpenReader: (String, String?) -> Unit,
    onOpenDnsGuide: () -> Unit,
    viewModel: ExploreViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ExploreContent(
        state = state,
        isExpanded = isExpanded,
        onQueryChange = viewModel::setQuery,
        onLanguageChange = viewModel::setLanguage,
        onCountryChange = viewModel::setCountry,
        onClearFilters = viewModel::clearFilters,
        onFavoriteChange = viewModel::setFavorite,
        onGridChange = viewModel::setGrid,
        onOpen = { source -> onOpenReader(source.homepageUrl, source.id) },
        onOpenDnsGuide = onOpenDnsGuide,
    )
}

/** Language filter values, in display order. */
private val LanguageFilters = listOf("", "bn", "en")

@Composable
private fun ExploreContent(
    state: ExploreUiState,
    isExpanded: Boolean,
    onQueryChange: (String) -> Unit,
    onLanguageChange: (String) -> Unit,
    onCountryChange: (String) -> Unit,
    onClearFilters: () -> Unit,
    onFavoriteChange: (String, Boolean) -> Unit,
    onGridChange: (Boolean) -> Unit,
    onOpen: (NewspaperSource) -> Unit,
    onOpenDnsGuide: () -> Unit,
) {
    var showCountryDialog by rememberSaveable { mutableStateOf(false) }
    // Grouped list rows hug with the 2dp segmented gap; tiles and wide-screen cards stand apart.
    val separateCards = isExpanded || state.isGrid
    val gap = if (separateCards) 12.dp else ListItemDefaults.SegmentedGap

    if (state.isLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
        return
    }

    LazyVerticalGrid(
        columns = when {
            state.isGrid -> GridCells.Adaptive(if (isExpanded) 200.dp else 156.dp)
            isExpanded -> GridCells.Adaptive(340.dp)
            else -> GridCells.Fixed(1)
        },
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = ListEndPadding),
        verticalArrangement = Arrangement.spacedBy(gap),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        fullWidth("header") {
            ExploreHeader(onOpenDnsGuide = onOpenDnsGuide)
        }
        fullWidth("search") {
            Column {
                SearchField(query = state.query, onQueryChange = onQueryChange)
                Spacer(Modifier.height(12.dp))
                FilterRow(
                    country = state.country,
                    language = state.language,
                    onCountryClick = { showCountryDialog = true },
                    onLanguageChange = onLanguageChange,
                )
            }
        }

        if (state.favorites.isNotEmpty() && state.query.isBlank()) {
            fullWidth("favorites") {
                Column(Modifier.padding(top = 16.dp)) {
                    SectionHeader(stringResource(R.string.explore_your_favorites))
                    FavoritesStrip(state.favorites, state.icons, onOpen)
                }
            }
        }

        fullWidth("results-header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Top pad mirrors SectionHeader's built-in bottom pad so the label centres on the toggle.
                SectionHeader(
                    text = stringResource(R.string.explore_results, state.results.size),
                    modifier = Modifier.weight(1f).padding(top = 8.dp).semantics { heading() },
                )
                LayoutToggle(isGrid = state.isGrid, onGridChange = onGridChange)
            }
        }

        if (state.results.isEmpty()) {
            fullWidth("empty") {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyState(
                        icon = Icons.Rounded.SearchOff,
                        message = stringResource(R.string.explore_empty),
                        modifier = Modifier.height(240.dp),
                    )
                    ExpressiveTonalButton(onClick = onClearFilters, text = stringResource(R.string.explore_clear_filters))
                }
            }
        } else {
            itemsIndexed(state.results, key = { _, item -> item.source.id }) { index, item ->
                val modifier = Modifier.animateItem(
                    placementSpec = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold),
                    fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    fadeOutSpec = spring(stiffness = Spring.StiffnessMediumLow),
                )
                if (state.isGrid) {
                    SourceTile(
                        item = item,
                        icon = state.icons[item.source.id],
                        onOpen = { onOpen(item.source) },
                        onFavoriteChange = { onFavoriteChange(item.source.id, it) },
                        modifier = modifier,
                    )
                } else {
                    SourceCard(
                        item = item,
                        icon = state.icons[item.source.id],
                        isFirst = index == 0,
                        isLast = index == state.results.lastIndex,
                        standalone = separateCards,
                        onOpen = { onOpen(item.source) },
                        onFavoriteChange = { onFavoriteChange(item.source.id, it) },
                        modifier = modifier,
                    )
                }
            }
        }

        fullWidth("disclaimer") {
            Text(
                stringResource(R.string.explore_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp, start = 16.dp, end = 16.dp),
            )
        }
    }

    if (showCountryDialog) {
        val options = listOf("") + state.countries
        OptionDialog(
            icon = Icons.Rounded.Public,
            title = stringResource(R.string.explore_country_title),
            options = options.map { countryLabel(it) },
            selectedIndex = options.indexOf(state.country).coerceAtLeast(0),
            onSelected = { onCountryChange(options[it]); showCountryDialog = false },
            onDismiss = { showCountryDialog = false },
        )
    }
}

private fun LazyGridScope.fullWidth(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

@Composable
private fun ExploreHeader(onOpenDnsGuide: () -> Unit) {
    Row(
        modifier = Modifier
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.captionBar)
            .fillMaxWidth()
            .padding(start = 8.dp, top = 16.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        ExpressiveIconButton(
            onClick = onOpenDnsGuide,
            icon = Icons.Rounded.Shield,
            contentDescription = stringResource(R.string.dns_guide_title),
        )
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    val focusManager = LocalFocusManager.current
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(stringResource(R.string.explore_search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.explore_clear_search))
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(50),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { focusManager.clearFocus() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

/** Region dropdown chip, then single-select language chips; scrolls sideways on narrow screens. */
@Composable
private fun FilterRow(
    country: String,
    language: String,
    onCountryClick: () -> Unit,
    onLanguageChange: (String) -> Unit,
) {
    val languageLabels = listOf(
        stringResource(R.string.filter_all_languages),
        stringResource(R.string.language_bangla),
        stringResource(R.string.language_english),
    )
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "country") {
            // A dropdown, not an on/off choice: keep it neutral so only the language pick stands out.
            ExploreChip(
                selected = false,
                onClick = onCountryClick,
                label = countryLabel(country),
                leadingIcon = Icons.Rounded.Public,
                trailingIcon = Icons.Rounded.ArrowDropDown,
            )
        }
        item(key = "divider") {
            Box(
                Modifier
                    .padding(horizontal = 4.dp, vertical = 8.dp)
                    .size(width = 1.dp, height = 24.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )
        }
        items(LanguageFilters.size, key = { "lang-" + LanguageFilters[it] }) { index ->
            val code = LanguageFilters[index]
            ExploreChip(
                selected = language == code,
                onClick = { onLanguageChange(code) },
                label = languageLabels[index],
                leadingIcon = if (language == code) Icons.Rounded.Check else null,
            )
        }
    }
}

/**
 * Filled pill chip with no outline: tonal at rest, primary when selected (secondaryContainer is
 * too close to surfaceContainerHigh in neutral wallpaper palettes to read as "on").
 */
@Composable
private fun ExploreChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
) {
    val haptic = LocalHapticFeedback.current
    FilterChip(
        selected = selected,
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onClick()
        },
        label = { Text(label, maxLines = 1) },
        leadingIcon = leadingIcon?.let { { Icon(it, null, Modifier.size(FilterChipDefaults.IconSize)) } },
        trailingIcon = trailingIcon?.let { { Icon(it, null, Modifier.size(FilterChipDefaults.IconSize)) } },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
            selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimary,
        ),
        border = null,
        modifier = Modifier.height(40.dp).pointerHoverIcon(PointerIcon.Hand),
    )
}

/** Connected list | grid icon toggle; the checked side morphs to a full pill. */
@Composable
private fun LayoutToggle(isGrid: Boolean, onGridChange: (Boolean) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val options = listOf(
        Triple(false, Icons.AutoMirrored.Rounded.ViewList, R.string.explore_view_list),
        Triple(true, Icons.Rounded.GridView, R.string.explore_view_grid),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        options.forEachIndexed { index, (grid, icon, label) ->
            val checked = isGrid == grid
            ToggleButton(
                checked = checked,
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onGridChange(grid)
                },
                shapes = if (index == 0) ButtonGroupDefaults.connectedLeadingButtonShapes()
                else ButtonGroupDefaults.connectedTrailingButtonShapes(),
                colors = ToggleButtonDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    checkedContainerColor = MaterialTheme.colorScheme.primary,
                    checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier.height(40.dp).pointerHoverIcon(PointerIcon.Hand),
            ) {
                Icon(icon, contentDescription = stringResource(label), modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** Grid tile: big favicon, name, domain; heart in the corner. */
@Composable
private fun SourceTile(
    item: SourceItem,
    icon: SourceIcon?,
    onOpen: () -> Unit,
    onFavoriteChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val source = item.source
    GroupedCard(
        isFirst = true,
        isLast = true,
        standalone = true,
        onClick = onOpen,
        onClickLabel = stringResource(R.string.action_open),
        modifier = modifier,
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 20.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SourceAvatar(source, icon, size = 64.dp)
                Spacer(Modifier.height(12.dp))
                Text(
                    source.localName ?: source.name,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    source.primaryHost.removePrefix("www."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(Modifier.align(Alignment.TopEnd).padding(4.dp)) {
                FavoriteToggle(checked = item.isFavorite, onCheckedChange = onFavoriteChange, name = source.name)
            }
        }
    }
}

@Composable
private fun FavoritesStrip(
    favorites: List<NewspaperSource>,
    icons: Map<String, SourceIcon>,
    onOpen: (NewspaperSource) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(favorites, key = { it.id }) { source ->
            Column(
                modifier = Modifier
                    .width(80.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.action_open)) { onOpen(source) }
                    .pointerHoverIcon(PointerIcon.Hand)
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SourceAvatar(source, icons[source.id], size = 56.dp)
                Spacer(Modifier.height(8.dp))
                Text(
                    source.localName ?: source.name,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun SourceCard(
    item: SourceItem,
    icon: SourceIcon?,
    isFirst: Boolean,
    isLast: Boolean,
    standalone: Boolean,
    onOpen: () -> Unit,
    onFavoriteChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val source = item.source
    GroupedCard(
        isFirst = isFirst,
        isLast = isLast,
        standalone = standalone,
        onClick = onOpen,
        onClickLabel = stringResource(R.string.action_open),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SourceAvatar(source, icon)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(source.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (source.localName != null) {
                    Text(
                        source.localName,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    stringResource(R.string.source_subtitle, source.primaryHost, languageLabel(source.languageCodes)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FavoriteToggle(
                checked = item.isFavorite,
                onCheckedChange = onFavoriteChange,
                name = source.name,
            )
        }
    }
}

@Composable
fun FavoriteToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit, name: String) {
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(if (checked) 1.15f else 1f, expressiveSpring(), label = "heartScale")
    IconToggleButton(
        checked = checked,
        onCheckedChange = {
            haptic.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
            onCheckedChange(it)
        },
        modifier = Modifier.size(48.dp).pointerHoverIcon(PointerIcon.Hand),
    ) {
        Crossfade(checked, label = "heart") { isChecked ->
            Icon(
                imageVector = if (isChecked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = stringResource(
                    if (isChecked) R.string.favorite_remove_cd else R.string.favorite_add_cd, name
                ),
                tint = if (isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale },
            )
        }
    }
}

/** Localized country name for an ISO code; empty means all countries. */
@Composable
fun countryLabel(code: String): String =
    if (code.isEmpty()) stringResource(R.string.filter_all_countries)
    else Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.getDefault()).ifEmpty { code }

/** Languages shown by their own name (autonym): "বাংলা", "English". */
fun languageLabel(codes: List<String>): String =
    codes.joinToString(", ") { code ->
        val locale = Locale.forLanguageTag(code)
        locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }
    }

