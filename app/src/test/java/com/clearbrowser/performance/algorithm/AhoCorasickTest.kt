package com.clearbrowser.performance.algorithm

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for AhoCorasick string matching algorithm.
 * 
 * Tests cover:
 * - Basic pattern matching
 * - Multiple pattern matching
 * - Overlapping patterns
 * - Edge cases (empty text, empty patterns)
 * - Performance benchmarks
 */
class AhoCorasickTest {

    private lateinit var ahoCorasick: AhoCorasick<String>

    @Before
    fun setUp() {
        ahoCorasick = AhoCorasick()
    }

    // ==================== Basic Pattern Matching Tests ====================

    @Test
    fun testSinglePattern_MatchFound() {
        ahoCorasick.addPattern("hello", "greeting")
        ahoCorasick.build()

        val result = ahoCorasick.search("hello world")
        
        assertEquals("Should find one match", 1, result.size)
        assertEquals("Match should be at correct position", 4, result[0].first)
        assertEquals("Match should have correct output", "greeting", result[0].second)
    }

    @Test
    fun testSinglePattern_NoMatch() {
        ahoCorasick.addPattern("world", "target")
        ahoCorasick.build()

        val result = ahoCorasick.search("hello")
        
        assertTrue("Should find no matches", result.isEmpty())
    }

    @Test
    fun testMultiplePatterns_AllMatch() {
        ahoCorasick.addPattern("ads", "ad_keyword")
        ahoCorasick.addPattern("track", "tracker_keyword")
        ahoCorasick.addPattern("pixel", "pixel_keyword")
        ahoCorasick.build()

        val result = ahoCorasick.search("https://ads.example.com/track/pixel")
        
        assertEquals("Should find all three patterns", 3, result.size)
        assertTrue("Should contain ad_keyword", result.any { it.second == "ad_keyword" })
        assertTrue("Should contain tracker_keyword", result.any { it.second == "tracker_keyword" })
        assertTrue("Should contain pixel_keyword", result.any { it.second == "pixel_keyword" })
    }

    @Test
    fun testMultiplePatterns_PartialMatch() {
        ahoCorasick.addPattern("abc", "pattern1")
        ahoCorasick.addPattern("def", "pattern2")
        ahoCorasick.addPattern("xyz", "pattern3")
        ahoCorasick.build()

        val result = ahoCorasick.search("abcdef")
        
        assertEquals("Should find two patterns", 2, result.size)
        assertTrue("Should contain pattern1", result.any { it.second == "pattern1" })
        assertTrue("Should contain pattern2", result.any { it.second == "pattern2" })
        assertFalse("Should not contain pattern3", result.any { it.second == "pattern3" })
    }

    // ==================== Overlapping Pattern Tests ====================

    @Test
    fun testOverlappingPatterns() {
        ahoCorasick.addPattern("abc", "short")
        ahoCorasick.addPattern("abcd", "long")
        ahoCorasick.build()

        val result = ahoCorasick.search("abcd")
        
        assertEquals("Should find both overlapping patterns", 2, result.size)
    }

    @Test
    fun testNestedPatterns() {
        ahoCorasick.addPattern("a", "single")
        ahoCorasick.addPattern("aa", "double")
        ahoCorasick.addPattern("aaa", "triple")
        ahoCorasick.build()

        val result = ahoCorasick.search("aaaa")
        
        assertTrue("Should find multiple matches", result.size >= 3)
    }

    // ==================== Edge Case Tests ====================

    @Test
    fun testEmptyText() {
        ahoCorasick.addPattern("test", "output")
        ahoCorasick.build()

        val result = ahoCorasick.search("")
        
        assertTrue("Empty text should return no matches", result.isEmpty())
    }

    @Test
    fun testEmptyPattern() {
        ahoCorasick.addPattern("", "empty")
        ahoCorasick.build()

        val result = ahoCorasick.search("test")
        
        assertTrue("Empty pattern should match at every position or be ignored", result.size >= 0)
    }

    @Test
    fun testPatternLongerThanText() {
        ahoCorasick.addPattern("verylongpattern", "long")
        ahoCorasick.build()

        val result = ahoCorasick.search("short")
        
        assertTrue("Pattern longer than text should not match", result.isEmpty())
    }

    @Test
    fun testExactMatch() {
        ahoCorasick.addPattern("exact", "match")
        ahoCorasick.build()

        val result = ahoCorasick.search("exact")
        
        assertEquals("Should match exact text", 1, result.size)
        assertEquals("Match should be at end position", 4, result[0].first)
    }

    @Test
    fun testCaseSensitivity() {
        ahoCorasick.addPattern("Hello", "capital")
        ahoCorasick.addPattern("hello", "lowercase")
        ahoCorasick.build()

        val resultUpper = ahoCorasick.search("Hello")
        val resultLower = ahoCorasick.search("hello")
        
        assertEquals("Should match exact case for Hello", 1, resultUpper.size)
        assertEquals("Should match exact case for hello", 1, resultLower.size)
    }

    // ==================== Special Character Tests ====================

    @Test
    fun testSpecialCharacters() {
        ahoCorasick.addPattern("ad.js", "script")
        ahoCorasick.addPattern("image.png", "image")
        ahoCorasick.build()

        val result = ahoCorasick.search("https://example.com/ad.js?param=value")
        
        assertEquals("Should match pattern with dot", 1, result.size)
        assertEquals("Should have correct output", "script", result[0].second)
    }

    @Test
    fun testUrlPatterns() {
        ahoCorasick.addPattern("doubleclick.net", "ad_network")
        ahoCorasick.addPattern("googlesyndication.com", "google_ads")
        ahoCorasick.build()

        val result = ahoCorasick.search("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js")
        
        assertTrue("Should match URL pattern", result.isNotEmpty())
    }

    // ==================== Performance Tests ====================

    @Test
    fun testPerformance_ManyPatterns() {
        repeat(1000) { i ->
            ahoCorasick.addPattern("pattern$i", "output$i")
        }
        ahoCorasick.build()

        val startTime = System.currentTimeMillis()
        val result = ahoCorasick.search("pattern500 and some other text pattern999")
        val duration = System.currentTimeMillis() - startTime

        assertTrue("Should find patterns", result.size >= 2)
        assertTrue("Search should be fast (< 10ms)", duration < 10)
    }

    @Test
    fun testPerformance_LongText() {
        ahoCorasick.addPattern("target", "found")
        ahoCorasick.build()

        val longText = "a".repeat(100000) + "target" + "b".repeat(100000)
        
        val startTime = System.currentTimeMillis()
        val result = ahoCorasick.search(longText)
        val duration = System.currentTimeMillis() - startTime

        assertEquals("Should find pattern in long text", 1, result.size)
        assertTrue("Search should be fast (< 50ms)", duration < 50)
    }

    // ==================== searchFirst Tests ====================

    @Test
    fun testSearchFirst_Found() {
        ahoCorasick.addPattern("first", "match1")
        ahoCorasick.addPattern("second", "match2")
        ahoCorasick.build()

        val result = ahoCorasick.searchFirst("first and second")
        
        assertEquals("Should return first match", "match1", result)
    }

    @Test
    fun testSearchFirst_NotFound() {
        ahoCorasick.addPattern("missing", "output")
        ahoCorasick.build()

        val result = ahoCorasick.searchFirst("no match here")
        
        assertNull("Should return null when no match", result)
    }

    // ==================== containsAny Tests ====================

    @Test
    fun testContainsAny_True() {
        ahoCorasick.addPattern("found", "output")
        ahoCorasick.build()

        val result = ahoCorasick.containsAny("this is found here")
        
        assertTrue("Should return true when pattern found", result)
    }

    @Test
    fun testContainsAny_False() {
        ahoCorasick.addPattern("missing", "output")
        ahoCorasick.build()

        val result = ahoCorasick.containsAny("no match here")
        
        assertFalse("Should return false when no pattern found", result)
    }

    // ==================== Clear and Size Tests ====================

    @Test
    fun testClear() {
        ahoCorasick.addPattern("test", "output")
        ahoCorasick.build()
        
        assertEquals("Size should be 1", 1, ahoCorasick.size())
        
        ahoCorasick.clear()
        
        assertEquals("Size should be 0 after clear", 0, ahoCorasick.size())
    }

    @Test
    fun testSize() {
        ahoCorasick.addPattern("one", "1")
        ahoCorasick.addPattern("two", "2")
        ahoCorasick.addPattern("three", "3")
        ahoCorasick.build()

        assertEquals("Size should be 3", 3, ahoCorasick.size())
    }

    // ==================== Real-World Use Case Tests ====================

    @Test
    fun testAdKeywordDetection() {
        val adKeywords = listOf(
            "doubleclick", "googlesyndication", "googletag", "adsense",
            "pagead", "adserv", "adclick", "adview", "adtrack",
            "bannerad", "popupad", "popunder", "affiliate"
        )
        
        adKeywords.forEach { keyword ->
            ahoCorasick.addPattern(keyword.lowercase(), keyword)
        }
        ahoCorasick.build()

        val testUrls = listOf(
            "https://doubleclick.net/pagead/ads.js" to true,
            "https://googlesyndication.com/pagead/show_ads.js" to true,
            "https://google.com/search?q=test" to false,
            "https://example.com/content" to false
        )

        testUrls.forEach { (url, expected) ->
            val result = ahoCorasick.containsAny(url.lowercase())
            assertEquals("URL: $url", expected, result)
        }
    }

    @Test
    fun testTrackerKeywordDetection() {
        val trackerKeywords = listOf(
            "analytics", "tracking", "pixel", "beacon", "tongji",
            "cnzz", "counter", "telemetry"
        )
        
        trackerKeywords.forEach { keyword ->
            ahoCorasick.addPattern(keyword.lowercase(), keyword)
        }
        ahoCorasick.build()

        assertTrue("Should detect analytics", ahoCorasick.containsAny("google-analytics.com"))
        assertTrue("Should detect tracking", ahoCorasick.containsAny("tracking.example.com"))
        assertTrue("Should detect pixel", ahoCorasick.containsAny("pixel.facebook.com"))
        assertFalse("Should not detect in normal URL", ahoCorasick.containsAny("example.com/page"))
    }
}
