package com.clearbrowser.core.webview

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import android.webkit.WebViewClient
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import com.clearbrowser.util.UrlUtils
import java.util.concurrent.ConcurrentHashMap

class PageLoadOptimizer(private val context: Context) {

    companion object {
        private const val MAX_RETRY_COUNT = 3
        private const val DEFAULT_TIMEOUT = 30000L
        private const val INTERNATIONAL_TIMEOUT = 60000L
        private const val RETRY_DELAY = 1000L
        
        @Volatile
        private var instance: PageLoadOptimizer? = null
        
        fun getInstance(context: Context): PageLoadOptimizer {
            return instance ?: synchronized(this) {
                instance ?: PageLoadOptimizer(context.applicationContext).also { instance = it }
            }
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val loadCallbacks = ConcurrentHashMap<String, MutableList<LoadCallback>>()
    private val retryCount = ConcurrentHashMap<String, Int>()
    private val loadTimeouts = ConcurrentHashMap<String, Runnable>()

    data class LoadConfig(
        val timeout: Long = DEFAULT_TIMEOUT,
        val retryCount: Int = MAX_RETRY_COUNT,
        val enableRetry: Boolean = true,
        val detectInternational: Boolean = true
    )

    interface LoadCallback {
        fun onLoadStarted(url: String)
        fun onLoadProgress(url: String, progress: Int)
        fun onLoadCompleted(url: String, loadTime: Long)
        fun onLoadFailed(url: String, error: String)
        fun onLoadTimeout(url: String)
        fun onRetry(url: String, retryCount: Int, maxRetry: Int)
    }

    fun getLoadConfig(url: String): LoadConfig {
        val isInternational = UrlUtils.isInternationalDomain(url)
        
        return LoadConfig(
            timeout = if (isInternational) INTERNATIONAL_TIMEOUT else DEFAULT_TIMEOUT,
            retryCount = if (isInternational) MAX_RETRY_COUNT else 2,
            enableRetry = true,
            detectInternational = true
        )
    }

    fun startLoadWithTimeout(
        webView: WebView,
        url: String,
        callback: LoadCallback
    ) {
        val config = getLoadConfig(url)
        
        loadCallbacks.getOrPut(url) { mutableListOf() }.add(callback)
        retryCount[url] = 0
        
        callback.onLoadStarted(url)
        
        val timeoutRunnable = Runnable {
            handleTimeout(webView, url, config)
        }
        
        loadTimeouts[url] = timeoutRunnable
        mainHandler.postDelayed(timeoutRunnable, config.timeout)
        
        DebugLog.d(LogTags.WEBVIEW) { 
            "Started loading: $url (timeout: ${config.timeout}ms, international: ${UrlUtils.isInternationalDomain(url)})" 
        }
    }

    private fun handleTimeout(webView: WebView, url: String, config: LoadConfig) {
        val currentRetry = retryCount[url] ?: 0
        
        if (currentRetry < config.retryCount && config.enableRetry) {
            retryCount[url] = currentRetry + 1
            
            loadCallbacks[url]?.forEach { callback ->
                callback.onRetry(url, currentRetry + 1, config.retryCount)
            }
            
            DebugLog.w(LogTags.WEBVIEW) { 
                "Load timeout, retrying ($currentRetry/${config.retryCount}): $url" 
            }
            
            mainHandler.postDelayed({
                webView.loadUrl(url)
                
                val newTimeoutRunnable = Runnable {
                    handleTimeout(webView, url, config)
                }
                loadTimeouts[url] = newTimeoutRunnable
                mainHandler.postDelayed(newTimeoutRunnable, config.timeout)
            }, RETRY_DELAY)
        } else {
            loadCallbacks[url]?.forEach { callback ->
                callback.onLoadTimeout(url)
            }
            
            DebugLog.e(LogTags.WEBVIEW) { "Load failed after $currentRetry retries: $url" }
            
            cleanup(url)
        }
    }

    fun onProgressChanged(url: String, progress: Int) {
        loadCallbacks[url]?.forEach { callback ->
            callback.onLoadProgress(url, progress)
        }
    }

    fun onPageFinished(url: String, loadTime: Long) {
        loadTimeouts[url]?.let { 
            mainHandler.removeCallbacks(it) 
        }
        
        loadCallbacks[url]?.forEach { callback ->
            callback.onLoadCompleted(url, loadTime)
        }
        
        DebugLog.d(LogTags.WEBVIEW) { 
            "Page loaded successfully: $url (${loadTime}ms, retries: ${retryCount[url] ?: 0})" 
        }
        
        cleanup(url)
    }

    fun onError(url: String, error: String) {
        loadTimeouts[url]?.let { 
            mainHandler.removeCallbacks(it) 
        }
        
        loadCallbacks[url]?.forEach { callback ->
            callback.onLoadFailed(url, error)
        }
        
        DebugLog.e(LogTags.WEBVIEW) { "Page load error: $url - $error" }
        
        cleanup(url)
    }

    private fun cleanup(url: String) {
        loadTimeouts.remove(url)?.let { mainHandler.removeCallbacks(it) }
        loadCallbacks.remove(url)
        retryCount.remove(url)
    }

    fun cancelLoad(url: String) {
        cleanup(url)
        DebugLog.d(LogTags.WEBVIEW) { "Load cancelled: $url" }
    }

    fun cancelAllLoads() {
        loadTimeouts.keys.toList().forEach { url ->
            cleanup(url)
        }
        DebugLog.d(LogTags.WEBVIEW) { "All loads cancelled" }
    }

    fun getRetryCount(url: String): Int {
        return retryCount[url] ?: 0
    }

    fun isInternationalSite(url: String): Boolean {
        return UrlUtils.isInternationalDomain(url)
    }
}
