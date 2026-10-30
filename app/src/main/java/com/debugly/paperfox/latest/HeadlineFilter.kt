package com.debugly.paperfox.latest

import com.debugly.paperfox.domain.model.FeedItem
import com.debugly.paperfox.domain.model.NewspaperSource

/** Narrows the region's feed papers and headlines by language, then by one optional paper. */
object HeadlineFilter {

    fun languages(papers: List<NewspaperSource>): List<String> =
        papers.flatMap { it.languageCodes }.distinct()

    /** Empty [language] means all languages; a language the region lacks also means all. */
    fun effectiveLanguage(language: String, available: List<String>): String =
        language.takeIf { it in available }.orEmpty()

    fun papers(papers: List<NewspaperSource>, language: String): List<NewspaperSource> =
        if (language.isEmpty()) papers else papers.filter { language in it.languageCodes }

    /**
     * Papers whose headlines to load: [selectedId] when it is among [papers], else all of them.
     * Narrowing in the query keeps busy outlets from using up the row limit.
     */
    fun sourceIds(papers: List<NewspaperSource>, selectedId: String?): List<String> =
        papers.firstOrNull { it.id == selectedId }?.let { listOf(it.id) } ?: papers.map { it.id }

    /** Headlines of [papers] only; [selectedId] narrows to one paper when it is among them. */
    fun headlines(items: List<FeedItem>, papers: List<NewspaperSource>, selectedId: String?): List<HeadlineItem> {
        val byId = papers.associateBy { it.id }
        val only = selectedId?.takeIf { it in byId }
        return items
            .filter { only == null || it.sourceId == only }
            .mapNotNull { item -> byId[item.sourceId]?.let { HeadlineItem(item, it) } }
    }
}
