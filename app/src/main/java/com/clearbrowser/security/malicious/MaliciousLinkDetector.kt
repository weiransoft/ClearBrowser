package com.clearbrowser.security.malicious

import android.content.Context
import com.clearbrowser.ClearBrowserApp
import com.clearbrowser.data.database.entity.MaliciousUrlEntity
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

class MaliciousLinkDetector private constructor(
    private val context: Context
) {
    private val maliciousUrlDao by lazy {
        ClearBrowserApp.instance.database.maliciousUrlDao()
    }
    
    private val blockStatisticsDao by lazy {
        ClearBrowserApp.instance.database.blockStatisticsDao()
    }

    private val blacklist = ConcurrentHashMap<String, MaliciousUrlEntity>()
    private val domainBlacklist = ConcurrentHashMap<String, Boolean>()
    private val suspiciousDomainPatterns = mutableListOf<SuspiciousPattern>()
    
    private val phishingKeywords = setOf(
        "login", "signin", "account", "verify", "secure", "update",
        "confirm", "password", "banking", "paypal", "amazon", "apple",
        "microsoft", "google", "facebook", "netflix", "spotify"
    )
    
    private val tldSpoofingPatterns = setOf(
        ".com-", ".net-", ".org-", "-com", "-net", "-org",
        ".tk", ".ml", ".ga", ".cf", ".gq"
    )

    suspend fun loadBlacklist() = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        try {
            DebugLog.d(LogTags.MALICIOUS) { "Loading malicious link blacklist..." }
            
            initSuspiciousPatterns()
            loadFromDatabase()
            
            val duration = System.currentTimeMillis() - startTime
            DebugLog.d(LogTags.MALICIOUS) { 
                "Malicious link detector initialized: ${blacklist.size} URLs, ${domainBlacklist.size} domains in ${DebugLog.formatDuration(duration)}"
            }
        } catch (e: Exception) {
            DebugLog.e(LogTags.MALICIOUS, "Failed to load blacklist", e)
        }
    }

    private suspend fun loadFromDatabase() = withContext(Dispatchers.IO) {
        try {
            val count = maliciousUrlDao.getCount()
            DebugLog.d(LogTags.MALICIOUS) { "Total malicious entries in database: $count" }
            
            val domains = maliciousUrlDao.getDomains(100000)
            domains.forEach { domain ->
                domainBlacklist[domain.lowercase()] = true
            }
            
            DebugLog.d(LogTags.MALICIOUS) { "Loaded ${domainBlacklist.size} domains from database" }
        } catch (e: Exception) {
            DebugLog.e(LogTags.MALICIOUS, "Failed to load from database", e)
        }
    }

    private fun initSuspiciousPatterns() {
        suspiciousDomainPatterns.apply {
            add(SuspiciousPattern("typosquatting", 30) { domain ->
                isTyposquatting(domain)
            })
            add(SuspiciousPattern("suspicious_tld", 40) { domain ->
                hasSuspiciousTld(domain)
            })
            add(SuspiciousPattern("phishing_keywords", 50) { domain ->
                containsPhishingKeywords(domain)
            })
            add(SuspiciousPattern("long_domain", 20) { domain ->
                domain.length > 50
            })
            add(SuspiciousPattern("many_subdomains", 25) { domain ->
                domain.split(".").size > 4
            })
            add(SuspiciousPattern("numeric_domain", 35) { domain ->
                domain.matches(Regex(".*\\d{4,}.*"))
            })
        }
        DebugLog.d(LogTags.MALICIOUS) { "Initialized ${suspiciousDomainPatterns.size} suspicious patterns" }
    }

    fun isMalicious(url: String): Boolean {
        if (url.isBlank()) return false
        
        try {
            val uri = URI(url)
            val domain = uri.host ?: return false
            val domainLower = domain.lowercase()
            
            if (domainBlacklist.containsKey(domainLower)) {
                DebugLog.d(LogTags.MALICIOUS) { "URL blocked by domain blacklist: $domainLower" }
                return true
            }
            
            for (blacklistedDomain in domainBlacklist.keys) {
                if (domainLower.endsWith(".$blacklistedDomain") || domainLower == blacklistedDomain) {
                    DebugLog.d(LogTags.MALICIOUS) { "URL blocked by subdomain match: $domainLower -> $blacklistedDomain" }
                    return true
                }
            }
            
            val urlHash = hashUrl(url)
            if (blacklist.containsKey(urlHash)) {
                DebugLog.d(LogTags.MALICIOUS) { "URL blocked by URL hash: $url" }
                return true
            }
            
            val riskScore = calculateRiskScore(url, domain)
            if (riskScore >= RISK_THRESHOLD) {
                DebugLog.d(LogTags.MALICIOUS) { "URL blocked by risk score: $url (score=$riskScore)" }
                return true
            }
            
            return false
        } catch (e: Exception) {
            DebugLog.w(LogTags.MALICIOUS) { "Failed to parse URL: $url" }
            return false
        }
    }

    fun calculateRiskScore(url: String, domain: String): Int {
        var score = 0
        
        if (!url.startsWith("https://")) {
            score += 20
        }
        
        if (containsSuspiciousCharacters(url)) {
            score += 30
        }
        
        if (hasRedirectParameters(url)) {
            score += 40
        }
        
        if (isIpAddress(domain)) {
            score += 50
        }
        
        for (pattern in suspiciousDomainPatterns) {
            if (pattern.checker(domain)) {
                score += pattern.score
            }
        }
        
        return score
    }

    private fun isTyposquatting(domain: String): Boolean {
        val popularDomains = setOf(
            "google", "facebook", "amazon", "apple", "microsoft",
            "paypal", "netflix", "twitter", "instagram", "linkedin",
            "alibaba", "taobao", "jd", "baidu", "qq", "weibo"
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
        val distance = levenshteinDistance(s1, s2)
        val maxAllowedDistance = maxOf(2, (maxOf(s1.length, s2.length) * 0.2).toInt())
        return distance in 1..maxAllowedDistance
    }
    
    private fun levenshteinDistance(s1: String, s2: String): Int {
        val len1 = s1.length
        val len2 = s2.length
        
        val dp = Array(len1 + 1) { IntArray(len2 + 1) }
        
        for (i in 0..len1) dp[i][0] = i
        for (j in 0..len2) dp[0][j] = j
        
        for (i in 1..len1) {
            for (j in 1..len2) {
                val cost = if (s1[i - 1].lowercaseChar() == s2[j - 1].lowercaseChar()) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + cost
                )
            }
        }
        
        return dp[len1][len2]
    }

    private fun hasSuspiciousTld(domain: String): Boolean {
        return tldSpoofingPatterns.any { pattern ->
            domain.contains(pattern)
        }
    }

    private fun containsPhishingKeywords(domain: String): Boolean {
        val domainLower = domain.lowercase()
        return phishingKeywords.any { keyword ->
            domainLower.contains(keyword) && !isLegitimateDomain(domain, keyword)
        }
    }

    private fun isLegitimateDomain(domain: String, keyword: String): Boolean {
        val legitimatePatterns = mapOf(
            "google" to listOf("google.com", "googleapis.com", "googleusercontent.com", "google.com.hk", "google.cn"),
            "facebook" to listOf("facebook.com", "fbcdn.net", "fbsbx.com"),
            "amazon" to listOf("amazon.com", "amazonaws.com", "cloudfront.net", "amazon.cn"),
            "apple" to listOf("apple.com", "icloud.com", "cdn-apple.com"),
            "microsoft" to listOf("microsoft.com", "azure.com", "office.com", "live.com"),
            "paypal" to listOf("paypal.com", "paypalobjects.com"),
            "netflix" to listOf("netflix.com", "nflxext.com", "nflximg.net"),
            "twitter" to listOf("twitter.com", "twimg.com", "t.co", "x.com"),
            "instagram" to listOf("instagram.com", "cdninstagram.com", "fbcdn.net"),
            "linkedin" to listOf("linkedin.com", "licdn.com"),
            "baidu" to listOf("baidu.com", "bdstatic.com", "baidustatic.com"),
            "qq" to listOf("qq.com", "qpic.cn", "gtimg.cn"),
            "taobao" to listOf("taobao.com", "tbcdn.cn", "alicdn.com"),
            "alibaba" to listOf("alibaba.com", "alicdn.com", "aliyun.com")
        )
        
        val legitimateList = legitimatePatterns[keyword] ?: return false
        return legitimateList.any { domain.endsWith(it) }
    }

    private fun containsSuspiciousCharacters(url: String): Boolean {
        val suspiciousPatterns = listOf(
            Regex("%[0-9A-Fa-f]{2}"),
            Regex("@[^@]*@"),
            Regex("//[^/]*//"),
            Regex("\\.\\."),
            Regex("[\\x00-\\x1F]")
        )
        
        return suspiciousPatterns.any { it.containsMatchIn(url) }
    }

    private fun hasRedirectParameters(url: String): Boolean {
        val redirectParams = listOf(
            "redirect", "redirect_uri", "redirect_url", "return", "return_url",
            "goto", "target", "dest", "destination", "next", "url", "link"
        )
        
        val urlLower = url.lowercase()
        return redirectParams.any { param ->
            urlLower.contains("$param=") || urlLower.contains("&$param=")
        }
    }

    private fun isIpAddress(domain: String): Boolean {
        val ipPattern = Regex(
            "^((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}" +
            "(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$"
        )
        return ipPattern.matches(domain)
    }

    private fun hashUrl(url: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest(url.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    suspend fun addToBlacklist(url: String, threatType: Int, riskScore: Int) = withContext(Dispatchers.IO) {
        DebugLog.d(LogTags.MALICIOUS) { "Adding to blacklist: $url (threatType=$threatType, riskScore=$riskScore)" }
        
        val urlHash = hashUrl(url)
        val entity = MaliciousUrlEntity(
            urlHash = urlHash,
            url = url,
            threatType = threatType,
            riskScore = riskScore
        )
        maliciousUrlDao.insert(entity)
        blacklist[urlHash] = entity
        
        if (!url.contains("/") && url.contains(".")) {
            domainBlacklist[url.lowercase()] = true
        }
        
        DebugLog.d(LogTags.MALICIOUS) { "Blacklist entry added successfully" }
    }

    suspend fun recordBlocked(url: String) = withContext(Dispatchers.IO) {
        blockStatisticsDao.recordThreatBlocked()
    }

    fun getThreatInfo(url: String): ThreatInfo? {
        try {
            val uri = URI(url)
            val domain = uri.host ?: return null
            val riskScore = calculateRiskScore(url, domain)
            
            return ThreatInfo(
                url = url,
                domain = domain,
                riskScore = riskScore,
                isMalicious = riskScore >= RISK_THRESHOLD || isMalicious(url),
                threats = identifyThreats(url, domain)
            )
        } catch (e: Exception) {
            return null
        }
    }

    private fun identifyThreats(url: String, domain: String): List<ThreatType> {
        val threats = mutableListOf<ThreatType>()
        
        if (domainBlacklist.containsKey(domain.lowercase())) threats.add(ThreatType.MALWARE)
        if (isTyposquatting(domain)) threats.add(ThreatType.TYPOSQUATTING)
        if (hasSuspiciousTld(domain)) threats.add(ThreatType.SUSPICIOUS_TLD)
        if (containsPhishingKeywords(domain)) threats.add(ThreatType.PHISHING_KEYWORDS)
        if (hasRedirectParameters(url)) threats.add(ThreatType.SUSPICIOUS_REDIRECT)
        if (isIpAddress(domain)) threats.add(ThreatType.IP_ADDRESS)
        if (!url.startsWith("https://")) threats.add(ThreatType.UNSAFE_CONNECTION)
        
        return threats
    }

    fun addDomainToBlacklist(domain: String) {
        domainBlacklist[domain.lowercase()] = true
        DebugLog.d(LogTags.MALICIOUS) { "Domain added to blacklist: $domain" }
    }

    fun getBlacklistSize(): Int = domainBlacklist.size

    data class SuspiciousPattern(
        val name: String,
        val score: Int,
        val checker: (String) -> Boolean
    )

    data class ThreatInfo(
        val url: String,
        val domain: String,
        val riskScore: Int,
        val isMalicious: Boolean,
        val threats: List<ThreatType>
    )

    enum class ThreatType {
        TYPOSQUATTING,
        SUSPICIOUS_TLD,
        PHISHING_KEYWORDS,
        SUSPICIOUS_REDIRECT,
        IP_ADDRESS,
        UNSAFE_CONNECTION,
        MALWARE,
        UNWANTED_SOFTWARE
    }

    companion object {
        private const val RISK_THRESHOLD = 70
        
        @Volatile
        private var instance: MaliciousLinkDetector? = null
        
        fun getInstance(context: Context): MaliciousLinkDetector {
            return instance ?: synchronized(this) {
                instance ?: MaliciousLinkDetector(context.applicationContext).also { 
                    instance = it
                    DebugLog.d(LogTags.MALICIOUS) { "MaliciousLinkDetector instance created" }
                }
            }
        }
    }
}
