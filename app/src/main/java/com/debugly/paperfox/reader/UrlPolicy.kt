package com.debugly.paperfox.reader

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URLDecoder

/** Where a navigation is allowed to go (FR-02, PRD §9 WebView notes, §14 security tests). */
sealed interface NavigationTarget {
    /** Load inside the reader. Always HTTPS. */
    data class Web(val url: String) : NavigationTarget

    /** Hand to another app via an explicit, user-initiated ACTION_VIEW (mailto:, tel:, sms:). */
    data class External(val url: String) : NavigationTarget

    /** Anything else: file:, content:, javascript:, data:, unknown intent:, custom schemes. */
    data object Blocked : NavigationTarget
}

object UrlPolicy {

    private val externalSchemes = setOf("mailto", "tel", "sms", "smsto")

    /**
     * Top-level URL for the reader (catalog entry, bookmark, typed link). HTTP is upgraded to
     * HTTPS; anything that isn't a valid web URL is rejected.
     */
    fun safeTopLevelUrl(raw: String): String? {
        val url = raw.trim().toHttpUrlOrNull() ?: return null
        return when (url.scheme) {
            "https" -> url.toString()
            "http" -> url.newBuilder().scheme("https").build().toString()
            else -> null
        }
    }

    fun classify(raw: String): NavigationTarget {
        val trimmed = raw.trim()
        val scheme = trimmed.substringBefore(':', missingDelimiterValue = "").lowercase()
        return when (scheme) {
            "https", "http" -> safeTopLevelUrl(trimmed)?.let { NavigationTarget.Web(it) } ?: NavigationTarget.Blocked
            in externalSchemes -> NavigationTarget.External(trimmed)
            // Never dispatch arbitrary intent: URIs; at most follow an HTTPS browser fallback.
            "intent" -> intentFallback(trimmed)?.let { NavigationTarget.Web(it) } ?: NavigationTarget.Blocked
            else -> NavigationTarget.Blocked
        }
    }

    private fun intentFallback(intentUri: String): String? {
        val marker = ";S.browser_fallback_url="
        val start = intentUri.indexOf(marker)
        if (start < 0) return null
        val encoded = intentUri.substring(start + marker.length).substringBefore(';')
        val decoded = runCatching { URLDecoder.decode(encoded, "UTF-8") }.getOrNull() ?: return null
        val url = decoded.toHttpUrlOrNull() ?: return null
        return if (url.scheme == "https") url.toString() else null
    }
}
