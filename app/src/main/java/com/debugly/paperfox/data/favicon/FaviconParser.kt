package com.debugly.paperfox.data.favicon

import okhttp3.HttpUrl

/**
 * Finds icon URLs declared in a page's `<link>` tags, best first. Pure Kotlin so it can be unit
 * tested; it never executes or renders the page.
 */
object FaviconParser {

    private val linkTag = Regex("<link\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val attribute = Regex("([a-zA-Z][\\w:-]*)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))")
    private val sizeToken = Regex("(\\d+)x(\\d+)", RegexOption.IGNORE_CASE)

    /** Declared icons, then the conventional `/apple-touch-icon.png` and `/favicon.ico`. */
    fun candidates(html: String, pageUrl: HttpUrl): List<HttpUrl> {
        val declared = linkTag.findAll(html).mapNotNull { match ->
            val attrs = attribute.findAll(match.value).associate { m ->
                m.groupValues[1].lowercase() to (m.groupValues[2].ifEmpty { m.groupValues[3] }.ifEmpty { m.groupValues[4] })
            }
            val rel = attrs["rel"]?.lowercase()?.split(' ', '\t')?.filter { it.isNotBlank() } ?: return@mapNotNull null
            val href = attrs["href"]?.trim()?.replace("&amp;", "&")?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val type = attrs["type"]?.lowercase().orEmpty()
            val score = score(rel, attrs["sizes"], type, href) ?: return@mapNotNull null
            val url = pageUrl.resolve(href)?.takeIf { it.scheme == "https" } ?: return@mapNotNull null
            score to url
        }.sortedByDescending { it.first }.map { it.second }.toList()

        val conventional = listOfNotNull(pageUrl.resolve("/apple-touch-icon.png"), pageUrl.resolve("/favicon.ico"))
        return (declared + conventional).distinct()
    }

    /** Higher is better; null means "not a usable raster icon". */
    private fun score(rel: List<String>, sizes: String?, type: String, href: String): Int? {
        val isApple = rel.any { it == "apple-touch-icon" || it == "apple-touch-icon-precomposed" }
        val isIcon = isApple || "icon" in rel
        if (!isIcon || "mask-icon" in rel) return null
        // Android's BitmapFactory can't decode SVG.
        if (type.contains("svg") || href.substringBefore('?').endsWith(".svg", ignoreCase = true)) return null
        val size = sizes?.let { s ->
            if (s.equals("any", ignoreCase = true)) 192
            else sizeToken.findAll(s).maxOfOrNull { it.groupValues[1].toInt() }
        } ?: if (isApple) 180 else 32
        // Prefer icons near 192px: big enough to look sharp, small enough to download quickly.
        val closeness = 1000 - kotlin.math.abs(192 - size.coerceAtMost(1024))
        return closeness + if (isApple) 50 else 0
    }
}
