package com.debugly.paperfox.filtering

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Registrable-domain (eTLD+1) helpers backed by OkHttp's bundled Public Suffix List. */
object Domains {
    /** `news.example.co.uk` → `example.co.uk`. IPs and unknown suffixes fall back to the host. */
    fun registrableDomain(host: String): String {
        val normalized = host.lowercase().trimEnd('.')
        return runCatching {
            HttpUrl.Builder().scheme("https").host(normalized).build().topPrivateDomain()
        }.getOrNull() ?: normalized
    }

    fun hostOf(url: String): String? = url.toHttpUrlOrNull()?.host

    /** Normalized "site" key used for per-site exceptions. */
    fun siteOf(url: String): String? = hostOf(url)?.let(::registrableDomain)
}

/**
 * Immutable, thread-safe set of blocked hostnames. A rule for `example.com` also matches every
 * subdomain. Deliberately host-only (PRD §8 option A): no ad-hoc parsing of cosmetic or complex
 * Adblock Plus syntax.
 */
class HostRuleSet private constructor(
    private val hosts: Set<String>,
    val version: String,
) {
    val size: Int get() = hosts.size

    fun matches(host: String): Boolean {
        var candidate = host.lowercase().trimEnd('.')
        while (true) {
            if (candidate in hosts) return true
            val dot = candidate.indexOf('.')
            if (dot < 0) return false
            candidate = candidate.substring(dot + 1)
            // Never treat a bare TLD as a rule target.
            if (candidate.indexOf('.') < 0) return false
        }
    }

    companion object {
        const val MAX_RULES = 200_000
        val EMPTY = HostRuleSet(emptySet(), "none")

        private val hostnameRegex =
            Regex("^(?=.{1,253}$)([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)(\\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)+$")
        private val ignoredHosts = setOf("localhost", "localhost.localdomain", "broadcasthost", "local")

        /**
         * Accepts plain hostnames, hosts-file lines (`0.0.0.0 host`) and simple `||host^` rules.
         * Anything else (cosmetic rules, regexes, options) is ignored rather than guessed at.
         */
        fun parse(text: String): HostRuleSet {
            var version = "unknown"
            val result = HashSet<String>()
            for (raw in text.lineSequence()) {
                val line = raw.trim()
                if (line.isEmpty()) continue
                if (line.startsWith("!") || line.startsWith("#")) {
                    val header = line.trimStart('!', '#', ' ')
                    if (header.startsWith("Version:", ignoreCase = true)) {
                        version = header.substringAfter(':').trim()
                    }
                    continue
                }
                val host = extractHost(line) ?: continue
                if (host in ignoredHosts || !hostnameRegex.matches(host)) continue
                result += host
                if (result.size >= MAX_RULES) break
            }
            return HostRuleSet(result, version)
        }

        private fun extractHost(line: String): String? {
            val withoutComment = line.substringBefore(" #").substringBefore("\t#").trim()
            return when {
                withoutComment.startsWith("||") -> {
                    // Only "||host^", optionally with "$third-party" (the engine only ever blocks
                    // third-party requests, so it changes nothing). Paths, wildcards and any other
                    // option are skipped.
                    val body = withoutComment.removePrefix("||").removeSuffix("\$third-party")
                    if (!body.endsWith("^") || body.dropLast(1).any { it == '/' || it == '$' || it == '*' || it == '^' }) null
                    else body.dropLast(1).lowercase()
                }
                withoutComment.startsWith("0.0.0.0 ") || withoutComment.startsWith("127.0.0.1 ") ||
                    withoutComment.startsWith("0.0.0.0\t") || withoutComment.startsWith("127.0.0.1\t") ->
                    withoutComment.split(' ', '\t').lastOrNull { it.isNotBlank() }?.lowercase()
                withoutComment.any { it.isWhitespace() || it == '/' || it == '$' || it == '#' } -> null
                else -> withoutComment.lowercase()
            }
        }
    }
}

/** Snapshot of the user's filtering choices. Immutable so worker threads can read it safely. */
data class FilterPolicy(
    val globalEnabled: Boolean,
    val disabledSites: Set<String>,
) {
    fun isEnabledFor(site: String): Boolean = globalEnabled && site !in disabledSites

    companion object {
        val DEFAULT = FilterPolicy(globalEnabled = true, disabledSites = emptySet())
    }
}

enum class FilterDecision { ALLOW, BLOCK }

/**
 * Pure decision function (FR-07, FR-10): block only third-party subresources whose host is on
 * the rule list, never the main frame, never when filtering is off for the top-level site.
 */
object FilterEngine {
    fun decide(
        rules: HostRuleSet,
        policy: FilterPolicy,
        requestUrl: String,
        topLevelHost: String?,
        isMainFrame: Boolean,
    ): FilterDecision {
        if (isMainFrame || topLevelHost.isNullOrEmpty()) return FilterDecision.ALLOW
        val url = requestUrl.toHttpUrlOrNull() ?: return FilterDecision.ALLOW // non-http(s): WebView handles it
        val topSite = Domains.registrableDomain(topLevelHost)
        if (!policy.isEnabledFor(topSite)) return FilterDecision.ALLOW
        if (Domains.registrableDomain(url.host) == topSite) return FilterDecision.ALLOW // first-party
        return if (rules.matches(url.host)) FilterDecision.BLOCK else FilterDecision.ALLOW
    }
}
