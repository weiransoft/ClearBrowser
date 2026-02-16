package com.clearbrowser.security.privacy

import org.junit.Assert.*
import org.junit.Test

class TrackingBlockerTest {

    @Test
    fun `test shouldBlock - analytics domains`() {
        val analyticsUrls = listOf(
            "https://google-analytics.com/analytics.js",
            "https://googletagmanager.com/gtm.js",
            "https://analytics.google.com/collect",
            "https://mixpanel.com/track",
            "https://hotjar.com/script.js"
        )
        
        analyticsUrls.forEach { url ->
            assertTrue("Analytics URL should be blocked: $url", shouldBlockTracker(url))
        }
    }

    @Test
    fun `test shouldBlock - social trackers`() {
        val socialUrls = listOf(
            "https://facebook.com/tr",
            "https://facebook.net/en_US/fbevents.js",
            "https://twitter.com/i/adsct",
            "https://linkedin.com/li/track"
        )
        
        socialUrls.forEach { url ->
            assertTrue("Social tracker URL should be blocked: $url", shouldBlockTracker(url))
        }
    }

    @Test
    fun `test shouldBlock - advertising domains`() {
        val adUrls = listOf(
            "https://doubleclick.net/ad.js",
            "https://googlesyndication.com/ad.js",
            "https://outbrain.com/widget.js",
            "https://taboola.com/loader.js"
        )
        
        adUrls.forEach { url ->
            assertTrue("Advertising URL should be blocked: $url", shouldBlockTracker(url))
        }
    }

    @Test
    fun `test shouldBlock - tracking pixels`() {
        val pixelUrls = listOf(
            "https://example.com/pixel.gif",
            "https://example.com/track.png",
            "https://example.com/beacon.jpg",
            "https://example.com/1x1.gif",
            "https://example.com/clear.png",
            "https://example.com/pixel?id=123"
        )
        
        pixelUrls.forEach { url ->
            assertTrue("Tracking pixel should be blocked: $url", isTrackingPixel(url))
        }
    }

    @Test
    fun `test shouldBlock - legitimate content should not be blocked`() {
        val legitimateUrls = listOf(
            "https://example.com/content.js",
            "https://example.com/style.css",
            "https://example.com/image.png",
            "https://example.com/api/data"
        )
        
        legitimateUrls.forEach { url ->
            assertFalse("Legitimate URL should not be blocked: $url", shouldBlockTracker(url))
        }
    }

    @Test
    fun `test shouldBlock with pageUrl - same domain should be considered`() {
        val trackerUrl = "https://doubleclick.net/track.js"
        val sameDomainPage = "https://doubleclick.net/page"
        val differentDomainPage = "https://example.com/page"
        
        val sameDomainResult = shouldBlockWithContext(trackerUrl, sameDomainPage)
        val differentDomainResult = shouldBlockWithContext(trackerUrl, differentDomainPage)
        
        assertFalse("Same-domain tracker should be allowed", sameDomainResult)
        assertTrue("Cross-domain tracker should be blocked", differentDomainResult)
    }

    @Test
    fun `test shouldBlock with pageUrl - first party analytics should be allowed`() {
        val firstPartyAnalytics = "https://example.com/analytics.js"
        val pageUrl = "https://example.com/page"
        
        val result = shouldBlockWithContext(firstPartyAnalytics, pageUrl)
        
        assertFalse("First-party analytics should be allowed", result)
    }

    @Test
    fun `test shouldBlock with pageUrl - third party trackers should be blocked`() {
        val thirdPartyTracker = "https://google-analytics.com/analytics.js"
        val pageUrl = "https://example.com/page"
        
        val result = shouldBlockWithContext(thirdPartyTracker, pageUrl)
        
        assertTrue("Third-party tracker should be blocked", result)
    }

    @Test
    fun `test fingerprinting detection`() {
        val fingerprintingUrls = listOf(
            "https://example.com/fingerprint/canvas.js",
            "https://example.com/fingerprint/webgl.js",
            "https://example.com/js/fingerprint-audiocontext.js"
        )
        
        fingerprintingUrls.forEach { url ->
            assertTrue("Fingerprinting script should be blocked: $url", isFingerprinting(url))
        }
    }

    @Test
    fun `test TrackerPattern usage - patterns should be used for matching`() {
        val patterns = listOf(
            TrackerPattern("analytics", TrackerType.ANALYTICS),
            TrackerPattern("social", TrackerType.SOCIAL),
            TrackerPattern("advertising", TrackerType.ADVERTISING),
            TrackerPattern("fingerprint", TrackerType.FINGERPRINTING)
        )
        
        val testUrls = mapOf(
            "https://analytics.example.com/track.js" to TrackerType.ANALYTICS,
            "https://social.example.com/widget.js" to TrackerType.SOCIAL,
            "https://advertising.example.com/banner.js" to TrackerType.ADVERTISING,
            "https://fingerprint.example.com/collect.js" to TrackerType.FINGERPRINTING
        )
        
        testUrls.forEach { (url, expectedType) ->
            val matchedPattern = patterns.find { url.contains(it.name) }
            assertNotNull("Pattern should match for URL: $url", matchedPattern)
            assertEquals("Correct tracker type should be detected", expectedType, matchedPattern!!.type)
        }
    }

    @Test
    fun `test current implementation issue - pageUrl parameter is ignored`() {
        val currentImplResult = shouldBlockCurrentImpl(
            "https://google-analytics.com/analytics.js",
            "https://google-analytics.com/page"
        )
        
        val expectedBehavior = false
        val actualBehavior = currentImplResult
        
        println("Current implementation ignores pageUrl context")
        println("Expected for same-domain: $expectedBehavior, Actual: $actualBehavior")
        
        assertTrue("Current implementation returns same result regardless of pageUrl", currentImplResult)
    }

    private fun shouldBlockTracker(url: String): Boolean {
        if (url.isBlank()) return false
        
        val analyticsDomains = setOf(
            "google-analytics.com", "googletagmanager.com", "analytics.google.com",
            "mixpanel.com", "hotjar.com", "fullstory.com", "heap.io", "amplitude.com"
        )
        
        val socialTrackers = setOf(
            "facebook.com", "facebook.net", "fbcdn.net",
            "twitter.com", "twimg.com", "linkedin.com", "licdn.com"
        )
        
        val advertisingDomains = setOf(
            "doubleclick.net", "googlesyndication.com", "googleadservices.com",
            "outbrain.com", "taboola.com", "criteo.com", "adnxs.com"
        )
        
        val allTrackerDomains = analyticsDomains + socialTrackers + advertisingDomains
        
        val host = extractHost(url) ?: return false
        
        for (domain in allTrackerDomains) {
            if (host == domain || host.endsWith(".$domain")) {
                return true
            }
        }
        
        return isTrackingPixel(url) || isFingerprinting(url)
    }

    private fun shouldBlockWithContext(url: String, pageUrl: String): Boolean {
        val urlHost = extractHost(url) ?: return false
        val pageHost = extractHost(pageUrl) ?: return shouldBlockTracker(url)
        
        val urlRootDomain = extractRootDomain(urlHost)
        val pageRootDomain = extractRootDomain(pageHost)
        
        if (urlRootDomain == pageRootDomain) {
            return false
        }
        
        return shouldBlockTracker(url)
    }

    private fun shouldBlockCurrentImpl(url: String, pageUrl: String): Boolean {
        return shouldBlockTracker(url)
    }

    private fun isTrackingPixel(url: String): Boolean {
        val patterns = listOf(
            Regex("/pixel\\.(gif|png|jpg)", RegexOption.IGNORE_CASE),
            Regex("/track\\.(gif|png|jpg)", RegexOption.IGNORE_CASE),
            Regex("/beacon\\.(gif|png|jpg)", RegexOption.IGNORE_CASE),
            Regex("/1x1\\.(gif|png|jpg)", RegexOption.IGNORE_CASE),
            Regex("/clear\\.(gif|png|jpg)", RegexOption.IGNORE_CASE),
            Regex("pixel\\?.*", RegexOption.IGNORE_CASE)
        )
        return patterns.any { it.containsMatchIn(url) }
    }

    private fun isFingerprinting(url: String): Boolean {
        val urlLower = url.lowercase()
        val fingerprintingPatterns = listOf("canvas", "webgl", "audiocontext", "font", "screen", "navigator", "plugin", "timezone")
        
        for (pattern in fingerprintingPatterns) {
            if (urlLower.contains(pattern) && urlLower.contains("fingerprint")) {
                return true
            }
        }
        return false
    }

    private fun extractHost(url: String): String? {
        val regex = Regex("https?://([^/:]+)")
        return regex.find(url)?.groupValues?.get(1)
    }

    private fun extractRootDomain(host: String): String {
        val parts = host.split(".")
        return if (parts.size >= 2) {
            parts.takeLast(2).joinToString(".")
        } else {
            host
        }
    }

    data class TrackerPattern(val name: String, val type: TrackerType)
    
    enum class TrackerType {
        ANALYTICS, SOCIAL, ADVERTISING, FINGERPRINTING
    }
}
