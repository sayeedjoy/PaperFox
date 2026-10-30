package com.debugly.paperfox.latest

import com.debugly.paperfox.domain.model.FeedItem
import com.debugly.paperfox.domain.model.NewspaperSource
import com.debugly.paperfox.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Test

class HeadlineFilterTest {

    private fun paper(id: String, language: String) = NewspaperSource(
        id = id, name = id, localName = null, homepageUrl = "https://$id.example/",
        domains = listOf("$id.example"), countryCode = "BD", languageCodes = listOf(language),
        categories = emptyList(), sourceType = SourceType.WEBSITE, feedUrl = "https://$id.example/feed",
    )

    private fun item(sourceId: String, n: Int) =
        FeedItem("https://$sourceId.example/$n", sourceId, "$sourceId $n", null, 1000L - n)

    private val alo = paper("alo", "bn")
    private val ittefaq = paper("ittefaq", "bn")
    private val tribune = paper("tribune", "en")
    private val papers = listOf(alo, ittefaq, tribune)
    private val items = listOf(item("alo", 1), item("tribune", 2), item("ittefaq", 3), item("other", 4))

    @Test
    fun `languages are those of the region's papers, in first-seen order`() {
        assertEquals(listOf("bn", "en"), HeadlineFilter.languages(papers))
    }

    @Test
    fun `all papers keeps every language`() {
        assertEquals(papers, HeadlineFilter.papers(papers, language = ""))
        assertEquals(listOf("alo", "tribune", "ittefaq"), HeadlineFilter.headlines(items, papers, selectedId = null).ids())
    }

    @Test
    fun `a language keeps only that language's papers and headlines`() {
        val bangla = HeadlineFilter.papers(papers, "bn")
        assertEquals(listOf(alo, ittefaq), bangla)
        assertEquals(listOf("alo", "ittefaq"), HeadlineFilter.headlines(items, bangla, selectedId = null).ids())

        val english = HeadlineFilter.papers(papers, "en")
        assertEquals(listOf("tribune"), HeadlineFilter.headlines(items, english, selectedId = null).ids())
    }

    @Test
    fun `a selected paper narrows further, and is ignored when outside the language`() {
        val bangla = HeadlineFilter.papers(papers, "bn")
        assertEquals(listOf("ittefaq"), HeadlineFilter.headlines(items, bangla, selectedId = "ittefaq").ids())
        assertEquals(listOf("alo", "ittefaq"), HeadlineFilter.headlines(items, bangla, selectedId = "tribune").ids())
    }

    @Test
    fun `queried sources are the shown papers, or just the selected one among them`() {
        val bangla = HeadlineFilter.papers(papers, "bn")
        assertEquals(listOf("alo", "ittefaq"), HeadlineFilter.sourceIds(bangla, selectedId = null))
        assertEquals(listOf("ittefaq"), HeadlineFilter.sourceIds(bangla, selectedId = "ittefaq"))
        assertEquals(listOf("alo", "ittefaq"), HeadlineFilter.sourceIds(bangla, selectedId = "tribune"))
        assertEquals(emptyList<String>(), HeadlineFilter.sourceIds(emptyList(), selectedId = null))
    }

    @Test
    fun `a language missing from the region falls back to all`() {
        assertEquals("", HeadlineFilter.effectiveLanguage("en", listOf("bn")))
        assertEquals("bn", HeadlineFilter.effectiveLanguage("bn", listOf("bn", "en")))
        assertEquals("", HeadlineFilter.effectiveLanguage("", listOf("bn")))
    }

    private fun List<HeadlineItem>.ids() = map { it.source.id }
}
