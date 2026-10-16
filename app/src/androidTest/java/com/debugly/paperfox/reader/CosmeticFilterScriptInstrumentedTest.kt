package com.debugly.paperfox.reader

import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class CosmeticFilterScriptInstrumentedTest {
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
    fun hidesRecognizedAdShellsWithoutHidingPageContent() {
        val result = AtomicReference<String?>()
        val finished = CountDownLatch(1)

        instrumentation.runOnMainSync {
            webView = WebView(instrumentation.targetContext).apply {
                settings.javaScriptEnabled = true
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String) {
                        view.evaluateJavascript(CosmeticFilterScript.source) {
                            // A second injection must be harmless, as commit-visible and finished
                            // callbacks can both run for the same document.
                            view.evaluateJavascript(CosmeticFilterScript.source) {
                                view.evaluateJavascript(
                                    """
                                    (function() {
                                      var dynamicAd = document.createElement('ins');
                                      dynamicAd.id = 'dynamic-ad';
                                      dynamicAd.className = 'adsbygoogle';
                                      dynamicAd.style.height = '100px';
                                      document.body.appendChild(dynamicAd);
                                      return {
                                        google: getComputedStyle(document.getElementById('div-gpt-ad-top')).display,
                                        sticky: getComputedStyle(document.getElementById('obfuscated-sticky-shell')).display,
                                        explicit: getComputedStyle(document.getElementById('explicit-ad')).display,
                                        dynamic: getComputedStyle(dynamicAd).display,
                                        content: getComputedStyle(document.getElementById('story')).display,
                                        promo: getComputedStyle(document.getElementById('promo')).display,
                                        styles: document.querySelectorAll('#paperfox-cosmetic-filter').length
                                      };
                                    })()
                                    """.trimIndent(),
                                ) { raw ->
                                    result.set(raw)
                                    finished.countDown()
                                }
                            }
                        }
                    }
                }
                loadDataWithBaseURL(
                    "https://example.test/story",
                    """
                    <!doctype html>
                    <html><body>
                      <article id="story"><p>This is legitimate article content.</p></article>
                      <div id="promo" class="promo-banner">A legitimate subscription promotion</div>
                      <div id="obfuscated-sticky-shell" style="position:fixed;height:140px;width:100%">
                        <button aria-label="Close">×</button>
                        <div id="div-gpt-ad-top" style="height:100px">Google ad shell</div>
                      </div>
                      <div id="explicit-ad" class="ad-slot" style="height:100px">Ad slot</div>
                    </body></html>
                    """.trimIndent(),
                    "text/html",
                    "UTF-8",
                    null,
                )
            }
        }

        assertTrue("Timed out waiting for cosmetic filtering", finished.await(15, TimeUnit.SECONDS))
        val values = JSONObject(result.get().orEmpty())
        assertEquals("none", values.getString("google"))
        assertEquals("none", values.getString("sticky"))
        assertEquals("none", values.getString("explicit"))
        assertEquals("none", values.getString("dynamic"))
        assertEquals("block", values.getString("content"))
        assertEquals("block", values.getString("promo"))
        assertEquals(1, values.getInt("styles"))
    }
}
