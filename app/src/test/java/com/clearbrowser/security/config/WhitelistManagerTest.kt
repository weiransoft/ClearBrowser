package com.clearbrowser.security.config

import android.content.Context
import com.clearbrowser.security.config.WhitelistManager.WhitelistEntry
import com.clearbrowser.security.config.WhitelistManager.WhitelistType
import com.clearbrowser.security.config.WhitelistManager.WhitelistSource
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mock
import org.mockito.MockitoAnnotations
import org.mockito.junit.MockitoJUnitRunner

/**
 * WhitelistManager 白盒测试
 * 
 * 测试策略:
 * 1. 路径覆盖 - 测试所有分支路径
 * 2. 条件组合 - 测试多条件判断
 * 3. 边界值分析 - 测试边界条件
 * 4. 等价类划分 - 有效/无效域名
 */
@RunWith(MockitoJUnitRunner::class)
class WhitelistManagerTest {

    @Mock
    private lateinit var mockContext: Context
    
    private lateinit var config: AdBlockerConfig

    @Before
    fun setup() {
        MockitoAnnotations.openMocks(this)
        
        config = AdBlockerConfig(
            whitelist = AdBlockerConfig.WhitelistConfig(
                imageDomains = setOf(
                    "images.unsplash.com",
                    "cdn.pixabay.com",
                    "th.bing.net"
                ),
                trustedDomains = setOf(
                    "google.com",
                    "facebook.com",
                    "microsoft.com",
                    "bing.com"
                ),
                cdnPatterns = setOf(
                    ".cdn.",
                    ".static.",
                    "cdn.jsdelivr.net"
                ),
                contentPatterns = setOf(
                    "/article/",
                    "/content/",
                    "/post/"
                ),
                normalLinkPatterns = setOf(
                    "/search",
                    "/click",
                    "/go"
                ),
                searchEngines = setOf(
                    "bing.com",
                    "google.com",
                    "baidu.com"
                )
            ),
            resourceTypes = AdBlockerConfig.ResourceTypeConfig(
                imageExtensions = setOf(".jpg", ".png", ".gif", ".webp"),
                criticalExtensions = setOf(".css", ".js")
            )
        )
    }

    // ==================== 域名匹配测试 ====================
    
    @Test
    fun `isImageDomain should match exact domain`() {
        assertTrue(config.whitelist.imageDomains.contains("images.unsplash.com"))
    }
    
    @Test
    fun `isTrustedDomain should match google`() {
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

    // ==================== CDN 资源测试 ====================
    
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

    // ==================== 内容路径测试 ====================
    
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

    // ==================== 关键资源测试 ====================
    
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

    // ==================== 图片资源测试 ====================
    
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

    // ==================== 广告关键词测试 ====================
    
    @Test
    fun `matchesAdKeyword should detect doubleclick`() {
        val configWithKeywords = AdBlockerConfig(
            keywords = AdBlockerConfig.KeywordConfig(
                adKeywords = setOf("doubleclick", "googlesyndication"),
                safePatterns = setOf("/admin", "/address")
            )
        )
        
        assertTrue(configWithKeywords.matchesAdKeyword("https://doubleclick.net/ad.js"))
    }
    
    @Test
    fun `matchesAdKeyword should not match safe pattern`() {
        val configWithKeywords = AdBlockerConfig(
            keywords = AdBlockerConfig.KeywordConfig(
                adKeywords = setOf("doubleclick"),
                safePatterns = setOf("/admin")
            )
        )
        
        assertFalse(configWithKeywords.matchesAdKeyword("https://example.com/admin"))
    }

    // ==================== WhitelistEntry 测试 ====================
    
    @Test
    fun `WhitelistEntry should store all properties`() {
        val entry = WhitelistEntry(
            id = "test_id",
            pattern = "example.com",
            type = WhitelistType.DOMAIN,
            source = WhitelistSource.USER,
            description = "Test entry",
            hitCount = 5
        )
        
        assertEquals("test_id", entry.id)
        assertEquals("example.com", entry.pattern)
        assertEquals(WhitelistType.DOMAIN, entry.type)
        assertEquals(WhitelistSource.USER, entry.source)
        assertEquals("Test entry", entry.description)
        assertEquals(5, entry.hitCount)
    }
    
    @Test
    fun `WhitelistEntry should have default values`() {
        val entry = WhitelistEntry(
            id = "test",
            pattern = "test.com",
            type = WhitelistType.DOMAIN,
            source = WhitelistSource.SYSTEM
        )
        
        assertEquals("", entry.description)
        assertEquals(0, entry.hitCount)
        assertNull(entry.expiryAt)
        assertNull(entry.lastHitAt)
    }

    // ==================== WhitelistType 枚举测试 ====================
    
    @Test
    fun `WhitelistType should have all expected values`() {
        val types = WhitelistType.values()
        
        assertEquals(5, types.size)
        assertTrue(types.contains(WhitelistType.DOMAIN))
        assertTrue(types.contains(WhitelistType.DOMAIN_PATTERN))
        assertTrue(types.contains(WhitelistType.REGEX))
        assertTrue(types.contains(WhitelistType.URL_PREFIX))
        assertTrue(types.contains(WhitelistType.RESOURCE_TYPE))
    }

    // ==================== WhitelistSource 枚举测试 ====================
    
    @Test
    fun `WhitelistSource should have all expected values`() {
        val sources = WhitelistSource.values()
        
        assertEquals(4, sources.size)
        assertTrue(sources.contains(WhitelistSource.SYSTEM))
        assertTrue(sources.contains(WhitelistSource.USER))
        assertTrue(sources.contains(WhitelistSource.REMOTE))
        assertTrue(sources.contains(WhitelistSource.AUTO_LEARNED))
    }

    // ==================== 边界测试 ====================
    
    @Test
    fun `should handle empty url`() {
        assertFalse(config.matchesAdKeyword(""))
        assertFalse(config.isCdnResource(""))
    }
    
    @Test
    fun `should handle very long url`() {
        val longUrl = "https://example.com/" + "a".repeat(10000) + ".js"
        assertFalse(config.isAdJs(longUrl))
    }
    
    @Test
    fun `should handle special characters in url`() {
        assertTrue(config.isCdnResource("https://example.cdn.com/script.js?param=value&other=123"))
    }
    
    @Test
    fun `should handle unicode in url`() {
        assertFalse(config.isTrustedDomain("例子.com"))
    }

    // ==================== 条件组合测试 ====================
    
    @Test
    fun `trusted domain should match with subdomain`() {
        assertTrue(config.isTrustedDomain("google.com"))
        assertTrue(config.isTrustedDomain("mail.google.com"))
        assertTrue(config.isTrustedDomain("www.google.com"))
        assertTrue(config.isTrustedDomain("drive.google.com"))
    }
    
    @Test
    fun `cdn resource detection should work with cdn pattern`() {
        assertTrue(config.isCdnResource("https://example.cdn.com/file.js"))
    }
    
    @Test
    fun `cdn resource detection should work with static pattern`() {
        assertTrue(config.isCdnResource("https://example.static.com/style.css"))
    }
    
    @Test
    fun `image extension detection should be case insensitive`() {
        assertTrue(config.isImageResource("https://example.com/image.JPG"))
        assertTrue(config.isImageResource("https://example.com/image.PNG"))
        assertTrue(config.isImageResource("https://example.com/image.GIF"))
    }

    // ==================== 搜索引擎配置测试 ====================
    
    @Test
    fun `searchEngines should contain major engines`() {
        val engines = config.whitelist.searchEngines
        
        assertTrue(engines.contains("bing.com"))
        assertTrue(engines.contains("google.com"))
        assertTrue(engines.contains("baidu.com"))
    }
    
    @Test
    fun `normalLinkPatterns should contain common patterns`() {
        val patterns = config.whitelist.normalLinkPatterns
        
        assertTrue(patterns.contains("/search"))
        assertTrue(patterns.contains("/click"))
        assertTrue(patterns.contains("/go"))
    }

    // ==================== 性能测试 ====================
    
    @Test
    fun `isTrustedDomain should be fast`() {
        val startTime = System.currentTimeMillis()
        
        repeat(1000) {
            config.isTrustedDomain("google.com")
        }
        
        val duration = System.currentTimeMillis() - startTime
        
        assertTrue("Should complete 1000 checks in under 100ms", duration < 100)
    }
    
    @Test
    fun `isCdnResource should be fast`() {
        val startTime = System.currentTimeMillis()
        
        repeat(1000) {
            config.isCdnResource("https://example.cdn.com/file.js")
        }
        
        val duration = System.currentTimeMillis() - startTime
        
        assertTrue("Should complete 1000 checks in under 100ms", duration < 100)
    }
}
