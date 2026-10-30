package com.debugly.paperfox.latest

import com.debugly.paperfox.domain.model.FeedItem
import com.debugly.paperfox.domain.model.NewspaperSource
import com.debugly.paperfox.filtering.Domains
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Parses RSS 2.0 and Atom feeds into headlines. Keeps only what Read mode lists — title, link,
 * image and time — and only dated links on the publisher's own sites. Refuses DTDs (XXE).
 */
object FeedParser {

    const val MAX_ITEMS = 60
    private const val MAX_CLOCK_SKEW_MS = 15L * 60 * 1000
    private val imgSrc = Regex("<img\\b[^>]*?\\bsrc\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
    private val tags = Regex("<[^>]+>")
    private val whitespace = Regex("\\s+")
    private val rootElementStart = Regex("<(rss|feed|rdf:RDF)[\\s>]", RegexOption.IGNORE_CASE)
    private val imageExtension =Regex("\\.(jpe?g|png|webp|gif)(\\?|$)", RegexOption.IGNORE_CASE)

    fun parse(xml: String, source: NewspaperSource, now: Long = System.currentTimeMillis()): List<FeedItem> {
        // Feeds never need a DTD; refusing one closes off XXE and entity-expansion attacks. A DTD can
        // only sit in the prolog, before the root element, so only that part is checked: some
        // feeds legitimately carry "<!doctype html>" inside CDATA article bodies.
        val rootStart = rootElementStart.find(xml)?.range?.first ?: return emptyList()
        val prolog = xml.substring(0, rootStart)
        if (prolog.contains("<!DOCTYPE", ignoreCase = true) || prolog.contains("<!ENTITY", ignoreCase = true)) return emptyList()
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            isExpandEntityReferences = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        val document = runCatching {
            factory.newDocumentBuilder().parse(InputSource(StringReader(xml.trimStart('\uFEFF', ' ', '\n', '\r', '\t'))))
        }.getOrNull() ?: return emptyList()

        val root = document.documentElement ?: return emptyList()
        val entries = if (root.tagName.equals("feed", ignoreCase = true)) root.children("entry") else root.descendants("item")
        val allowedSites = source.domains.mapTo(HashSet()) { Domains.registrableDomain(it) }

        return entries.take(MAX_ITEMS).mapNotNull { entry ->
            val link = linkOf(entry)?.toHttpUrlOrNull() ?: return@mapNotNull null
            if (link.scheme != "https" || Domains.registrableDomain(link.host) !in allowedSites) return@mapNotNull null
            val title = cleanText(entry.childText("title")).takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            // An undated or future-dated item would be restamped "now" on every refresh and stay
            // pinned atop Latest, so only a small clock skew is tolerated.
            val published = dateOf(entry)?.takeIf { it <= now + MAX_CLOCK_SKEW_MS } ?: return@mapNotNull null
            FeedItem(
                url = link.toString(),
                sourceId = source.id,
                title = title,
                imageUrl = imageOf(entry),
                publishedAt = published.coerceAtMost(now),
            )
        }.distinctBy { it.url }
    }

    private fun linkOf(entry: Element): String? {
        // Atom: <link rel="alternate" href="…"/>; RSS: <link>…</link>, falling back to a permalink guid.
        entry.children("link").forEach { link ->
            val href = link.getAttribute("href")
            val rel = link.getAttribute("rel")
            if (href.isNotBlank() && (rel.isEmpty() || rel == "alternate")) return href.trim()
            val text = link.textContent?.trim()
            if (!text.isNullOrEmpty()) return text
        }
        return entry.children("guid").firstOrNull()
            ?.takeIf { it.getAttribute("isPermaLink") != "false" }
            ?.textContent?.trim()?.takeIf { it.startsWith("https://") }
    }

    private fun imageOf(entry: Element): String? {
        val candidates = mutableListOf<Pair<Int, String>>()
        for (tag in listOf("media:content", "media:thumbnail")) {
            entry.descendants(tag).forEach { media ->
                val url = media.getAttribute("url")
                val medium = media.getAttribute("medium")
                val type = media.getAttribute("type")
                val looksLikeImage = medium == "image" || type.startsWith("image/") || tag == "media:thumbnail" ||
                    (medium.isEmpty() && type.isEmpty() && imageExtension.containsMatchIn(url))
                if (url.isNotBlank() && looksLikeImage) {
                    candidates += (media.getAttribute("width").toIntOrNull() ?: 0) to url
                }
            }
        }
        entry.children("enclosure").forEach { enclosure ->
            if (enclosure.getAttribute("type").startsWith("image/")) candidates += 0 to enclosure.getAttribute("url")
        }
        val best = candidates.maxByOrNull { it.first }?.second
            ?: listOf("content:encoded", "description", "summary", "content")
                .firstNotNullOfOrNull { imgSrc.find(entry.childText(it))?.groupValues?.get(1) }
        return best?.replace("&amp;", "&")?.toHttpUrlOrNull()?.let { url ->
            when (url.scheme) {
                "https" -> url.toString()
                "http" -> url.newBuilder().scheme("https").build().toString()
                else -> null
            }
        }
    }

    private val rfc822 = listOf(
        DateTimeFormatter.RFC_1123_DATE_TIME,
        DateTimeFormatterBuilder().parseCaseInsensitive()
            .appendPattern("EEE, d MMM yy HH:mm[:ss] Z").toFormatter(Locale.ENGLISH),
        DateTimeFormatterBuilder().parseCaseInsensitive()
            .appendPattern("EEE, d MMM yyyy HH:mm[:ss] zzz").toFormatter(Locale.ENGLISH),
    )

    private fun dateOf(entry: Element): Long? {
        val raw = listOf("pubDate", "published", "updated", "dc:date")
            .map { cleanText(entry.childText(it)) }
            .firstOrNull { it.isNotEmpty() } ?: return null
        runCatching { return OffsetDateTime.parse(raw).toInstant().toEpochMilli() }
        runCatching { return Instant.parse(raw).toEpochMilli() }
        for (format in rfc822) runCatching { return ZonedDateTime.parse(raw, format).toInstant().toEpochMilli() }
        return null
    }

    /** Plain text: tags stripped, common entities decoded, whitespace collapsed. */
    fun cleanText(raw: String): String = raw
        .replace(tags, " ")
        .replace("&nbsp;", " ").replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
        .replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
        .replace(whitespace, " ")
        .trim()

    private fun Element.children(tag: String): List<Element> =
        (0 until childNodes.length).map { childNodes.item(it) }
            .filterIsInstance<Element>()
            .filter { it.tagName.equals(tag, ignoreCase = true) }

    private fun Element.descendants(tag: String): List<Element> {
        val list = getElementsByTagName(tag)
        return (0 until list.length).mapNotNull { list.item(it) as? Element }
    }

    private fun Element.childText(tag: String): String =
        children(tag).firstOrNull()?.let { node -> textOf(node) }.orEmpty()

    private fun textOf(node: Node): String = node.textContent.orEmpty()
}
