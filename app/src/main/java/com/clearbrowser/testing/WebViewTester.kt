package com.clearbrowser.testing

import android.content.Context
import android.webkit.WebView
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class WebViewTester(private val context: Context) {

    data class PageLoadResult(
        val success: Boolean,
        val loadTime: Long,
        val title: String?,
        val error: String?,
        val adBlocked: Int = 0,
        val trackerBlocked: Int = 0,
        val hiddenLinks: Int = 0
    )

    data class InteractionResult(
        val success: Boolean,
        val elementFound: Boolean,
        val clickSuccess: Boolean,
        val error: String?
    )

    suspend fun testPageLoad(
        webView: WebView,
        url: String,
        timeoutMs: Long = 30000
    ): PageLoadResult = withContext(Dispatchers.Main) {
        val startTime = System.currentTimeMillis()
        val resultRef = AtomicReference<PageLoadResult?>(null)
        val latch = CountDownLatch(1)
        
        webView.webViewClient = object : android.webkit.WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                val loadTime = System.currentTimeMillis() - startTime
                val title = view?.title
                
                view?.evaluateJavascript("""
                    (function() {
                        var adCount = 0;
                        var trackerCount = 0;
                        var hiddenCount = 0;
                        
                        var hiddenElements = document.querySelectorAll('[style*="display: none"], [style*="visibility: hidden"]');
                        hiddenCount = hiddenElements.length;
                        
                        return JSON.stringify({
                            adBlocked: adCount,
                            trackerBlocked: trackerCount,
                            hiddenLinks: hiddenCount
                        });
                    })();
                """) { value ->
                    try {
                        val json = JSONObject(value.replace("\"", "").replace("'", "\""))
                        resultRef.set(PageLoadResult(
                            success = true,
                            loadTime = loadTime,
                            title = title,
                            error = null,
                            adBlocked = json.optInt("adBlocked", 0),
                            trackerBlocked = json.optInt("trackerBlocked", 0),
                            hiddenLinks = json.optInt("hiddenLinks", 0)
                        ))
                    } catch (e: Exception) {
                        resultRef.set(PageLoadResult(
                            success = true,
                            loadTime = loadTime,
                            title = title,
                            error = null
                        ))
                    }
                    latch.countDown()
                }
            }
            
            override fun onReceivedError(
                view: WebView?,
                request: android.webkit.WebResourceRequest?,
                error: android.webkit.WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    resultRef.set(PageLoadResult(
                        success = false,
                        loadTime = System.currentTimeMillis() - startTime,
                        title = null,
                        error = "Error: ${error?.description}"
                    ))
                    latch.countDown()
                }
            }
        }
        
        webView.loadUrl(url)
        
        withTimeout(timeoutMs) {
            withContext(Dispatchers.IO) {
                latch.await(timeoutMs, TimeUnit.MILLISECONDS)
            }
        }
        
        resultRef.get() ?: PageLoadResult(
            success = false,
            loadTime = System.currentTimeMillis() - startTime,
            title = null,
            error = "Timeout"
        )
    }

    suspend fun testClickElement(
        webView: WebView,
        selector: String,
        timeoutMs: Long = 5000
    ): InteractionResult = withContext(Dispatchers.Main) {
        val resultRef = AtomicReference<InteractionResult?>(null)
        val latch = CountDownLatch(1)
        
        webView.evaluateJavascript("""
            (function() {
                var element = document.querySelector('$selector');
                if (!element) {
                    return JSON.stringify({ elementFound: false, clickSuccess: false, error: 'Element not found' });
                }
                
                try {
                    element.click();
                    return JSON.stringify({ elementFound: true, clickSuccess: true, error: null });
                } catch(e) {
                    return JSON.stringify({ elementFound: true, clickSuccess: false, error: e.message });
                }
            })();
        """) { value ->
            try {
                val json = JSONObject(value.replace("\"", "").replace("'", "\""))
                resultRef.set(InteractionResult(
                    success = json.optBoolean("clickSuccess", false),
                    elementFound = json.optBoolean("elementFound", false),
                    clickSuccess = json.optBoolean("clickSuccess", false),
                    error = json.optString("error", null)
                ))
            } catch (e: Exception) {
                resultRef.set(InteractionResult(
                    success = false,
                    elementFound = false,
                    clickSuccess = false,
                    error = "Parse error: ${e.message}"
                ))
            }
            latch.countDown()
        }
        
        withTimeout(timeoutMs) {
            withContext(Dispatchers.IO) {
                latch.await(timeoutMs, TimeUnit.MILLISECONDS)
            }
        }
        
        resultRef.get() ?: InteractionResult(
            success = false,
            elementFound = false,
            clickSuccess = false,
            error = "Timeout"
        )
    }

    suspend fun checkContentVisible(
        webView: WebView,
        selector: String
    ): Boolean = withContext(Dispatchers.Main) {
        val resultRef = AtomicReference<Boolean>(false)
        val latch = CountDownLatch(1)
        
        webView.evaluateJavascript("""
            (function() {
                var element = document.querySelector('$selector');
                if (!element) return false;
                
                var style = window.getComputedStyle(element);
                return style.display !== 'none' && 
                       style.visibility !== 'hidden' && 
                       style.opacity !== '0';
            })();
        """) { value ->
            resultRef.set(value == "true")
            latch.countDown()
        }
        
        withContext(Dispatchers.IO) {
            latch.await(5, TimeUnit.SECONDS)
        }
        
        resultRef.get()
    }

    suspend fun getAdBlockedCount(webView: WebView): Int = withContext(Dispatchers.Main) {
        val resultRef = AtomicReference<Int>(0)
        val latch = CountDownLatch(1)
        
        webView.evaluateJavascript("""
            (function() {
                var count = 0;
                var allElements = document.querySelectorAll('*');
                for (var i = 0; i < allElements.length; i++) {
                    var el = allElements[i];
                    var style = window.getComputedStyle(el);
                    if (style.display === 'none' || style.visibility === 'hidden') {
                        var className = (el.className || '').toString().toLowerCase();
                        var id = (el.id || '').toLowerCase();
                        if (className.indexOf('ad') !== -1 || id.indexOf('ad') !== -1 ||
                            className.indexOf('banner') !== -1 || className.indexOf('promo') !== -1) {
                            count++;
                        }
                    }
                }
                return count;
            })();
        """) { value ->
            resultRef.set(value?.toIntOrNull() ?: 0)
            latch.countDown()
        }
        
        withContext(Dispatchers.IO) {
            latch.await(5, TimeUnit.SECONDS)
        }
        
        resultRef.get()
    }
}
