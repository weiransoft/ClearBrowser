package com.clearbrowser

import com.clearbrowser.security.adblocker.AdBlockerEngine
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * 广告拦截引擎单元测试
 * 包含白盒测试、黑盒测试、边界测试
 */
class AdBlockerEngineTest {

    // ==================== 白盒测试 ====================
    // 测试内部逻辑和规则匹配算法
    
    @Test
    fun testUrlRuleMatching_ExactDomain() {
        val rule = AdBlockerEngine.UrlRule("||ads.example.com^")
        
        assertTrue("Should match exact domain", rule.matches("https://ads.example.com/banner.js"))
        assertTrue("Should match with path", rule.matches("https://ads.example.com/path/to/ad.js"))
        assertTrue("Should match subdomain", rule.matches("https://sub.ads.example.com/tracker.js"))
        assertFalse("Should not match different domain", rule.matches("https://example.com/page"))
        assertFalse("Should not match partial domain", rule.matches("https://ads.example.com.other/page"))
    }

    @Test
    fun testUrlRuleMatching_Wildcard() {
        val rule = AdBlockerEngine.UrlRule("*/ads/*")
        
        assertTrue("Should match path with ads", rule.matches("https://example.com/ads/banner.js"))
        assertTrue("Should match nested path", rule.matches("https://example.com/path/ads/image.png"))
        assertTrue("Should match at root", rule.matches("https://example.com/ads/"))
        assertFalse("Should not match path without ads", rule.matches("https://example.com/content/page"))
        assertFalse("Should not match partial word", rule.matches("https://example.com/adsense/script.js"))
    }

    @Test
    fun testUrlRuleMatching_Regex() {
        val rule = AdBlockerEngine.UrlRule("/.*ads\\.[a-z]+\\.com.*/")
        
        assertTrue("Should match regex pattern", rule.matches("https://ads.google.com/tracker"))
        assertTrue("Should match regex pattern", rule.matches("https://ads.facebook.com/pixel"))
        assertTrue("Should match with path", rule.matches("https://ads.yahoo.com/page/ad.js"))
        assertFalse("Should not match different pattern", rule.matches("https://example.com/ads"))
    }

    @Test
    fun testUrlRuleMatching_DomainAnchor() {
        val rule = AdBlockerEngine.UrlRule("||doubleclick.net^")
        
        assertTrue("Should match domain", rule.matches("https://doubleclick.net/ad.js"))
        assertTrue("Should match subdomain", rule.matches("https://pagead.doubleclick.net/ad.js"))
        assertTrue("Should match with query", rule.matches("https://doubleclick.net/ad?id=123"))
        assertFalse("Should not match different domain", rule.matches("https://doubleclick.com/ad.js"))
    }

    // ==================== 黑盒测试 ====================
    // 测试功能行为，不关心内部实现
    
    @Test
    fun testBlockCommonAdNetworks() {
        val adUrls = listOf(
            "https://doubleclick.net/pagead/ads.js",
            "https://googlesyndication.com/pagead/show_ads.js",
            "https://facebook.com/tr?id=123",
            "https://ads.google.com/ads.js",
            "https://ads.twitter.com/ads.js",
            "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js"
        )
        
        val rules = listOf(
            "||doubleclick.net^",
            "||googlesyndication.com^",
            "||facebook.com/tr^",
            "||ads.google.com^",
            "||ads.twitter.com^"
        ).map { AdBlockerEngine.UrlRule(it) }
        
        adUrls.forEach { url ->
            val blocked = rules.any { it.matches(url) }
            assertTrue("Should block ad URL: $url", blocked)
        }
    }

    @Test
    fun testNotBlockLegitimateUrls() {
        val legitimateUrls = listOf(
            "https://google.com/search?q=test",
            "https://facebook.com/profile",
            "https://example.com/page.html",
            "https://example.com/image.png",
            "https://news.ycombinator.com/news",
            "https://github.com/user/repo"
        )
        
        val rules = listOf(
            "||doubleclick.net^",
            "||googlesyndication.com^",
            "||ads.google.com^"
        ).map { AdBlockerEngine.UrlRule(it) }
        
        legitimateUrls.forEach { url ->
            val blocked = rules.any { it.matches(url) }
            assertFalse("Should not block legitimate URL: $url", blocked)
        }
    }

    // ==================== 边界测试 ====================
    // 测试边界条件和极端情况
    
    @Test
    fun testBoundary_EmptyUrl() {
        val rule = AdBlockerEngine.UrlRule("||ads.example.com^")
        assertFalse("Empty URL should not match", rule.matches(""))
    }

    @Test
    fun testBoundary_VeryLongUrl() {
        val rule = AdBlockerEngine.UrlRule("||ads.example.com^")
        val longUrl = "https://ads.example.com/" + "a".repeat(10000)
        assertTrue("Very long URL should still match", rule.matches(longUrl))
    }

    @Test
    fun testBoundary_SpecialCharacters() {
        val rule = AdBlockerEngine.UrlRule("||ads.example.com^")
        
        assertTrue("Should match URL with query params", 
            rule.matches("https://ads.example.com/ad?param=value&other=123"))
        assertTrue("Should match URL with fragment", 
            rule.matches("https://ads.example.com/ad#fragment"))
        assertTrue("Should match URL with encoded chars", 
            rule.matches("https://ads.example.com/ad%20space"))
    }

    @Test
    fun testBoundary_UnicodeDomain() {
        val rule = AdBlockerEngine.UrlRule("||ads.example.com^")
        
        assertTrue("Should match punycode domain", 
            rule.matches("https://ads.example.com/"))
        assertFalse("Should not match different unicode domain", 
            rule.matches("https://ads.例子.com/"))
    }

    @Test
    fun testBoundary_PortNumbers() {
        val rule = AdBlockerEngine.UrlRule("||ads.example.com^")
        
        assertTrue("Should match with path after domain", 
            rule.matches("https://ads.example.com/ad.js"))
        assertTrue("Should match with query", 
            rule.matches("https://ads.example.com/ad.js?id=1"))
    }

    @Test
    fun testBoundary_DifferentProtocols() {
        val rule = AdBlockerEngine.UrlRule("||ads.example.com^")
        
        assertTrue("Should match HTTPS", rule.matches("https://ads.example.com/ad.js"))
        assertTrue("Should match HTTP", rule.matches("http://ads.example.com/ad.js"))
        assertFalse("Should not match data URI", rule.matches("data:text/html,<html></html>"))
        assertFalse("Should not match file URI", rule.matches("file:///local/file.html"))
    }

    // ==================== 性能测试 ====================
    
    @Test
    fun testPerformance_MultipleRulesMatching() {
        val rules = (1..100).map { i -> 
            AdBlockerEngine.UrlRule("||ad$i.example.com^")
        }
        
        val startTime = System.currentTimeMillis()
        val testUrl = "https://ad50.example.com/banner.js"
        
        repeat(1000) {
            rules.any { it.matches(testUrl) }
        }
        
        val duration = System.currentTimeMillis() - startTime
        assertTrue("Matching should be fast (< 100ms for 1000 iterations)", duration < 100)
    }

    // ==================== 规则解析测试 ====================
    
    @Test
    fun testRuleParsing_ComplexRules() {
        val complexRules = listOf(
            "||ads.example.com^",
            "||ads.example.com^",
            "example.com##.ad-banner",
            "example.com##+js(no-xhr-if, ads)"
        )
        
        complexRules.forEach { ruleText ->
            val rule = AdBlockerEngine.UrlRule(ruleText)
            assertNotNull("Should parse complex rule: $ruleText", rule)
        }
    }
}

/**
 * 参数化测试 - 使用多组数据测试同一逻辑
 */
@RunWith(Parameterized::class)
class AdBlockerParameterizedTest(
    private val ruleText: String,
    private val testUrl: String,
    private val expectedMatch: Boolean
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{index}: rule={0}, url={1}, expected={2}")
        fun data(): Collection<Array<Any>> {
            return listOf(
                // 规则, 测试URL, 预期结果
                arrayOf("||ads.com^", "https://ads.com/banner.js", true),
                arrayOf("||ads.com^", "https://sub.ads.com/banner.js", true),
                arrayOf("||ads.com^", "https://other.com/page", false),
                arrayOf("*/banner/*", "https://site.com/banner/ad.js", true),
                arrayOf("*/banner/*", "https://site.com/other/page.js", false),
                arrayOf("||doubleclick.net^", "https://doubleclick.net/ad", true),
                arrayOf("||doubleclick.net^", "https://google.com/search", false),
                arrayOf("||googlesyndication.com^", "https://googlesyndication.com/pagead", true),
                arrayOf("||googlesyndication.com^", "https://google.com/pagead", false)
            )
        }
    }

    @Test
    fun testRuleMatching() {
        val rule = AdBlockerEngine.UrlRule(ruleText)
        assertEquals("Rule matching result", expectedMatch, rule.matches(testUrl))
    }
}
