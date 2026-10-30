package com.debugly.paperfox.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "favorite_source")
data class FavoriteSourceEntity(
    @PrimaryKey val sourceId: String,
    val sortOrder: Int,
    val createdAt: Long,
)

@Entity(tableName = "bookmark", indices = [Index(value = ["url"], unique = true)])
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val sourceId: String?,
    val createdAt: Long,
    val lastOpenedAt: Long? = null,
)

@Entity(tableName = "site_exception")
data class SiteExceptionEntity(
    @PrimaryKey val site: String,
    val filteringEnabled: Boolean,
    val updatedAt: Long,
)

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorite_source ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAll(): Flow<List<FavoriteSourceEntity>>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM favorite_source")
    suspend fun maxSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: FavoriteSourceEntity)

    @Query("DELETE FROM favorite_source WHERE sourceId = :sourceId")
    suspend fun delete(sourceId: String)

    @Query("UPDATE favorite_source SET sortOrder = :order WHERE sourceId = :sourceId")
    suspend fun updateOrder(sourceId: String, order: Int)

    @Transaction
    suspend fun reorder(orderedIds: List<String>) {
        orderedIds.forEachIndexed { index, id -> updateOrder(id, index) }
    }

    @Query("DELETE FROM favorite_source")
    suspend fun deleteAll()
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmark ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmark WHERE url = :url)")
    fun observeIsBookmarked(url: String): Flow<Boolean>

    @Upsert
    suspend fun upsert(entity: BookmarkEntity)

    @Query("SELECT * FROM bookmark WHERE url = :url LIMIT 1")
    suspend fun findByUrl(url: String): BookmarkEntity?

    @Query("DELETE FROM bookmark WHERE url = :url")
    suspend fun deleteByUrl(url: String)

    @Query("DELETE FROM bookmark WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE bookmark SET title = :title WHERE id = :id")
    suspend fun updateTitle(id: Long, title: String)

    @Query("UPDATE bookmark SET lastOpenedAt = :time WHERE url = :url")
    suspend fun markOpened(url: String, time: Long)

    @Query("DELETE FROM bookmark")
    suspend fun deleteAll()
}

@Dao
interface SiteExceptionDao {
    @Query("SELECT * FROM site_exception WHERE filteringEnabled = 0 ORDER BY site ASC")
    fun observeDisabled(): Flow<List<SiteExceptionEntity>>

    @Upsert
    suspend fun upsert(entity: SiteExceptionEntity)

    @Query("DELETE FROM site_exception WHERE site = :site")
    suspend fun delete(site: String)

    @Query("DELETE FROM site_exception")
    suspend fun deleteAll()
}

/** Cached feed headline. Article text is never stored (PRD: no offline full-text copies). */
@Entity(tableName = "feed_item", indices = [Index("sourceId"), Index("publishedAt")])
data class FeedItemEntity(
    @PrimaryKey val url: String,
    val sourceId: String,
    val title: String,
    val imageUrl: String?,
    val publishedAt: Long,
    val fetchedAt: Long,
)

@Dao
interface FeedDao {
    @Query("SELECT * FROM feed_item WHERE sourceId IN (:sourceIds) ORDER BY publishedAt DESC LIMIT :limit")
    fun observeLatest(sourceIds: List<String>, limit: Int): Flow<List<FeedItemEntity>>

    @Upsert
    suspend fun upsert(items: List<FeedItemEntity>)

    @Query("DELETE FROM feed_item WHERE publishedAt < :before")
    suspend fun deleteOlderThan(before: Long)

    /** Keeps only the newest [keep] items of one source. */
    @Query(
        "DELETE FROM feed_item WHERE sourceId = :sourceId AND url NOT IN " +
            "(SELECT url FROM feed_item WHERE sourceId = :sourceId ORDER BY publishedAt DESC LIMIT :keep)"
    )
    suspend fun trimSource(sourceId: String, keep: Int)

    @Query("DELETE FROM feed_item")
    suspend fun deleteAll()
}

@Database(
    entities = [FavoriteSourceEntity::class, BookmarkEntity::class, SiteExceptionEntity::class, FeedItemEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class PaperFoxDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun siteExceptionDao(): SiteExceptionDao
    abstract fun feedDao(): FeedDao

    companion object {
        /** v2 adds the Read mode headline cache; existing user data is untouched. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `feed_item` (`url` TEXT NOT NULL, `sourceId` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, `imageUrl` TEXT, `publishedAt` INTEGER NOT NULL, " +
                        "`fetchedAt` INTEGER NOT NULL, PRIMARY KEY(`url`))"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_feed_item_sourceId` ON `feed_item` (`sourceId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_feed_item_publishedAt` ON `feed_item` (`publishedAt`)")
            }
        }
    }
}
