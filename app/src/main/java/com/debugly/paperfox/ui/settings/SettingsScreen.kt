@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.debugly.paperfox.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RemoveModerator
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import com.debugly.paperfox.BuildConfig
import com.debugly.paperfox.R
import com.debugly.paperfox.ui.SettingsViewModel
import com.debugly.paperfox.ui.components.ConfirmDialog
import com.debugly.paperfox.ui.components.ExpressiveLargeTopAppBar
import com.debugly.paperfox.ui.components.ExpressiveSwitch
import com.debugly.paperfox.ui.components.OptionDialog
import com.debugly.paperfox.ui.components.SectionHeader
import com.debugly.paperfox.ui.components.SegmentedGroup
import com.debugly.paperfox.ui.components.SettingsItem
import com.debugly.paperfox.ui.components.ThemeModeDropdown
import com.debugly.paperfox.ui.explore.countryLabel
import com.debugly.paperfox.ui.navigation.DnsGuideRoute
import com.debugly.paperfox.ui.navigation.LicensesRoute
import com.debugly.paperfox.ui.navigation.ListEndPadding
import com.debugly.paperfox.ui.navigation.PrivacyNoticeRoute
import com.debugly.paperfox.ui.navigation.SiteExceptionsRoute
import com.debugly.paperfox.ui.theme.BadgeColors
import kotlinx.coroutines.launch

/** App language options: empty tag follows the system. */
private val LanguageTags = listOf("", "en", "bn")
private val TextZoomOptions = listOf(85, 100, 115, 130, 150, 175, 200)
private val CountryOptions = listOf("", "BD")

private enum class Confirm(
    val icon: ImageVector,
    @param:StringRes val title: Int,
    @param:StringRes val body: Int,
    @param:StringRes val done: Int,
) {
    BrowsingData(Icons.Rounded.CleaningServices, R.string.confirm_clear_browsing_title, R.string.confirm_clear_browsing_body, R.string.done_clear_browsing),
    Bookmarks(Icons.Rounded.Bookmarks, R.string.confirm_clear_bookmarks_title, R.string.confirm_clear_bookmarks_body, R.string.done_clear_bookmarks),
    Favorites(Icons.Rounded.FavoriteBorder, R.string.confirm_clear_favorites_title, R.string.confirm_clear_favorites_body, R.string.done_clear_favorites),
    Reset(Icons.Rounded.RestartAlt, R.string.confirm_reset_title, R.string.confirm_reset_body, R.string.done_reset),
}

private enum class Picker { Language, TextSize, Country }

@Composable
fun SettingsScreen(
    snackbarHostState: SnackbarHostState,
    onNavigate: (NavKey) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = state.prefs
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var confirm by rememberSaveable { mutableStateOf<Confirm?>(null) }
    var picker by rememberSaveable { mutableStateOf<Picker?>(null) }

    val currentLanguageTag = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore(',').substringBefore('-')
    val languageNames = listOf(
        stringResource(R.string.language_system),
        stringResource(R.string.language_english),
        stringResource(R.string.language_bangla),
    )

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = { ExpressiveLargeTopAppBar(title = stringResource(R.string.tab_settings), scrollBehavior = scrollBehavior) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 700.dp).fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = ListEndPadding),
            ) {
                // ----- Appearance -----
                item {
                    SectionHeader(stringResource(R.string.settings_section_appearance))
                    SegmentedGroup {
                        val count = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 4 else 3
                        var i = 0
                        var themeMenuOpen by remember { mutableStateOf(false) }
                        SettingsItem(
                            icon = Icons.Rounded.Palette, title = stringResource(R.string.settings_theme),
                            index = i++, count = count, badge = BadgeColors.Amber,
                            onClick = { themeMenuOpen = true },
                            trailingContent = {
                                ThemeModeDropdown(
                                    selected = prefs.themeMode,
                                    expanded = themeMenuOpen,
                                    onExpandedChange = { themeMenuOpen = it },
                                    onSelected = viewModel::setThemeMode,
                                )
                            },
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            SettingsItem(
                                icon = Icons.Rounded.Wallpaper, title = stringResource(R.string.settings_dynamic_color),
                                subtitle = stringResource(R.string.settings_dynamic_color_subtitle),
                                index = i++, count = count, badge = BadgeColors.Apricot,
                                onClick = { viewModel.setDynamicColor(!prefs.dynamicColor) },
                                trailingContent = { ExpressiveSwitch(prefs.dynamicColor, viewModel::setDynamicColor) },
                            )
                        }
                        SettingsItem(
                            icon = Icons.Rounded.Language, title = stringResource(R.string.settings_language),
                            subtitle = languageNames[LanguageTags.indexOf(currentLanguageTag).coerceAtLeast(0)],
                            index = i++, count = count, badge = BadgeColors.Lavender,
                            onClick = { picker = Picker.Language },
                        )
                        SettingsItem(
                            icon = Icons.Rounded.FormatSize, title = stringResource(R.string.settings_text_size),
                            subtitle = stringResource(R.string.settings_text_size_value, prefs.textZoom),
                            index = i, count = count, badge = BadgeColors.Sky,
                            onClick = { picker = Picker.TextSize },
                        )
                    }
                    Spacer(Modifier.height(32.dp))
                }

                // ----- Protection -----
                item {
                    SectionHeader(stringResource(R.string.settings_section_protection))
                    SegmentedGroup {
                        SettingsItem(
                            icon = Icons.Rounded.Shield, title = stringResource(R.string.settings_filtering),
                            subtitle = stringResource(
                                if (prefs.filteringEnabled) R.string.settings_filtering_on else R.string.settings_filtering_off
                            ),
                            index = 0, count = 4, badge = BadgeColors.Mint,
                            onClick = { viewModel.setFilteringEnabled(!prefs.filteringEnabled) },
                            trailingContent = { ExpressiveSwitch(prefs.filteringEnabled, viewModel::setFilteringEnabled) },
                        )
                        SettingsItem(
                            icon = Icons.Rounded.RemoveModerator, title = stringResource(R.string.settings_exceptions),
                            subtitle = if (state.exceptions.isEmpty()) stringResource(R.string.settings_exceptions_none)
                            else context.resources.getQuantityString(R.plurals.settings_exceptions_count, state.exceptions.size, state.exceptions.size),
                            index = 1, count = 4, badge = BadgeColors.Coral,
                            onClick = { onNavigate(SiteExceptionsRoute) },
                        )
                        SettingsItem(
                            icon = Icons.Rounded.FilterList, title = stringResource(R.string.settings_filter_list),
                            subtitle = stringResource(R.string.settings_filter_list_value, state.ruleVersion, state.ruleCount),
                            index = 2, count = 4, badge = BadgeColors.Sky,
                            onClick = {},
                        )
                        SettingsItem(
                            icon = Icons.Rounded.Dns, title = stringResource(R.string.dns_guide_title),
                            subtitle = stringResource(R.string.settings_dns_subtitle),
                            index = 3, count = 4, badge = BadgeColors.Cyan,
                            onClick = { onNavigate(DnsGuideRoute) },
                        )
                    }
                    Spacer(Modifier.height(32.dp))
                }

                // ----- Connection -----
                item {
                    SectionHeader(stringResource(R.string.settings_section_connection))
                    SegmentedGroup {
                        SettingsItem(
                            icon = Icons.Rounded.DataSaverOn, title = stringResource(R.string.settings_data_saver),
                            subtitle = stringResource(R.string.settings_data_saver_subtitle),
                            index = 0, count = 1, badge = BadgeColors.Mint,
                            onClick = { viewModel.setDataSaver(!prefs.dataSaver) },
                            trailingContent = { ExpressiveSwitch(prefs.dataSaver, viewModel::setDataSaver) },
                        )
                    }
                    Spacer(Modifier.height(32.dp))
                }

                // ----- Explore -----
                item {
                    SectionHeader(stringResource(R.string.settings_section_explore))
                    SegmentedGroup {
                        SettingsItem(
                            icon = Icons.Rounded.Public, title = stringResource(R.string.settings_default_region),
                            subtitle = countryLabel(prefs.defaultCountry),
                            index = 0, count = 1, badge = BadgeColors.Apricot,
                            onClick = { picker = Picker.Country },
                        )
                    }
                    Spacer(Modifier.height(32.dp))
                }

                // ----- Your data -----
                item {
                    SectionHeader(stringResource(R.string.settings_section_data))
                    SegmentedGroup {
                        SettingsItem(
                            icon = Icons.Rounded.CleaningServices, title = stringResource(R.string.settings_clear_browsing),
                            subtitle = stringResource(R.string.settings_clear_browsing_subtitle),
                            index = 0, count = 4, badge = BadgeColors.Silver, onClick = { confirm = Confirm.BrowsingData },
                        )
                        SettingsItem(
                            icon = Icons.Rounded.Bookmarks, title = stringResource(R.string.settings_clear_bookmarks),
                            index = 1, count = 4, badge = BadgeColors.Periwinkle, onClick = { confirm = Confirm.Bookmarks },
                        )
                        SettingsItem(
                            icon = Icons.Rounded.FavoriteBorder, title = stringResource(R.string.settings_clear_favorites),
                            index = 2, count = 4, badge = BadgeColors.Rose, onClick = { confirm = Confirm.Favorites },
                        )
                        SettingsItem(
                            icon = Icons.Rounded.RestartAlt, title = stringResource(R.string.settings_reset),
                            subtitle = stringResource(R.string.settings_reset_subtitle),
                            index = 3, count = 4, badge = BadgeColors.Amber, onClick = { confirm = Confirm.Reset },
                        )
                    }
                    Spacer(Modifier.height(32.dp))
                }

                // ----- About -----
                item {
                    SectionHeader(stringResource(R.string.settings_section_about))
                    SegmentedGroup {
                        SettingsItem(
                            icon = Icons.Rounded.Info, title = stringResource(R.string.settings_version),
                            subtitle = BuildConfig.VERSION_NAME,
                            index = 0, count = 3, badge = BadgeColors.Periwinkle,
                            onClick = {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                                try { context.startActivity(intent) } catch (_: ActivityNotFoundException) { }
                            },
                        )
                        SettingsItem(
                            icon = Icons.Rounded.Policy, title = stringResource(R.string.privacy_title),
                            subtitle = stringResource(R.string.settings_privacy_subtitle),
                            index = 1, count = 3, badge = BadgeColors.Lavender,
                            onClick = { onNavigate(PrivacyNoticeRoute) },
                        )
                        SettingsItem(
                            icon = Icons.Rounded.Code, title = stringResource(R.string.licenses_title),
                            subtitle = stringResource(R.string.settings_licenses_subtitle),
                            index = 2, count = 3, badge = BadgeColors.Silver,
                            onClick = { onNavigate(LicensesRoute) },
                        )
                    }
                }
            }
        }
    }

    when (picker) {
        Picker.Language -> OptionDialog(
            icon = Icons.Rounded.Language,
            title = stringResource(R.string.settings_language),
            options = languageNames,
            selectedIndex = LanguageTags.indexOf(currentLanguageTag).coerceAtLeast(0),
            onSelected = { index ->
                picker = null
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(LanguageTags[index]))
            },
            onDismiss = { picker = null },
        )
        Picker.TextSize -> OptionDialog(
            icon = Icons.Rounded.FormatSize,
            title = stringResource(R.string.settings_text_size),
            options = TextZoomOptions.map { stringResource(R.string.settings_text_size_value, it) },
            selectedIndex = TextZoomOptions.indexOf(prefs.textZoom).coerceAtLeast(0),
            onSelected = { viewModel.setTextZoom(TextZoomOptions[it]); picker = null },
            onDismiss = { picker = null },
        )
        Picker.Country -> OptionDialog(
            icon = Icons.Rounded.Public,
            title = stringResource(R.string.settings_default_region),
            options = CountryOptions.map { countryLabel(it) },
            selectedIndex = CountryOptions.indexOf(prefs.defaultCountry).coerceAtLeast(0),
            onSelected = { viewModel.setDefaultCountry(CountryOptions[it]); picker = null },
            onDismiss = { picker = null },
        )
        null -> Unit
    }

    confirm?.let { action ->
        val doneMessage = stringResource(action.done)
        ConfirmDialog(
            icon = action.icon,
            title = stringResource(action.title),
            text = stringResource(action.body),
            confirmText = stringResource(if (action == Confirm.Reset) R.string.action_reset else R.string.action_clear),
            onConfirm = {
                confirm = null
                val notify: () -> Unit = { scope.launch { snackbarHostState.showSnackbar(doneMessage) } }
                when (action) {
                    Confirm.BrowsingData -> viewModel.clearBrowsingData(notify)
                    Confirm.Bookmarks -> viewModel.clearBookmarks(notify)
                    Confirm.Favorites -> viewModel.clearFavorites(notify)
                    Confirm.Reset -> viewModel.resetPreferences(notify)
                }
            },
            onDismiss = { confirm = null },
        )
    }
}
