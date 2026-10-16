package com.debugly.paperfox.data.catalog

import com.debugly.paperfox.domain.model.NewspaperSource
import com.debugly.paperfox.domain.model.SourceType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

@Serializable
internal data class CatalogDto(
    val version: Int,
    val sources: List<SourceDto>,
)

@Serializable
internal data class SourceDto(
    val id: String? = null,
    val name: String? = null,
    val localName: String? = null,
    val homepageUrl: String? = null,
    val domains: List<String> = emptyList(),
    val countryCode: String? = null,
    val languageCodes: List<String> = emptyList(),
    val categories: List<String> = emptyList(),
    val sourceType: String = "WEBSITE",
    val isActive: Boolean = true,
    val feedUrl: String? = null,
)

data class CatalogParseResult(
    val version: Int,
    val sources: List<NewspaperSource>,
    /** Human-readable reasons for skipped entries; logged locally only (FR-01). */
    val rejected: List<String>,
)

/**
 * Parses and validates the newspaper catalog (FR-01, FR-02): HTTPS homepages only, explicit
 * approved hosts, homepage host must be one of them, and malformed entries are skipped.
 */
object CatalogParser {

    private val json = Json { ignoreUnknownKeys = true }
    private val hostnameRegex = Regex("^(?=.{1,253}$)([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)(\\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)+$")
    private val idRegex = Regex("^[a-z0-9][a-z0-9_-]{1,63}$")
    private val countryRegex = Regex("^[A-Z]{2}$")
    private val languageRegex = Regex("^[a-z]{2,3}(-[A-Za-z0-9]{2,8})*$")

    fun parse(text: String): CatalogParseResult {
        val dto = json.decodeFromString(CatalogDto.serializer(), text)
        val rejected = mutableListOf<String>()
        val seenIds = HashSet<String>()
        val sources = dto.sources.mapIndexedNotNull { index, entry ->
            val result = validate(entry)
            when {
                result.isFailure -> {
                    rejected += "#$index (${entry.id ?: "no id"}): ${result.exceptionOrNull()?.message}"
                    null
                }
                !seenIds.add(result.getOrThrow().id) -> {
                    rejected += "#$index (${entry.id}): duplicate id"
                    null
                }
                else -> result.getOrNull()
            }
        }
        return CatalogParseResult(dto.version, sources, rejected)
    }

    private fun validate(dto: SourceDto): Result<NewspaperSource> = runCatching {
        require(dto.isActive) { "inactive" }
        val id = requireNotNull(dto.id) { "missing id" }
        require(idRegex.matches(id)) { "invalid id" }
        val name = dto.name?.trim()
        require(!name.isNullOrEmpty()) { "missing name" }
        val url = requireNotNull(dto.homepageUrl?.toHttpUrlOrNull()) { "invalid homepage URL" }
        require(url.scheme == "https") { "homepage must use HTTPS" }
        val domains = dto.domains.map { it.trim().lowercase() }.distinct()
        require(domains.isNotEmpty()) { "no approved domains" }
        require(domains.all { hostnameRegex.matches(it) }) { "invalid domain" }
        require(url.host in domains) { "homepage host ${url.host} is not an approved domain" }
        val country = requireNotNull(dto.countryCode?.uppercase()) { "missing country" }
        require(countryRegex.matches(country)) { "invalid country code" }
        require(dto.languageCodes.isNotEmpty() && dto.languageCodes.all { languageRegex.matches(it) }) { "invalid languages" }
        val type = SourceType.entries.firstOrNull { it.name == dto.sourceType } ?: error("unknown source type")
        val feed = dto.feedUrl?.let { raw ->
            val feedUrl = requireNotNull(raw.toHttpUrlOrNull()) { "invalid feed URL" }
            require(feedUrl.scheme == "https") { "feed must use HTTPS" }
            feedUrl.toString()
        }

        NewspaperSource(
            id = id,
            name = name,
            localName = dto.localName?.trim()?.ifEmpty { null },
            homepageUrl = url.toString(),
            // Homepage host first so it is the source's primary display host.
            domains = listOf(url.host) + (domains - url.host),
            countryCode = country,
            languageCodes = dto.languageCodes,
            categories = dto.categories,
            sourceType = type,
            feedUrl = feed,
        )
    }
}
