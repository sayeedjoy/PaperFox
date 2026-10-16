package com.debugly.paperfox

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.debugly.paperfox.filtering.ContentFilter
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import okhttp3.OkHttpClient
import javax.inject.Inject

@HiltAndroidApp
class PaperFoxApp : Application(), SingletonImageLoader.Factory {

    @Inject
    lateinit var contentFilter: ContentFilter

    @Inject
    lateinit var okHttpClient: Lazy<OkHttpClient>

    override fun onCreate() {
        super.onCreate()
        // Service-worker fetches bypass WebViewClient; route them through the same rules (FR-08).
        contentFilter.installServiceWorkerInterception()
    }

    /** Feed and article images: fetched over the app's HTTPS-only client, cached on device. */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient.get() })) }
            .crossfade(true)
            .build()
}
