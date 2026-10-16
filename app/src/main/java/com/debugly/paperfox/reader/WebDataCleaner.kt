package com.debugly.paperfox.reader

import android.content.Context
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import com.debugly.paperfox.filtering.Domains
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/** Removes WebView cookies, storage and cache (FR-16). WebView APIs require the main thread. */
@Singleton
class WebDataCleaner @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    suspend fun clearAll() = withContext(Dispatchers.Main) {
        val cookies = CookieManager.getInstance()
        suspendCancellableCoroutine { cont -> cookies.removeAllCookies { cont.resume(Unit) } }
        cookies.flush()
        WebStorage.getInstance().deleteAllData()
        GeolocationPermissions.getInstance().clearAll()
        WebViewDatabase.getInstance(context).clearHttpAuthUsernamePassword()
        WebView(context).apply {
            clearCache(true)
            destroy()
        }
    }

    /**
     * Best-effort removal of one site's cookies and web storage. Cookies are expired for the
     * host and its registrable domain on path "/"; cache is shared and left alone.
     */
    suspend fun clearSite(pageUrl: String) = withContext(Dispatchers.Main) {
        val url = pageUrl.toHttpUrlOrNull() ?: return@withContext
        val cookies = CookieManager.getInstance()
        val site = Domains.registrableDomain(url.host)
        val names = cookies.getCookie(pageUrl).orEmpty()
            .split(';')
            .mapNotNull { it.substringBefore('=').trim().takeIf(String::isNotEmpty) }
        val expiry = "Expires=Thu, 01 Jan 1970 00:00:00 GMT; Max-Age=0; Path=/"
        for (name in names) {
            cookies.setCookie(pageUrl, "$name=; $expiry")
            cookies.setCookie(pageUrl, "$name=; Domain=.$site; $expiry")
        }
        cookies.flush()
        WebStorage.getInstance().deleteOrigin("${url.scheme}://${url.host}")
    }
}
