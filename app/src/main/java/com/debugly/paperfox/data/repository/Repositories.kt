package com.debugly.paperfox.data.repository

import android.content.Context
import android.util.Log
import com.debugly.paperfox.data.catalog.CatalogParser
import com.debugly.paperfox.data.db.BookmarkDao
import com.debugly.paperfox.data.db.BookmarkEntity
import com.debugly.paperfox.data.db.FavoriteDao
import com.debugly.paperfox.data.db.FavoriteSourceEntity
import com.debugly.paperfox.data.db.SiteExceptionDao
import com.debugly.paperfox.data.db.SiteExceptionEntity
import com.debugly.paperfox.domain.model.Bookmark
import com.debugly.paperfox.domain.model.NewspaperSource
import com.debugly.paperfox.domain.model.SiteException
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Bundled, offline newspaper directory (FR-01). Parsed once and cached in memory. */
@Singleton
class NewspaperRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val mutex = Mutex()
    private var cache: List<NewspaperSource>? = null

    val sources: Flow<List<NewspaperSource>> = flow { emit(load()) }.flowOn(Dispatchers.IO)

    suspend fun load(): List<NewspaperSource> = mutex.withLock {
        cache ?: withContext(Dispatchers.IO) {
            runCatching {
                val text = context.assets.open(CATALOG).bufferedReader().use { it.readText() }
                val result = CatalogParser.parse(text)
                result.rejected.forEach { Log.w(TAG, "Catalog entry skipped: $it") }
                result.sources
            }.getOrElse {
                Log.e(TAG, "Catalog failed to load", it)
                emptyList()
            }
        }.also { cache = it }
    }

    suspend fun byId(id: String): NewspaperSource? = load().firstOrNull { it.id == id }

    /** Best-effort association of a page host to a catalog source via approved domains. */
    suspend fun forHost(host: String): NewspaperSource? = load().firstOrNull { host in it.domains }

    private companion object {
        const val TAG = "NewspaperRepository"
        const val CATALOG = "catalog/newspapers.json"
    }
}

@Singleton
class FavoritesRepository @Inject constructor(private val dao: FavoriteDao) {
    /** Favorite source ids in the user's order. */
    val favoriteIds: Flow<List<String>> = dao.observeAll().map { list -> list.map { it.sourceId } }

    suspend fun add(sourceId: String) {
        dao.insert(FavoriteSourceEntity(sourceId, dao.maxSortOrder() + 1, System.currentTimeMillis()))
    }

    suspend fun remove(sourceId: String) = dao.delete(sourceId)

    suspend fun toggle(sourceId: String, favorite: Boolean) = if (favorite) add(sourceId) else remove(sourceId)

    suspend fun reorder(orderedIds: List<String>) = dao.reorder(orderedIds)

    suspend fun clear() = dao.deleteAll()
}

@Singleton
class BookmarkRepository @Inject constructor(private val dao: BookmarkDao) {
    val bookmarks: Flow<List<Bookmark>> = dao.observeAll().map { list -> list.map { it.toModel() } }

    fun isBookmarked(url: String): Flow<Boolean> = dao.observeIsBookmarked(url)

    suspend fun add(url: String, title: String, sourceId: String?) {
        val existing = dao.findByUrl(url)
        dao.upsert(
            BookmarkEntity(
                id = existing?.id ?: 0,
                url = url,
                title = title.ifBlank { url },
                sourceId = sourceId,
                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
            )
        )
    }

    suspend fun restore(bookmark: Bookmark) = dao.upsert(
        BookmarkEntity(bookmark.id, bookmark.url, bookmark.title, bookmark.sourceId, bookmark.createdAt)
    )

    suspend fun removeByUrl(url: String) = dao.deleteByUrl(url)
    suspend fun remove(id: Long) = dao.deleteById(id)
    suspend fun rename(id: Long, title: String) = dao.updateTitle(id, title.trim())
    suspend fun markOpened(url: String) = dao.markOpened(url, System.currentTimeMillis())
    suspend fun clear() = dao.deleteAll()

    private fun BookmarkEntity.toModel() = Bookmark(id, url, title, sourceId, createdAt)
}

/** Per-site filtering exceptions keyed by registrable domain (FR-10). */
@Singleton
class SiteExceptionRepository @Inject constructor(private val dao: SiteExceptionDao) {
    val exceptions: Flow<List<SiteException>> =
        dao.observeDisabled().map { list -> list.map { SiteException(it.site, it.updatedAt) } }

    suspend fun setFilteringEnabled(site: String, enabled: Boolean) {
        if (enabled) dao.delete(site)
        else dao.upsert(SiteExceptionEntity(site, filteringEnabled = false, updatedAt = System.currentTimeMillis()))
    }

    suspend fun clear() = dao.deleteAll()
}
