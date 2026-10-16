package com.debugly.paperfox.latest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.debugly.paperfox.data.favicon.FaviconRepository
import com.debugly.paperfox.data.favicon.SourceIcon
import com.debugly.paperfox.data.repository.FavoritesRepository
import com.debugly.paperfox.data.repository.NewspaperRepository
import com.debugly.paperfox.data.repository.SettingsRepository
import com.debugly.paperfox.domain.model.FeedItem
import com.debugly.paperfox.domain.model.NewspaperSource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HeadlineItem(val item: FeedItem, val source: NewspaperSource)

data class LatestUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    /** Selected region (ISO country), empty for all regions. */
    val region: String = "",
    /** Regions that have at least one paper with a public feed. */
    val regions: List<String> = emptyList(),
    /** Languages among the region's feed papers; the filter shows only when there are several. */
    val languages: List<String> = emptyList(),
    /** Selected language (BCP-47), empty for all papers. */
    val language: String = "",
    /** Papers in [region] and [language] that offer a feed, favorites first. */
    val sources: List<NewspaperSource> = emptyList(),
    /** Selected paper id, or null for every paper in the region. */
    val selectedSourceId: String? = null,
    val headlines: List<HeadlineItem> = emptyList(),
    val icons: Map<String, SourceIcon> = emptyMap(),
    val hasRefreshed: Boolean = false,
    /** Off under Data saver: headline thumbnails aren't downloaded. */
    val showImages: Boolean = true,
)

/** Latest headlines from the selected region's papers (their public RSS/Atom feeds). */
@HiltViewModel
class LatestViewModel @Inject constructor(
    newspapers: NewspaperRepository,
    favorites: FavoritesRepository,
    favicons: FaviconRepository,
    private val feeds: FeedRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    // Saved in settings so the filters survive leaving the app. Data saver rides along to stay
    // within combine's five typed flows.
    private val filters = settings.preferences
        .map { Triple(it.latestSourceId.ifEmpty { null }, it.latestLanguage, it.dataSaver) }
        .distinctUntilChanged()
    private val region = settings.preferences.map { it.defaultCountry }.distinctUntilChanged()

    private val regionSources = combine(newspapers.sources, favorites.favoriteIds, region) { sources, favIds, region ->
        val withFeeds = sources.filter { it.feedUrl != null }
        val regions = withFeeds.map { it.countryCode }.distinct().sortedWith(compareBy({ it != "BD" }, { it }))
        val order = favIds.withIndex().associate { it.value to it.index }
        val inRegion = withFeeds
            .filter { region.isEmpty() || it.countryCode == region }
            .sortedBy { order[it.id] ?: Int.MAX_VALUE }
        Triple(region, regions, inRegion)
    }

    val uiState: StateFlow<LatestUiState> = combine(
        regionSources, feeds.items, feeds.state, filters, favicons.icons,
    ) { (region, regions, regionPapers), items, refresh, (selectedId, lang, dataSaver), icons ->
        val languages = HeadlineFilter.languages(regionPapers)
        val effectiveLanguage = HeadlineFilter.effectiveLanguage(lang, languages)
        val papers = HeadlineFilter.papers(regionPapers, effectiveLanguage)
        LatestUiState(
            isLoading = false,
            isRefreshing = refresh.isRefreshing,
            region = region,
            regions = regions,
            languages = languages,
            language = effectiveLanguage,
            sources = papers,
            selectedSourceId = selectedId?.takeIf { id -> papers.any { it.id == id } },
            headlines = HeadlineFilter.headlines(items, papers, selectedId),
            icons = icons,
            hasRefreshed = refresh.region == region && refresh.lastRefreshedAt > 0,
            showImages = !dataSaver,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LatestUiState())

    init {
        // Fetch whenever the region changes (and on first open), only for that region's papers.
        viewModelScope.launch { region.collect { feeds.refresh(it) } }
        viewModelScope.launch { favicons.prefetch(newspapers.load()) }
    }

    fun refresh() {
        viewModelScope.launch { feeds.refresh(uiState.value.region, force = true) }
    }

    fun select(sourceId: String?) {
        viewModelScope.launch { settings.setLatestSource(sourceId) }
    }

    /** Empty [code] shows every language; a paper picked in another language is cleared. */
    fun setLanguage(code: String) {
        viewModelScope.launch { settings.setLatestLanguage(code) }
    }

    /** Changes the app-wide region (also used as Explore's default). */
    fun setRegion(country: String) {
        viewModelScope.launch {
            settings.setLatestSource(null)
            settings.setDefaultCountry(country)
        }
    }
}
