package com.clearbrowser.core.webview

import android.content.Context
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import com.clearbrowser.security.adblocker.AdBlockerEngine
import com.clearbrowser.security.malicious.MaliciousLinkDetector
import com.clearbrowser.security.privacy.TrackingBlocker
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import com.clearbrowser.util.UrlUtils
import java.net.URL

class SecurityInterceptor(private val context: Context) {

    private val adBlockerEngine: AdBlockerEngine by lazy {
        AdBlockerEngine.getInstance(context)
    }
    
    private val maliciousLinkDetector: MaliciousLinkDetector by lazy {
        MaliciousLinkDetector.getInstance(context)
    }
    
    private val trackingBlocker: TrackingBlocker by lazy {
        TrackingBlocker.getInstance(context)
    }

    data class InterceptResult(
        val shouldBlock: Boolean,
        val reason: BlockReason? = null,
        val response: WebResourceResponse? = null
    )

    enum class BlockReason {
        ADVERTISEMENT,
        TRACKER,
        MALICIOUS,
        HIDDEN_LINK,
        SUSPICIOUS_REDIRECT
    }

    fun interceptRequest(
        request: WebResourceRequest,
        pageUrl: String
    ): InterceptResult {
        val url = request.url.toString()
        val urlLower = url.lowercase()
        
        if (UrlUtils.isLocalUrl(url) || UrlUtils.isDataUrl(url)) {
            return InterceptResult(shouldBlock = false)
        }
        
        if (isWhitelisted(url, pageUrl)) {
            return InterceptResult(shouldBlock = false)
        }
        
        val classification = UrlUtils.classifyUrl(url)
        
        if (classification == UrlUtils.UrlClassification.AD) {
            DebugLog.d(LogTags.AD_BLOCKER) { "Blocked ad URL: $url" }
            return InterceptResult(
                shouldBlock = true,
                reason = BlockReason.ADVERTISEMENT,
                response = createEmptyResponse()
            )
        }
        
        if (classification == UrlUtils.UrlClassification.TRACKER) {
            DebugLog.d(LogTags.TRACKING) { "Blocked tracker URL: $url" }
            return InterceptResult(
                shouldBlock = true,
                reason = BlockReason.TRACKER,
                response = createEmptyResponse()
            )
        }
        
        if (adBlockerEngine.shouldBlock(url, pageUrl)) {
            DebugLog.d(LogTags.AD_BLOCKER) { "Blocked by ad rules: $url" }
            return InterceptResult(
                shouldBlock = true,
                reason = BlockReason.ADVERTISEMENT,
                response = createEmptyResponse()
            )
        }
        
        if (trackingBlocker.shouldBlock(url)) {
            DebugLog.d(LogTags.TRACKING) { "Blocked by tracker rules: $url" }
            return InterceptResult(
                shouldBlock = true,
                reason = BlockReason.TRACKER,
                response = createEmptyResponse()
            )
        }
        
        if (maliciousLinkDetector.isMalicious(url)) {
            DebugLog.d(LogTags.MALICIOUS) { "Blocked malicious URL: $url" }
            return InterceptResult(
                shouldBlock = true,
                reason = BlockReason.MALICIOUS,
                response = createEmptyResponse()
            )
        }
        
        if (isSuspiciousRedirect(url, pageUrl)) {
            DebugLog.d(LogTags.SECURITY) { "Blocked suspicious redirect: $url" }
            return InterceptResult(
                shouldBlock = true,
                reason = BlockReason.SUSPICIOUS_REDIRECT,
                response = createEmptyResponse()
            )
        }
        
        return InterceptResult(shouldBlock = false)
    }

    private fun isWhitelisted(url: String, pageUrl: String): Boolean {
        val urlLower = url.lowercase()
        
        val whitelistPatterns = listOf(
            "googleapis.com",
            "gstatic.com",
            "google.com",
            "google-analytics.com",
            "googletagmanager.com",
            "facebook.net",
            "twitter.com/i/",
            "cdnjs.cloudflare.com",
            "unpkg.com",
            "jsdelivr.net",
            "fonts.googleapis.com",
            "fonts.gstatic.com",
            "use.fontawesome.com"
        )
        
        if (whitelistPatterns.any { urlLower.contains(it) }) {
            return true
        }
        
        if (UrlUtils.isSameDomain(url, pageUrl)) {
            return true
        }
        
        val criticalResources = listOf(
            ".js", ".css", ".woff", ".woff2", ".ttf", ".eot",
            ".png", ".jpg", ".jpeg", ".gif", ".webp", ".svg",
            ".mp4", ".webm", ".mp3", ".ogg", ".wav"
        )
        
        val path = UrlUtils.getUrlPath(url).lowercase()
        if (criticalResources.any { path.endsWith(it) }) {
            if (UrlUtils.isSameRootDomain(url, pageUrl)) {
                return true
            }
        }
        
        return false
    }

    private fun isSuspiciousRedirect(url: String, pageUrl: String): Boolean {
        if (UrlUtils.isSameDomain(url, pageUrl)) {
            return false
        }
        
        val urlLower = url.lowercase()
        
        val suspiciousPatterns = listOf(
            "click.", "clk.", "go.", "jump.", "redirect.",
            "track.", "trk.", "aff.", "affiliate.",
            "promo.", "promotion.", "offer.",
            "utm_source", "utm_medium", "utm_campaign",
            "fbclid=", "gclid=", "msclkid=",
            "referrer=", "ref=", "source="
        )
        
        var suspiciousScore = 0
        suspiciousPatterns.forEach { pattern ->
            if (urlLower.contains(pattern)) {
                suspiciousScore++
            }
        }
        
        if (suspiciousScore >= 3) {
            return true
        }
        
        val urlLength = url.length
        val queryLength = try {
            URL(url).query?.length ?: 0
        } catch (e: Exception) {
            0
        }
        
        if (urlLength > 200 && queryLength > 100) {
            return true
        }
        
        return false
    }

    private fun createEmptyResponse(): WebResourceResponse {
        return WebResourceResponse(
            "text/plain",
            "UTF-8",
            "".byteInputStream()
        )
    }

    companion object {
        @Volatile
        private var instance: SecurityInterceptor? = null
        
        fun getInstance(context: Context): SecurityInterceptor {
            return instance ?: synchronized(this) {
                instance ?: SecurityInterceptor(context.applicationContext).also { instance = it }
            }
        }
    }
}
