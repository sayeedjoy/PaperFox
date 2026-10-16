package com.debugly.paperfox.readmode

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class ArticleBlock(
    /** "p" paragraph, "h" heading, "q" quote, "li" list item, "img" image. */
    val t: String,
    val x: String? = null,
    val src: String? = null,
    val cap: String? = null,
)

/** What Read mode shows: title, image and content. Lives only in memory, never stored. */
@Serializable
data class CleanArticle(
    val title: String = "",
    val leadImage: String? = null,
    val lang: String? = null,
    val dir: String? = null,
    val blocks: List<ArticleBlock> = emptyList(),
)

sealed interface ReadModeResult {
    data class Ready(val article: CleanArticle) : ReadModeResult
    /** The publisher marks the page as subscriber-only; Read mode won't show it. */
    data object Paywalled : ReadModeResult
    /** No readable text on the page (e.g. a pure video or image page). */
    data object Empty : ReadModeResult
    data object Failed : ReadModeResult
}

@Serializable
private data class RawStatus(val status: String, val message: String? = null)

/**
 * Mozilla Readability (Apache-2.0) plus PaperFox's extraction step, run with
 * `evaluateJavascript` on the page already open in the reader, so it works on any site and on
 * pages that only render with JavaScript or after sign-in. No JavaScript bridge is involved.
 */
@Singleton
class ReadModeScript @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cached: String? = null

    /** The combined script, wrapped in one function scope so nothing leaks into page globals. */
    suspend fun source(): String = cached ?: withContext(Dispatchers.IO) {
        val parts = listOf("Readability.js", "extract.js").map { name ->
            context.assets.open("readability/$name").bufferedReader().use { it.readText() }
        }
        "(function(){\nvar module = undefined;\n${parts.joinToString("\n;\n")}\n})()".also { cached = it }
    }

    /** `evaluateJavascript` hands back the returned JS string JSON-encoded, so decode twice. */
    suspend fun decode(raw: String?): ReadModeResult = withContext(Dispatchers.Default) {
        runCatching {
            val payload = json.decodeFromString<String>(raw ?: return@runCatching ReadModeResult.Failed)
            when (json.decodeFromString<RawStatus>(payload).status) {
                "ok" -> ReadModeResult.Ready(json.decodeFromString<CleanArticle>(payload))
                "paywalled" -> ReadModeResult.Paywalled
                "empty" -> ReadModeResult.Empty
                else -> ReadModeResult.Failed
            }
        }.getOrElse {
            Log.w(TAG, "Couldn't read Read mode result", it)
            ReadModeResult.Failed
        }
    }

    private companion object {
        const val TAG = "ReadModeScript"
    }
}
