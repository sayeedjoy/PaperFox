package com.debugly.paperfox.data.favicon

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class FaviconParserTest {

    private val page = "https://www.example-news.com/bangla/".toHttpUrl()

    @Test
    fun `prefers a large apple-touch-icon and resolves relative URLs`() {
        val html = """
            <html><head>
            <link rel="icon" href="/favicon-16.png" sizes="16x16">
            <link rel="shortcut icon" href="favicon.ico">
            <LINK REL='apple-touch-icon' SIZES='180x180' HREF='https://cdn.example-news.com/touch.png?v=2&amp;x=1'>
            <link rel="icon" type="image/png" sizes="192x192" href="/android-chrome-192.png">
            </head>
        """.trimIndent()
        val urls = FaviconParser.candidates(html, page).map { it.toString() }
        assertEquals("https://cdn.example-news.com/touch.png?v=2&x=1", urls[0])
        assertEquals("https://www.example-news.com/android-chrome-192.png", urls[1])
        assertEquals("https://www.example-news.com/bangla/favicon.ico", urls[2])
    }

    @Test
    fun `skips svg, mask icons and insecure URLs, then adds conventional fallbacks`() {
        val html = """
            <link rel="icon" type="image/svg+xml" href="/icon.svg">
            <link rel="mask-icon" href="/safari.svg" color="#000">
            <link rel="icon" href="http://insecure.example/i.png">
            <link rel="stylesheet" href="/main.css">
        """.trimIndent()
        val urls = FaviconParser.candidates(html, page).map { it.toString() }
        assertEquals(
            listOf("https://www.example-news.com/apple-touch-icon.png", "https://www.example-news.com/favicon.ico"),
            urls,
        )
        assertFalse(urls.any { it.endsWith(".svg") || it.startsWith("http:") })
    }

    @Test
    fun `empty or unreadable markup still yields fallbacks`() {
        assertEquals(2, FaviconParser.candidates("", page).size)
    }
}
