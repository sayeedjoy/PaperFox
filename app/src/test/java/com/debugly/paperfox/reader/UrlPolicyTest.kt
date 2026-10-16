package com.debugly.paperfox.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlPolicyTest {

    @Test
    fun `https stays and http is upgraded`() {
        assertEquals("https://www.prothomalo.com/", UrlPolicy.safeTopLevelUrl("https://www.prothomalo.com"))
        assertEquals("https://example.com/a?b=1", UrlPolicy.safeTopLevelUrl("http://example.com/a?b=1"))
    }

    @Test
    fun `unsafe top-level schemes are rejected`() {
        assertNull(UrlPolicy.safeTopLevelUrl("javascript:alert(1)"))
        assertNull(UrlPolicy.safeTopLevelUrl("file:///sdcard/x.html"))
        assertNull(UrlPolicy.safeTopLevelUrl("data:text/html,<b>x</b>"))
        assertNull(UrlPolicy.safeTopLevelUrl("not a url"))
    }

    @Test
    fun `classifies navigations`() {
        assertEquals(NavigationTarget.Web("https://a.com/"), UrlPolicy.classify("https://a.com/"))
        assertEquals(NavigationTarget.Web("https://a.com/"), UrlPolicy.classify("http://a.com/"))
        assertEquals(NavigationTarget.External("mailto:news@example.com"), UrlPolicy.classify("mailto:news@example.com"))
        assertEquals(NavigationTarget.External("tel:+8801700000000"), UrlPolicy.classify("tel:+8801700000000"))
        assertEquals(NavigationTarget.Blocked, UrlPolicy.classify("javascript:void(0)"))
        assertEquals(NavigationTarget.Blocked, UrlPolicy.classify("file:///etc/hosts"))
        assertEquals(NavigationTarget.Blocked, UrlPolicy.classify("content://com.example/x"))
        assertEquals(NavigationTarget.Blocked, UrlPolicy.classify("market://details?id=x"))
    }

    @Test
    fun `intent uris only follow an https browser fallback`() {
        val withFallback = "intent://article/1#Intent;scheme=news;package=com.example;" +
            "S.browser_fallback_url=https%3A%2F%2Fexample.com%2Farticle%2F1;end"
        assertEquals(NavigationTarget.Web("https://example.com/article/1"), UrlPolicy.classify(withFallback))

        val httpFallback = "intent://x#Intent;scheme=x;S.browser_fallback_url=http%3A%2F%2Fexample.com;end"
        assertEquals(NavigationTarget.Blocked, UrlPolicy.classify(httpFallback))
        assertEquals(NavigationTarget.Blocked, UrlPolicy.classify("intent://x#Intent;scheme=x;package=evil;end"))
    }
}
