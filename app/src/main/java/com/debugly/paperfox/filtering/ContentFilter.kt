package com.debugly.paperfox.filtering

import android.content.Context
import android.util.Log
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import androidx.webkit.ServiceWorkerClientCompat
import androidx.webkit.ServiceWorkerControllerCompat
import androidx.webkit.WebViewFeature
import com.debugly.paperfox.data.repository.SettingsRepository
import com.debugly.paperfox.data.repository.SiteExceptionRepository
import com.debugly.paperfox.di.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Loads the bundled rule packs off the main thread and publishes them as one set, atomically.
 * The PaperFox list comes first so its `Version:` header is the one reported in Settings.
 */
@Singleton
class RuleSetRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val _rules = MutableStateFlow(HostRuleSet.EMPTY)
    val rules: StateFlow<HostRuleSet> = _rules.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) {
            // A list that fails to load is skipped; the others still apply.
            val texts = BUNDLED_LISTS.mapNotNull { path ->
                runCatching { context.assets.open(path).bufferedReader().use { it.readText() } }
                    .onFailure { Log.w(TAG, "Bundled filter list $path failed to load", it) }
                    .getOrNull()
            }
            if (texts.isEmpty()) {
                Log.w(TAG, "No bundled filter list loaded; filtering inactive")
                return@launch
            }
            runCatching { HostRuleSet.parse(texts.joinToString("\n")) }
                .onSuccess { _rules.value = it }
                .onFailure { Log.w(TAG, "Bundled filter lists failed to parse; filtering inactive", it) }
        }
    }

    private companion object {
        const val TAG = "RuleSetRepository"
        val BUNDLED_LISTS = listOf(
            "filters/default_blocklist.txt",
            // GPL-3.0, AdGuard; see assets/licenses/adguard_filters_GPL-3.0.txt.
            "filters/adguard_mobile_adservers.txt",
        )
    }
}

/**
 * Bridges WebView callbacks to [FilterEngine]. Everything it reads is an immutable snapshot in a
 * StateFlow, so it is safe on WebView's network threads; it never touches Compose or Views.
 */
@Singleton
class ContentFilter @Inject constructor(
    private val ruleSets: RuleSetRepository,
    settings: SettingsRepository,
    exceptions: SiteExceptionRepository,
    @ApplicationScope scope: CoroutineScope,
) {
    val policy: StateFlow<FilterPolicy> =
        combine(settings.preferences, exceptions.exceptions) { prefs, list ->
            FilterPolicy(prefs.filteringEnabled, list.mapTo(HashSet()) { it.site })
        }.stateIn(scope, SharingStarted.Eagerly, FilterPolicy.DEFAULT)

    /**
     * Last top-level host shown in the reader. Service-worker requests carry no page context, so
     * they are evaluated against it (PRD FR-08: documented approximation).
     */
    @Volatile
    var activeTopLevelHost: String? = null

    fun decide(requestUrl: String, topLevelHost: String?, isMainFrame: Boolean): FilterDecision =
        FilterEngine.decide(ruleSets.rules.value, policy.value, requestUrl, topLevelHost, isMainFrame)

    fun isEnabledForSite(site: String): Boolean = policy.value.isEnabledFor(site)

    /** Returns an empty response for blocked requests, or null to let WebView load normally. */
    fun intercept(request: WebResourceRequest, topLevelHost: String?): WebResourceResponse? {
        val decision = decide(request.url.toString(), topLevelHost, request.isForMainFrame)
        return if (decision == FilterDecision.BLOCK) emptyResponse() else null
    }

    /** Route service-worker fetches through the same evaluator where the WebView supports it. */
    fun installServiceWorkerInterception() {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_BASIC_USAGE)) return
        val controller = ServiceWorkerControllerCompat.getInstance()
        if (WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_FILE_ACCESS)) {
            controller.serviceWorkerWebSettings.allowFileAccess = false
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_CONTENT_ACCESS)) {
            controller.serviceWorkerWebSettings.allowContentAccess = false
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_SHOULD_INTERCEPT_REQUEST)) {
            controller.setServiceWorkerClient(object : ServiceWorkerClientCompat() {
                override fun shouldInterceptRequest(request: WebResourceRequest): WebResourceResponse? =
                    intercept(request, activeTopLevelHost)
            })
        }
    }

    private fun emptyResponse() = WebResourceResponse(
        "text/plain", "utf-8", 204, "No Content",
        mapOf("Cache-Control" to "no-store"),
        ByteArrayInputStream(ByteArray(0))
    )
}
