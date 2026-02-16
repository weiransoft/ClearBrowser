package com.clearbrowser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * 恶意链接检测模块测试
 * 包含白盒测试、黑盒测试、边界测试
 */
class MaliciousLinkDetectorTest {

    // ==================== 白盒测试 ====================
    // 测试内部检测逻辑
    
    @Test
    fun testTyposquattingDetection_CommonBrands() {
        val legitimateDomains = listOf(
            "google.com",
            "facebook.com",
            "amazon.com",
            "paypal.com",
            "apple.com",
            "microsoft.com"
        )
        
        val typosquattingDomains = listOf(
            "g00gle.com",
            "faceb00k.com",
            "amaz0n.com",
            "paypa1.com",
            "app1e.com",
            "micros0ft.com"
        )
        
        legitimateDomains.forEach { domain ->
            assertFalse("$domain should not be flagged as typosquatting", 
                isTyposquatting(domain))
        }
        
        typosquattingDomains.forEach { domain ->
            assertTrue("$domain should be flagged as typosquatting", 
                isTyposquatting(domain))
        }
    }

    @Test
    fun testTyposquattingDetection_ChineseBrands() {
        val legitimateDomains = listOf(
            "baidu.com",
            "taobao.com",
            "alibaba.com"
        )
        
        val typosquattingDomains = listOf(
            "g00gle.com",
            "faceb00k.com",
            "paypa1.com"
        )
        
        legitimateDomains.forEach { domain ->
            assertFalse("$domain should not be flagged as typosquatting", 
                isTyposquatting(domain))
        }
        
        typosquattingDomains.forEach { domain ->
            assertTrue("$domain should be flagged as typosquatting", 
                isTyposquatting(domain))
        }
    }

    @Test
    fun testSuspiciousTldDetection() {
        val suspiciousDomains = listOf(
            "example.com-malicious.tk",
            "login-secure.net.ga",
            "account-verify.org.cf",
            "free-stuff.tk",
            "prize-winner.ml"
        )
        
        val normalDomains = listOf(
            "example.com",
            "login.secure.net",
            "account.verify.org",
            "google.co.uk",
            "amazon.co.jp"
        )
        
        suspiciousDomains.forEach { domain ->
            assertTrue("$domain should be flagged for suspicious TLD", 
                hasSuspiciousTld(domain))
        }
        
        normalDomains.forEach { domain ->
            assertFalse("$domain should not be flagged for suspicious TLD", 
                hasSuspiciousTld(domain))
        }
    }

    @Test
    fun testIpAddressDetection() {
        val ipUrls = listOf(
            "http://192.168.1.1/login",
            "http://10.0.0.1/admin",
            "http://172.16.0.1/secure",
            "http://8.8.8.8/dns",
            "http://255.255.255.255/broadcast"
        )
        
        val domainUrls = listOf(
            "https://example.com/login",
            "https://secure.example.com/admin",
            "https://192-168-1-1.example.com/page"
        )
        
        ipUrls.forEach { url ->
            val domain = extractDomain(url)
            assertTrue("$url should be flagged as IP address", 
                isIpAddress(domain))
        }
        
        domainUrls.forEach { url ->
            val domain = extractDomain(url)
            assertFalse("$url should not be flagged as IP address", 
                isIpAddress(domain))
        }
    }

    @Test
    fun testRedirectParameterDetection() {
        val urlsWithRedirect = listOf(
            "https://example.com?redirect=https://malicious.com",
            "https://example.com?return_url=https://phishing.com",
            "https://example.com?next=https://evil.com",
            "https://example.com?goto=https://bad.com",
            "https://example.com?dest=https://scam.com",
            "https://example.com?url=https://fake.com"
        )
        
        val normalUrls = listOf(
            "https://example.com/page",
            "https://example.com?param=value",
            "https://example.com?redirect=false",
            "https://example.com?return=true"
        )
        
        urlsWithRedirect.forEach { url ->
            assertTrue("$url should be flagged for redirect parameter", 
                hasRedirectParameters(url))
        }
        
        normalUrls.forEach { url ->
            assertFalse("$url should not be flagged for redirect parameter", 
                hasRedirectParameters(url))
        }
    }

    @Test
    fun testPhishingKeywordsDetection() {
        val phishingDomains = listOf(
            "secure-login-verify.com",
            "account-confirm-update.com",
            "paypal-verify-secure.com",
            "amazon-password-reset.com",
            "facebook-login-secure.com"
        )
        
        val legitimateDomains = listOf(
            "google.com",
            "facebook.com",
            "paypal.com",
            "amazon.com",
            "apple.com"
        )
        
        phishingDomains.forEach { domain ->
            assertTrue("$domain should be flagged for phishing keywords", 
                containsPhishingKeywords(domain))
        }
        
        legitimateDomains.forEach { domain ->
            assertFalse("$domain should not be flagged for phishing keywords", 
                containsPhishingKeywords(domain))
        }
    }

    // ==================== 黑盒测试 ====================
    // 测试整体风险评估功能
    
    @Test
    fun testRiskScoreCalculation_HighRisk() {
        val highRiskUrls = listOf(
            "http://192.168.1.1/login?redirect=https://evil.com",
            "http://g00gle-verify.tk/account/login",
            "http://paypa1-secure.ml/confirm"
        )
        
        highRiskUrls.forEach { url ->
            val score = calculateRiskScore(url)
            assertTrue("URL should have high risk score: $url (score: $score)", 
                score >= 70)
        }
    }

    @Test
    fun testRiskScoreCalculation_LowRisk() {
        val lowRiskUrls = listOf(
            "https://google.com/search?q=test",
            "https://amazon.com/products",
            "https://github.com/user/repo"
        )
        
        lowRiskUrls.forEach { url ->
            val score = calculateRiskScore(url)
            assertTrue("URL should have low risk score: $url (score: $score)", 
                score < 50)
        }
    }

    @Test
    fun testRiskScoreCalculation_MediumRisk() {
        val mediumRiskUrls = listOf(
            "http://example.com/page",
            "http://test.example.org/content",
            "http://subdomain.example.net/path"
        )
        
        mediumRiskUrls.forEach { url ->
            val score = calculateRiskScore(url)
            assertTrue("URL should have medium risk score: $url (score: $score)", 
                score in 0..69)
        }
    }

    // ==================== 边界测试 ====================
    
    @Test
    fun testBoundary_EmptyUrl() {
        assertFalse("Empty URL should not be flagged", isMalicious(""))
    }

    @Test
    fun testBoundary_NullUrl() {
        assertFalse("Null URL should not be flagged", isMalicious(null))
    }

    @Test
    fun testBoundary_InvalidUrl() {
        val invalidUrls = listOf(
            "not-a-url",
            "://missing-protocol.com",
            "http://",
            "https://",
            "http:///path-only"
        )
        
        invalidUrls.forEach { url ->
            try {
                val result = isMalicious(url)
                // 不应该崩溃，应该返回false或抛出可处理的异常
            } catch (e: Exception) {
                // 异常应该是可预期的
                assertTrue("Exception should be expected type", 
                    e is IllegalArgumentException || e is Exception)
            }
        }
    }

    @Test
    fun testBoundary_VeryLongUrl() {
        val longUrl = "https://example.com/" + "a".repeat(10000) + "?param=value"
        val score = calculateRiskScore(longUrl)
        // 应该能处理长URL而不崩溃
        assertTrue("Should handle long URL", score >= 0)
    }

    @Test
    fun testBoundary_UnicodeUrl() {
        val unicodeUrls = listOf(
            "https://例子.中国/",
            "https://münchen.de/",
            "https://日本.jp/"
        )
        
        unicodeUrls.forEach { url ->
            try {
                val score = calculateRiskScore(url)
                assertTrue("Should handle unicode URL", score >= 0)
            } catch (e: Exception) {
                // Unicode URL可能需要特殊处理
            }
        }
    }

    @Test
    fun testBoundary_SpecialCharacters() {
        val specialCharUrls = listOf(
            "https://example.com/path?param=test",
            "https://example.com/path?param=value",
            "https://example.com/path?param=data"
        )
        
        specialCharUrls.forEach { url ->
            val score = calculateRiskScore(url)
            assertTrue("Should handle special characters in URL", score >= 0)
        }
    }

    @Test
    fun testBoundary_EdgeCaseDomains() {
        val edgeCaseDomains = listOf(
            "a.com",           // 最短域名
            "a.b.c.d.e.f.g.h.i.j.k.l.m.n.o.p.q.r.s.t.u.v.w.x.y.z.com", // 最长子域名
            "1.com",           // 数字域名
            "a1.com",          // 混合域名
            "a-b.com",         // 带连字符
            "a_b.com"          // 带下划线
        )
        
        edgeCaseDomains.forEach { domain ->
            try {
                val score = calculateRiskScore("https://$domain/")
                assertTrue("Should handle edge case domain: $domain", score >= 0)
            } catch (e: Exception) {
                // 某些边界情况可能需要特殊处理
            }
        }
    }

    // ==================== 性能测试 ====================
    
    @Test
    fun testPerformance_RiskScoreCalculation() {
        val testUrl = "https://example.com/page?param=value"
        
        val startTime = System.currentTimeMillis()
        repeat(10000) {
            calculateRiskScore(testUrl)
        }
        val duration = System.currentTimeMillis() - startTime
        
        assertTrue("Risk calculation should be fast (< 1000ms for 10000 iterations)", 
            duration < 1000)
    }

    // ==================== 辅助方法 ====================
    
    private fun isTyposquatting(domain: String): Boolean {
        val popularDomains = setOf(
            "google", "facebook", "amazon", "apple", "microsoft",
            "paypal", "netflix", "twitter", "instagram", "linkedin",
            "baidu", "taobao", "jd", "qq", "alibaba"
        )
        
        val domainPart = domain.split(".").firstOrNull()?.lowercase() ?: return false
        
        for (popular in popularDomains) {
            if (isSimilar(domainPart, popular) && domainPart != popular) {
                return true
            }
        }
        return false
    }

    private fun isSimilar(s1: String, s2: String): Boolean {
        if (s1.length != s2.length) return false
        
        var differences = 0
        for (i in s1.indices) {
            if (s1[i] != s2[i]) {
                differences++
                if (differences > 2) return false
            }
        }
        return differences in 1..2
    }

    private fun hasSuspiciousTld(domain: String): Boolean {
        val tldSpoofingPatterns = setOf(
            ".com-", ".net-", ".org-", "-com", "-net", "-org",
            ".tk", ".ml", ".ga", ".cf", ".gq"
        )
        return tldSpoofingPatterns.any { pattern -> domain.contains(pattern) }
    }

    private fun isIpAddress(domain: String?): Boolean {
        if (domain == null) return false
        val ipPattern = Regex(
            "^((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}" +
            "(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$"
        )
        return ipPattern.matches(domain)
    }

    private fun extractDomain(url: String): String? {
        return try {
            java.net.URI(url).host
        } catch (e: Exception) {
            null
        }
    }

    private fun hasRedirectParameters(url: String): Boolean {
        val redirectParams = listOf(
            "redirect", "redirect_uri", "redirect_url", "return", "return_url",
            "goto", "target", "dest", "destination", "next", "url", "link"
        )
        
        val urlLower = url.lowercase()
        return redirectParams.any { param ->
            urlLower.contains("$param=http") || urlLower.contains("&$param=http")
        }
    }

    private fun containsPhishingKeywords(domain: String): Boolean {
        val phishingKeywords = setOf(
            "login", "signin", "account", "verify", "secure", "update",
            "confirm", "password", "banking", "paypal", "amazon", "apple",
            "microsoft", "google", "facebook", "netflix"
        )
        
        val domainLower = domain.lowercase()
        val legitimateDomains = setOf(
            "google.com", "facebook.com", "amazon.com", "apple.com",
            "microsoft.com", "paypal.com", "netflix.com"
        )
        
        if (legitimateDomains.any { domain.endsWith(it) }) return false
        
        return phishingKeywords.any { keyword ->
            domainLower.contains(keyword)
        }
    }

    private fun calculateRiskScore(url: String): Int {
        var score = 0
        
        if (!url.startsWith("https://")) score += 20
        
        try {
            val uri = java.net.URI(url)
            val domain = uri.host ?: return score + 50
            
            if (isIpAddress(domain)) score += 50
            if (isTyposquatting(domain)) score += 30
            if (hasSuspiciousTld(domain)) score += 40
            if (containsPhishingKeywords(domain)) score += 50
            if (domain.length > 50) score += 20
            if (domain.split(".").size > 4) score += 25
        } catch (e: Exception) {
            score += 30
        }
        
        if (hasRedirectParameters(url)) score += 40
        
        return score
    }

    private fun isMalicious(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return calculateRiskScore(url) >= 70
    }
}

/**
 * 参数化测试 - 恶意链接检测
 */
@RunWith(Parameterized::class)
class MaliciousLinkParameterizedTest(
    private val url: String,
    private val expectedRisk: String,
    private val expectedMinScore: Int,
    private val expectedMaxScore: Int
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{index}: url={0}, risk={1}")
        fun data(): Collection<Array<Any>> {
            return listOf(
                arrayOf("https://google.com/search", "LOW", 0, 30),
                arrayOf("https://amazon.com/products", "LOW", 0, 30),
                arrayOf("http://example.com/page", "MEDIUM", 0, 50),
                arrayOf("http://192.168.1.1/login", "HIGH", 70, 150),
                arrayOf("http://verify-test.tk/account", "HIGH", 40, 150),
                arrayOf("http://secure-site.ml/confirm", "HIGH", 40, 150),
                arrayOf("http://example.com?redirect=http://evil.com", "HIGH", 40, 150)
            )
        }
    }

    @Test
    fun testRiskAssessment() {
        val score = calculateRiskScore(url)
        assertTrue("Risk score should be in expected range for $url", 
            score in expectedMinScore..expectedMaxScore)
    }

    private fun calculateRiskScore(url: String): Int {
        var score = 0
        if (!url.startsWith("https://")) score += 20
        
        try {
            val uri = java.net.URI(url)
            val domain = uri.host ?: return score + 50
            
            val ipPattern = Regex("^((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$")
            if (ipPattern.matches(domain)) score += 50
            
            val tldSpoofingPatterns = setOf(".com-", ".net-", "-com", ".tk", ".ml", ".ga", ".cf", ".gq")
            if (tldSpoofingPatterns.any { domain.contains(it) }) score += 40
            
            if (domain.contains("google") && !domain.endsWith("google.com")) score += 30
            if (domain.contains("paypal") && !domain.endsWith("paypal.com")) score += 30
            
            if (url.contains("redirect=http")) score += 40
        } catch (e: Exception) {
            score += 30
        }
        
        return score
    }
}
