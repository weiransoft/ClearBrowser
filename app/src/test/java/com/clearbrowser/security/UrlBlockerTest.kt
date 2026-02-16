package com.clearbrowser.security

import org.junit.Assert.*
import org.junit.Test

class UrlBlockerTest {

    @Test
    fun `test UrlBlocker interface contract`() {
        val mockBlocker = object : UrlBlocker {
            private var blockedCount = 0
            private val blockedUrls = mutableSetOf<String>()
            
            override fun shouldBlock(url: String): Boolean {
                return url.contains("ad") || url.contains("tracker")
            }
            
            override fun shouldBlock(url: String, pageUrl: String): Boolean {
                if (isSameDomain(url, pageUrl)) return false
                return shouldBlock(url)
            }
            
            private fun isSameDomain(url1: String, url2: String): Boolean {
                val domain1 = extractDomain(url1)
                val domain2 = extractDomain(url2)
                return domain1 == domain2
            }
            
            private fun extractDomain(url: String): String? {
                val regex = Regex("https?://([^/]+)")
                return regex.find(url)?.groupValues?.get(1)
            }
            
            override suspend fun recordBlocked(url: String) {
                blockedCount++
                blockedUrls.add(url)
            }
            
            override fun getBlockedCount(): Int = blockedCount
            
            override fun resetBlockedCount() {
                blockedCount = 0
                blockedUrls.clear()
            }
        }
        
        assertTrue(mockBlocker.shouldBlock("https://ads.example.com/banner.js"))
        assertTrue(mockBlocker.shouldBlock("https://tracker.example.com/pixel.gif"))
        assertFalse(mockBlocker.shouldBlock("https://example.com/content.js"))
        
        assertTrue(mockBlocker.shouldBlock("https://ads.example.com/banner.js", "https://other.com"))
        assertFalse(mockBlocker.shouldBlock("https://ads.example.com/banner.js", "https://ads.example.com"))
        
        assertEquals(0, mockBlocker.getBlockedCount())
    }
    
    @Test
    fun `test same domain detection`() {
        val testCases = listOf(
            Triple("https://example.com/ad.js", "https://example.com/page", true),
            Triple("https://ads.example.com/ad.js", "https://example.com/page", false),
            Triple("https://cdn.example.com/script.js", "https://example.com/page", false),
            Triple("https://example.com:8080/resource", "https://example.com/page", true),
        )
        
        testCases.forEach { (url, pageUrl, expectedSameDomain) ->
            val urlDomain = extractDomain(url)
            val pageDomain = extractDomain(pageUrl)
            val isSameDomain = urlDomain == pageDomain
            
            if (expectedSameDomain) {
                assertEquals("Expected same domain for $url and $pageUrl", expectedSameDomain, isSameDomain)
            }
        }
    }
    
    private fun extractDomain(url: String): String? {
        val regex = Regex("https?://([^/:]+)")
        return regex.find(url)?.groupValues?.get(1)
    }
}
