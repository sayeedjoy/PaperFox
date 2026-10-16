package com.debugly.paperfox.domain.model

/** A curated, verified publisher entry from the bundled catalog (PRD §10). */
data class NewspaperSource(
    val id: String,
    val name: String,
    /** Native-script name (e.g. Bangla) used for display and search; optional. */
    val localName: String?,
    val homepageUrl: String,
    /** Approved hosts for site association; the homepage host is always among them. */
    val domains: List<String>,
    val countryCode: String,
    val languageCodes: List<String>,
    val categories: List<String>,
    val sourceType: SourceType,
    /** Publisher's own public RSS/Atom feed, used only for headlines in Read mode (FR-19). */
    val feedUrl: String? = null,
) {
    val primaryHost: String get() = domains.first()

    /** Two-letter-ish monogram for the badge (we don't ship publisher logos). */
    val monogram: String
        get() = name.split(' ', '-', '.')
            .filter { it.isNotBlank() && it.first().isLetterOrDigit() && it.lowercase() !in MonogramStopWords }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifEmpty { name.take(1).uppercase() }

    fun matches(query: String): Boolean {
        if (query.isBlank()) return true
        val q = query.trim()
        return name.contains(q, ignoreCase = true) ||
            (localName?.contains(q, ignoreCase = true) == true) ||
            domains.any { it.contains(q, ignoreCase = true) }
    }

    private companion object {
        val MonogramStopWords = setOf("the")
    }
}

enum class SourceType { WEBSITE, AUTHORIZED_FEED }

/** A headline from a publisher's public feed. Only title, link, image and time are kept. */
data class FeedItem(
    val url: String,
    val sourceId: String,
    val title: String,
    val imageUrl: String?,
    val publishedAt: Long,
)

data class Bookmark(
    val id: Long,
    val url: String,
    val title: String,
    val sourceId: String?,
    val createdAt: Long,
)

data class SiteException(
    val site: String,
    val updatedAt: Long,
)
