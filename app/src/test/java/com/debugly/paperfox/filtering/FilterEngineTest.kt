package com.debugly.paperfox.filtering

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FilterEngineTest {

    private val rules = HostRuleSet.parse(
        """
        ! Version: test-1
        doubleclick.net
        ||googlesyndication.com^
        0.0.0.0 tracker.example
        127.0.0.1 ads.example.org # trailing comment
        ||cdn.example.com/path^
        ##.ad-banner
        not a host
        localhost
        """.trimIndent()
    )
    private val on = FilterPolicy(globalEnabled = true, disabledSites = emptySet())

    @Test
    fun `parses supported formats and ignores the rest`() {
        assertEquals("test-1", rules.version)
        assertEquals(4, rules.size)
        assertTrue(rules.matches("doubleclick.net"))
        assertTrue(rules.matches("googlesyndication.com"))
        assertTrue(rules.matches("tracker.example"))
        assertTrue(rules.matches("ads.example.org"))
        assertFalse(rules.matches("cdn.example.com"))
        assertFalse(rules.matches("localhost"))
    }

    @Test
    fun `rules match subdomains but not lookalikes`() {
        assertTrue(rules.matches("securepubads.g.doubleclick.net"))
        assertTrue(rules.matches("PAGEAD2.GoogleSyndication.com."))
        assertFalse(rules.matches("notdoubleclick.net"))
        assertFalse(rules.matches("doubleclick.net.example.com"))
        assertFalse(rules.matches("net"))
    }

    @Test
    fun `blocks third-party matching subresources`() {
        val decision = FilterEngine.decide(
            rules, on, "https://securepubads.g.doubleclick.net/tag/js/gpt.js", "www.prothomalo.com", isMainFrame = false,
        )
        assertEquals(FilterDecision.BLOCK, decision)
    }

    @Test
    fun `never blocks the main frame`() {
        val decision = FilterEngine.decide(rules, on, "https://doubleclick.net/", "doubleclick.net", isMainFrame = true)
        assertEquals(FilterDecision.ALLOW, decision)
    }

    @Test
    fun `allows first-party requests even when listed`() {
        val decision = FilterEngine.decide(
            rules, on, "https://static.doubleclick.net/a.js", "www.doubleclick.net", isMainFrame = false,
        )
        assertEquals(FilterDecision.ALLOW, decision)
    }

    @Test
    fun `allows unlisted third parties`() {
        val decision = FilterEngine.decide(
            rules, on, "https://images.cdn-provider.com/photo.jpg", "www.thedailystar.net", isMainFrame = false,
        )
        assertEquals(FilterDecision.ALLOW, decision)
    }

    @Test
    fun `site exception and global switch disable blocking`() {
        val url = "https://doubleclick.net/ad.js"
        val excepted = FilterPolicy(globalEnabled = true, disabledSites = setOf("prothomalo.com"))
        assertEquals(FilterDecision.ALLOW, FilterEngine.decide(rules, excepted, url, "www.prothomalo.com", false))
        assertEquals(FilterDecision.BLOCK, FilterEngine.decide(rules, excepted, url, "www.jugantor.com", false))
        val off = FilterPolicy(globalEnabled = false, disabledSites = emptySet())
        assertEquals(FilterDecision.ALLOW, FilterEngine.decide(rules, off, url, "www.jugantor.com", false))
    }

    @Test
    fun `non-web schemes and missing context are left to WebView`() {
        assertEquals(FilterDecision.ALLOW, FilterEngine.decide(rules, on, "blob:https://x/1", "www.a.com", false))
        assertEquals(FilterDecision.ALLOW, FilterEngine.decide(rules, on, "data:text/plain,hi", "www.a.com", false))
        assertEquals(FilterDecision.ALLOW, FilterEngine.decide(rules, on, "https://doubleclick.net/x", null, false))
    }

    @Test
    fun `registrable domain uses the public suffix list`() {
        assertEquals("ittefaq.com.bd", Domains.registrableDomain("www.ittefaq.com.bd"))
        assertEquals("bbc.co.uk", Domains.registrableDomain("www.bbc.co.uk"))
        assertEquals("prothomalo.com", Domains.registrableDomain("en.prothomalo.com"))
    }

    @Test
    fun `bundled list parses and blocks well-known ad hosts`() {
        val bundled = HostRuleSet.parse(File("src/main/assets/filters/default_blocklist.txt").readText())
        assertTrue(bundled.size > 40)
        assertTrue(bundled.matches("pagead2.googlesyndication.com"))
        assertTrue(bundled.matches("cdn.taboola.com"))
        assertFalse(bundled.matches("www.prothomalo.com"))
    }

    @Test
    fun `third-party option is accepted but other options are not`() {
        val parsed = HostRuleSet.parse(
            """
            ||ads.example^${'$'}third-party
            ||popup.example^${'$'}popup
            ||wild*.example^${'$'}third-party
            ||nocaret.example
            """.trimIndent()
        )
        assertEquals(1, parsed.size)
        assertTrue(parsed.matches("cdn.ads.example"))
    }

    @Test
    fun `bundled AdGuard section parses and combines with the built-in list`() {
        val builtIn = File("src/main/assets/filters/default_blocklist.txt").readText()
        val adguard = File("src/main/assets/filters/adguard_mobile_adservers.txt").readText()
        val adguardOnly = HostRuleSet.parse(adguard)
        val combined = HostRuleSet.parse(builtIn + "\n" + adguard)
        assertTrue(adguardOnly.size > 800)
        assertTrue(adguardOnly.matches("ad.youku.com"))
        assertEquals(HostRuleSet.parse(builtIn).version, combined.version)
        assertTrue(combined.matches("cdn.taboola.com"))
        assertTrue(combined.matches("ad.youku.com"))
        assertFalse(combined.matches("www.prothomalo.com"))
    }
}
