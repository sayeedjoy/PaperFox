package com.debugly.paperfox.reader

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Message
import android.view.View
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SafeBrowsingResponse
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.debugly.paperfox.filtering.ContentFilter
import com.debugly.paperfox.filtering.Domains
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

enum class ReaderError { Offline, Secure, Unsafe, InvalidLink, Crashed, Generic }

/** Callbacks from the WebView. All on the main thread except [onRequestBlocked]. */
interface ReaderWebListener {
    fun onPageStarted(url: String)
    fun onPageFinished(url: String, title: String?)
    fun onHistoryChanged(url: String, canGoBack: Boolean, canGoForward: Boolean)
    fun onProgress(progress: Int)
    fun onTitle(title: String)
    fun onMainFrameError(error: ReaderError)
    fun onExternalLink(url: String)
    fun onNavigationBlocked()
    fun onRenderProcessGone()
    fun onPageIcon(icon: Bitmap)

    /** Called on a WebView network thread. Must be thread-safe. */
    fun onRequestBlocked()
}

/**
 * WebViewClient that (1) filters third-party ad/tracker subresources through [ContentFilter],
 * (2) restricts navigation schemes, (3) upgrades HTTP main-frame loads to HTTPS and
 * (4) refuses TLS errors instead of proceeding.
 */
class ReaderWebViewClient(
    private val filter: ContentFilter,
    private val listener: ReaderWebListener,
) : WebViewClient() {

    /** Snapshot of the top-level host, written from both main and network threads. */
    @Volatile
    private var topLevelHost: String? = null

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
        if (request.isForMainFrame) {
            request.url.host?.let { updateTopLevelHost(it) }
            return null
        }
        val response = filter.intercept(request, topLevelHost)
        if (response != null) listener.onRequestBlocked()
        return response
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val raw = request.url.toString()
        val scheme = request.url.scheme?.lowercase()
        if (!request.isForMainFrame) {
            // Sub-frames may navigate over the web; never to other schemes.
            return scheme != "https" && scheme != "http"
        }
        return when (val target = UrlPolicy.classify(raw)) {
            is NavigationTarget.Web -> {
                if (scheme == "https" && target.url.toHttpUrlOrNull() != null) {
                    false
                } else {
                    view.loadUrl(target.url) // HTTP upgraded, or an intent: HTTPS fallback
                    true
                }
            }
            is NavigationTarget.External -> {
                // Only on a real user tap; pages may not launch apps on their own.
                if (request.hasGesture()) listener.onExternalLink(target.url) else listener.onNavigationBlocked()
                true
            }
            NavigationTarget.Blocked -> {
                listener.onNavigationBlocked()
                true
            }
        }
    }

    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
        Uri.parse(url).host?.let { updateTopLevelHost(it) }
        listener.onPageStarted(url)
    }

    override fun onPageCommitVisible(view: WebView, url: String) {
        applyCosmeticFiltering(view, url)
    }

    override fun onPageFinished(view: WebView, url: String) {
        applyCosmeticFiltering(view, url)
        listener.onPageFinished(url, view.title)
        listener.onHistoryChanged(url, view.canGoBack(), view.canGoForward())
    }

    override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
        Uri.parse(url).host?.let { updateTopLevelHost(it) }
        listener.onHistoryChanged(url, view.canGoBack(), view.canGoForward())
    }

    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
        if (!request.isForMainFrame) return
        val mapped = when (error.errorCode) {
            ERROR_HOST_LOOKUP, ERROR_CONNECT, ERROR_TIMEOUT, ERROR_PROXY_AUTHENTICATION -> ReaderError.Offline
            ERROR_FAILED_SSL_HANDSHAKE -> ReaderError.Secure
            ERROR_UNSAFE_RESOURCE -> ReaderError.Unsafe
            ERROR_UNSUPPORTED_SCHEME, ERROR_BAD_URL -> ReaderError.InvalidLink
            else -> ReaderError.Generic
        }
        listener.onMainFrameError(mapped)
    }

    @SuppressLint("WebViewClientOnReceivedSslError")
    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
        handler.cancel() // never proceed past certificate errors
        val errorHost = Uri.parse(error.url).host
        if (errorHost != null && errorHost == topLevelHost) listener.onMainFrameError(ReaderError.Secure)
    }

    override fun onSafeBrowsingHit(
        view: WebView,
        request: WebResourceRequest,
        threatType: Int,
        callback: SafeBrowsingResponse,
    ) {
        callback.backToSafety(true)
        if (request.isForMainFrame) listener.onMainFrameError(ReaderError.Unsafe)
    }

    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
        listener.onRenderProcessGone()
        return true // the screen recreates the WebView instead of crashing the app
    }

    private fun updateTopLevelHost(host: String) {
        topLevelHost = host
        filter.activeTopLevelHost = host
    }

    private fun applyCosmeticFiltering(view: WebView, url: String) {
        val site = Domains.siteOf(url) ?: return
        if (filter.isEnabledForSite(site)) view.evaluateJavascript(CosmeticFilterScript.source, null)
    }
}

/** Progress/title, and default-deny for every page permission (camera, mic, location, files). */
class ReaderChromeClient(private val listener: ReaderWebListener) : WebChromeClient() {
    override fun onProgressChanged(view: WebView, newProgress: Int) = listener.onProgress(newProgress)
    override fun onReceivedTitle(view: WebView, title: String?) {
        if (!title.isNullOrBlank()) listener.onTitle(title)
    }

    override fun onReceivedIcon(view: WebView, icon: Bitmap?) {
        if (icon != null) listener.onPageIcon(icon)
    }

    override fun onPermissionRequest(request: PermissionRequest) = request.deny()
    override fun onGeolocationPermissionsShowPrompt(origin: String, callback: GeolocationPermissions.Callback) =
        callback.invoke(origin, false, false)

    override fun onShowFileChooser(
        webView: WebView,
        filePathCallback: ValueCallback<Array<Uri>>,
        fileChooserParams: FileChooserParams,
    ): Boolean {
        filePathCallback.onReceiveValue(null)
        return true
    }

    override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean = false
    override fun onShowCustomView(view: View, callback: CustomViewCallback) = callback.onCustomViewHidden()
}

/** Secure defaults (PRD §9): no file/content access, no mixed content, Safe Browsing on, no JS bridge. */
@SuppressLint("SetJavaScriptEnabled")
fun WebView.applyReaderDefaults(textZoom: Int) {
    settings.apply {
        javaScriptEnabled = true // publisher sites need it; no addJavascriptInterface anywhere
        domStorageEnabled = true
        allowFileAccess = false
        allowContentAccess = false
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        safeBrowsingEnabled = true
        setGeolocationEnabled(false)
        setSupportMultipleWindows(false)
        javaScriptCanOpenWindowsAutomatically = false
        mediaPlaybackRequiresUserGesture = true
        builtInZoomControls = true
        displayZoomControls = false
        loadWithOverviewMode = true
        useWideViewPort = true
        this.textZoom = textZoom
    }
    CookieManager.getInstance().setAcceptCookie(true)
}
