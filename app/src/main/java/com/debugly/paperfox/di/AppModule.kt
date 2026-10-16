package com.debugly.paperfox.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.debugly.paperfox.data.db.BookmarkDao
import com.debugly.paperfox.data.db.FavoriteDao
import com.debugly.paperfox.data.db.FeedDao
import com.debugly.paperfox.data.db.PaperFoxDatabase
import com.debugly.paperfox.data.db.SiteExceptionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

/** Process-lifetime scope for eager state (filter policy, rule loading). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): PaperFoxDatabase =
        Room.databaseBuilder(context, PaperFoxDatabase::class.java, "paperfox.db")
            .addMigrations(PaperFoxDatabase.MIGRATION_1_2)
            .build()

    @Provides
    fun provideFavoriteDao(db: PaperFoxDatabase): FavoriteDao = db.favoriteDao()

    @Provides
    fun provideFeedDao(db: PaperFoxDatabase): FeedDao = db.feedDao()

    @Provides
    fun provideBookmarkDao(db: PaperFoxDatabase): BookmarkDao = db.bookmarkDao()

    @Provides
    fun provideSiteExceptionDao(db: PaperFoxDatabase): SiteExceptionDao = db.siteExceptionDao()

    /**
     * For app-owned requests only (favicons, public feeds, feed images). Publisher pages load in
     * WebView, not through this.
     */
    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .followSslRedirects(false) // never follow an https → http downgrade
        .build()

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }
}
