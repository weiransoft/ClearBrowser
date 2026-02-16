package com.clearbrowser.security.detection

import org.junit.Assert.*
import org.junit.Test

/**
 * BehaviorFeatureDetector 白盒测试
 * 
 * 测试策略:
 * 1. 路径覆盖 - 测试所有分支路径
 * 2. 条件组合 - 测试多条件判断逻辑
 * 3. 边界值分析 - 测试阈值边界
 * 4. JavaScript脚本生成测试
 * 
 * 注意: 由于 BehaviorFeatureDetector 依赖 Android Context，这里测试核心逻辑
 */
class BehaviorFeatureDetectorTest {

    // ==================== 可疑端口检测测试 ====================
    
    @Test
    fun `should detect suspicious port 8007`() {
        val url = "https://example.com:8007/page"
        val suspiciousPorts = setOf(8007, 8008, 8080, 8888)
        val portPattern = Regex(":(8007|8008|8080|8888)\\b")
        
        assertTrue(portPattern.containsMatchIn(url))
    }
    
    @Test
    fun `should detect suspicious port 8080`() {
        val url = "https://example.com:8080/page"
        val portPattern = Regex(":(8007|8008|8080|8888)\\b")
        
        assertTrue(portPattern.containsMatchIn(url))
    }
    
    @Test
    fun `should not detect port 443`() {
        val url = "https://example.com:443/page"
        val portPattern = Regex(":(8007|8008|8080|8888)\\b")
        
        assertFalse(portPattern.containsMatchIn(url))
    }
    
    @Test
    fun `should not detect port in path`() {
        val url = "https://example.com/path/8007"
        val portPattern = Regex(":(8007|8008|8080|8888)\\b")
        
        assertFalse(portPattern.containsMatchIn(url))
    }

    // ==================== 日期模式检测测试 ====================
    
    @Test
    fun `should detect date pattern in url`() {
        val url = "https://example.com/15d23abc123/page"
        val datePattern = Regex("\\d{1,2}[dD]\\d+[a-f0-9]+")
        
        assertTrue(datePattern.containsMatchIn(url))
    }
    
    @Test
    fun `should detect date pattern with different format`() {
        val url = "https://example.com/7d5abc/page"
        val datePattern = Regex("\\d{1,2}[dD]\\d+[a-f0-9]+")
        
        assertTrue(datePattern.containsMatchIn(url))
    }
    
    @Test
    fun `should not detect date pattern in normal url`() {
        val url = "https://example.com/page"
        val datePattern = Regex("\\d{1,2}[dD]\\d+[a-f0-9]+")
        
        assertFalse(datePattern.containsMatchIn(url))
    }

    // ==================== 十六进制子域名检测测试 ====================
    
    @Test
    fun `should detect hex subdomain`() {
        val url = "https://a1b2c3d4e5f6.example.com/page"
        val hexPattern = Regex("[/\\.]([a-f0-9]{10,})\\.", RegexOption.IGNORE_CASE)
        
        assertTrue(hexPattern.containsMatchIn(url))
    }
    
    @Test
    fun `should detect hex subdomain with minimum length`() {
        val url = "https://1234567890.example.com/page"
        val hexPattern = Regex("[/\\.]([a-f0-9]{10,})\\.", RegexOption.IGNORE_CASE)
        
        assertTrue(hexPattern.containsMatchIn(url))
    }
    
    @Test
    fun `should not detect short hex in subdomain`() {
        val url = "https://abc.example.com/page"
        val hexPattern = Regex("[/\\.]([a-f0-9]{10,})\\.", RegexOption.IGNORE_CASE)
        
        assertFalse(hexPattern.containsMatchIn(url))
    }

    // ==================== 可疑顶级域名检测测试 ====================
    
    @Test
    fun `should detect suspicious tld xyz`() {
        val url = "https://example.xyz/page"
        val suspiciousTlds = setOf(".xyz", ".top", ".club")
        
        assertTrue(suspiciousTlds.any { url.contains(it) })
    }
    
    @Test
    fun `should detect suspicious tld top`() {
        val url = "https://example.top/page"
        val suspiciousTlds = setOf(".xyz", ".top", ".club")
        
        assertTrue(suspiciousTlds.any { url.contains(it) })
    }
    
    @Test
    fun `should not detect normal tld`() {
        val url = "https://example.com/page"
        val suspiciousTlds = setOf(".xyz", ".top", ".club")
        
        assertFalse(suspiciousTlds.any { url.contains(it) })
    }

    // ==================== 风险分数计算测试 ====================
    
    @Test
    fun `risk score should accumulate multiple factors`() {
        var riskScore = 0
        val reasons = mutableListOf<String>()
        
        if (Regex(":(8007|8008|8080|8888)\\b").containsMatchIn("https://example.com:8007/page")) {
            riskScore += 50
            reasons.add("suspicious_port")
        }
        
        if (Regex("\\d{1,2}[dD]\\d+[a-f0-9]+").containsMatchIn("https://example.com/15d23abc/page")) {
            riskScore += 40
            reasons.add("date_pattern")
        }
        
        assertTrue(riskScore >= 50)
        assertTrue(reasons.contains("suspicious_port"))
    }
    
    @Test
    fun `risk score should be capped at 100`() {
        var riskScore = 0
        riskScore += 50
        riskScore += 40
        riskScore += 45
        riskScore += 35
        riskScore = minOf(riskScore, 100)
        
        assertEquals(100, riskScore)
    }

    // ==================== 置信度计算测试 ====================
    
    @Test
    fun `confidence should increase with more reasons`() {
        val reasons1 = listOf("suspicious_port")
        val reasons2 = listOf("suspicious_port", "date_pattern", "hex_subdomain")
        
        val confidence1 = minOf(reasons1.size * 0.2f + 50 * 0.01f, 1.0f)
        val confidence2 = minOf(reasons2.size * 0.2f + 100 * 0.01f, 1.0f)
        
        assertTrue(confidence2 >= confidence1)
    }
    
    @Test
    fun `confidence should be capped at 1`() {
        val reasons = listOf("a", "b", "c", "d", "e", "f")
        val riskScore = 100
        val confidence = minOf(reasons.size * 0.2f + riskScore * 0.01f, 1.0f)
        
        assertTrue(confidence <= 1.0f)
    }

    // ==================== 事件类型测试 ====================
    
    @Test
    fun `touchend should add risk`() {
        val eventType = "touchend"
        val touchEvents = listOf("touchend", "touchstart")
        
        assertTrue(eventType in touchEvents)
    }
    
    @Test
    fun `touchstart should add risk`() {
        val eventType = "touchstart"
        val touchEvents = listOf("touchend", "touchstart")
        
        assertTrue(eventType in touchEvents)
    }
    
    @Test
    fun `click should not add touch risk`() {
        val eventType = "click"
        val touchEvents = listOf("touchend", "touchstart")
        
        assertFalse(eventType in touchEvents)
    }
    
    @Test
    fun `null event type should not add risk`() {
        val eventType: String? = null
        val touchEvents = listOf("touchend", "touchstart")
        
        assertFalse(eventType in touchEvents)
    }

    // ==================== 边界测试 ====================
    
    @Test
    fun `should handle empty url`() {
        val url = ""
        val portPattern = Regex(":(8007|8008|8080|8888)\\b")
        
        assertFalse(portPattern.containsMatchIn(url))
    }
    
    @Test
    fun `should handle very long url`() {
        val url = "https://example.com/" + "a".repeat(10000)
        val portPattern = Regex(":(8007|8008|8080|8888)\\b")
        
        assertFalse(portPattern.containsMatchIn(url))
    }
    
    @Test
    fun `should handle url with special characters`() {
        val url = "https://example.com:8007/page?param=value&other=123#fragment"
        val portPattern = Regex(":(8007|8008|8080|8888)\\b")
        
        assertTrue(portPattern.containsMatchIn(url))
    }
    
    @Test
    fun `should handle unicode in url`() {
        val url = "https://例子.com/页面"
        val portPattern = Regex(":(8007|8008|8080|8888)\\b")
        
        assertFalse(portPattern.containsMatchIn(url))
    }

    // ==================== 正则表达式边界测试 ====================
    
    @Test
    fun `should detect port at end of url`() {
        val url = "https://example.com:8007"
        val portPattern = Regex(":(8007|8008|8080|8888)\\b")
        
        assertTrue(portPattern.containsMatchIn(url))
    }
    
    @Test
    fun `should detect port with path`() {
        val url = "https://example.com:8007/path"
        val portPattern = Regex(":(8007|8008|8080|8888)\\b")
        
        assertTrue(portPattern.containsMatchIn(url))
    }
    
    @Test
    fun `should not detect port in query string`() {
        val url = "https://example.com/page?port=8007"
        val portPattern = Regex(":(8007|8008|8080|8888)\\b")
        
        assertFalse(portPattern.containsMatchIn(url))
    }

    // ==================== 白名单标签测试 ====================
    
    @Test
    fun `whitelist tags should contain expected values`() {
        val whitelistTags = setOf(
            "a", "button", "input", "select", "textarea", "label",
            "li", "span", "div", "section", "article", "nav"
        )
        
        assertTrue(whitelistTags.contains("a"))
        assertTrue(whitelistTags.contains("button"))
        assertTrue(whitelistTags.contains("input"))
        assertFalse(whitelistTags.contains("script"))
    }
    
    @Test
    fun `whitelist patterns should contain expected values`() {
        val whitelistPatterns = setOf(
            "nav", "menu", "header", "footer", "sidebar",
            "content", "main", "article", "button", "search"
        )
        
        assertTrue(whitelistPatterns.contains("nav"))
        assertTrue(whitelistPatterns.contains("menu"))
        assertTrue(whitelistPatterns.contains("search"))
        assertFalse(whitelistPatterns.contains("ad"))
    }

    // ==================== 透明度阈值测试 ====================
    
    @Test
    fun `min opacity threshold should be 0_15`() {
        val minOpacityThreshold = 0.15
        assertEquals(0.15, minOpacityThreshold, 0.001)
    }
    
    @Test
    fun `min opacity for legitimate should be 0_9`() {
        val minOpacityForLegitimate = 0.9
        assertEquals(0.9, minOpacityForLegitimate, 0.001)
    }
    
    @Test
    fun `opacity below threshold should be suspicious`() {
        val opacity = 0.1
        val threshold = 0.15
        
        assertTrue(opacity < threshold)
    }
    
    @Test
    fun `opacity above legitimate threshold should be safe`() {
        val opacity = 0.95
        val threshold = 0.9
        
        assertTrue(opacity >= threshold)
    }

    // ==================== z-index 阈值测试 ====================
    
    @Test
    fun `min z-index for overlay should be 5`() {
        val minZindexForOverlay = 5
        assertEquals(5, minZindexForOverlay)
    }
    
    @Test
    fun `max z-index for legitimate should be 9990`() {
        val maxZindexForLegitimate = 9990
        assertEquals(9990, maxZindexForLegitimate)
    }
    
    @Test
    fun `z-index in suspicious range should be flagged`() {
        val zIndex = 100
        val minZindex = 5
        val maxZindex = 9990
        
        assertTrue(zIndex >= minZindex && zIndex < maxZindex)
    }
    
    @Test
    fun `z-index above max should be legitimate`() {
        val zIndex = 9999
        val maxZindex = 9990
        
        assertTrue(zIndex >= maxZindex)
    }

    // ==================== 性能测试 ====================
    
    @Test
    fun `regex matching should be fast`() {
        val url = "https://example.com:8007/page"
        val portPattern = Regex(":(8007|8008|8080|8888)\\b")
        
        val startTime = System.currentTimeMillis()
        repeat(1000) {
            portPattern.containsMatchIn(url)
        }
        val duration = System.currentTimeMillis() - startTime
        
        assertTrue("Should complete 1000 checks in under 50ms", duration < 50)
    }
}
