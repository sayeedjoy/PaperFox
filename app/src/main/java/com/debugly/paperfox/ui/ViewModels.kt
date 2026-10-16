package com.debugly.paperfox.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.debugly.paperfox.data.favicon.FaviconRepository
import com.debugly.paperfox.data.favicon.SourceIcon
import com.debugly.paperfox.data.repository.AppPreferences
import com.debugly.paperfox.data.repository.BookmarkRepository
import com.debugly.paperfox.data.repository.FavoritesRepository
import com.debugly.paperfox.data.repository.NewspaperRepository
import com.debugly.paperfox.data.repository.SettingsRepository
import com.debugly.paperfox.data.repository.SiteExceptionRepository
import com.debugly.paperfox.domain.model.Bookmark
import com.debugly.paperfox.domain.model.NewspaperSource
import com.debugly.paperfox.domain.model.SiteException
import com.debugly.paperfox.filtering.RuleSetRepository
import com.debugly.paperfox.reader.WebDataCleaner
import com.debugly.paperfox.ui.theme.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// ---------------------------------------------------------------------------------------------
// App root
// ---------------------------------------------------------------------------------------------

sealed interface MainUiState {
    data object Loading : MainUiState
    data class Ready(val prefs: AppPreferences) : MainUiState
}

@HiltViewModel
class MainViewModel @Inject constructor(
    private val settings: SettingsRepository,
) : ViewModel() {
    val uiState: StateFlow<MainUiState> = settings.preferences
        .map<AppPreferences, MainUiState> { MainUiState.Ready(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, MainUiState.Loading)

    fun completeOnboarding(defaultCountry: String) = viewModelScope.launch {
        settings.setDefaultCountry(defaultCountry)
        settings.setOnboardingComplete()
    }
}

// ---------------------------------------------------------------------------------------------
// Explore
// ---------------------------------------------------------------------------------------------

data class SourceItem(val source: NewspaperSource, val isFavorite: Boolean)

data class ExploreUiState(
    val isLoading: Boolean = true,
    val query: String = "",
    /** BCP-47 language filter, empty for all. */
    val language: String = "",
    /** ISO country filter, empty for all. */
    val country: String = "",
    val countries: List<String> = emptyList(),
    val results: List<SourceItem> = emptyList(),
    val favorites: List<NewspaperSource> = emptyList(),
    val totalSources: Int = 0,
    val isGrid: Boolean = false,
    val icons: Map<String, SourceIcon> = emptyMap(),
)

private data class ExploreFilters(val query: String = "", val language: String = "", val country: String? = null)

@HiltViewModel
class ExploreViewModel @Inject constructor(
    newspapers: NewspaperRepository,
    private val settings: SettingsRepository,
    private val favorites: FavoritesRepository,
    favicons: FaviconRepository,
) : ViewModel() {

    private val filters = MutableStateFlow(ExploreFilters())

    init {
        // Icons for the whole directory: cached ones show instantly, missing ones download once.
        viewModelScope.launch { favicons.prefetch(newspapers.load()) }
    }

    val uiState: StateFlow<ExploreUiState> = combine(
        newspapers.sources, favorites.favoriteIds, filters, settings.preferences, favicons.icons,
    ) { sources, favoriteIds, f, prefs, icons ->
        val favoriteSet = favoriteIds.toSet()
        val countries = sources.map { it.countryCode }.distinct()
            .sortedWith(compareBy({ it != "BD" }, { it }))
        // The user's onboarding default applies until they pick a country here.
        val country = (f.country ?: prefs.defaultCountry).takeIf { it.isEmpty() || it in countries } ?: ""
        val filtered = sources.filter { s ->
            s.matches(f.query) &&
                (f.language.isEmpty() || f.language in s.languageCodes) &&
                (country.isEmpty() || s.countryCode == country)
        }
        val byId = sources.associateBy { it.id }
        ExploreUiState(
            isLoading = false,
            query = f.query,
            language = f.language,
            country = country,
            countries = countries,
            results = filtered.map { SourceItem(it, it.id in favoriteSet) },
            favorites = favoriteIds.mapNotNull { byId[it] },
            totalSources = sources.size,
            isGrid = prefs.exploreGrid,
            icons = icons,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExploreUiState())

    fun setQuery(query: String) = filters.update { it.copy(query = query) }
    fun setLanguage(language: String) = filters.update { it.copy(language = language) }
    fun setCountry(country: String) = filters.update { it.copy(country = country) }
    fun clearFilters() = filters.update { ExploreFilters(query = it.query, language = "", country = "") }

    fun setGrid(grid: Boolean) = viewModelScope.launch { settings.setExploreGrid(grid) }

    fun setFavorite(sourceId: String, favorite: Boolean) = viewModelScope.launch {
        favorites.toggle(sourceId, favorite)
    }
}

// ---------------------------------------------------------------------------------------------
// Favorites & bookmarks
// ---------------------------------------------------------------------------------------------

data class FavoritesUiState(
    val isLoading: Boolean = true,
    val sources: List<NewspaperSource> = emptyList(),
    val bookmarks: List<Bookmark> = emptyList(),
    val sourceNames: Map<String, String> = emptyMap(),
    val icons: Map<String, SourceIcon> = emptyMap(),
)

@HiltViewModel
class FavoritesViewModel @Inject constructor(
    private val newspapers: NewspaperRepository,
    private val favorites: FavoritesRepository,
    private val bookmarks: BookmarkRepository,
    favicons: FaviconRepository,
) : ViewModel() {

    init {
        viewModelScope.launch { favicons.prefetch(newspapers.load()) }
    }

    val uiState: StateFlow<FavoritesUiState> = combine(
        newspapers.sources, favorites.favoriteIds, bookmarks.bookmarks, favicons.icons,
    ) { sources, ids, saved, icons ->
        val byId = sources.associateBy { it.id }
        FavoritesUiState(
            isLoading = false,
            sources = ids.mapNotNull { byId[it] },
            bookmarks = saved,
            sourceNames = byId.mapValues { it.value.name },
            icons = icons,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FavoritesUiState())

    fun removeFavorite(sourceId: String) = viewModelScope.launch { favorites.remove(sourceId) }

    /** Undo: put the source back at its previous position. */
    fun restoreFavorite(sourceId: String, previousOrder: List<String>) = viewModelScope.launch {
        favorites.add(sourceId)
        favorites.reorder(previousOrder)
    }

    fun move(sourceId: String, delta: Int) = viewModelScope.launch {
        val ids = uiState.value.sources.map { it.id }.toMutableList()
        val from = ids.indexOf(sourceId)
        val to = (from + delta).coerceIn(0, ids.lastIndex)
        if (from < 0 || from == to) return@launch
        ids.add(to, ids.removeAt(from))
        favorites.reorder(ids)
    }

    fun removeBookmark(bookmark: Bookmark) = viewModelScope.launch { bookmarks.remove(bookmark.id) }
    fun restoreBookmark(bookmark: Bookmark) = viewModelScope.launch { bookmarks.restore(bookmark) }
    fun renameBookmark(bookmark: Bookmark, title: String) = viewModelScope.launch {
        if (title.isNotBlank()) bookmarks.rename(bookmark.id, title)
    }
}

// ---------------------------------------------------------------------------------------------
// Settings
// ---------------------------------------------------------------------------------------------

data class SettingsUiState(
    val prefs: AppPreferences = AppPreferences(),
    val exceptions: List<SiteException> = emptyList(),
    val ruleVersion: String = "",
    val ruleCount: Int = 0,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val exceptions: SiteExceptionRepository,
    private val favorites: FavoritesRepository,
    private val bookmarks: BookmarkRepository,
    private val webData: WebDataCleaner,
    ruleSets: RuleSetRepository,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        settings.preferences, exceptions.exceptions, ruleSets.rules,
    ) { prefs, list, rules ->
        SettingsUiState(prefs, list, rules.version, rules.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settings.setThemeMode(mode) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { settings.setDynamicColor(enabled) }
    fun setFilteringEnabled(enabled: Boolean) = viewModelScope.launch { settings.setFilteringEnabled(enabled) }
    fun setDataSaver(enabled: Boolean) = viewModelScope.launch { settings.setDataSaver(enabled) }
    fun setTextZoom(percent: Int) = viewModelScope.launch { settings.setTextZoom(percent) }
    fun setDefaultCountry(country: String) = viewModelScope.launch { settings.setDefaultCountry(country) }
    fun setDnsAcknowledged(preset: String) = viewModelScope.launch { settings.setDnsAcknowledged(preset) }

    fun removeException(site: String) = viewModelScope.launch { exceptions.setFilteringEnabled(site, true) }
    fun restoreException(site: String) = viewModelScope.launch { exceptions.setFilteringEnabled(site, false) }

    fun clearBrowsingData(onDone: () -> Unit) = viewModelScope.launch { webData.clearAll(); onDone() }
    fun clearBookmarks(onDone: () -> Unit) = viewModelScope.launch { bookmarks.clear(); onDone() }
    fun clearFavorites(onDone: () -> Unit) = viewModelScope.launch { favorites.clear(); onDone() }

    /** Resets preferences and site exceptions; behavior updates immediately via the flows. */
    fun resetPreferences(onDone: () -> Unit) = viewModelScope.launch {
        settings.reset()
        exceptions.clear()
        onDone()
    }

    suspend fun currentPrefs(): AppPreferences = settings.preferences.first()
}
