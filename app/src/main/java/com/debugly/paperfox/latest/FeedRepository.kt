package com.debugly.paperfox.latest

import android.util.Log
import com.debugly.paperfox.data.db.FeedDao
import com.debugly.paperfox.data.db.FeedItemEntity
import com.debugly.paperfox.data.repository.NewspaperRepository
import com.debugly.paperfox.data.repository.SettingsRepository
import com.debugly.paperfox.domain.model.FeedItem
import com.debugly.paperfox.domain.model.NewspaperSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

data class FeedRefreshState(
    val isRefreshing: Boolean = false,
    val lastRefreshedAt: Long = 0L,
    /** Region (ISO country, empty for all) the last refresh covered. */
    val region: String? = null,
    /** Sources whose feed couldn't be loaded in the last refresh. */
    val failedSourceIds: Set<String> = emptySet(),
)

/**
 * Headlines from publishers' own public RSS/Atom feeds (PRD FR-19). Feeds are fetched directly
 * from each publisher; only headline metadata is cached, never article text.
 */
@Singleton
class FeedRepository @Inject constructor(
    private val client: OkHttpClient,
    private val dao: FeedDao,
    private val newspapers: NewspaperRepository,
    private val settings: SettingsRepository,
) {
    /** Newest cached headlines of [sourceIds] only, so filtered-out papers don't use up the limit. */
    fun items(sourceIds: List<String>): Flow<List<FeedItem>> =
        if (sourceIds.isEmpty()) flowOf(emptyList())
        else dao.observeLatest(sourceIds, limit = 400).map { list ->
            list.map { FeedItem(it.url, it.sourceId, it.title, it.imageUrl, it.publishedAt) }
        }

    private val _state = MutableStateFlow(FeedRefreshState())
    val state: StateFlow<FeedRefreshState> = _state.asStateFlow()

    private val refreshLock = Mutex()

    /**
     * Fetches feeds of papers in [region] only (ISO country; empty means every region), unless
     * that region was refreshed recently and [force] isn't set.
     */
    suspend fun refresh(region: String, force: Boolean = false) {
        refreshLock.withLock {
            val current = _state.value
            val fresh = current.region == region &&
                System.currentTimeMillis() - current.lastRefreshedAt < MIN_INTERVAL_MS
            if (fresh && !force) return
            _state.update { it.copy(isRefreshing = true) }
            var sources = emptyList<NewspaperSource>()
            try {
                sources = feedSources(region)
                // Fewer downloads sharing a slow link means each finishes before callTimeout.
                val dataSaver = settings.preferences.first().dataSaver
                val network = Semaphore(if (dataSaver) MAX_PARALLEL_DATA_SAVER else MAX_PARALLEL)
                val failed = withContext(Dispatchers.IO) {
                    coroutineScope {
                        sources.map { source ->
                            async { network.withPermit { if (refreshSource(source)) null else source.id } }
                        }.awaitAll().filterNotNull().toSet()
                    }
                }
                dao.deleteOlderThan(System.currentTimeMillis() - MAX_AGE_MS)
                _state.update { FeedRefreshState(false, System.currentTimeMillis(), region, failed) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Headline refresh failed", error)
                _state.update {
                    FeedRefreshState(
                        isRefreshing = false,
                        lastRefreshedAt = System.currentTimeMillis(),
                        region = region,
                        failedSourceIds = sources.mapTo(mutableSetOf()) { source -> source.id },
                    )
                }
            } finally {
                // Cancellation must not leave this singleton's UI state spinning indefinitely.
                _state.update { it.copy(isRefreshing = false) }
            }
        }
    }

    suspend fun feedSources(region: String): List<NewspaperSource> =
        newspapers.load().filter { it.feedUrl != null && (region.isEmpty() || it.countryCode == region) }

    private suspend fun refreshSource(source: NewspaperSource): Boolean {
        val xml = runCatching { download(source.feedUrl!!) }
            .onFailure { Log.i(TAG, "Feed unavailable for ${source.id}: ${it.message}") }
            .getOrNull() ?: return false
        val now = System.currentTimeMillis()
        val items = FeedParser.parse(xml, source, now)
        if (items.isEmpty()) return false
        dao.upsert(items.map { FeedItemEntity(it.url, it.sourceId, it.title, it.imageUrl, it.publishedAt, now) })
        dao.trimSource(source.id, keep = FeedParser.MAX_ITEMS)
        return true
    }

    private fun download(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/rss+xml, application/atom+xml, application/xml;q=0.9, text/xml;q=0.8")
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body ?: return null
            if (body.contentLength() > MAX_FEED_BYTES) return null
            val src = body.source()
            src.request(MAX_FEED_BYTES + 1)
            if (src.buffer.size > MAX_FEED_BYTES) return null
            return src.buffer.readString(body.contentType()?.charset() ?: Charsets.UTF_8)
        }
    }

    suspend fun clear() {
        dao.deleteAll()
        _state.update { FeedRefreshState() }
    }

    private companion object {
        const val TAG = "FeedRepository"
        const val USER_AGENT = "PaperFox/1.0 (Android; feed reader)"
        const val MAX_PARALLEL = 4
        const val MAX_PARALLEL_DATA_SAVER = 2
        const val MAX_FEED_BYTES = 2L * 1024 * 1024
        const val MIN_INTERVAL_MS = 15L * 60 * 1000
        const val MAX_AGE_MS = 3L * 24 * 60 * 60 * 1000
    }
}
