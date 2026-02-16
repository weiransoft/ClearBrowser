package com.clearbrowser.security.privacy

import android.content.Context
import com.clearbrowser.ClearBrowserApp
import com.clearbrowser.security.UrlBlocker
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class TrackingBlocker private constructor(
    private val context: Context
) : UrlBlocker {
    
    private val blockStatisticsDao by lazy {
        ClearBrowserApp.instance.database.blockStatisticsDao()
    }

    private val trackerDomains = ConcurrentHashMap<String, TrackerInfo>()
    private val trackerPatterns = mutableListOf<TrackerPattern>()
    private val blockedCount = AtomicInteger(0)

    private val analyticsDomains = setOf(
        "google-analytics.com", "googletagmanager.com", "analytics.google.com",
        "adobe.com", "omtrdc.net", "newrelic.com", "mixpanel.com",
        "hotjar.com", "fullstory.com", "heap.io", "amplitude.com",
        "segment.com", "optimizely.com", "crazyegg.com", "mouseflow.com"
    )
    
    private val socialTrackers = setOf(
        "facebook.com", "facebook.net", "fbcdn.net",
        "twitter.com", "twimg.com",
        "linkedin.com", "licdn.com",
        "pinterest.com", "pinimg.com",
        "tiktok.com", "tiktokcdn.com"
    )
    
    private val advertisingDomains = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "facebook.com/tr", "fb.com/tr",
        "amazon-adsystem.com", "ads.yahoo.com",
        "ads.twitter.com", "ads.linkedin.com",
        "outbrain.com", "taboola.com", "criteo.com",
        "adnxs.com", "pubmatic.com", "openx.net",
        "rubiconproject.com", "advertising.com"
    )
    
    private val fingerprintingPatterns = listOf(
        "canvas", "webgl", "audiocontext", "font",
        "screen", "navigator", "plugin", "timezone"
    )

    suspend fun loadTrackers() = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        try {
            DebugLog.d(LogTags.TRACKING) { "Loading tracking blocker..." }
            
            initTrackerPatterns()
            initTrackerDomains()
            
            val duration = System.currentTimeMillis() - startTime
            DebugLog.d(LogTags.TRACKING) { 
                "Tracking blocker initialized: ${trackerDomains.size} trackers in ${DebugLog.formatDuration(duration)}"
            }
        } catch (e: Exception) {
            DebugLog.e(LogTags.TRACKING, "Failed to load trackers", e)
        }
    }

    private fun initTrackerPatterns() {
        trackerPatterns.apply {
            add(TrackerPattern("analytics", TrackerType.ANALYTICS))
            add(TrackerPattern("social", TrackerType.SOCIAL))
            add(TrackerPattern("advertising", TrackerType.ADVERTISING))
            add(TrackerPattern("fingerprint", TrackerType.FINGERPRINTING))
        }
        DebugLog.d(LogTags.TRACKING) { "Initialized ${trackerPatterns.size} tracker patterns" }
    }

    private fun initTrackerDomains() {
        var analyticsCount = 0
        var socialCount = 0
        var adCount = 0
        
        analyticsDomains.forEach { domain ->
            trackerDomains[domain] = TrackerInfo(domain, TrackerType.ANALYTICS)
            analyticsCount++
        }
        
        socialTrackers.forEach { domain ->
            trackerDomains[domain] = TrackerInfo(domain, TrackerType.SOCIAL)
            socialCount++
        }
        
        advertisingDomains.forEach { domain ->
            trackerDomains[domain] = TrackerInfo(domain, TrackerType.ADVERTISING)
            adCount++
        }
        
        DebugLog.d(LogTags.TRACKING) { 
            "Loaded trackers: $analyticsCount analytics, $socialCount social, $adCount advertising"
        }
    }

    override fun shouldBlock(url: String): Boolean {
        if (url.isBlank()) return false
        
        try {
            val uri = URI(url)
            val host = uri.host ?: return false
            
            for ((domain, info) in trackerDomains) {
                if (host == domain || host.endsWith(".$domain")) {
                    DebugLog.d(LogTags.TRACKING) { "Blocking tracker: $host (${info.type})" }
                    return true
                }
            }
            
            val urlLower = url.lowercase()
            for (pattern in fingerprintingPatterns) {
                if (urlLower.contains(pattern) && urlLower.contains("fingerprint")) {
                    DebugLog.d(LogTags.TRACKING) { "Blocking fingerprinting script: $url" }
                    return true
                }
            }
            
            if (isTrackingPixel(url)) {
                DebugLog.d(LogTags.TRACKING) { "Blocking tracking pixel: $url" }
                return true
            }
            
            return false
        } catch (e: Exception) {
            DebugLog.w(LogTags.TRACKING) { "Failed to parse URL: $url" }
            return false
        }
    }
    
    override fun shouldBlock(url: String, pageUrl: String): Boolean {
        if (url.isBlank()) return false
        if (pageUrl.isBlank()) return shouldBlock(url)
        
        try {
            val urlUri = URI(url)
            val pageUri = URI(pageUrl)
            
            val urlHost = urlUri.host ?: return shouldBlock(url)
            val pageHost = pageUri.host ?: return shouldBlock(url)
            
            val urlRootDomain = extractRootDomain(urlHost)
            val pageRootDomain = extractRootDomain(pageHost)
            
            if (urlRootDomain == pageRootDomain) {
                return false
            }
            
            return shouldBlock(url)
        } catch (e: Exception) {
            DebugLog.w(LogTags.TRACKING) { "Failed to parse URLs: $url, $pageUrl" }
            return shouldBlock(url)
        }
    }
    
    private fun extractRootDomain(host: String): String {
        val parts = host.split(".")
        val doubleTlds = setOf("co.uk", "com.cn", "net.cn", "org.cn", "ac.uk", "gov.uk", "co.jp", "ne.jp", "or.jp")
        
        if (parts.size >= 3) {
            val lastTwo = "${parts[parts.size - 2]}.${parts[parts.size - 1]}"
            if (lastTwo in doubleTlds) {
                return parts.takeLast(3).joinToString(".")
            }
        }
        
        return if (parts.size >= 2) {
            parts.takeLast(2).joinToString(".")
        } else {
            host
        }
    }

    private fun isTrackingPixel(url: String): Boolean {
        val trackingPixelPatterns = listOf(
            Regex("/pixel\\.(gif|png|jpg)", RegexOption.IGNORE_CASE),
            Regex("/track\\.(gif|png|jpg)", RegexOption.IGNORE_CASE),
            Regex("/beacon\\.(gif|png|jpg)", RegexOption.IGNORE_CASE),
            Regex("/1x1\\.(gif|png|jpg)", RegexOption.IGNORE_CASE),
            Regex("/clear\\.(gif|png|jpg)", RegexOption.IGNORE_CASE),
            Regex("pixel\\?.*", RegexOption.IGNORE_CASE)
        )
        
        return trackingPixelPatterns.any { it.containsMatchIn(url) }
    }

    fun getTrackerType(url: String): TrackerType? {
        try {
            val uri = URI(url)
            val host = uri.host ?: return null
            
            for ((domain, info) in trackerDomains) {
                if (host == domain || host.endsWith(".$domain")) {
                    return info.type
                }
            }
            
            return null
        } catch (e: Exception) {
            return null
        }
    }

    override suspend fun recordBlocked(url: String) = withContext(Dispatchers.IO) {
        blockedCount.incrementAndGet()
        blockStatisticsDao.recordTrackerBlocked()
    }
    
    override fun getBlockedCount(): Int = blockedCount.get()
    
    override fun resetBlockedCount() {
        blockedCount.set(0)
    }

    fun addCustomTracker(domain: String, type: TrackerType) {
        trackerDomains[domain] = TrackerInfo(domain, type)
        DebugLog.d(LogTags.TRACKING) { "Custom tracker added: $domain ($type)" }
    }

    data class TrackerInfo(
        val domain: String,
        val type: TrackerType
    )

    data class TrackerPattern(
        val name: String,
        val type: TrackerType
    )

    enum class TrackerType {
        ANALYTICS,
        SOCIAL,
        ADVERTISING,
        FINGERPRINTING,
        CUSTOM
    }

    companion object {
        @Volatile
        private var instance: TrackingBlocker? = null
        
        fun getInstance(context: Context): TrackingBlocker {
            return instance ?: synchronized(this) {
                instance ?: TrackingBlocker(context.applicationContext).also { 
                    instance = it
                    DebugLog.d(LogTags.TRACKING) { "TrackingBlocker instance created" }
                }
            }
        }
    }
}
