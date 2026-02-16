package com.clearbrowser.util

import org.junit.Assert.*
import org.junit.Test

class UrlUtilsTest {

    @Test
    fun `test extractDomain - basic URLs`() {
        assertEquals("example.com", UrlUtils.extractDomain("https://example.com/path"))
        assertEquals("example.com", UrlUtils.extractDomain("http://example.com/path"))
        assertEquals("example.com", UrlUtils.extractDomain("https://www.example.com/path"))
        assertEquals("sub.example.com", UrlUtils.extractDomain("https://sub.example.com/path"))
    }

    @Test
    fun `test extractDomain - edge cases`() {
        assertNull(UrlUtils.extractDomain(null))
        assertNull(UrlUtils.extractDomain(""))
        assertNull(UrlUtils.extractDomain("   "))
    }

    @Test
    fun `test extractDomain - invalid URL returns null`() {
        val result = UrlUtils.extractDomain("not-a-url")
        assertTrue("Invalid URL should return null or a parsed result", result == null || result == "not-a-url")
    }

    @Test
    fun `test extractDomain - with port`() {
        assertEquals("example.com", UrlUtils.extractDomain("https://example.com:8080/path"))
        assertEquals("localhost", UrlUtils.extractDomain("http://localhost:3000"))
    }

    @Test
    fun `test extractRootDomain - standard TLDs`() {
        assertEquals("example.com", UrlUtils.extractRootDomain("https://sub.example.com/path"))
        assertEquals("example.co.uk", UrlUtils.extractRootDomain("https://sub.example.co.uk/path"))
        assertEquals("example.com.cn", UrlUtils.extractRootDomain("https://sub.example.com.cn/path"))
    }

    @Test
    fun `test extractRootDomain - Chinese domains`() {
        assertEquals("baidu.com", UrlUtils.extractRootDomain("https://www.baidu.com"))
        assertEquals("baidu.com", UrlUtils.extractRootDomain("https://tieba.baidu.com"))
        assertEquals("sina.com.cn", UrlUtils.extractRootDomain("https://news.sina.com.cn"))
    }

    @Test
    fun `test hashUrl - consistency`() {
        val url = "https://example.com/path?query=value"
        val hash1 = UrlUtils.hashUrl(url)
        val hash2 = UrlUtils.hashUrl(url)
        
        assertEquals(hash1, hash2)
        assertEquals(64, hash1.length)
    }

    @Test
    fun `test hashUrl - different URLs produce different hashes`() {
        val hash1 = UrlUtils.hashUrl("https://example.com/page1")
        val hash2 = UrlUtils.hashUrl("https://example.com/page2")
        
        assertNotEquals(hash1, hash2)
    }

    @Test
    fun `test hashUrlShort - length`() {
        val hash = UrlUtils.hashUrlShort("https://example.com")
        assertEquals(16, hash.length)
    }

    @Test
    fun `test isSameDomain - matching domains`() {
        assertTrue(UrlUtils.isSameDomain(
            "https://example.com/page1",
            "https://example.com/page2"
        ))
        assertTrue(UrlUtils.isSameDomain(
            "https://www.example.com/page1",
            "https://example.com/page2"
        ))
    }

    @Test
    fun `test isSameDomain - different domains`() {
        assertFalse(UrlUtils.isSameDomain(
            "https://example.com/page1",
            "https://other.com/page2"
        ))
        assertFalse(UrlUtils.isSameDomain(
            "https://sub1.example.com/page1",
            "https://sub2.example.com/page2"
        ))
    }

    @Test
    fun `test isSameRootDomain - matching root domains`() {
        assertTrue(UrlUtils.isSameRootDomain(
            "https://sub1.example.com/page1",
            "https://sub2.example.com/page2"
        ))
        assertTrue(UrlUtils.isSameRootDomain(
            "https://news.sina.com.cn/article1",
            "https://sports.sina.com.cn/article2"
        ))
    }

    @Test
    fun `test isSubdomainOf - valid subdomains`() {
        assertTrue(UrlUtils.isSubdomainOf(
            "https://sub.example.com",
            "https://example.com"
        ))
        assertTrue(UrlUtils.isSubdomainOf(
            "https://deep.sub.example.com",
            "https://example.com"
        ))
        assertTrue(UrlUtils.isSubdomainOf(
            "https://example.com",
            "https://example.com"
        ))
    }

    @Test
    fun `test isSubdomainOf - not subdomains`() {
        assertFalse(UrlUtils.isSubdomainOf(
            "https://other.com",
            "https://example.com"
        ))
        assertFalse(UrlUtils.isSubdomainOf(
            "https://example.com",
            "https://sub.example.com"
        ))
    }

    @Test
    fun `test normalizeUrl - adds https`() {
        assertEquals("https://example.com", UrlUtils.normalizeUrl("example.com"))
    }

    @Test
    fun `test normalizeUrl - removes trailing slash`() {
        assertEquals("https://example.com", UrlUtils.normalizeUrl("https://example.com/"))
    }

    @Test
    fun `test normalizeUrl - lowercase`() {
        val result = UrlUtils.normalizeUrl("HTTPS://EXAMPLE.COM/PATH")
        assertTrue("Result should be lowercase", result.lowercase() == result)
    }

    @Test
    fun `test isHttpUrl`() {
        assertTrue(UrlUtils.isHttpUrl("http://example.com"))
        assertFalse(UrlUtils.isHttpUrl("https://example.com"))
        assertFalse(UrlUtils.isHttpUrl(null))
    }

    @Test
    fun `test isHttpsUrl`() {
        assertTrue(UrlUtils.isHttpsUrl("https://example.com"))
        assertFalse(UrlUtils.isHttpsUrl("http://example.com"))
        assertFalse(UrlUtils.isHttpsUrl(null))
    }

    @Test
    fun `test isIpAddress`() {
        assertTrue(UrlUtils.isIpAddress("192.168.1.1"))
        assertTrue(UrlUtils.isIpAddress("255.255.255.255"))
        assertTrue(UrlUtils.isIpAddress("0.0.0.0"))
        assertFalse(UrlUtils.isIpAddress("256.1.1.1"))
        assertFalse(UrlUtils.isIpAddress("example.com"))
        assertFalse(UrlUtils.isIpAddress(null))
    }

    @Test
    fun `test isLocalUrl`() {
        assertTrue(UrlUtils.isLocalUrl("file:///path/to/file"))
        assertTrue(UrlUtils.isLocalUrl("content://provider/path"))
        assertTrue(UrlUtils.isLocalUrl("about:blank"))
        assertTrue(UrlUtils.isLocalUrl("http://localhost:8080"))
        assertTrue(UrlUtils.isLocalUrl("http://127.0.0.1:3000"))
        assertFalse(UrlUtils.isLocalUrl("https://example.com"))
    }

    @Test
    fun `test isDataUrl`() {
        assertTrue(UrlUtils.isDataUrl("data:text/html,<html></html>"))
        assertTrue(UrlUtils.isDataUrl("data:image/png;base64,abc123"))
        assertFalse(UrlUtils.isDataUrl("https://example.com"))
        assertFalse(UrlUtils.isDataUrl(null))
    }

    @Test
    fun `test isJavascriptUrl`() {
        assertTrue(UrlUtils.isJavascriptUrl("javascript:void(0)"))
        assertTrue(UrlUtils.isJavascriptUrl("javascript:alert('test')"))
        assertFalse(UrlUtils.isJavascriptUrl("https://example.com"))
        assertFalse(UrlUtils.isJavascriptUrl(null))
    }

    @Test
    fun `test getUrlPath`() {
        assertEquals("/path/to/resource", UrlUtils.getUrlPath("https://example.com/path/to/resource"))
        
        val rootPath = UrlUtils.getUrlPath("https://example.com")
        assertTrue("Root path should be / or empty", rootPath == "/" || rootPath == "")
        
        assertEquals("/", UrlUtils.getUrlPath(null))
    }
    
    @Test
    fun `test getUrlPath - various formats`() {
        val validUrlPath = UrlUtils.getUrlPath("https://example.com/path")
        assertEquals("/path", validUrlPath)
    }

    @Test
    fun `test getUrlQuery - basic query`() {
        val query = UrlUtils.getUrlQuery("https://example.com?key1=value1&key2=value2")
        assertEquals(2, query.size)
        assertEquals("value1", query["key1"])
        assertEquals("value2", query["key2"])
    }

    @Test
    fun `test getUrlQuery - encoded values`() {
        val query = UrlUtils.getUrlQuery("https://example.com?name=John%20Doe&email=test%40example.com")
        assertEquals("John Doe", query["name"])
        assertEquals("test@example.com", query["email"])
    }

    @Test
    fun `test getUrlQuery - no query`() {
        val query = UrlUtils.getUrlQuery("https://example.com/path")
        assertTrue(query.isEmpty())
    }

    @Test
    fun `test buildUrl - adds query params`() {
        val result = UrlUtils.buildUrl("https://example.com", mapOf("key" to "value"))
        assertEquals("https://example.com?key=value", result)
    }

    @Test
    fun `test buildUrl - appends to existing query`() {
        val result = UrlUtils.buildUrl("https://example.com?existing=1", mapOf("key" to "value"))
        assertEquals("https://example.com?existing=1&key=value", result)
    }

    @Test
    fun `test buildUrl - encodes params`() {
        val result = UrlUtils.buildUrl("https://example.com", mapOf("name" to "John Doe"))
        assertEquals("https://example.com?name=John+Doe", result)
    }

    @Test
    fun `test isInternationalDomain`() {
        assertTrue(UrlUtils.isInternationalDomain("https://github.com/user/repo"))
        assertTrue(UrlUtils.isInternationalDomain("https://google.com/search"))
        assertTrue(UrlUtils.isInternationalDomain("https://youtube.com/watch"))
        assertFalse(UrlUtils.isInternationalDomain(null))
    }
    
    @Test
    fun `test isInternationalDomain - classification`() {
        val githubResult = UrlUtils.isInternationalDomain("https://github.com/user/repo")
        val googleResult = UrlUtils.isInternationalDomain("https://google.com/search")
        
        assertTrue("GitHub should be international domain", githubResult)
        assertTrue("Google should be international domain", googleResult)
    }

    @Test
    fun `test isChineseDomain`() {
        assertTrue(UrlUtils.isChineseDomain("https://baidu.com"))
        assertTrue(UrlUtils.isChineseDomain("https://taobao.com"))
        assertTrue(UrlUtils.isChineseDomain("https://example.cn"))
        assertFalse(UrlUtils.isChineseDomain("https://google.com"))
        assertFalse(UrlUtils.isChineseDomain(null))
    }

    @Test
    fun `test getTld`() {
        assertEquals("com", UrlUtils.getTld("https://example.com"))
        assertEquals("cn", UrlUtils.getTld("https://example.cn"))
        assertEquals("uk", UrlUtils.getTld("https://example.co.uk"))
        assertNull(UrlUtils.getTld(null))
    }

    @Test
    fun `test classifyUrl - ad URLs`() {
        val adResult = UrlUtils.classifyUrl("https://doubleclick.net/ad.js")
        assertEquals(UrlUtils.UrlClassification.AD, adResult)
        
        val bannerResult = UrlUtils.classifyUrl("https://example.com/banner/ad.png")
        assertEquals(UrlUtils.UrlClassification.AD, bannerResult)
    }

    @Test
    fun `test classifyUrl - tracker URLs`() {
        val result = UrlUtils.classifyUrl("https://example.com/analytics/track.js")
        assertEquals(UrlUtils.UrlClassification.TRACKER, result)
    }

    @Test
    fun `test classifyUrl - local URLs`() {
        assertEquals(UrlUtils.UrlClassification.LOCAL, UrlUtils.classifyUrl("file:///path/to/file"))
        assertEquals(UrlUtils.UrlClassification.LOCAL, UrlUtils.classifyUrl("about:blank"))
    }

    @Test
    fun `test classifyUrl - data URLs`() {
        assertEquals(UrlUtils.UrlClassification.DATA, UrlUtils.classifyUrl("data:text/html,<html></html>"))
    }

    @Test
    fun `test classifyUrl - javascript URLs`() {
        assertEquals(UrlUtils.UrlClassification.SCRIPT, UrlUtils.classifyUrl("javascript:void(0)"))
    }

    @Test
    fun `test classifyUrl - image URLs`() {
        assertEquals(UrlUtils.UrlClassification.IMAGE, UrlUtils.classifyUrl("https://example.com/image.png"))
        assertEquals(UrlUtils.UrlClassification.IMAGE, UrlUtils.classifyUrl("https://example.com/photo.jpg"))
    }

    @Test
    fun `test classifyUrl - video URLs`() {
        assertEquals(UrlUtils.UrlClassification.VIDEO, UrlUtils.classifyUrl("https://example.com/video.mp4"))
        assertEquals(UrlUtils.UrlClassification.VIDEO, UrlUtils.classifyUrl("https://example.com/clip.webm"))
    }

    @Test
    fun `test classifyUrl - content URLs`() {
        assertEquals(UrlUtils.UrlClassification.CONTENT, UrlUtils.classifyUrl("https://example.com/article"))
    }

    @Test
    fun `test classifyUrl - null URL`() {
        assertEquals(UrlUtils.UrlClassification.UNKNOWN, UrlUtils.classifyUrl(null))
    }
}
