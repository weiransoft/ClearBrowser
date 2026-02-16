package com.clearbrowser.util

import org.junit.Assert.*
import org.junit.Test

/**
 * Unit tests for UrlUtils.
 * 
 * Tests cover:
 * - URL parsing
 * - Domain extraction
 * - URL validation
 * - Edge cases
 */
class UrlUtilsExtendedTest {

    // ==================== Domain Extraction Tests ====================

    @Test
    fun testExtractDomain_ValidUrls() {
        val testCases = mapOf(
            "https://www.google.com/search" to "google.com",
            "https://mail.google.com/inbox" to "mail.google.com",
            "https://sub.domain.example.com/page" to "sub.domain.example.com",
            "https://example.com" to "example.com"
        )

        testCases.forEach { (url, expectedDomain) ->
            val domain = UrlUtils.extractDomain(url)
            assertEquals("Domain extraction for $url", expectedDomain, domain)
        }
    }

    @Test
    fun testExtractDomain_InvalidUrls() {
        val invalidUrls = listOf(
            "",
            "not-a-url",
            null
        )

        invalidUrls.forEach { url ->
            val domain = UrlUtils.extractDomain(url)
            assertNull("Invalid URL should return null: $url", domain)
        }
    }

    // ==================== Root Domain Extraction Tests ====================

    @Test
    fun testExtractRootDomain() {
        assertEquals("Should extract root domain", "google.com", 
            UrlUtils.extractRootDomain("https://mail.google.com"))
        assertEquals("Should handle simple domain", "example.com", 
            UrlUtils.extractRootDomain("https://example.com"))
    }

    // ==================== URL Hash Tests ====================

    @Test
    fun testHashUrl() {
        val url = "https://example.com/page"
        val hash = UrlUtils.hashUrl(url)
        
        assertNotNull("Hash should not be null", hash)
        assertEquals("Hash should be SHA-256 length (64 chars)", 64, hash.length)
        assertTrue("Hash should be hexadecimal", hash.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun testHashUrl_Consistency() {
        val url = "https://example.com/page"
        val hash1 = UrlUtils.hashUrl(url)
        val hash2 = UrlUtils.hashUrl(url)
        
        assertEquals("Same URL should produce same hash", hash1, hash2)
    }

    @Test
    fun testHashUrlShort() {
        val url = "https://example.com/page"
        val hash = UrlUtils.hashUrlShort(url)
        
        assertEquals("Short hash should be 16 characters", 16, hash.length)
    }

    // ==================== Same Domain Tests ====================

    @Test
    fun testIsSameDomain_True() {
        assertTrue("Should be same domain", 
            UrlUtils.isSameDomain("https://example.com/page1", "https://example.com/page2"))
        assertTrue("Should be same domain with www", 
            UrlUtils.isSameDomain("https://www.example.com/page1", "https://example.com/page2"))
    }

    @Test
    fun testIsSameDomain_False() {
        assertFalse("Should not be same domain", 
            UrlUtils.isSameDomain("https://example.com/page1", "https://other.com/page2"))
        assertFalse("Should not be same domain for subdomain", 
            UrlUtils.isSameDomain("https://mail.example.com/page1", "https://example.com/page2"))
    }

    // ==================== Same Root Domain Tests ====================

    @Test
    fun testIsSameRootDomain_True() {
        assertTrue("Should be same root domain", 
            UrlUtils.isSameRootDomain("https://mail.example.com/page1", "https://www.example.com/page2"))
        assertTrue("Should be same root domain", 
            UrlUtils.isSameRootDomain("https://a.example.com", "https://b.example.com"))
    }

    // ==================== Subdomain Tests ====================

    @Test
    fun testIsSubdomainOf_True() {
        assertTrue("mail.example.com is subdomain of example.com", 
            UrlUtils.isSubdomainOf("https://mail.example.com", "https://example.com"))
        assertTrue("a.b.example.com is subdomain of example.com", 
            UrlUtils.isSubdomainOf("https://a.b.example.com", "https://example.com"))
    }

    @Test
    fun testIsSubdomainOf_False() {
        assertFalse("example.com is not subdomain of other.com", 
            UrlUtils.isSubdomainOf("https://example.com", "https://other.com"))
        assertFalse("example.com is not subdomain of mail.example.com", 
            UrlUtils.isSubdomainOf("https://example.com", "https://mail.example.com"))
    }

    // ==================== URL Normalization Tests ====================

    @Test
    fun testNormalizeUrl() {
        assertEquals("Should add https://", "https://example.com", 
            UrlUtils.normalizeUrl("example.com"))
        assertEquals("Should remove trailing slash", "https://example.com", 
            UrlUtils.normalizeUrl("https://example.com/"))
        assertEquals("Should convert to lowercase", "https://example.com/page", 
            UrlUtils.normalizeUrl("HTTPS://EXAMPLE.COM/PAGE"))
    }

    // ==================== HTTP/HTTPS Tests ====================

    @Test
    fun testIsHttpUrl() {
        assertTrue("Should detect HTTP", UrlUtils.isHttpUrl("http://example.com"))
        assertFalse("Should not detect HTTP for HTTPS", UrlUtils.isHttpUrl("https://example.com"))
        assertFalse("Should not detect HTTP for null", UrlUtils.isHttpUrl(null))
    }

    @Test
    fun testIsHttpsUrl() {
        assertTrue("Should detect HTTPS", UrlUtils.isHttpsUrl("https://example.com"))
        assertFalse("Should not detect HTTPS for HTTP", UrlUtils.isHttpsUrl("http://example.com"))
        assertFalse("Should not detect HTTPS for null", UrlUtils.isHttpsUrl(null))
    }

    // ==================== IP Address Tests ====================

    @Test
    fun testIsIpAddress_True() {
        assertTrue("Should detect valid IP", UrlUtils.isIpAddress("192.168.1.1"))
        assertTrue("Should detect valid IP", UrlUtils.isIpAddress("10.0.0.1"))
        assertTrue("Should detect valid IP", UrlUtils.isIpAddress("255.255.255.255"))
    }

    @Test
    fun testIsIpAddress_False() {
        assertFalse("Should not detect invalid IP", UrlUtils.isIpAddress("256.1.1.1"))
        assertFalse("Should not detect domain as IP", UrlUtils.isIpAddress("example.com"))
        assertFalse("Should not detect null as IP", UrlUtils.isIpAddress(null))
    }

    // ==================== Local URL Tests ====================

    @Test
    fun testIsLocalUrl_True() {
        assertTrue("Should detect file://", UrlUtils.isLocalUrl("file:///path/to/file"))
        assertTrue("Should detect content://", UrlUtils.isLocalUrl("content://provider/path"))
        assertTrue("Should detect about:", UrlUtils.isLocalUrl("about:blank"))
        assertTrue("Should detect localhost", UrlUtils.isLocalUrl("http://localhost:8080"))
        assertTrue("Should detect 127.0.0.1", UrlUtils.isLocalUrl("http://127.0.0.1/app"))
    }

    @Test
    fun testIsLocalUrl_False() {
        assertFalse("Should not detect remote URL as local", UrlUtils.isLocalUrl("https://example.com"))
        assertFalse("Should not detect null as local", UrlUtils.isLocalUrl(null))
    }

    // ==================== Data URL Tests ====================

    @Test
    fun testIsDataUrl() {
        assertTrue("Should detect data URL", UrlUtils.isDataUrl("data:text/html,<h1>Hello</h1>"))
        assertFalse("Should not detect regular URL as data URL", UrlUtils.isDataUrl("https://example.com"))
        assertFalse("Should not detect null as data URL", UrlUtils.isDataUrl(null))
    }

    // ==================== JavaScript URL Tests ====================

    @Test
    fun testIsJavascriptUrl() {
        assertTrue("Should detect javascript URL", UrlUtils.isJavascriptUrl("javascript:alert(1)"))
        assertFalse("Should not detect regular URL as javascript URL", UrlUtils.isJavascriptUrl("https://example.com"))
        assertFalse("Should not detect null as javascript URL", UrlUtils.isJavascriptUrl(null))
    }

    // ==================== URL Path Tests ====================

    @Test
    fun testGetUrlPath() {
        assertEquals("Should extract path", "/search", 
            UrlUtils.getUrlPath("https://google.com/search?q=test"))
        assertEquals("Should return root for no path", "/", 
            UrlUtils.getUrlPath("https://example.com"))
        assertEquals("Should handle complex path", "/a/b/c", 
            UrlUtils.getUrlPath("https://example.com/a/b/c?d=e"))
    }

    // ==================== URL Query Tests ====================

    @Test
    fun testGetUrlQuery() {
        val url = "https://example.com/page?a=1&b=2&c=3"
        val params = UrlUtils.getUrlQuery(url)
        
        assertEquals("Should have 3 parameters", 3, params.size)
        assertEquals("Parameter a should be 1", "1", params["a"])
        assertEquals("Parameter b should be 2", "2", params["b"])
        assertEquals("Parameter c should be 3", "3", params["c"])
    }

    @Test
    fun testGetUrlQuery_EmptyQuery() {
        val url = "https://example.com/page"
        val params = UrlUtils.getUrlQuery(url)
        
        assertTrue("Should have no parameters", params.isEmpty())
    }

    // ==================== Build URL Tests ====================

    @Test
    fun testBuildUrl() {
        val baseUrl = "https://example.com/api"
        val params = mapOf("id" to "123", "name" to "test")
        val result = UrlUtils.buildUrl(baseUrl, params)
        
        assertTrue("Should contain base URL", result.startsWith("https://example.com/api?"))
        assertTrue("Should contain id parameter", result.contains("id=123"))
        assertTrue("Should contain name parameter", result.contains("name=test"))
    }

    @Test
    fun testBuildUrl_EmptyParams() {
        val baseUrl = "https://example.com/api"
        val result = UrlUtils.buildUrl(baseUrl, emptyMap())
        
        assertEquals("Should return base URL unchanged", baseUrl, result)
    }

    // ==================== TLD Tests ====================

    @Test
    fun testGetTld() {
        assertEquals("Should extract .com", "com", UrlUtils.getTld("https://example.com"))
        assertEquals("Should extract .org", "org", UrlUtils.getTld("https://example.org"))
        assertNull("Should return null for invalid URL", UrlUtils.getTld("not-a-url"))
    }

    // ==================== Chinese Domain Tests ====================

    @Test
    fun testIsChineseDomain_True() {
        assertTrue("Should detect .cn domain", UrlUtils.isChineseDomain("https://example.cn"))
        assertTrue("Should detect baidu.com", UrlUtils.isChineseDomain("https://baidu.com"))
        assertTrue("Should detect taobao.com", UrlUtils.isChineseDomain("https://taobao.com"))
    }

    @Test
    fun testIsChineseDomain_False() {
        assertFalse("Should not detect non-Chinese domain", UrlUtils.isChineseDomain("https://google.com"))
        assertFalse("Should not detect null", UrlUtils.isChineseDomain(null))
    }

    // ==================== International Domain Tests ====================

    @Test
    fun testIsInternationalDomain_True() {
        assertTrue("Should detect github.com", UrlUtils.isInternationalDomain("https://github.com"))
        assertTrue("Should detect google.com", UrlUtils.isInternationalDomain("https://google.com"))
    }

    @Test
    fun testIsInternationalDomain_False() {
        assertFalse("Should not detect unknown domain", UrlUtils.isInternationalDomain("https://unknown-local-domain.xyz"))
    }

    // ==================== URL Classification Tests ====================

    @Test
    fun testClassifyUrl_Local() {
        assertEquals("Should classify as LOCAL", UrlUtils.UrlClassification.LOCAL, 
            UrlUtils.classifyUrl("file:///path/to/file"))
        assertEquals("Should classify as LOCAL", UrlUtils.UrlClassification.LOCAL, 
            UrlUtils.classifyUrl("about:blank"))
    }

    @Test
    fun testClassifyUrl_Script() {
        assertEquals("Should classify as SCRIPT", UrlUtils.UrlClassification.SCRIPT, 
            UrlUtils.classifyUrl("javascript:alert(1)"))
    }

    @Test
    fun testClassifyUrl_Data() {
        assertEquals("Should classify as DATA", UrlUtils.UrlClassification.DATA, 
            UrlUtils.classifyUrl("data:text/html,<h1>Hello</h1>"))
    }

    @Test
    fun testClassifyUrl_Ad() {
        assertEquals("Should classify as AD", UrlUtils.UrlClassification.AD, 
            UrlUtils.classifyUrl("https://doubleclick.net/ads.js"))
    }

    @Test
    fun testClassifyUrl_Tracker() {
        assertEquals("Should classify as TRACKER", UrlUtils.UrlClassification.TRACKER, 
            UrlUtils.classifyUrl("https://example.com/analytics.js"))
    }

    @Test
    fun testClassifyUrl_Image() {
        assertEquals("Should classify as IMAGE", UrlUtils.UrlClassification.IMAGE, 
            UrlUtils.classifyUrl("https://example.com/image.png"))
    }

    @Test
    fun testClassifyUrl_Video() {
        assertEquals("Should classify as VIDEO", UrlUtils.UrlClassification.VIDEO, 
            UrlUtils.classifyUrl("https://example.com/video.mp4"))
    }

    @Test
    fun testClassifyUrl_Content() {
        assertEquals("Should classify as CONTENT", UrlUtils.UrlClassification.CONTENT, 
            UrlUtils.classifyUrl("https://example.com/page"))
    }

    @Test
    fun testClassifyUrl_Unknown() {
        assertEquals("Should classify as UNKNOWN for null", UrlUtils.UrlClassification.UNKNOWN, 
            UrlUtils.classifyUrl(null))
        assertEquals("Should classify as UNKNOWN for empty", UrlUtils.UrlClassification.UNKNOWN, 
            UrlUtils.classifyUrl(""))
    }

    // ==================== Edge Case Tests ====================

    @Test
    fun testHandleNullInput() {
        assertNull("Should handle null URL for domain extraction", 
            UrlUtils.extractDomain(null))
        assertFalse("Should handle null URL for HTTP check", 
            UrlUtils.isHttpUrl(null))
        assertFalse("Should handle null URL for HTTPS check", 
            UrlUtils.isHttpsUrl(null))
    }

    @Test
    fun testHandleEmptyInput() {
        assertNull("Should handle empty URL for domain extraction", 
            UrlUtils.extractDomain(""))
    }

    @Test
    fun testHandleVeryLongUrl() {
        val longUrl = "https://example.com/" + "a".repeat(10000)
        
        val domain = UrlUtils.extractDomain(longUrl)
        assertEquals("Should extract domain from long URL", "example.com", domain)
    }

    // ==================== Performance Tests ====================

    @Test
    fun testPerformance_ManyUrlExtractions() {
        val urls = (1..1000).map { i -> 
            "https://domain$i.example$i.com/page$i?param=$i"
        }

        val startTime = System.currentTimeMillis()
        urls.forEach { url ->
            UrlUtils.extractDomain(url)
        }
        val duration = System.currentTimeMillis() - startTime

        assertTrue("1000 domain extractions should be fast (< 100ms)", duration < 100)
    }
}
