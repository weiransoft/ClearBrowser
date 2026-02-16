package com.clearbrowser.performance

import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern

object PerformanceOptimizations {
    
    private val messageDigestPool = ThreadLocal<MessageDigest>()
    
    private val urlCache = ConcurrentHashMap<String, CachedUrlComponents>()
    
    private val regexCache = ConcurrentHashMap<String, Pattern>()
    
    private val hashCache = ConcurrentHashMap<String, String>()
    
    private const val MAX_CACHE_SIZE = 10000
    
    data class CachedUrlComponents(
        val protocol: String,
        val host: String,
        val path: String,
        val query: String?,
        val isHttps: Boolean
    )
    
    fun getSha256Hash(input: String): String {
        hashCache[input]?.let { return it }
        
        val md = messageDigestPool.get() ?: run {
            MessageDigest.getInstance("SHA-256").also { messageDigestPool.set(it) }
        }
        
        md.reset()
        val digest = md.digest(input.toByteArray())
        val hash = digest.joinToString("") { "%02x".format(it) }
        
        if (hashCache.size < MAX_CACHE_SIZE) {
            hashCache[input] = hash
        }
        
        return hash
    }
    
    fun parseUrl(url: String): CachedUrlComponents? {
        urlCache[url]?.let { return it }
        
        try {
            val protocolEnd = url.indexOf("://")
            if (protocolEnd == -1) return null
            
            val protocol = url.substring(0, protocolEnd)
            val rest = url.substring(protocolEnd + 3)
            
            val pathStart = rest.indexOf('/')
            val queryStart = rest.indexOf('?')
            
            val host = if (pathStart != -1) {
                rest.substring(0, pathStart)
            } else if (queryStart != -1) {
                rest.substring(0, queryStart)
            } else {
                rest
            }
            
            val path = if (pathStart != -1) {
                if (queryStart != -1) {
                    rest.substring(pathStart, queryStart)
                } else {
                    rest.substring(pathStart)
                }
            } else {
                "/"
            }
            
            val query = if (queryStart != -1) {
                rest.substring(queryStart + 1)
            } else {
                null
            }
            
            val components = CachedUrlComponents(
                protocol = protocol.lowercase(),
                host = host.lowercase(),
                path = path.lowercase(),
                query = query,
                isHttps = protocol.equals("https", ignoreCase = true)
            )
            
            if (urlCache.size < MAX_CACHE_SIZE) {
                urlCache[url] = components
            }
            
            return components
        } catch (e: Exception) {
            return null
        }
    }
    
    fun getOrCreatePattern(regex: String, flags: Int = 0): Pattern {
        val key = "$regex:$flags"
        return regexCache.getOrPut(key) {
            Pattern.compile(regex, flags)
        }
    }
    
    fun matchesPattern(input: String, pattern: Pattern): Boolean {
        val matcher = pattern.matcher(input)
        return matcher.matches()
    }
    
    fun containsPattern(input: String, pattern: Pattern): Boolean {
        val matcher = pattern.matcher(input)
        return matcher.find()
    }
    
    fun clearCaches() {
        urlCache.clear()
        hashCache.clear()
        regexCache.clear()
    }
    
    fun getCacheStats(): Map<String, Int> {
        return mapOf(
            "urlCache" to urlCache.size,
            "hashCache" to hashCache.size,
            "regexCache" to regexCache.size
        )
    }
    
    fun <K, V> createLruCache(maxSize: Int): MutableMap<K, V> {
        return object : LinkedHashMap<K, V>(maxSize, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean {
                return size > maxSize
            }
        }
    }
    
    private val trustedDomains = hashSetOf(
        "google.com", "youtube.com", "facebook.com", "twitter.com", "instagram.com",
        "linkedin.com", "github.com", "microsoft.com", "apple.com", "amazon.com",
        "baidu.com", "taobao.com", "jd.com", "qq.com", "weixin.qq.com",
        "sina.com.cn", "163.com", "sohu.com", "zhihu.com", "bilibili.com",
        "alipay.com", "tmall.com", "douyin.com", "tiktok.com", "bytedance.com"
    )
    
    fun isTrustedDomain(host: String): Boolean {
        val lowerHost = host.lowercase()
        if (trustedDomains.contains(lowerHost)) return true
        
        for (domain in trustedDomains) {
            if (lowerHost.endsWith(".$domain")) return true
        }
        
        return false
    }
    
    private val suspiciousTlds = hashSetOf(
        "tk", "ml", "ga", "cf", "gq", "xyz", "top", "wang", "vip", "club", "online", "site"
    )
    
    fun hasSuspiciousTld(host: String): Boolean {
        val parts = host.split(".")
        if (parts.isEmpty()) return false
        return suspiciousTlds.contains(parts.last().lowercase())
    }
    
    private val adKeywords = hashSetOf(
        "ads", "ad", "adv", "advert", "advertisement", "banner", "promo",
        "sponsor", "tracking", "tracker", "analytics", "pixel", "beacon"
    )
    
    fun containsAdKeyword(url: String): Boolean {
        val lower = url.lowercase()
        for (keyword in adKeywords) {
            if (lower.contains(keyword)) return true
        }
        return false
    }
    
    private val suspiciousPorts = hashSetOf(
        8007, 8008, 8080, 8888, 2087, 2082, 2083, 2095, 2096
    )
    
    fun hasSuspiciousPort(url: String): Boolean {
        val portPattern = getOrCreatePattern(":(\\d+)(?:/|$)")
        val matcher = portPattern.matcher(url)
        if (matcher.find()) {
            val port = matcher.group(1).toIntOrNull()
            return port != null && suspiciousPorts.contains(port)
        }
        return false
    }
    
    fun fastUrlCheck(url: String): FastCheckResult {
        val components = parseUrl(url) ?: return FastCheckResult(url, 0, emptyList())
        
        val risks = mutableListOf<String>()
        var riskScore = 0
        
        if (!components.isHttps) {
            riskScore += 10
            risks.add("insecure_protocol")
        }
        
        if (hasSuspiciousTld(components.host)) {
            riskScore += 25
            risks.add("suspicious_tld")
        }
        
        if (containsAdKeyword(url)) {
            riskScore += 20
            risks.add("ad_keyword")
        }
        
        if (hasSuspiciousPort(url)) {
            riskScore += 30
            risks.add("suspicious_port")
        }
        
        val ipPattern = getOrCreatePattern("^\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}$")
        if (matchesPattern(components.host, ipPattern)) {
            riskScore += 35
            risks.add("ip_address_host")
        }
        
        return FastCheckResult(url, riskScore, risks)
    }
    
    data class FastCheckResult(
        val url: String,
        val riskScore: Int,
        val risks: List<String>
    ) {
        val isSuspicious: Boolean get() = riskScore >= 40
        val isHighRisk: Boolean get() = riskScore >= 60
    }
}
