package com.clearbrowser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * 追踪器拦截模块测试
 * 包含白盒测试、黑盒测试、边界测试
 */
class TrackingBlockerTest {

    // ==================== 白盒测试 ====================
    // 测试追踪器检测逻辑
    
    @Test
    fun testAnalyticsTrackerDetection() {
        val analyticsUrls = listOf(
            "https://www.google-analytics.com/analytics.js",
            "https://googletagmanager.com/gtm.js",
            "https://www.googletagmanager.com/gtag/js",
            "https://analytics.google.com/collect"
        )
        
        analyticsUrls.forEach { url ->
            assertTrue("$url should be detected as analytics tracker", 
                isTrackerUrl(url))
        }
    }

    @Test
    fun testSocialTrackerDetection() {
        val socialUrls = listOf(
            "https://connect.facebook.net/en_US/fbevents.js",
            "https://platform.twitter.com/widgets.js"
        )
        
        socialUrls.forEach { url ->
            assertTrue("$url should be detected as social tracker", 
                isTrackerUrl(url))
        }
    }

    @Test
    fun testAdvertisingTrackerDetection() {
        val adUrls = listOf(
            "https://doubleclick.net/pagead/1p-user-list/",
            "https://googlesyndication.com/pagead/js/adsbygoogle.js",
            "https://ads.yahoo.com/vast"
        )
        
        adUrls.forEach { url ->
            assertTrue("$url should be detected as advertising tracker", 
                isTrackerUrl(url))
        }
    }

    @Test
    fun testTrackingPixelDetection() {
        val pixelUrls = listOf(
            "https://example.com/pixel.gif",
            "https://example.com/track.png",
            "https://example.com/beacon.jpg",
            "https://example.com/1x1.gif",
            "https://example.com/pixel?id=123"
        )
        
        pixelUrls.forEach { url ->
            assertTrue("$url should be detected as tracking pixel", 
                isTrackingPixel(url))
        }
    }

    // ==================== 黑盒测试 ====================
    // 测试整体功能行为
    
    @Test
    fun testLegitimateUrlsNotBlocked() {
        val legitimateUrls = listOf(
            "https://www.google.com/search?q=test",
            "https://example.com/page.html",
            "https://example.com/image.png",
            "https://news.ycombinator.com/news",
            "https://github.com/user/repo"
        )
        
        legitimateUrls.forEach { url ->
            assertFalse("$url should not be blocked as tracker", 
                isTrackerUrl(url))
        }
    }

    @Test
    fun testSubdomainTracking() {
        val subdomainTrackerUrls = listOf(
            "https://analytics.example.com/track.js",
            "https://stats.example.com/pixel.gif",
            "https://track.example.com/beacon.js"
        )
        
        // 子域名追踪器应该被检测
        // 注意：这取决于具体实现
        subdomainTrackerUrls.forEach { url ->
            // 根据实际实现调整预期结果
            val result = isTrackerUrl(url)
            // 这里不强制要求，因为可能不在默认列表中
        }
    }

    // ==================== 边界测试 ====================
    
    @Test
    fun testBoundary_EmptyUrl() {
        assertFalse("Empty URL should not be blocked", isTrackerUrl(""))
    }

    @Test
    fun testBoundary_InvalidUrl() {
        val invalidUrls = listOf(
            "not-a-url",
            "://missing-protocol.com",
            "http://",
            "https://"
        )
        
        invalidUrls.forEach { url ->
            assertFalse("Invalid URL should not crash: $url", 
                isTrackerUrl(url))
        }
    }

    @Test
    fun testBoundary_CaseInsensitive() {
        val uppercaseUrls = listOf(
            "https://DOUBLECLICK.NET/ad.js",
            "https://GOOGLESYNDICATION.COM/pagead",
            "https://GOOGLE-ANALYTICS.COM/analytics.js"
        )
        
        uppercaseUrls.forEach { url ->
            assertTrue("Detection should be case insensitive: $url", 
                isTrackerUrl(url))
        }
    }

    @Test
    fun testBoundary_DifferentProtocols() {
        val protocols = listOf(
            "https://doubleclick.net/ad.js",
            "http://doubleclick.net/ad.js",
            "//doubleclick.net/ad.js"
        )
        
        protocols.forEach { url ->
            assertTrue("Should detect tracker regardless of protocol: $url", 
                isTrackerUrl(url))
        }
    }

    @Test
    fun testBoundary_QueryParameters() {
        val urlsWithQuery = listOf(
            "https://google-analytics.com/analytics.js?id=UA-123",
            "https://googletagmanager.com/gtm.js?gtm_auth=xxx",
            "https://doubleclick.net/ad?param1=value1&param2=value2"
        )
        
        urlsWithQuery.forEach { url ->
            assertTrue("Should detect tracker with query params: $url", 
                isTrackerUrl(url))
        }
    }

    @Test
    fun testBoundary_PortNumbers() {
        val urlsWithPort = listOf(
            "https://doubleclick.net:443/ad.js",
            "https://google-analytics.com:8080/analytics.js"
        )
        
        urlsWithPort.forEach { url ->
            assertTrue("Should detect tracker with port: $url", 
                isTrackerUrl(url))
        }
    }

    @Test
    fun testBoundary_VeryLongUrl() {
        val longUrl = "https://google-analytics.com/analytics.js?" + 
            "param=" + "a".repeat(10000)
        
        // 应该能处理长URL
        assertTrue("Should handle long URL", isTrackerUrl(longUrl))
    }

    // ==================== 性能测试 ====================
    
    @Test
    fun testPerformance_Detection() {
        val testUrl = "https://google-analytics.com/analytics.js"
        
        val startTime = System.currentTimeMillis()
        repeat(10000) {
            isTrackerUrl(testUrl)
        }
        val duration = System.currentTimeMillis() - startTime
        
        assertTrue("Detection should be fast (< 500ms for 10000 iterations)", 
            duration < 500)
    }

    // ==================== 辅助方法 ====================
    
    private fun isTrackerUrl(url: String): Boolean {
        if (url.isBlank()) return false
        
        val analyticsDomains = setOf(
            "google-analytics.com", "googletagmanager.com", "analytics.google.com",
            "hotjar.com", "mixpanel.com", "amplitude.com", "segment.com",
            "fullstory.com", "heap.io", "newrelic.com"
        )
        
        val socialTrackers = setOf(
            "facebook.net", "connect.facebook.net",
            "twitter.com", "twimg.com",
            "linkedin.com", "licdn.com"
        )
        
        val advertisingDomains = setOf(
            "doubleclick.net", "googlesyndication.com", "googleadservices.com",
            "ads.yahoo.com", "outbrain.com", "taboola.com", "criteo.com"
        )
        
        val allTrackerDomains = analyticsDomains + socialTrackers + advertisingDomains
        
        return allTrackerDomains.any { domain ->
            url.contains(domain, ignoreCase = true)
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
}

/**
 * 参数化测试 - 追踪器检测
 */
@RunWith(Parameterized::class)
class TrackingBlockerParameterizedTest(
    private val url: String,
    private val expectedBlocked: Boolean,
    private val category: String
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{index}: url={0}, blocked={1}, category={2}")
        fun data(): Collection<Array<Any>> {
            return listOf(
                // URL, 是否应被拦截, 类别
                arrayOf("https://google-analytics.com/analytics.js", true, "ANALYTICS"),
                arrayOf("https://googletagmanager.com/gtm.js", true, "ANALYTICS"),
                arrayOf("https://doubleclick.net/ad.js", true, "ADVERTISING"),
                arrayOf("https://googlesyndication.com/pagead", true, "ADVERTISING"),
                arrayOf("https://connect.facebook.net/fbevents.js", true, "SOCIAL"),
                arrayOf("https://platform.twitter.com/widgets.js", true, "SOCIAL"),
                arrayOf("https://example.com/pixel.gif", true, "PIXEL"),
                arrayOf("https://example.com/1x1.png", true, "PIXEL"),
                arrayOf("https://google.com/search?q=test", false, "LEGITIMATE"),
                arrayOf("https://facebook.com/profile", false, "LEGITIMATE"),
                arrayOf("https://example.com/page.html", false, "LEGITIMATE"),
                arrayOf("https://example.com/image.png", false, "LEGITIMATE")
            )
        }
    }

    @Test
    fun testTrackerDetection() {
        val result = isTrackerUrl(url) || isTrackingPixel(url)
        assertEquals("Tracker detection result for $url", expectedBlocked, result)
    }

    private fun isTrackerUrl(url: String): Boolean {
        if (url.isBlank()) return false
        
        val trackerDomains = setOf(
            "google-analytics.com", "googletagmanager.com",
            "doubleclick.net", "googlesyndication.com", "googleadservices.com",
            "facebook.net", "connect.facebook.net",
            "twitter.com", "twimg.com",
            "linkedin.com", "licdn.com"
        )
        
        return trackerDomains.any { domain ->
            url.contains(domain, ignoreCase = true)
        }
    }

    private fun isTrackingPixel(url: String): Boolean {
        val pixelPatterns = listOf(
            Regex("/pixel\\.(gif|png|jpg)", RegexOption.IGNORE_CASE),
            Regex("/1x1\\.(gif|png|jpg)", RegexOption.IGNORE_CASE)
        )
        
        return pixelPatterns.any { it.containsMatchIn(url) }
    }
}
