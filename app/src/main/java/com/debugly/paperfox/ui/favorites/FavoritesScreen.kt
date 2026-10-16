@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.debugly.paperfox.ui.favorites

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.debugly.paperfox.R
import com.debugly.paperfox.domain.model.Bookmark
import com.debugly.paperfox.domain.model.NewspaperSource
import com.debugly.paperfox.filtering.Domains
import com.debugly.paperfox.ui.FavoritesUiState
import com.debugly.paperfox.ui.FavoritesViewModel
import com.debugly.paperfox.ui.components.ConnectedChoiceGroup
import com.debugly.paperfox.ui.components.DualActionRow
import com.debugly.paperfox.ui.components.EmptyState
import com.debugly.paperfox.ui.components.ExpressiveIconButton
import com.debugly.paperfox.ui.components.ExpressiveLargeTopAppBar
import com.debugly.paperfox.ui.components.ExpressiveTextButton
import com.debugly.paperfox.ui.components.ExpressiveTonalButton
import com.debugly.paperfox.ui.components.GroupedCard
import com.debugly.paperfox.ui.components.IconBadge
import com.debugly.paperfox.ui.components.FaviconAvatar
import com.debugly.paperfox.ui.components.SourceAvatar
import com.debugly.paperfox.ui.navigation.ListEndPadding
import com.debugly.paperfox.ui.theme.BadgeColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun FavoritesScreen(
    isExpanded: Boolean,
    snackbarHostState: SnackbarHostState,
    onOpenReader: (String, String?) -> Unit,
    onBrowse: () -> Unit,
    viewModel: FavoritesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var reorderMode by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Bookmark?>(null) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    fun undoable(message: String, onUndo: () -> Unit) {
        scope.showUndo(snackbarHostState, message, context.getString(R.string.action_undo), onUndo)
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0),
            topBar = {
                ExpressiveLargeTopAppBar(
                    title = stringResource(R.string.tab_favorites),
                    scrollBehavior = scrollBehavior,
                    actions = {
                        if (tab == 0 && state.sources.size > 1) {
                            ExpressiveIconButton(
                                onClick = { reorderMode = !reorderMode },
                                icon = if (reorderMode) Icons.Rounded.Check else Icons.Rounded.SwapVert,
                                contentDescription = stringResource(
                                    if (reorderMode) R.string.favorites_reorder_done else R.string.favorites_reorder
                                ),
                                containerColor = if (reorderMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = if (reorderMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    },
                )
            },
        ) { padding ->
            if (state.isLoading) {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { LoadingIndicator() }
                return@Scaffold
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = if (reorderMode) 140.dp else ListEndPadding),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item(key = "tabs") {
                    ConnectedChoiceGroup(
                        options = listOf(
                            stringResource(R.string.favorites_tab_sources),
                            stringResource(R.string.favorites_tab_bookmarks),
                        ),
                        icons = listOf(Icons.Rounded.Favorite, Icons.Rounded.Bookmark),
                        selectedIndex = tab,
                        onSelected = { tab = it; reorderMode = false },
                        modifier = Modifier.widthIn(max = 700.dp).padding(top = 8.dp, bottom = 22.dp),
                    )
                }
                if (tab == 0) {
                    favoriteItems(
                        state = state,
                        reorderMode = reorderMode,
                        onOpen = { onOpenReader(it.homepageUrl, it.id) },
                        onMove = viewModel::move,
                        onRemove = { source ->
                            val previous = state.sources.map { it.id }
                            viewModel.removeFavorite(source.id)
                            undoable(context.getString(R.string.favorite_removed, source.name)) {
                                viewModel.restoreFavorite(source.id, previous)
                            }
                        },
                        onBrowse = onBrowse,
                    )
                } else {
                    bookmarkItems(
                        state = state,
                        onOpen = { onOpenReader(it.url, it.sourceId) },
                        onEdit = { editing = it },
                        onDelete = { bookmark ->
                            viewModel.removeBookmark(bookmark)
                            undoable(context.getString(R.string.bookmark_deleted)) { viewModel.restoreBookmark(bookmark) }
                        },
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = reorderMode && tab == 0,
            modifier = Modifier.align(Alignment.BottomCenter).zIndex(1f),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            HorizontalFloatingToolbar(
                expanded = true,
                modifier = Modifier.padding(bottom = 24.dp).offset(y = -FloatingToolbarDefaults.ScreenOffset),
                expandedShadowElevation = 0.dp,
                leadingContent = {
                    Text(
                        stringResource(R.string.favorites_reorder_hint),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                },
            ) {
                FilledIconButton(onClick = { reorderMode = false }, modifier = Modifier.width(64.dp)) {
                    Icon(Icons.Rounded.Check, stringResource(R.string.favorites_reorder_done))
                }
            }
        }
    }

    editing?.let { bookmark ->
        EditBookmarkSheet(
            bookmark = bookmark,
            onDismiss = { editing = null },
            onSave = { title -> viewModel.renameBookmark(bookmark, title); editing = null },
            onDelete = {
                editing = null
                viewModel.removeBookmark(bookmark)
                undoable(context.getString(R.string.bookmark_deleted)) { viewModel.restoreBookmark(bookmark) }
            },
        )
    }
}


private fun androidx.compose.foundation.lazy.LazyListScope.favoriteItems(
    state: FavoritesUiState,
    reorderMode: Boolean,
    onOpen: (NewspaperSource) -> Unit,
    onMove: (String, Int) -> Unit,
    onRemove: (NewspaperSource) -> Unit,
    onBrowse: () -> Unit,
) {
    if (state.sources.isEmpty()) {
        item(key = "favorites-empty") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                EmptyState(
                    icon = Icons.Rounded.FavoriteBorder,
                    message = stringResource(R.string.favorites_empty),
                    modifier = Modifier.height(280.dp),
                )
                ExpressiveTonalButton(onClick = onBrowse, text = stringResource(R.string.favorites_browse))
            }
        }
        return
    }
    itemsIndexed(state.sources, key = { _, s -> "fav-" + s.id }) { index, source ->
        GroupedCard(
            isFirst = index == 0,
            isLast = index == state.sources.lastIndex,
            onClick = { if (!reorderMode) onOpen(source) },
            onClickLabel = stringResource(R.string.action_open),
            modifier = Modifier
                .widthIn(max = 700.dp)
                .animateItem(
                    placementSpec = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold),
                    fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    fadeOutSpec = spring(stiffness = Spring.StiffnessMediumLow),
                ),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SourceAvatar(source, state.icons[source.id])
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(source.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        source.localName ?: source.primaryHost,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (reorderMode) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ExpressiveIconButton(
                            onClick = { onMove(source.id, -1) },
                            icon = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = stringResource(R.string.favorites_move_up, source.name),
                            enabled = index > 0,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            size = 44.dp,
                        )
                        ExpressiveIconButton(
                            onClick = { onMove(source.id, 1) },
                            icon = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.favorites_move_down, source.name),
                            enabled = index < state.sources.lastIndex,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            size = 44.dp,
                        )
                    }
                } else {
                    com.debugly.paperfox.ui.explore.FavoriteToggle(
                        checked = true,
                        onCheckedChange = { onRemove(source) },
                        name = source.name,
                    )
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.bookmarkItems(
    state: FavoritesUiState,
    onOpen: (Bookmark) -> Unit,
    onEdit: (Bookmark) -> Unit,
    onDelete: (Bookmark) -> Unit,
) {
    if (state.bookmarks.isEmpty()) {
        item(key = "bookmarks-empty") {
            EmptyState(
                icon = Icons.Rounded.BookmarkBorder,
                message = stringResource(R.string.bookmarks_empty),
                modifier = Modifier.height(320.dp),
            )
        }
        return
    }
    itemsIndexed(state.bookmarks, key = { _, b -> "bm-" + b.id }) { index, bookmark ->
        val haptic = LocalHapticFeedback.current
        val dismissState = rememberSwipeToDismissBoxState()
        SwipeToDismissBox(
            state = dismissState,
            enableDismissFromStartToEnd = false,
            onDismiss = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onDelete(bookmark)
            },
            modifier = Modifier
                .widthIn(max = 700.dp)
                .animateItem(
                    placementSpec = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold),
                    fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    fadeOutSpec = spring(stiffness = Spring.StiffnessMediumLow),
                ),
            backgroundContent = {
                val active = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            if (active) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.errorContainer,
                            RoundedCornerShape(100.dp)
                        )
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = if (active) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            },
        ) {
            GroupedCard(
                isFirst = index == 0,
                isLast = index == state.bookmarks.lastIndex,
                onClick = { onOpen(bookmark) },
                onLongClick = { onEdit(bookmark) },
                onClickLabel = stringResource(R.string.action_open),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FaviconAvatar(icon = bookmark.sourceId?.let { state.icons[it] }) {
                        IconBadge(
                            icon = Icons.Rounded.Bookmark,
                            containerColor = bookmark.sourceId?.let { BadgeColors.forKey(it) } ?: MaterialTheme.colorScheme.tertiaryContainer,
                            iconColor = if (bookmark.sourceId != null) BadgeColors.ContentTint else MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(bookmark.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val host = Domains.hostOf(bookmark.url) ?: bookmark.url
                        val sourceName = bookmark.sourceId?.let { state.sourceNames[it] }
                        Text(
                            listOfNotNull(sourceName ?: host, formatDate(bookmark.createdAt)).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    ExpressiveIconButton(
                        onClick = { onEdit(bookmark) },
                        icon = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.bookmark_edit_cd, bookmark.title),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        size = 44.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun EditBookmarkSheet(
    bookmark: Bookmark,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var title by rememberSaveable(bookmark.id) { mutableStateOf(bookmark.title) }
    var titleError by rememberSaveable { mutableStateOf(false) }

    fun hideThen(action: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { if (!sheetState.isVisible) action() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.statusBarsPadding(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.ime)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.bookmark_edit_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 24.dp),
            )
            IconBadge(
                icon = Icons.Rounded.Bookmark,
                containerColor = MaterialTheme.colorScheme.primary,
                iconColor = MaterialTheme.colorScheme.onPrimary,
                size = 80.dp,
            )
            Spacer(Modifier.height(24.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; titleError = false },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.bookmark_title_label)) },
                isError = titleError,
                supportingText = if (titleError) {
                    { Text(stringResource(R.string.bookmark_title_error)) }
                } else null,
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                bookmark.url,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(24.dp))
            ExpressiveTextButton(
                onClick = { hideThen(onDelete) },
                text = stringResource(R.string.bookmark_delete),
                contentColor = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(16.dp))
            DualActionRow(
                dismissText = stringResource(R.string.cancel),
                confirmText = stringResource(R.string.action_save),
                onDismiss = { hideThen(onDismiss) },
                onConfirm = {
                    if (title.isBlank()) titleError = true else hideThen { onSave(title) }
                },
                modifier = Modifier.navigationBarsPadding().padding(bottom = 16.dp),
            )
        }
    }
}

private fun formatDate(millis: Long): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(millis))

/** Delete-then-undo snackbar: dismiss any current one, auto-hide after a few seconds. */
fun CoroutineScope.showUndo(
    hostState: SnackbarHostState,
    message: String,
    undoLabel: String,
    onUndo: () -> Unit,
) {
    launch {
        hostState.currentSnackbarData?.dismiss()
        val timeout = launch { delay(4000); hostState.currentSnackbarData?.dismiss() }
        val result = hostState.showSnackbar(
            message = message,
            actionLabel = undoLabel,
            withDismissAction = true,
            duration = SnackbarDuration.Indefinite,
        )
        timeout.cancel()
        if (result == SnackbarResult.ActionPerformed) onUndo()
    }
}
