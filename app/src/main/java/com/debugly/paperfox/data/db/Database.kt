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

@Database(
    entities = [FavoriteSourceEntity::class, BookmarkEntity::class, SiteExceptionEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class PaperFoxDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun siteExceptionDao(): SiteExceptionDao
}
