package com.debugly.paperfox

import android.app.Application
import com.debugly.paperfox.filtering.ContentFilter
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class PaperFoxApp : Application() {

    @Inject
    lateinit var contentFilter: ContentFilter

    override fun onCreate() {
        super.onCreate()
        // Service-worker fetches bypass WebViewClient; route them through the same rules (FR-08).
        contentFilter.installServiceWorkerInterception()
    }
}
