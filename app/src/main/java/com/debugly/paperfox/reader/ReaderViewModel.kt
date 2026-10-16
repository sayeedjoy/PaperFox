package com.debugly.paperfox.reader

import android.graphics.Bitmap
import androidx.annotation.StringRes
import com.debugly.paperfox.data.favicon.FaviconRepository
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.debugly.paperfox.R
import com.debugly.paperfox.data.repository.BookmarkRepository
import com.debugly.paperfox.data.repository.NewspaperRepository
import com.debugly.paperfox.data.repository.SettingsRepository
import com.debugly.paperfox.data.repository.SiteExceptionRepository
import com.debugly.paperfox.filtering.ContentFilter
import com.debugly.paperfox.filtering.Domains
import com.debugly.paperfox.ui.navigation.ReaderRoute
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PageState(
    val url: String,
    val title: String = "",
    val progress: Int = 0,
    val isLoading: Boolean = true,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val blockedCount: Int = 0,
    val error: ReaderError? = null,
    /** Bumped to tear down and recreate the WebView (e.g. after a renderer crash). */
    val webViewGeneration: Int = 0,
    val sourceName: String? = null,
)

data class ReaderUiState(
    val page: PageState,
    val host: String,
    val site: String,
    val isSecure: Boolean,
    val isBookmarked: Boolean,
    val filteringGlobal: Boolean,
    val filteringForSite: Boolean,
    val textZoom: Int,
)

sealed interface ReaderEvent {
    data object Reload : ReaderEvent
    data class Message(@param:StringRes val text: Int) : ReaderEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = ReaderViewModel.Factory::class)
class ReaderViewModel @AssistedInject constructor(
    @Assisted private val route: ReaderRoute,
    private val savedState: SavedStateHandle,
    private val bookmarks: BookmarkRepository,
    private val exceptions: SiteExceptionRepository,
    private val newspapers: NewspaperRepository,
    private val webData: WebDataCleaner,
    private val favicons: FaviconRepository,
    val contentFilter: ContentFilter,
    settings: SettingsRepository,
) : ViewModel(), ReaderWebListener {

    @AssistedFactory
    interface Factory {
        fun create(route: ReaderRoute): ReaderViewModel
    }

    /** Null when the requested URL is not a safe web URL (FR-02); the screen shows an error. */
    val startUrl: String? = savedState.get<String>(KEY_URL) ?: UrlPolicy.safeTopLevelUrl(route.url)

    private val page = MutableStateFlow(
        PageState(
            url = startUrl ?: route.url,
            isLoading = startUrl != null,
            error = if (startUrl == null) ReaderError.InvalidLink else null,
        )
    )

    private val events = Channel<ReaderEvent>(Channel.BUFFERED)
    val eventFlow = events.receiveAsFlow()

    private val isBookmarked = page.map { it.url }.distinctUntilChanged()
        .flatMapLatest { bookmarks.isBookmarked(it) }

    val uiState: StateFlow<ReaderUiState> = combine(
        page, isBookmarked, contentFilter.policy, settings.preferences,
    ) { page, bookmarked, policy, prefs ->
        val host = Domains.hostOf(page.url).orEmpty()
        val site = if (host.isEmpty()) "" else Domains.registrableDomain(host)
        ReaderUiState(
            page = page,
            host = host,
            site = site,
            isSecure = page.url.startsWith("https://"),
            isBookmarked = bookmarked,
            filteringGlobal = policy.globalEnabled,
            filteringForSite = site.isNotEmpty() && policy.isEnabledFor(site),
            textZoom = prefs.textZoom,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        ReaderUiState(page.value, "", "", true, false, true, true, 100),
    )

    init {
        viewModelScope.launch {
            val source = route.sourceId?.let { newspapers.byId(it) }
            page.update { it.copy(sourceName = source?.name) }
        }
        if (startUrl != null) viewModelScope.launch { bookmarks.markOpened(startUrl) }
    }

    // ----- WebView callbacks ----------------------------------------------------------------

    override fun onPageStarted(url: String) {
        page.update { it.copy(url = url, isLoading = true, error = null, blockedCount = 0) }
        savedState[KEY_URL] = url
    }

    override fun onPageFinished(url: String, title: String?) {
        page.update { it.copy(url = url, isLoading = false, progress = 100, title = title?.takeIf { t -> t.isNotBlank() } ?: it.title) }
    }

    override fun onHistoryChanged(url: String, canGoBack: Boolean, canGoForward: Boolean) {
        page.update { it.copy(url = url, canGoBack = canGoBack, canGoForward = canGoForward) }
        savedState[KEY_URL] = url
        resolveSourceName(url)
    }

    override fun onProgress(progress: Int) = page.update { it.copy(progress = progress, isLoading = progress < 100) }
    override fun onTitle(title: String) = page.update { it.copy(title = title) }
    override fun onMainFrameError(error: ReaderError) = page.update { it.copy(error = error, isLoading = false) }
    override fun onRequestBlocked() = page.update { it.copy(blockedCount = it.blockedCount + 1) }
    override fun onNavigationBlocked() = sendMessage(R.string.reader_link_blocked)
    override fun onRenderProcessGone() = page.update { it.copy(error = ReaderError.Crashed, isLoading = false) }

    /** Only stores the icon when the page is on one of the source's approved hosts. */
    override fun onPageIcon(icon: Bitmap) {
        val host = Domains.hostOf(page.value.url) ?: return
        viewModelScope.launch {
            val source = route.sourceId?.let { newspapers.byId(it) }?.takeIf { host in it.domains }
                ?: newspapers.forHost(host)
                ?: return@launch
            favicons.saveFromPage(source.id, icon)
        }
    }

    /** Handled by the screen (needs an Activity to start); kept here for a single listener. */
    var externalLinkHandler: ((String) -> Unit)? = null
    override fun onExternalLink(url: String) {
        externalLinkHandler?.invoke(url)
    }

    // ----- User actions -----------------------------------------------------------------------

    fun retry() {
        val current = page.value
        if (current.error == ReaderError.Crashed) {
            page.update { it.copy(error = null, isLoading = true, webViewGeneration = it.webViewGeneration + 1) }
        } else {
            page.update { it.copy(error = null, isLoading = true) }
            events.trySend(ReaderEvent.Reload)
        }
    }

    fun toggleBookmark() {
        val state = uiState.value
        viewModelScope.launch {
            if (state.isBookmarked) {
                bookmarks.removeByUrl(state.page.url)
                sendMessage(R.string.bookmark_removed)
            } else {
                val sourceId = route.sourceId ?: newspapers.forHost(state.host)?.id
                bookmarks.add(state.page.url, state.page.title.ifBlank { state.host }, sourceId)
                sendMessage(R.string.bookmark_saved)
            }
        }
    }

    /** Per-site toggle (FR-10). Reloads so the change applies to every request on the page. */
    fun setFilteringForSite(enabled: Boolean) {
        val site = uiState.value.site.ifEmpty { return }
        viewModelScope.launch {
            exceptions.setFilteringEnabled(site, enabled)
            sendMessage(if (enabled) R.string.reader_filter_on_for_site else R.string.reader_filter_off_for_site)
            page.update { it.copy(error = null) }
            events.send(ReaderEvent.Reload)
        }
    }

    /** One-tap recovery from a broken load (FR-11): a visible, reversible site exception. */
    fun tryWithoutFiltering() = setFilteringForSite(false)

    fun clearSiteData() {
        val url = page.value.url
        viewModelScope.launch {
            webData.clearSite(url)
            sendMessage(R.string.reader_site_data_cleared)
            events.send(ReaderEvent.Reload)
        }
    }

    fun sendMessage(@StringRes text: Int) {
        events.trySend(ReaderEvent.Message(text))
    }

    private fun resolveSourceName(url: String) {
        if (route.sourceId != null) return
        val host = Domains.hostOf(url) ?: return
        viewModelScope.launch {
            val name = newspapers.forHost(host)?.name
            page.update { it.copy(sourceName = name) }
        }
    }

    private companion object {
        const val KEY_URL = "reader_current_url"
    }
}
