package com.debugly.paperfox.data.favicon

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.debugly.paperfox.di.ApplicationScope
import com.debugly.paperfox.domain.model.NewspaperSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/** A cached publisher icon. [fullBleed] icons are opaque squares that can fill a circle. */
data class SourceIcon(val bitmap: Bitmap, val fullBleed: Boolean)

/**
 * Downloads each publisher's favicon directly from its official homepage (no third-party favicon
 * service), normalizes it to a small PNG and keeps it in app storage. Icons are then shown
 * offline; stale ones refresh in the background.
 */
@Singleton
class FaviconRepository @Inject constructor(
    @param:ApplicationContext context: Context,
    private val client: OkHttpClient,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val dir = File(context.filesDir, "favicons")
    private val _icons = MutableStateFlow<Map<String, SourceIcon>>(emptyMap())
    val icons: StateFlow<Map<String, SourceIcon>> = _icons.asStateFlow()

    private val diskLoaded = CompletableDeferred<Unit>()
    private val inFlight: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val network = Semaphore(MAX_PARALLEL)

    init {
        scope.launch(Dispatchers.IO) {
            dir.mkdirs()
            val loaded = dir.listFiles { f -> f.extension == "png" }.orEmpty().mapNotNull { file ->
                decodeStored(file)?.let { file.nameWithoutExtension to it }
            }.toMap()
            _icons.update { loaded + it }
            diskLoaded.complete(Unit)
        }
    }

    /** Fetches missing or stale icons for [sources]. Safe to call repeatedly. */
    fun prefetch(sources: List<NewspaperSource>) {
        scope.launch(Dispatchers.IO) {
            diskLoaded.await()
            val now = System.currentTimeMillis()
            for (source in sources) {
                if (!needsFetch(source.id, now) || !inFlight.add(source.id)) continue
                launch {
                    try {
                        network.withPermit { fetch(source) }
                    } finally {
                        inFlight.remove(source.id)
                    }
                }
            }
        }
    }

    /**
     * Fallback for sites that refuse non-browser clients: keep the favicon the reader's WebView
     * received while showing the publisher's page. Never replaces an icon we already have.
     */
    fun saveFromPage(sourceId: String, icon: Bitmap) {
        if (icon.width < MIN_SIZE || icon.height < MIN_SIZE) return
        val copy = icon.copy(Bitmap.Config.ARGB_8888, false) ?: return // WebView may recycle its bitmap
        scope.launch(Dispatchers.IO) {
            diskLoaded.await()
            if (_icons.value.containsKey(sourceId) || !inFlight.add(sourceId)) return@launch
            try {
                val normalized = normalize(copy)
                if (store(sourceId, normalized)) {
                    _icons.update { it + (sourceId to SourceIcon(normalized, isOpaqueSquare(normalized))) }
                    File(dir, "$sourceId.miss").delete()
                }
            } finally {
                inFlight.remove(sourceId)
            }
        }
    }

    private fun needsFetch(id: String, now: Long): Boolean {
        val png = File(dir, "$id.png")
        if (png.exists()) return now - png.lastModified() > REFRESH_AFTER_MS
        val miss = File(dir, "$id.miss")
        return !miss.exists() || now - miss.lastModified() > RETRY_MISS_AFTER_MS
    }

    private fun fetch(source: NewspaperSource) {
        val homepage = source.homepageUrl.toHttpUrlOrNull() ?: return
        val candidates = runCatching { candidatesFrom(homepage, source) }
            .getOrElse { FaviconParser.candidates("", homepage) }

        for (url in candidates) {
            val bitmap = runCatching { download(url) }.getOrNull() ?: continue
            val normalized = normalize(bitmap)
            if (store(source.id, normalized)) {
                _icons.update { it + (source.id to SourceIcon(normalized, isOpaqueSquare(normalized))) }
                File(dir, "${source.id}.miss").delete()
                return
            }
        }
        // Keep any older icon; just remember the miss so we don't retry on every launch.
        File(dir, "${source.id}.miss").apply { writeText(""); setLastModified(System.currentTimeMillis()) }
        Log.i(TAG, "No usable favicon for ${source.id}")
    }

    /** Reads the start of the homepage (where `<head>` lives) and lists its declared icons. */
    private fun candidatesFrom(homepage: HttpUrl, source: NewspaperSource): List<HttpUrl> {
        client.newCall(request(homepage, "text/html")).execute().use { response ->
            val finalUrl = response.request.url
            // Only trust markup served by the publisher's approved hosts.
            if (!response.isSuccessful || finalUrl.host !in source.domains) {
                return FaviconParser.candidates("", homepage)
            }
            val body = response.body ?: return FaviconParser.candidates("", homepage)
            val src = body.source()
            src.request(MAX_HTML_BYTES)
            val html = src.buffer.readUtf8(minOf(src.buffer.size, MAX_HTML_BYTES))
            return FaviconParser.candidates(html, finalUrl)
        }
    }

    private fun download(url: HttpUrl): Bitmap? {
        client.newCall(request(url, "image/*")).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body ?: return null
            if (body.contentLength() > MAX_ICON_BYTES) return null
            val src = body.source()
            src.request(MAX_ICON_BYTES + 1)
            if (src.buffer.size > MAX_ICON_BYTES) return null
            val bytes = src.buffer.readByteArray()
            return decodeBounded(bytes)
        }
    }

    private fun request(url: HttpUrl, accept: String) = Request.Builder()
        .url(url)
        .header("Accept", accept)
        .header("User-Agent", USER_AGENT)
        .build()

    /** Rejects absurd dimensions before allocating, then decodes (PNG, ICO, JPEG, WebP, GIF). */
    private fun decodeBounded(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth < MIN_SIZE || bounds.outHeight < MIN_SIZE) return null
        if (bounds.outWidth > 4096 || bounds.outHeight > 4096) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= STORED_SIZE) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun normalize(bitmap: Bitmap): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= STORED_SIZE) return bitmap
        val scale = STORED_SIZE.toFloat() / largest
        return Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
    }

    /** Writes atomically so a crash mid-write never leaves a corrupt icon. */
    private fun store(id: String, bitmap: Bitmap): Boolean = try {
        val tmp = File(dir, "$id.png.tmp")
        tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        tmp.renameTo(File(dir, "$id.png"))
    } catch (e: IOException) {
        Log.w(TAG, "Couldn't store favicon for $id", e)
        false
    }

    private fun decodeStored(file: File): SourceIcon? =
        BitmapFactory.decodeFile(file.path)?.let { SourceIcon(it, isOpaqueSquare(it)) }

    /** Opaque, roughly square icons (e.g. apple-touch-icons) look best filling the circle. */
    private fun isOpaqueSquare(bitmap: Bitmap): Boolean {
        if (bitmap.width < 48 || kotlin.math.abs(bitmap.width - bitmap.height) > 2) return false
        val w = bitmap.width - 1
        val h = bitmap.height - 1
        return listOf(0 to 0, w to 0, 0 to h, w to h, w / 2 to 0, 0 to h / 2)
            .all { (x, y) -> (bitmap.getPixel(x, y) ushr 24) > 200 }
    }

    private companion object {
        const val TAG = "FaviconRepository"
        const val USER_AGENT = "PaperFox/1.0 (Android; favicon fetcher)"
        const val MAX_PARALLEL = 4
        const val MAX_HTML_BYTES = 256L * 1024
        const val MAX_ICON_BYTES = 512L * 1024
        const val MIN_SIZE = 16
        const val STORED_SIZE = 128
        const val REFRESH_AFTER_MS = 30L * 24 * 60 * 60 * 1000
        const val RETRY_MISS_AFTER_MS = 12L * 60 * 60 * 1000
    }
}
