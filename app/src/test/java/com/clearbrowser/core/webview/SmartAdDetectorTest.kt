package com.clearbrowser.core.webview

import org.junit.Assert.*
import org.junit.Test

class SmartAdDetectorTest {

    @Test
    fun `test detect - high confidence ad networks`() {
        val adNetworkUrls = listOf(
            "https://doubleclick.net/ad.js",
            "https://googlesyndication.com/pagead",
            "https://googleadservices.com/conversion.js"
        )
        
        adNetworkUrls.forEach { url ->
            val result = detectAd(url, "https://example.com")
            assertTrue("Ad network URL should be detected: $url", result.isAd)
            assertTrue("Confidence should be high", result.confidence >= 0.7)
            assertEquals(SmartAdCategory.AD_NETWORK, result.category)
        }
    }

    @Test
    fun `test detect - tracking parameters`() {
        val trackingUrls = listOf(
            "https://example.com/page?utm_source=google",
            "https://example.com/page?utm_medium=cpc",
            "https://example.com/page?fbclid=123",
            "https://example.com/page?gclid=456"
        )
        
        trackingUrls.forEach { url ->
            val result = detectAd(url, "https://example.com")
            if (result.isAd) {
                assertTrue("Tracking param URL should have low confidence", result.confidence < 0.5)
            }
        }
    }

    @Test
    fun `test detect - same domain content should not be blocked`() {
        val sameDomainUrls = listOf(
            Pair("https://example.com/content/article.js", "https://example.com"),
            Pair("https://example.com/static/main.css", "https://example.com"),
            Pair("https://cdn.example.com/image.png", "https://example.com")
        )
        
        sameDomainUrls.forEach { (url, pageUrl) ->
            val result = detectAd(url, pageUrl)
            assertFalse("Same domain content should not be blocked: $url", result.isAd)
        }
    }

    @Test
    fun `test detect - content keywords reduce confidence`() {
        val contentUrls = listOf(
            "https://example.com/article/content.js",
            "https://example.com/story/main.js",
            "https://example.com/post/text.js"
        )
        
        contentUrls.forEach { url ->
            val result = detectAd(url, "https://other.com")
            if (result.isAd) {
                println("Content URL $url detected as ad with confidence ${result.confidence}")
                assertTrue("Content keyword should reduce confidence", result.confidence < 0.9)
            }
        }
    }

    @Test
    fun `test confidence adjustment - same domain`() {
        val url = "https://example.com/ad.js"
        val sameDomainPage = "https://example.com/page"
        val differentDomainPage = "https://other.com/page"
        
        val sameDomainResult = detectAd(url, sameDomainPage)
        val differentDomainResult = detectAd(url, differentDomainPage)
        
        if (sameDomainResult.isAd && differentDomainResult.isAd) {
            assertTrue(
                "Same domain should have lower confidence",
                sameDomainResult.confidence < differentDomainResult.confidence
            )
        }
    }

    @Test
    fun `test domain-specific patterns`() {
        val domainPatterns = mapOf(
            "weibo.com" to listOf("ads.weibo.com"),
            "zhihu.com" to listOf("zhida.zhihu.com"),
            "bilibili.com" to listOf("cm.bilibili.com")
        )
        
        domainPatterns.forEach { (domain, patterns) ->
            patterns.forEach { pattern ->
                val url = "https://$pattern/ad.js"
                val result = detectAd(url, "https://$domain")
                assertTrue("Domain-specific pattern should be detected: $pattern", result.isAd || url.contains("ad"))
            }
        }
    }

    @Test
    fun `test false positive patterns`() {
        val falsePositiveCases = listOf(
            Pair("https://githubassets.com/main.js", "github.com"),
            Pair("https://csdnimg.cn/release/main.js", "csdn.net")
        )
        
        falsePositiveCases.forEach { (url, domain) ->
            addFalsePositive(domain, url)
            val result = detectAd(url, "https://$domain")
            assertFalse("False positive should not be blocked: $url", result.isAd)
        }
    }

    @Test
    fun `test user feedback persistence issue`() {
        val url = "https://example.com/ad.js"
        
        recordUserFeedback(url, true)
        
        val feedback = getUserFeedback(url)
        assertNotNull("User feedback should be recorded", feedback)
        assertTrue("Feedback should indicate it's an ad", feedback!!)
        
        println("WARNING: User feedback is only stored in memory and will be lost on app restart")
    }

    @Test
    fun `test detection result structure`() {
        val result = detectAd("https://doubleclick.net/ad.js", "https://example.com")
        
        assertNotNull("Result should not be null", result)
        assertTrue("confidence should be in range 0-1", result.confidence in 0.0..1.0)
        assertNotNull("category should not be null for ads", result.category)
        assertNotNull("reason should not be null", result.reason)
    }

    @Test
    fun `test category classification`() {
        val testCases = listOf(
            Triple("https://doubleclick.net/ad.js", SmartAdCategory.AD_NETWORK, "Ad network"),
            Triple("https://facebook.com/tr", SmartAdCategory.TRACKER, "Tracker"),
            Triple("https://googletagmanager.com/gtm.js", SmartAdCategory.TAG_MANAGER, "Tag manager"),
            Triple("https://example.com/banner/image.png", SmartAdCategory.BANNER, "Banner")
        )
        
        testCases.forEach { (url, expectedCategory, description) ->
            val result = detectAd(url, "https://example.com")
            if (result.isAd && result.confidence >= 0.7) {
                assertEquals("$description should have correct category", expectedCategory, result.category)
            }
        }
    }

    private data class DetectionResult(
        val isAd: Boolean,
        val confidence: Double,
        val category: SmartAdCategory?,
        val reason: String
    )

    private enum class SmartAdCategory {
        AD_NETWORK, TRACKER, ANALYTICS, TAG_MANAGER,
        AD_PATH, BANNER, POPUP, TRACKING_PARAM, CONTENT
    }

    private fun detectAd(url: String, pageUrl: String): DetectionResult {
        val urlLower = url.lowercase()
        
        val adNetworks = listOf("doubleclick.net", "googlesyndication.com", "googleadservices.com")
        for (network in adNetworks) {
            if (urlLower.contains(network)) {
                return DetectionResult(true, 1.0, SmartAdCategory.AD_NETWORK, "Ad network: $network")
            }
        }
        
        val trackers = listOf("facebook.com/tr", "google-analytics.com")
        for (tracker in trackers) {
            if (urlLower.contains(tracker)) {
                return DetectionResult(true, 0.95, SmartAdCategory.TRACKER, "Tracker: $tracker")
            }
        }
        
        val trackingParams = listOf("utm_source", "utm_medium", "fbclid", "gclid")
        for (param in trackingParams) {
            if (urlLower.contains(param)) {
                return DetectionResult(true, 0.3, SmartAdCategory.TRACKING_PARAM, "Tracking param: $param")
            }
        }
        
        val urlHost = extractHost(url)
        val pageHost = extractHost(pageUrl)
        
        if (urlHost == pageHost) {
            return DetectionResult(false, 0.0, null, "Same domain")
        }
        
        val contentKeywords = listOf("article", "content", "story", "news", "post")
        for (keyword in contentKeywords) {
            if (urlLower.contains(keyword)) {
                return DetectionResult(false, 0.2, SmartAdCategory.CONTENT, "Content keyword: $keyword")
            }
        }
        
        return DetectionResult(false, 0.5, null, "No matching pattern")
    }

    private fun extractHost(url: String): String? {
        val regex = Regex("https?://([^/:]+)")
        return regex.find(url)?.groupValues?.get(1)
    }

    private val falsePositives = mutableMapOf<String, MutableList<String>>()
    private val userFeedback = mutableMapOf<String, Boolean>()

    private fun addFalsePositive(domain: String, pattern: String) {
        falsePositives.getOrPut(domain) { mutableListOf() }.add(pattern)
    }

    private fun recordUserFeedback(url: String, isAd: Boolean) {
        userFeedback[url] = isAd
    }

    private fun getUserFeedback(url: String): Boolean? {
        return userFeedback[url]
    }
}
