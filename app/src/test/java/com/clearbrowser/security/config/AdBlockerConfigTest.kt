package com.clearbrowser.security.config

import android.content.Context
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mock
import org.mockito.Mockito.`when`
import org.mockito.MockitoAnnotations
import org.mockito.junit.MockitoJUnitRunner

/**
 * AdBlockerConfig 白盒测试
 * 
 * 测试策略:
 * 1. 功能测试 - 测试所有公开方法
 * 2. 边界测试 - 测试边界条件
 * 3. 路径覆盖 - 测试所有分支
 * 4. 条件组合 - 测试多条件判断
 */
@RunWith(MockitoJUnitRunner::class)
class AdBlockerConfigTest {

    @Mock
    private lateinit var mockContext: Context
    
    private lateinit var config: AdBlockerConfig

    @Before
    fun setup() {
        MockitoAnnotations.openMocks(this)
        
        config = AdBlockerConfig(
            version = "2.0.0",
            keywords = AdBlockerConfig.KeywordConfig(
                adKeywords = setOf("doubleclick", "googlesyndication", "adsense"),
                adPathPatterns = setOf("/ad/", "/ads/", "/banner/"),
                safePatterns = setOf("/admin", "/address", "/adapt"),
                trackerKeywords = setOf("analytics", "tracking", "pixel"),
                maliciousKeywords = setOf("malware", "phishing")
            ),
            whitelist = AdBlockerConfig.WhitelistConfig(
                imageDomains = setOf("images.unsplash.com", "cdn.pixabay.com"),
                trustedDomains = setOf("google.com", "facebook.com", "microsoft.com"),
                cdnPatterns = setOf(".cdn.", ".static."),
                contentPatterns = setOf("/article/", "/content/"),
                normalLinkPatterns = setOf("/search", "/click"),
                searchEngines = setOf("bing.com", "google.com", "baidu.com")
            ),
            patterns = AdBlockerConfig.PatternConfig(
                suspiciousPorts = setOf(8007, 8008, 8888),
                suspiciousTlds = setOf(".xyz", ".top", ".club"),
                punycodeDetection = true
            ),
            thresholds = AdBlockerConfig.ThresholdConfig(
                blockRiskScore = 70,
                warnRiskScore = 40
            ),
            jsDetection = AdBlockerConfig.JsDetectionConfig(
                adJsKeywords = setOf("/ad", "doubleclick", "analytics.js"),
                suspiciousJsKeywords = setOf("/cc/", "/adserver"),
                suspiciousJsTlds = setOf(".xyz/", ".top/"),
                enablePunycodeDetection = true
            ),
            imageDetection = AdBlockerConfig.ImageDetectionConfig(
                safeImageKeywords = setOf("logo", "icon", "avatar"),
                adImageKeywords = setOf("/ad/", "doubleclick", "pixel."),
                trustedImageDomains = setOf("bing.com", "microsoft.com"),
                safeImageExceptions = setOf("adbanner", "ad-logo")
            ),
            behaviorDetection = AdBlockerConfig.BehaviorDetectionConfig(
                minOpacityThreshold = 0.15,
                minZindexForOverlay = 5,
                maxZindexForLegitimate = 9990,
                whitelistTags = setOf("a", "button", "input"),
                whitelistPatterns = setOf("nav", "menu", "header"),
                minOpacityForLegitimate = 0.9
            ),
            resourceTypes = AdBlockerConfig.ResourceTypeConfig(
                imageExtensions = setOf(".jpg", ".png", ".gif"),
                criticalExtensions = setOf(".css", ".js")
            )
        )
    }

    // ==================== isImageDomain 测试 ====================
    
    @Test
    fun `isImageDomain should return true for exact match`() {
        assertTrue(config.isImageDomain("images.unsplash.com"))
    }
    
    @Test
    fun `isImageDomain should return true for subdomain`() {
        assertTrue(config.isImageDomain("cdn.images.unsplash.com"))
    }
    
    @Test
    fun `isImageDomain should return false for different domain`() {
        assertFalse(config.isImageDomain("example.com"))
    }
    
    @Test
    fun `isImageDomain should return false for partial match`() {
        assertFalse(config.isImageDomain("unsplash.com"))
    }
    
    @Test
    fun `isImageDomain should match exact case`() {
        assertTrue(config.isImageDomain("images.unsplash.com"))
    }
    
    @Test
    fun `isImageDomain should not match different case`() {
        assertFalse(config.isImageDomain("IMAGES.UNSPLASH.COM"))
    }

    // ==================== isTrustedDomain 测试 ====================
    
    @Test
    fun `isTrustedDomain should match exact domain`() {
        assertTrue(config.isTrustedDomain("google.com"))
    }
    
    @Test
    fun `isTrustedDomain should match subdomain`() {
        assertTrue(config.isTrustedDomain("www.google.com"))
        assertTrue(config.isTrustedDomain("mail.google.com"))
    }
    
    @Test
    fun `isTrustedDomain should not match different domain`() {
        assertFalse(config.isTrustedDomain("google.evil.com"))
    }
    
    @Test
    fun `isTrustedDomain should handle empty domain`() {
        assertFalse(config.isTrustedDomain(""))
    }

    // ==================== isCdnResource 测试 ====================
    
    @Test
    fun `isCdnResource should detect cdn pattern`() {
        assertTrue(config.isCdnResource("https://example.cdn.com/script.js"))
    }
    
    @Test
    fun `isCdnResource should detect static pattern`() {
        assertTrue(config.isCdnResource("https://example.static.com/style.css"))
    }
    
    @Test
    fun `isCdnResource should return false for non-cdn`() {
        assertFalse(config.isCdnResource("https://example.com/script.js"))
    }
    
    @Test
    fun `isCdnResource should be case insensitive`() {
        assertTrue(config.isCdnResource("https://example.CDN.com/script.js"))
    }

    // ==================== isContentPath 测试 ====================
    
    @Test
    fun `isContentPath should match article path`() {
        assertTrue(config.isContentPath("/article/123"))
    }
    
    @Test
    fun `isContentPath should match content path`() {
        assertTrue(config.isContentPath("/content/page"))
    }
    
    @Test
    fun `isContentPath should not match non-content path`() {
        assertFalse(config.isContentPath("/ads/banner"))
    }

    // ==================== isCriticalResource 测试 ====================
    
    @Test
    fun `isCriticalResource should match css extension`() {
        assertTrue(config.isCriticalResource("https://example.com/style.css"))
    }
    
    @Test
    fun `isCriticalResource should match js extension`() {
        assertTrue(config.isCriticalResource("https://example.com/script.js"))
    }
    
    @Test
    fun `isCriticalResource should not match image extension`() {
        assertFalse(config.isCriticalResource("https://example.com/image.jpg"))
    }
    
    @Test
    fun `isCriticalResource should not match with query params`() {
        assertFalse(config.isCriticalResource("https://example.com/style.css?v=1.0"))
    }
    
    @Test
    fun `isCriticalResource should match exact extension`() {
        assertTrue(config.isCriticalResource("https://example.com/style.css"))
    }

    // ==================== isImageResource 测试 ====================
    
    @Test
    fun `isImageResource should match jpg`() {
        assertTrue(config.isImageResource("https://example.com/image.jpg"))
    }
    
    @Test
    fun `isImageResource should match png`() {
        assertTrue(config.isImageResource("https://example.com/image.png"))
    }
    
    @Test
    fun `isImageResource should match gif`() {
        assertTrue(config.isImageResource("https://example.com/image.gif"))
    }
    
    @Test
    fun `isImageResource should not match html`() {
        assertFalse(config.isImageResource("https://example.com/page.html"))
    }

    // ==================== matchesAdKeyword 测试 ====================
    
    @Test
    fun `matchesAdKeyword should detect doubleclick`() {
        assertTrue(config.matchesAdKeyword("https://doubleclick.net/ad.js"))
    }
    
    @Test
    fun `matchesAdKeyword should detect googlesyndication`() {
        assertTrue(config.matchesAdKeyword("https://googlesyndication.com/pagead"))
    }
    
    @Test
    fun `matchesAdKeyword should not match safe pattern`() {
        assertFalse(config.matchesAdKeyword("https://example.com/admin"))
    }
    
    @Test
    fun `matchesAdKeyword should prioritize safe patterns`() {
        assertFalse(config.matchesAdKeyword("https://example.com/admin/ads"))
    }
    
    @Test
    fun `matchesAdKeyword should be case insensitive`() {
        assertTrue(config.matchesAdKeyword("https://DOUBLECLICK.net/ad.js"))
    }

    // ==================== matchesAdPath 测试 ====================
    
    @Test
    fun `matchesAdPath should detect ad path`() {
        assertTrue(config.matchesAdPath("https://example.com/ad/banner.js"))
    }
    
    @Test
    fun `matchesAdPath should detect ads path`() {
        assertTrue(config.matchesAdPath("https://example.com/ads/script.js"))
    }
    
    @Test
    fun `matchesAdPath should not match safe path`() {
        assertFalse(config.matchesAdPath("https://example.com/admin"))
    }
    
    @Test
    fun `matchesAdPath should not match address`() {
        assertFalse(config.matchesAdPath("https://example.com/address"))
    }

    // ==================== isAdJs 测试 ====================
    
    @Test
    fun `isAdJs should detect ad in path`() {
        assertTrue(config.isAdJs("https://example.com/ad/script.js"))
    }
    
    @Test
    fun `isAdJs should detect doubleclick`() {
        assertTrue(config.isAdJs("https://doubleclick.net/script.js"))
    }
    
    @Test
    fun `isAdJs should detect analytics js`() {
        assertTrue(config.isAdJs("https://example.com/analytics.js"))
    }
    
    @Test
    fun `isAdJs should not match normal js`() {
        assertFalse(config.isAdJs("https://example.com/app.js"))
    }

    // ==================== isSuspiciousJs 测试 ====================
    
    @Test
    fun `isSuspiciousJs should detect suspicious keywords`() {
        assertTrue(config.isSuspiciousJs("https://example.com/cc/tracker.js"))
    }
    
    @Test
    fun `isSuspiciousJs should detect adserver`() {
        assertTrue(config.isSuspiciousJs("https://example.com/adserver/script.js"))
    }
    
    @Test
    fun `isSuspiciousJs should detect suspicious tld`() {
        assertTrue(config.isSuspiciousJs("https://example.xyz/script.js"))
    }
    
    @Test
    fun `isSuspiciousJs should detect top tld`() {
        assertTrue(config.isSuspiciousJs("https://example.top/script.js"))
    }
    
    @Test
    fun `isSuspiciousJs should not match normal js`() {
        assertFalse(config.isSuspiciousJs("https://example.com/app.js"))
    }

    // ==================== isSafeImage 测试 ====================
    
    @Test
    fun `isSafeImage should detect logo`() {
        assertTrue(config.isSafeImage("https://example.com/logo.png"))
    }
    
    @Test
    fun `isSafeImage should detect icon`() {
        assertTrue(config.isSafeImage("https://example.com/icon.png"))
    }
    
    @Test
    fun `isSafeImage should detect avatar`() {
        assertTrue(config.isSafeImage("https://example.com/avatar.jpg"))
    }
    
    @Test
    fun `isSafeImage should not match adbanner exception`() {
        assertFalse(config.isSafeImage("https://example.com/adbanner.png"))
    }
    
    @Test
    fun `isSafeImage should not match ad-logo exception`() {
        assertFalse(config.isSafeImage("https://example.com/ad-logo.png"))
    }
    
    @Test
    fun `isSafeImage should not match normal image`() {
        assertFalse(config.isSafeImage("https://example.com/image123.png"))
    }

    // ==================== isAdImage 测试 ====================
    
    @Test
    fun `isAdImage should detect ad path`() {
        assertTrue(config.isAdImage("https://example.com/ad/banner.png"))
    }
    
    @Test
    fun `isAdImage should detect doubleclick`() {
        assertTrue(config.isAdImage("https://doubleclick.net/banner.png"))
    }
    
    @Test
    fun `isAdImage should detect pixel tracking`() {
        assertTrue(config.isAdImage("https://example.com/pixel.gif"))
    }
    
    @Test
    fun `isAdImage should not match normal image`() {
        assertFalse(config.isAdImage("https://example.com/photo.jpg"))
    }

    // ==================== isTrustedImageDomain 测试 ====================
    
    @Test
    fun `isTrustedImageDomain should match bing`() {
        assertTrue(config.isTrustedImageDomain("bing.com"))
    }
    
    @Test
    fun `isTrustedImageDomain should match subdomain`() {
        assertTrue(config.isTrustedImageDomain("www.bing.com"))
    }
    
    @Test
    fun `isTrustedImageDomain should match containing domain`() {
        assertTrue(config.isTrustedImageDomain("r.bing.com"))
    }
    
    @Test
    fun `isTrustedImageDomain should not match other domain`() {
        assertFalse(config.isTrustedImageDomain("example.com"))
    }

    // ==================== isWhitelistTag 测试 ====================
    
    @Test
    fun `isWhitelistTag should match anchor`() {
        assertTrue(config.isWhitelistTag("a"))
    }
    
    @Test
    fun `isWhitelistTag should match button`() {
        assertTrue(config.isWhitelistTag("button"))
    }
    
    @Test
    fun `isWhitelistTag should match input`() {
        assertTrue(config.isWhitelistTag("input"))
    }
    
    @Test
    fun `isWhitelistTag should be case insensitive`() {
        assertTrue(config.isWhitelistTag("A"))
        assertTrue(config.isWhitelistTag("BUTTON"))
    }
    
    @Test
    fun `isWhitelistTag should not match div`() {
        assertFalse(config.isWhitelistTag("div"))
    }

    // ==================== isWhitelistPattern 测试 ====================
    
    @Test
    fun `isWhitelistPattern should match nav in class`() {
        assertTrue(config.isWhitelistPattern("nav-bar", ""))
    }
    
    @Test
    fun `isWhitelistPattern should match menu in id`() {
        assertTrue(config.isWhitelistPattern("", "main-menu"))
    }
    
    @Test
    fun `isWhitelistPattern should match header in class`() {
        assertTrue(config.isWhitelistPattern("site-header", ""))
    }
    
    @Test
    fun `isWhitelistPattern should not match random class`() {
        assertFalse(config.isWhitelistPattern("random-class", ""))
    }
    
    @Test
    fun `isWhitelistPattern should be case insensitive`() {
        assertTrue(config.isWhitelistPattern("NAV-BAR", ""))
        assertTrue(config.isWhitelistPattern("", "MAIN-MENU"))
    }

    // ==================== 边界测试 ====================
    
    @Test
    fun `should handle empty url`() {
        assertFalse(config.matchesAdKeyword(""))
        assertFalse(config.matchesAdPath(""))
        assertFalse(config.isAdJs(""))
        assertFalse(config.isSuspiciousJs(""))
    }
    
    @Test
    fun `should handle null-like values`() {
        assertFalse(config.isImageDomain(""))
        assertFalse(config.isTrustedDomain(""))
    }
    
    @Test
    fun `should handle very long url`() {
        val longUrl = "https://example.com/" + "a".repeat(10000) + ".js"
        assertFalse(config.isAdJs(longUrl))
    }
    
    @Test
    fun `should handle special characters in url`() {
        assertTrue(config.isAdJs("https://example.com/ad/script.js?param=value&other=123"))
        assertTrue(config.isAdJs("https://example.com/ad/script.js#fragment"))
    }
    
    @Test
    fun `should handle unicode in url`() {
        assertFalse(config.isAdJs("https://例子.com/广告.js"))
    }

    // ==================== 条件组合测试 ====================
    
    @Test
    fun `safe pattern should override ad keyword`() {
        val url = "https://example.com/admin/ads/page"
        assertFalse(config.matchesAdKeyword(url))
        assertFalse(config.matchesAdPath(url))
    }
    
    @Test
    fun `exception should override safe keyword`() {
        val url = "https://example.com/adbanner.png"
        assertFalse(config.isSafeImage(url))
    }
    
    @Test
    fun `adImage should detect ad path`() {
        val url = "https://example.com/ad/banner.png"
        assertTrue(config.isAdImage(url))
    }
    
    @Test
    fun `trusted domain should be whitelisted`() {
        assertTrue(config.isTrustedDomain("google.com"))
        assertTrue(config.isTrustedDomain("mail.google.com"))
        assertTrue(config.isTrustedDomain("www.google.com"))
    }
    
    @Test
    fun `cdn resource detection should work with cdn pattern`() {
        assertTrue(config.isCdnResource("https://any.cdn.anything.com/file.js"))
    }
    
    @Test
    fun `cdn resource detection should work with static pattern`() {
        assertTrue(config.isCdnResource("https://example.static.com/file.js"))
    }
}
