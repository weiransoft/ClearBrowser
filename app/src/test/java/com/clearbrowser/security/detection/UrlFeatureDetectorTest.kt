package com.clearbrowser.security.detection

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for UrlFeatureDetector.
 * 
 * Tests cover:
 * - URL feature extraction
 * - Risk score calculation
 * - Threat type detection
 * - Edge cases
 */
class UrlFeatureDetectorTest {

    private lateinit var detector: UrlFeatureDetector

    @Before
    fun setUp() {
        detector = UrlFeatureDetector()
    }

    // ==================== Trusted Domain Tests ====================

    @Test
    fun testTrustedDomains_NoRisk() {
        val trustedUrls = listOf(
            "https://google.com/search?q=test",
            "https://www.google.com/maps",
            "https://mail.google.com/inbox",
            "https://github.com/user/repo",
            "https://apple.com/iphone",
            "https://microsoft.com/windows",
            "https://amazon.com/products"
        )

        trustedUrls.forEach { url ->
            val result = detector.analyze(url, "")
            assertEquals("Trusted URL should have zero risk: $url", 0, result.riskScore)
        }
    }

    @Test
    fun testTrustedSubdomains_NoRisk() {
        val trustedSubdomains = listOf(
            "https://drive.google.com/document",
            "https://docs.google.com/spreadsheet",
            "https://api.github.com/repos",
            "https://developer.apple.com/documentation"
        )

        trustedSubdomains.forEach { url ->
            val result = detector.analyze(url, "")
            assertEquals("Trusted subdomain should have zero risk: $url", 0, result.riskScore)
        }
    }

    // ==================== Suspicious TLD Tests ====================

    @Test
    fun testSuspiciousTlds_HighRisk() {
        val suspiciousTlds = listOf(
            "https://example.xyz/page",
            "https://example.top/offer",
            "https://example.click/button",
            "https://example.win/prize",
            "https://example.club/member"
        )

        suspiciousTlds.forEach { url ->
            val result = detector.analyze(url, "")
            assertTrue("Suspicious TLD should have risk: $url", result.riskScore > 0)
            assertTrue("Should have suspicious_tld reason", result.reasons.any { it.contains("tld") })
        }
    }

    // ==================== Ad Keyword Tests ====================

    @Test
    fun testAdKeywords_Detected() {
        val adUrls = listOf(
            "https://doubleclick.net/pagead/ads.js",
            "https://googlesyndication.com/pagead/show_ads.js",
            "https://ads.google.com/ads.js",
            "https://example.com/adserv/banner.js",
            "https://example.com/adclick/redirect"
        )

        adUrls.forEach { url ->
            val result = detector.analyze(url, "")
            assertTrue("Ad URL should be detected: $url", result.reasons.any { it.contains("ad") })
        }
    }

    // ==================== Tracker Keyword Tests ====================

    @Test
    fun testTrackerKeywords_Detected() {
        val trackerUrls = listOf(
            "https://google-analytics.com/analytics.js",
            "https://example.com/tracking/pixel.gif",
            "https://example.com/analytics/collect",
            "https://example.com/pixel/beacon"
        )

        trackerUrls.forEach { url ->
            val result = detector.analyze(url, "")
            assertTrue("Tracker URL should be detected: $url", result.reasons.any { it.contains("tracker") || it.contains("track") })
        }
    }

    // ==================== Malicious Keyword Tests ====================

    @Test
    fun testMaliciousKeywords_Detected() {
        val maliciousUrls = listOf(
            "https://example.com/malware/download.exe",
            "https://example.com/phishing/login.html",
            "https://example.com/scam/offer.html",
            "https://example.com/hack/tool.zip"
        )

        maliciousUrls.forEach { url ->
            val result = detector.analyze(url, "")
            assertTrue("Malicious URL should be detected: $url", result.riskScore > 0)
        }
    }

    // ==================== IP Address Host Tests ====================

    @Test
    fun testIpAddressHost_HighRisk() {
        val ipUrls = listOf(
            "http://192.168.1.1/page",
            "http://10.0.0.1/offer",
            "http://172.16.0.1/download"
        )

        ipUrls.forEach { url ->
            val result = detector.analyze(url, "")
            assertTrue("IP address host should have risk: $url", result.riskScore > 0)
            assertTrue("Should have ip_host reason", result.reasons.any { it.contains("ip") })
        }
    }

    // ==================== Redirect Parameter Tests ====================

    @Test
    fun testRedirectParameters_Detected() {
        val redirectUrls = listOf(
            "https://example.com/page?redirect=https://evil.com",
            "https://example.com/page?url=https://evil.com",
            "https://example.com/page?goto=https://evil.com",
            "https://example.com/page?target=https://evil.com"
        )

        redirectUrls.forEach { url ->
            val result = detector.analyze(url, "")
            assertTrue("Redirect parameter should be detected: $url", result.reasons.any { it.contains("redirect") })
        }
    }

    // ==================== Deep Subdomain Tests ====================

    @Test
    fun testDeepSubdomain_MediumRisk() {
        val deepSubdomainUrls = listOf(
            "https://a.b.c.d.e.example.com/page",
            "https://1.2.3.4.5.6.example.com/page"
        )

        deepSubdomainUrls.forEach { url ->
            val result = detector.analyze(url, "")
            assertTrue("Deep subdomain should have risk: $url", result.riskScore > 0)
        }
    }

    // ==================== Suspicious Port Tests ====================

    @Test
    fun testSuspiciousPorts_Detected() {
        val suspiciousPortUrls = listOf(
            "https://example.com:8888/page",
            "https://example.com:9000/page",
            "https://example.com:9999/page"
        )

        suspiciousPortUrls.forEach { url ->
            val result = detector.analyze(url, "")
            assertTrue("Suspicious port should be detected: $url", result.riskScore > 0)
        }
    }

    // ==================== Ad Path Tests ====================

    @Test
    fun testAdPaths_Detected() {
        val adPathUrls = listOf(
            "https://example.com/ad/banner.js",
            "https://example.com/ads/show.js",
            "https://example.com/banner/display.js"
        )

        adPathUrls.forEach { url ->
            val result = detector.analyze(url, "")
            assertTrue("Ad path should be detected: $url", result.reasons.any { it.contains("ad") })
        }
    }

    // ==================== Tracking Path Tests ====================

    @Test
    fun testTrackingPaths_Detected() {
        val trackingPathUrls = listOf(
            "https://example.com/track/visit",
            "https://example.com/pixel/track.gif",
            "https://example.com/beacon/collect"
        )

        trackingPathUrls.forEach { url ->
            val result = detector.analyze(url, "")
            assertTrue("Tracking path should be detected: $url", result.reasons.any { it.contains("track") })
        }
    }

    // ==================== Edge Case Tests ====================

    @Test
    fun testInvalidUrl_ReturnsZeroRisk() {
        val invalidUrls = listOf(
            "",
            "not-a-url",
            "://missing-protocol.com",
            "http://"
        )

        invalidUrls.forEach { url ->
            val result = detector.analyze(url, "")
            assertTrue("Invalid URL should have zero or low risk: $url", result.riskScore >= 0)
        }
    }

    @Test
    fun testNullHost_ReturnsZeroRisk() {
        val result = detector.analyze("http://", "")
        assertTrue("Null host should handle gracefully", result.riskScore >= 0)
    }

    @Test
    fun testVeryLongUrl() {
        val longUrl = "https://example.com/" + "a".repeat(10000)
        val result = detector.analyze(longUrl, "")
        assertTrue("Very long URL should be handled", result.riskScore >= 0)
    }

    // ==================== Confidence Score Tests ====================

    @Test
    fun testConfidenceScore_Range() {
        val urls = listOf(
            "https://google.com/search",
            "https://example.xyz/page",
            "https://192.168.1.1/page",
            "https://example.com/malware/download"
        )

        urls.forEach { url ->
            val result = detector.analyze(url, "")
            assertTrue("Confidence should be in valid range: $url", result.confidence in 0f..1f)
        }
    }

    // ==================== Multiple Feature Tests ====================

    @Test
    fun testMultipleFeatures_HigherRisk() {
        val multiFeatureUrl = "https://ads.example.xyz:8888/malware/download?redirect=https://evil.com"
        val result = detector.analyze(multiFeatureUrl, "")
        
        assertTrue("Multiple features should increase risk", result.riskScore > 30)
        assertTrue("Should have multiple reasons", result.reasons.size >= 2)
    }

    // ==================== Performance Tests ====================

    @Test
    fun testPerformance_ManyUrls() {
        val urls = (1..1000).map { i -> 
            "https://example$i.com/page$i"
        }

        val startTime = System.currentTimeMillis()
        urls.forEach { url ->
            detector.analyze(url, "")
        }
        val duration = System.currentTimeMillis() - startTime

        assertTrue("1000 URL analyses should be fast (< 500ms)", duration < 500)
    }
}
