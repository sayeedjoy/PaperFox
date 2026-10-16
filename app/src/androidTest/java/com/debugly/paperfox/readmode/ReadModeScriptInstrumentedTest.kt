package com.debugly.paperfox.readmode

import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class ReadModeScriptInstrumentedTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var webView: WebView? = null

    @After
    fun tearDown() {
        instrumentation.runOnMainSync {
            webView?.destroy()
            webView = null
        }
    }

    @Test
    fun usesArticleSchemaWhenRenderedPageHasNoReadableBody() {
        val article = extract(
            """
            <!doctype html>
            <html lang="en">
              <head>
                <title>Example Daily | Latest news</title>
                <meta property="og:title" content="Example Daily | Latest news">
                <meta property="og:image" content="https://example.test/assets/site-logo.png">
                <script type="application/ld+json">
                  {
                    "@context": "https://schema.org",
                    "@type": ["NewsArticle", "Article"],
                    "headline": "Harbor city approves a resilient shoreline plan",
                    "image": {"@type": "ImageObject", "url": "https://cdn.example.test/photos/shoreline.jpg"},
                    "articleBody": "&lt;p&gt;Council members approved the long-awaited shoreline plan after months of public consultation and engineering review.&lt;/p&gt;&lt;p&gt;Construction will begin next spring and will protect homes, roads, and wetlands from increasingly severe coastal flooding.&lt;/p&gt;"
                  }
                </script>
              </head>
              <body><header><img src="/assets/site-logo.png" alt="Example Daily logo"></header></body>
            </html>
            """.trimIndent(),
        )

        assertEquals("Harbor city approves a resilient shoreline plan", article.title)
        assertEquals("https://cdn.example.test/photos/shoreline.jpg", article.leadImage)
        assertTrue(article.blocks.sumOf { it.x.orEmpty().length } > 200)
        assertTrue(article.blocks.first().x.orEmpty().startsWith("Council members approved"))
    }

    @Test
    fun rejectsBrandImageAndRemovesHeadlineRepeatedInBody() {
        val headline = "Harbor city approves a resilient shoreline plan"
        val article = extract(
            """
            <!doctype html>
            <html lang="en">
              <head>
                <title>Example Daily | Latest news</title>
                <meta property="og:title" content="Example Daily | Latest news">
                <meta property="og:image" content="https://example.test/assets/example-daily-logo.png">
              </head>
              <body>
                <header><h1>Example Daily</h1></header>
                <main>
                  <article>
                    <h1>$headline</h1>
                    <p>$headline</p>
                    <figure>
                      <img src="https://cdn.example.test/photos/shoreline.jpg" width="1200" height="675">
                      <figcaption>The proposed shoreline and wetland restoration area</figcaption>
                    </figure>
                    <p>Council members approved the long-awaited shoreline plan after months of public consultation and independent engineering review.</p>
                    <p>Construction will begin next spring and will protect homes, roads, and wetlands from increasingly severe coastal flooding.</p>
                    <p>The project also creates a public walking route and restores native habitat along three kilometres of the waterfront.</p>
                  </article>
                </main>
              </body>
            </html>
            """.trimIndent(),
        )

        assertEquals(headline, article.title)
        assertFalse(article.leadImage.orEmpty().contains("logo", ignoreCase = true))
        assertFalse(article.blocks.take(4).any { it.x == headline })
        assertTrue(article.blocks.any { it.t == "img" && it.src?.contains("shoreline.jpg") == true })
    }

    private fun extract(html: String): CleanArticle {
        val context = instrumentation.targetContext
        val script = runBlocking { ReadModeScript(context).source() }
        val result = AtomicReference<String?>()
        val loaded = CountDownLatch(1)

        instrumentation.runOnMainSync {
            webView = WebView(context).apply {
                settings.javaScriptEnabled = true
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String) {
                        view.evaluateJavascript(script) { raw ->
                            result.set(raw)
                            loaded.countDown()
                        }
                    }
                }
                loadDataWithBaseURL("https://example.test/story", html, "text/html", "UTF-8", null)
            }
        }

        assertTrue("Timed out waiting for Read mode extraction", loaded.await(15, TimeUnit.SECONDS))
        val decoded = runBlocking { ReadModeScript(context).decode(result.get()) }
        assertTrue("Expected a readable article but got $decoded", decoded is ReadModeResult.Ready)
        return (decoded as ReadModeResult.Ready).article
    }
}
