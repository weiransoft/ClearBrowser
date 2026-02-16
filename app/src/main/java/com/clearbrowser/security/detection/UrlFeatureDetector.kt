package com.clearbrowser.security.detection

import android.net.Uri
import com.clearbrowser.performance.algorithm.AhoCorasick
import java.util.regex.Pattern

class UrlFeatureDetector {
    
    data class UrlAnalysisResult(
        val riskScore: Int,
        val confidence: Float,
        val type: ThreatDetectionEngine.ThreatType,
        val reasons: List<String>
    )
    
    private data class Feature(
        val name: String,
        val weight: Int,
        val type: ThreatDetectionEngine.ThreatType
    )
    
    private val suspiciousPorts = hashSetOf(
        8007, 8008, 8888, 9000, 9999
    )
    
    private val suspiciousTlds = hashSetOf(
        "xyz", "top", "club", "win", "loan", "click", "link", "work",
        "tk", "ml", "ga", "cf", "gq", "pw"
    )
    
    private val adKeywordMatcher = AhoCorasick<String>().apply {
        listOf(
            "doubleclick", "googlesyndication", "googletag", "adsense",
            "pagead", "adserv", "adclick", "adview", "adtrack",
            "bannerad", "popupad", "popunder", "affiliate"
        ).forEach { addPattern(it.lowercase(), it) }
        build()
    }
    
    private val trackerKeywordMatcher = AhoCorasick<String>().apply {
        listOf(
            "analytics", "tracking", "pixel", "beacon", "tongji", "cnzz",
            "stat.", "counter", "telemetry"
        ).forEach { addPattern(it.lowercase(), it) }
        build()
    }
    
    private val maliciousKeywordMatcher = AhoCorasick<String>().apply {
        listOf(
            "malware", "phishing", "scam", "fraud", "hack", "crack", "warez",
            "pirate", "keygen", "serial", "patch", "activat"
        ).forEach { addPattern(it.lowercase(), it) }
        build()
    }
    
    private val redirectKeywords = hashSetOf(
        "redirect=", "goto=", "forward=", "jump=", "redir=", "url=",
        "target=", "dest=", "nexturl="
    )
    
    private val hexSubdomainPattern = Pattern.compile("^[a-f0-9]{12,}$", Pattern.CASE_INSENSITIVE)
    private val datePattern = Pattern.compile("\\d{1,2}[dD]\\d+[a-f0-9]+")
    private val ipAddressPattern = Pattern.compile("^\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}$")
    private val suspiciousPathPattern = Pattern.compile("/[a-f0-9]{24,}")
    
    private val trustedDomainTrie = com.clearbrowser.performance.algorithm.DomainTrie<Boolean>().apply {
        setOf(
            "google.com", "googleapis.com", "googleusercontent.com", "gstatic.com",
            "facebook.com", "fbcdn.net", "twitter.com", "twimg.com",
            "microsoft.com", "msn.com", "live.com", "office.com",
            "apple.com", "icloud.com", "amazon.com", "amazonaws.com",
            "cloudflare.com", "cloudfront.net", "akamai.net",
            "bing.com", "baidu.com", "qq.com", "taobao.com", "tmall.com",
            "jd.com", "weibo.com", "zhihu.com", "csdn.net", "juejin.cn",
            "github.com", "githubusercontent.com", "githubassets.com"
        ).forEach { insert(it, true) }
    }
    
    fun analyze(url: String, pageUrl: String): UrlAnalysisResult {
        val features = mutableListOf<Feature>()
        val reasons = mutableListOf<String>()
        
        try {
            val uri = Uri.parse(url)
            val host = uri.host?.lowercase() ?: return UrlAnalysisResult(0, 0f, ThreatDetectionEngine.ThreatType.UNKNOWN, emptyList())
            val path = uri.path?.lowercase() ?: "/"
            val query = uri.query?.lowercase() ?: ""
            val port = if (uri.port > 0) uri.port else getDefaultPort(uri.scheme)
            val fullUrl = url.lowercase()
            
            if (isTrustedDomain(host)) {
                return UrlAnalysisResult(0, 0f, ThreatDetectionEngine.ThreatType.UNKNOWN, emptyList())
            }
            
            analyzePort(port, features, reasons)
            analyzeTld(host, features, reasons)
            analyzeHost(host, features, reasons)
            analyzePath(path, features, reasons)
            analyzeQuery(query, features, reasons)
            analyzeKeywords(fullUrl, features, reasons)
            
        } catch (e: Exception) {
            return UrlAnalysisResult(0, 0f, ThreatDetectionEngine.ThreatType.UNKNOWN, listOf("url_parse_error"))
        }
        
        val totalRisk = minOf(features.sumOf { it.weight }, 100)
        val dominantFeature = features.maxByOrNull { it.weight }
        val confidence = if (features.isNotEmpty()) {
            minOf(features.size * 0.12f + features.sumOf { it.weight } * 0.008f, 0.95f)
        } else 0f
        
        return UrlAnalysisResult(
            riskScore = totalRisk,
            confidence = confidence,
            type = dominantFeature?.type ?: ThreatDetectionEngine.ThreatType.UNKNOWN,
            reasons = reasons.distinct()
        )
    }
    
    private fun getDefaultPort(scheme: String?): Int {
        return when (scheme?.lowercase()) {
            "https" -> 443
            "http" -> 80
            else -> 80
        }
    }
    
    private fun isTrustedDomain(host: String): Boolean {
        return trustedDomainTrie.matchesAny(host)
    }
    
    private fun analyzePort(port: Int, features: MutableList<Feature>, reasons: MutableList<String>) {
        if (port in suspiciousPorts) {
            features.add(Feature("suspicious_port", 50, ThreatDetectionEngine.ThreatType.SUSPICIOUS_SCRIPT))
            reasons.add("port_$port")
        }
    }
    
    private fun analyzeTld(host: String, features: MutableList<Feature>, reasons: MutableList<String>) {
        val parts = host.split(".")
        if (parts.isNotEmpty()) {
            val tld = parts.last()
            if (tld in suspiciousTlds) {
                features.add(Feature("suspicious_tld", 35, ThreatDetectionEngine.ThreatType.MALICIOUS_LINK))
                reasons.add("tld.$tld")
            }
        }
    }
    
    private fun analyzeHost(host: String, features: MutableList<Feature>, reasons: MutableList<String>) {
        if (ipAddressPattern.matcher(host).matches()) {
            features.add(Feature("ip_address_host", 40, ThreatDetectionEngine.ThreatType.MALICIOUS_LINK))
            reasons.add("ip_host")
        }
        
        val parts = host.split(".")
        if (parts.size > 4) {
            features.add(Feature("deep_subdomain", 20, ThreatDetectionEngine.ThreatType.SUSPICIOUS_SCRIPT))
            reasons.add("deep_subdomain")
        }
        
        if (parts.isNotEmpty() && hexSubdomainPattern.matcher(parts[0]).matches()) {
            features.add(Feature("hex_subdomain", 45, ThreatDetectionEngine.ThreatType.HIDDEN_REDIRECT))
            reasons.add("hex_subdomain")
        }
        
        if (datePattern.matcher(host).find()) {
            features.add(Feature("date_in_host", 40, ThreatDetectionEngine.ThreatType.HIDDEN_REDIRECT))
            reasons.add("date_pattern_host")
        }
    }
    
    private fun analyzePath(path: String, features: MutableList<Feature>, reasons: MutableList<String>) {
        if (suspiciousPathPattern.matcher(path).find()) {
            features.add(Feature("suspicious_path", 30, ThreatDetectionEngine.ThreatType.HIDDEN_REDIRECT))
            reasons.add("hash_path")
        }
        
        if (datePattern.matcher(path).find()) {
            features.add(Feature("date_in_path", 35, ThreatDetectionEngine.ThreatType.HIDDEN_REDIRECT))
            reasons.add("date_pattern_path")
        }
        
        if (path.contains("/ad/") || path.contains("/ads/") || path.contains("/banner/")) {
            features.add(Feature("ad_path", 30, ThreatDetectionEngine.ThreatType.AD))
            reasons.add("ad_path")
        }
        
        if (path.contains("/track") || path.contains("/pixel") || path.contains("/beacon")) {
            features.add(Feature("tracking_path", 35, ThreatDetectionEngine.ThreatType.TRACKER))
            reasons.add("tracking_path")
        }
    }
    
    private fun analyzeQuery(query: String, features: MutableList<Feature>, reasons: MutableList<String>) {
        for (keyword in redirectKeywords) {
            if (query.contains(keyword)) {
                features.add(Feature("redirect_param", 40, ThreatDetectionEngine.ThreatType.HIDDEN_REDIRECT))
                reasons.add("redirect_query")
                break
            }
        }
    }
    
    private fun analyzeKeywords(fullUrl: String, features: MutableList<Feature>, reasons: MutableList<String>) {
        if (adKeywordMatcher.containsAny(fullUrl)) {
            features.add(Feature("ad_keyword", 30, ThreatDetectionEngine.ThreatType.AD))
            reasons.add("ad_keyword")
        }
        
        if (trackerKeywordMatcher.containsAny(fullUrl)) {
            features.add(Feature("tracker_keyword", 25, ThreatDetectionEngine.ThreatType.TRACKER))
            reasons.add("tracker_keyword")
        }
        
        if (maliciousKeywordMatcher.containsAny(fullUrl)) {
            features.add(Feature("malicious_keyword", 50, ThreatDetectionEngine.ThreatType.MALICIOUS_LINK))
            reasons.add("malicious_keyword")
        }
    }
}
