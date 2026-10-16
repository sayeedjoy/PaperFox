package com.debugly.paperfox.data.catalog

import com.debugly.paperfox.ui.settings.DnsPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CatalogParserTest {

    @Test
    fun `bundled catalog is fully valid`() {
        val result = CatalogParser.parse(File("src/main/assets/catalog/newspapers.json").readText())
        assertTrue("rejected: ${result.rejected}", result.rejected.isEmpty())
        assertTrue(result.sources.size >= 20)
        assertTrue(result.sources.all { it.homepageUrl.startsWith("https://") })
        assertTrue(result.sources.any { it.countryCode == "BD" && "bn" in it.languageCodes })
    }

    @Test
    fun `malformed and unsafe entries are skipped, valid ones kept`() {
        val json = """
            {"version": 2, "sources": [
              {"id": "ok", "name": "Good Paper", "homepageUrl": "https://www.good.example", "domains": ["www.good.example"], "countryCode": "BD", "languageCodes": ["bn"]},
              {"id": "http", "name": "Plain", "homepageUrl": "http://plain.example", "domains": ["plain.example"], "countryCode": "BD", "languageCodes": ["bn"]},
              {"id": "lookalike", "name": "Fake", "homepageUrl": "https://g00d.example", "domains": ["www.good.example"], "countryCode": "BD", "languageCodes": ["en"]},
              {"id": "noname", "homepageUrl": "https://x.example", "domains": ["x.example"], "countryCode": "BD", "languageCodes": ["en"]},
              {"id": "js", "name": "JS", "homepageUrl": "javascript:alert(1)", "domains": ["x.example"], "countryCode": "BD", "languageCodes": ["en"]},
              {"id": "inactive", "name": "Old", "homepageUrl": "https://old.example", "domains": ["old.example"], "countryCode": "BD", "languageCodes": ["en"], "isActive": false},
              {"id": "ok", "name": "Duplicate", "homepageUrl": "https://dup.example", "domains": ["dup.example"], "countryCode": "BD", "languageCodes": ["en"]}
            ]}
        """.trimIndent()
        val result = CatalogParser.parse(json)
        assertEquals(listOf("ok"), result.sources.map { it.id })
        assertEquals(6, result.rejected.size)
        assertEquals("www.good.example", result.sources.single().primaryHost)
    }

    @Test
    fun `search matches English, Bangla and host`() {
        val sources = CatalogParser.parse(File("src/main/assets/catalog/newspapers.json").readText()).sources
        val prothomAlo = sources.first { it.id == "prothom-alo" }
        assertTrue(prothomAlo.matches("prothom"))
        assertTrue(prothomAlo.matches("প্রথম আলো"))
        assertTrue(prothomAlo.matches("PROTHOMALO.COM"))
        assertEquals("PA", prothomAlo.monogram)
        assertEquals("DS", sources.first { it.id == "daily-star" }.monogram)
    }

    @Test
    fun `nextdns hostname needs a valid configuration id`() {
        assertEquals("abc123.dns.nextdns.io", DnsPreset.nextDnsHostname("ABC123"))
        assertNull(DnsPreset.nextDnsHostname("abc12"))
        assertNull(DnsPreset.nextDnsHostname("https://x"))
        assertTrue(DnsPreset.entries.filter { it.hostname != null }.none { it.hostname!!.contains("://") })
    }
}
