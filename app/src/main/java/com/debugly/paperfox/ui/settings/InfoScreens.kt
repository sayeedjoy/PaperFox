@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.debugly.paperfox.ui.settings

import androidx.annotation.StringRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.RemoveModerator
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.debugly.paperfox.R
import com.debugly.paperfox.ui.SettingsViewModel
import com.debugly.paperfox.ui.components.AppSnackbarHost
import com.debugly.paperfox.ui.components.EmptyState
import com.debugly.paperfox.ui.components.ExpressiveIconButton
import com.debugly.paperfox.ui.components.ExpressiveLargeTopAppBar
import com.debugly.paperfox.ui.components.GroupedCard
import com.debugly.paperfox.ui.components.IconBadge
import com.debugly.paperfox.ui.components.InfoCard
import com.debugly.paperfox.ui.components.SectionHeader
import com.debugly.paperfox.ui.favorites.showUndo
import com.debugly.paperfox.ui.navigation.ListEndPadding
import com.debugly.paperfox.ui.theme.BadgeColors
import java.text.DateFormat
import java.util.Date

/** Sites where the user turned filtering off (FR-10), each revocable with undo. */
@Composable
fun SiteExceptionsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ExpressiveLargeTopAppBar(stringResource(R.string.settings_exceptions), scrollBehavior, onBack = onBack) },
        snackbarHost = { AppSnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 700.dp).fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = ListEndPadding),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                item {
                    InfoCard(
                        icon = Icons.Rounded.RemoveModerator,
                        title = stringResource(R.string.exceptions_info_title),
                        body = stringResource(R.string.exceptions_info_body),
                        iconBadge = BadgeColors.Coral,
                        modifier = Modifier.padding(bottom = 22.dp),
                    )
                }
                if (state.exceptions.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Rounded.Shield,
                            message = stringResource(R.string.exceptions_empty),
                            modifier = Modifier.height(280.dp),
                        )
                    }
                }
                itemsIndexed(state.exceptions, key = { _, e -> e.site }) { index, exception ->
                    GroupedCard(
                        isFirst = index == 0,
                        isLast = index == state.exceptions.lastIndex,
                        onClick = {},
                        modifier = Modifier.animateItem(
                            placementSpec = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold),
                            fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            fadeOutSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        ),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconBadge(Icons.Rounded.RemoveModerator, BadgeColors.Coral.first, BadgeColors.Coral.second)
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(exception.site, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    stringResource(
                                        R.string.exceptions_since,
                                        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(exception.updatedAt))
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            ExpressiveIconButton(
                                onClick = {
                                    viewModel.removeException(exception.site)
                                    scope.showUndo(
                                        snackbarHostState,
                                        context.getString(R.string.exceptions_removed, exception.site),
                                        context.getString(R.string.action_undo),
                                    ) { viewModel.restoreException(exception.site) }
                                },
                                icon = Icons.Rounded.Shield,
                                contentDescription = stringResource(R.string.exceptions_remove_cd, exception.site),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                size = 44.dp,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Privacy notice (PRD §12 minimum content). */
@Composable
fun PrivacyNoticeScreen(onBack: () -> Unit) {
    val sections = listOf(
        R.string.privacy_local_title to R.string.privacy_local_body,
        R.string.privacy_publishers_title to R.string.privacy_publishers_body,
        R.string.privacy_filtering_title to R.string.privacy_filtering_body,
        R.string.privacy_dns_title to R.string.privacy_dns_body,
        R.string.privacy_diagnostics_title to R.string.privacy_diagnostics_body,
        R.string.privacy_delete_title to R.string.privacy_delete_body,
    )
    TextSectionsScreen(
        title = stringResource(R.string.privacy_title),
        heroIcon = Icons.Rounded.Policy,
        sections = sections,
        onBack = onBack,
    )
}

/** Third-party code, font and data attributions. */
@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val sections = listOf(
        R.string.licenses_androidx_title to R.string.licenses_androidx_body,
        R.string.licenses_libraries_title to R.string.licenses_libraries_body,
        R.string.licenses_font_title to R.string.licenses_font_body,
        R.string.licenses_filters_title to R.string.licenses_filters_body,
        R.string.licenses_catalog_title to R.string.licenses_catalog_body,
        R.string.licenses_readmode_title to R.string.licenses_readmode_body,
    )
    TextSectionsScreen(
        title = stringResource(R.string.licenses_title),
        heroIcon = Icons.Rounded.Code,
        sections = sections,
        onBack = onBack,
    )
}

@Composable
private fun TextSectionsScreen(
    title: String,
    heroIcon: androidx.compose.ui.graphics.vector.ImageVector,
    sections: List<Pair<Int, Int>>,
    onBack: () -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ExpressiveLargeTopAppBar(title, scrollBehavior, onBack = onBack) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 700.dp).fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = ListEndPadding),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item {
                    IconBadge(
                        heroIcon,
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.onPrimaryContainer,
                        size = 96.dp,
                    )
                }
                sections.forEach { (titleRes, bodyRes) ->
                    item { TextSection(titleRes, bodyRes) }
                }
            }
        }
    }
}

@Composable
private fun TextSection(@StringRes title: Int, @StringRes body: Int) {
    Column(Modifier.fillMaxWidth()) {
        SectionHeader(stringResource(title))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            elevation = CardDefaults.cardElevation(0.dp),
        ) {
            Text(
                stringResource(body),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(20.dp),
            )
        }
    }
}
