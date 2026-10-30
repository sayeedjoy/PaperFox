package com.debugly.paperfox.latest

import com.debugly.paperfox.domain.model.NewspaperSource
import com.debugly.paperfox.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class FeedParserTest {

    private val source = NewspaperSource(
        id = "paper", name = "Paper", localName = null, homepageUrl = "https://www.paper.example/",
        domains = listOf("www.paper.example", "paper.example"), countryCode = "BD",
        languageCodes = listOf("bn"), categories = emptyList(), sourceType = SourceType.WEBSITE,
        feedUrl = "https://www.paper.example/feed/",
    )
    private val now = Instant.parse("2026-10-16T15:00:00Z").toEpochMilli()

    @Test
    fun `parses rss with media content, escaped and cdata images`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/" xmlns:content="http://purl.org/rss/1.0/modules/content/">
            <channel><title>Paper</title>
              <item>
                <title>প্রথম খবর &amp; আরও</title>
                <link>https://www.paper.example/news/1</link>
                <pubDate>Fri, 16 Oct 2026 13:50:55 +0000</pubDate>
                <media:content url="https://cdn.paper.example/small.jpg" width="140" medium="image"/>
                <media:content url="https://cdn.paper.example/large.jpg" width="800" medium="image"/>
              </item>
              <item>
                <title><![CDATA[Second <b>story</b>]]></title>
                <link>https://paper.example/news/2</link>
                <pubDate>Fri, 16 Oct 2026 20:06:24 +0600</pubDate>
                <description><![CDATA[<img style="float:left" width="150" src="http://cdn.paper.example/two.jpg"> Text]]></description>
              </item>
              <item>
                <title>Third</title>
                <link>https://www.paper.example/news/3</link>
                <pubDate>
                  2026-10-16T14:04:09Z
                </pubDate>
                <description>&lt;p&gt;&lt;img src="https://cdn.paper.example/three.webp"&gt;&lt;/p&gt;</description>
              </item>
              <item>
                <title>Off-site link is dropped</title>
                <link>https://evil.example/phish</link>
              </item>
              <item>
                <title>Insecure link is dropped</title>
                <link>http://www.paper.example/news/4</link>
              </item>
            </channel></rss>
        """.trimIndent()

        val items = FeedParser.parse(xml, source, now)
        assertEquals(3, items.size)

        assertEquals("প্রথম খবর & আরও", items[0].title)
        assertEquals("https://www.paper.example/news/1", items[0].url)
        assertEquals("https://cdn.paper.example/large.jpg", items[0].imageUrl)
        assertEquals(Instant.parse("2026-10-16T13:50:55Z").toEpochMilli(), items[0].publishedAt)

        assertEquals("Second story", items[1].title)
        assertEquals("https://cdn.paper.example/two.jpg", items[1].imageUrl) // upgraded to https
        assertEquals(Instant.parse("2026-10-16T14:06:24Z").toEpochMilli(), items[1].publishedAt)

        assertEquals("https://cdn.paper.example/three.webp", items[2].imageUrl)
        assertEquals(Instant.parse("2026-10-16T14:04:09Z").toEpochMilli(), items[2].publishedAt)
    }

    @Test
    fun `parses atom feeds`() {
        val xml = """
            <feed xmlns="http://www.w3.org/2005/Atom">
              <title>Paper</title>
              <entry>
                <title type="html">Atom &lt;i&gt;story&lt;/i&gt;</title>
                <link rel="alternate" href="https://www.paper.example/a/1"/>
                <link rel="enclosure" href="https://www.paper.example/a/1.mp3"/>
                <published>2026-10-16T14:30:47.000000Z</published>
                <summary>No image here</summary>
              </entry>
            </feed>
        """.trimIndent()
        val item = FeedParser.parse(xml, source, now).single()
        assertEquals("Atom story", item.title)
        assertEquals("https://www.paper.example/a/1", item.url)
        assertNull(item.imageUrl)
        assertEquals(Instant.parse("2026-10-16T14:30:47Z").toEpochMilli(), item.publishedAt)
    }

    @Test
    fun `undated and unparseable dates are dropped`() {
        val xml = """
            <rss><channel>
              <item><title>A</title><link>https://www.paper.example/a</link></item>
              <item><title>B</title><link>https://www.paper.example/b</link><pubDate>Fri, 16 Oct 2026, 14:00:00 +0600</pubDate></item>
              <item><title>C</title><link>https://www.paper.example/c</link><pubDate>Fri, 16 Oct 2026 14:00:00 +0000</pubDate></item>
            </channel></rss>
        """.trimIndent()
        assertEquals(listOf("C"), FeedParser.parse(xml, source, now).map { it.title })
    }

    @Test
    fun `future dates are dropped beyond clock skew, clamped within it`() {
        val xml = """
            <rss><channel>
              <item><title>Mislabelled zone</title><link>https://www.paper.example/a</link><pubDate>Fri, 16 Oct 2026 21:00:00 GMT</pubDate></item>
              <item><title>Skewed clock</title><link>https://www.paper.example/b</link><pubDate>Fri, 16 Oct 2026 15:05:00 GMT</pubDate></item>
            </channel></rss>
        """.trimIndent()
        val item = FeedParser.parse(xml, source, now).single()
        assertEquals("Skewed clock", item.title)
        assertEquals(now, item.publishedAt)
    }

    @Test
    fun `refuses doctype and entity declarations`() {
        val xxe = """
            <?xml version="1.0"?>
            <!DOCTYPE rss [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
            <rss><channel><item><title>&xxe;</title><link>https://www.paper.example/x</link></item></channel></rss>
        """.trimIndent()
        assertEquals(emptyList<Any>(), FeedParser.parse(xxe, source, now))
        assertEquals(emptyList<Any>(), FeedParser.parse("not xml at all", source, now))
    }

    @Test
    fun `html doctype inside cdata content is fine`() {
        val xml = """
            <rss version="2.0" xmlns:content="http://purl.org/rss/1.0/modules/content/"><channel>
              <item>
                <title>Story</title>
                <link>https://www.paper.example/s</link>
                <pubDate>Fri, 16 Oct 2026 14:00:00 +0000</pubDate>
                <content:encoded><![CDATA[<!doctype html><html><body><img src="https://cdn.paper.example/s.jpg"></body></html>]]></content:encoded>
              </item>
            </channel></rss>
        """.trimIndent()
        val item = FeedParser.parse(xml, source, now).single()
        assertEquals("https://cdn.paper.example/s.jpg", item.imageUrl)
    }
}
