package com.clearbrowser.security.detection

import android.content.Context
import com.clearbrowser.security.config.AdBlockerConfig
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import com.clearbrowser.util.UrlUtils
import java.net.URI
import java.util.concurrent.ConcurrentHashMap

class MultiDimensionalFeatureDetector(
    private val config: AdBlockerConfig
) {
    
    data class FeatureVector(
        val url: String,
        val domain: String,
        val rootDomain: String,
        val path: String,
        val query: String,
        val resourceType: ResourceType,
        val isHttps: Boolean,
        val port: Int,
        val pathDepth: Int,
        val queryParamCount: Int,
        val hasSuspiciousKeywords: Boolean,
        val hasAdKeywords: Boolean,
        val hasTrackerKeywords: Boolean,
        val hasSafeKeywords: Boolean,
        val isImageResource: Boolean,
        val isCdnResource: Boolean,
        val isTrustedDomain: Boolean,
        val isSameDomain: Boolean,
        val isSameRootDomain: Boolean,
        val pathEntropy: Double,
        val domainEntropy: Double
    )
    
    data class DetectionResult(
        val isAd: Boolean,
        val confidence: Double,
        val riskScore: Int,
        val threatType: ThreatType,
        val reasons: List<String>,
        val features: FeatureVector
    )
    
    enum class ResourceType {
        MAIN_FRAME, SUB_FRAME, SCRIPT, STYLESHEET, IMAGE, FONT, MEDIA, XHR, OTHER
    }
    
    enum class ThreatType {
        AD, TRACKER, MALICIOUS, SUSPICIOUS, UNKNOWN, SAFE
    }
    
    private val domainHistory = ConcurrentHashMap<String, DomainHistory>()
    
    fun analyze(
        url: String,
        pageUrl: String,
        resourceType: ResourceType = ResourceType.OTHER
    ): DetectionResult {
        val features = extractFeatures(url, pageUrl, resourceType)
        val scores = calculateScores(features)
        
        val isAd = scores.confidence >= config.thresholds.adConfidence
        val riskScore = calculateRiskScore(scores, features)
        val threatType = determineThreatType(scores, features)
        val reasons = collectReasons(scores, features)
        
        updateDomainHistory(features.domain, !isAd)
        
        return DetectionResult(
            isAd = isAd,
            confidence = scores.confidence,
            riskScore = riskScore,
            threatType = threatType,
            reasons = reasons,
            features = features
        )
    }
    
    private fun extractFeatures(
        url: String,
        pageUrl: String,
        resourceType: ResourceType
    ): FeatureVector {
        val uri = try { URI(url) } catch (e: Exception) { return createEmptyFeatures(url) }
        
        val domain = uri.host?.lowercase() ?: ""
        val rootDomain = UrlUtils.extractRootDomain(url) ?: ""
        val path = uri.path?.lowercase() ?: ""
        val query = uri.query?.lowercase() ?: ""
        
        val pageDomain = UrlUtils.extractDomain(pageUrl) ?: ""
        val pageRootDomain = UrlUtils.extractRootDomain(pageUrl) ?: ""
        
        val urlLower = url.lowercase()
        
        return FeatureVector(
            url = url,
            domain = domain,
            rootDomain = rootDomain,
            path = path,
            query = query,
            resourceType = resourceType,
            isHttps = uri.scheme?.equals("https", ignoreCase = true) == true,
            port = uri.port.takeIf { it > 0 } ?: (if (uri.scheme == "https") 443 else 80),
            pathDepth = path.split("/").filter { it.isNotEmpty() }.size,
            queryParamCount = if (query.isNotEmpty()) query.split("&").size else 0,
            hasSuspiciousKeywords = checkSuspiciousKeywords(urlLower),
            hasAdKeywords = config.matchesAdKeyword(urlLower),
            hasTrackerKeywords = checkTrackerKeywords(urlLower),
            hasSafeKeywords = checkSafeKeywords(urlLower),
            isImageResource = config.isImageResource(url),
            isCdnResource = config.isCdnResource(url),
            isTrustedDomain = config.isTrustedDomain(domain),
            isSameDomain = domain == pageDomain,
            isSameRootDomain = rootDomain == pageRootDomain && rootDomain.isNotEmpty(),
            pathEntropy = calculateEntropy(path),
            domainEntropy = calculateEntropy(domain)
        )
    }
    
    private fun createEmptyFeatures(url: String): FeatureVector {
        return FeatureVector(
            url = url,
            domain = "",
            rootDomain = "",
            path = "",
            query = "",
            resourceType = ResourceType.OTHER,
            isHttps = false,
            port = 80,
            pathDepth = 0,
            queryParamCount = 0,
            hasSuspiciousKeywords = false,
            hasAdKeywords = false,
            hasTrackerKeywords = false,
            hasSafeKeywords = false,
            isImageResource = false,
            isCdnResource = false,
            isTrustedDomain = false,
            isSameDomain = false,
            isSameRootDomain = false,
            pathEntropy = 0.0,
            domainEntropy = 0.0
        )
    }
    
    private fun checkSuspiciousKeywords(url: String): Boolean {
        return config.patterns.suspiciousTlds.any { url.endsWith(it) } ||
               config.keywords.maliciousKeywords.any { url.contains(it) }
    }
    
    private fun checkTrackerKeywords(url: String): Boolean {
        return config.keywords.trackerKeywords.any { url.contains(it) }
    }
    
    private fun checkSafeKeywords(url: String): Boolean {
        return config.keywords.safePatterns.any { url.contains(it) }
    }
    
    private fun calculateEntropy(str: String): Double {
        if (str.isEmpty()) return 0.0
        
        val freq = str.groupingBy { it }.eachCount()
        val length = str.length.toDouble()
        
        return -freq.values.sumOf { count ->
            val p = count / length
            p * kotlin.math.log2(p)
        }
    }
    
    private fun calculateScores(features: FeatureVector): Scores {
        var adScore = 0.0
        var trackerScore = 0.0
        var suspiciousScore = 0.0
        var safeScore = 0.0
        
        if (features.hasAdKeywords) adScore += 0.4
        if (config.matchesAdPath(features.url)) adScore += 0.3
        
        if (features.hasTrackerKeywords) trackerScore += 0.5
        
        if (features.hasSuspiciousKeywords) suspiciousScore += 0.4
        if (features.port in config.patterns.suspiciousPorts) suspiciousScore += 0.3
        
        if (features.hasSafeKeywords) safeScore += 0.4
        if (features.isTrustedDomain) safeScore += 0.5
        if (features.isImageResource && features.isCdnResource) safeScore += 0.3
        
        if (features.isSameDomain) {
            adScore -= config.penalties.sameDomain
            trackerScore -= config.penalties.sameDomain
        }
        
        if (features.isSameRootDomain) {
            adScore -= config.penalties.sameRootDomain
            trackerScore -= config.penalties.sameRootDomain
        }
        
        if (config.isContentPath(features.path)) {
            adScore -= config.penalties.contentKeyword
            safeScore += 0.2
        }
        
        if (features.isImageResource) {
            adScore -= config.penalties.imageFile
        }
        
        if (features.isCdnResource) {
            adScore -= config.penalties.cdnResource
        }
        
        val history = domainHistory[features.domain]
        if (history != null && history.visitCount > 5) {
            val safeRatio = history.safeCount.toDouble() / history.visitCount
            if (safeRatio > 0.8) {
                safeScore += 0.3
            }
        }
        
        val maxAdScore = maxOf(0.0, adScore)
        val maxTrackerScore = maxOf(0.0, trackerScore)
        val maxSuspiciousScore = maxOf(0.0, suspiciousScore)
        
        val confidence = maxOf(maxAdScore, maxTrackerScore, maxSuspiciousScore) - safeScore
        
        return Scores(
            adScore = maxAdScore,
            trackerScore = maxTrackerScore,
            suspiciousScore = maxSuspiciousScore,
            safeScore = safeScore,
            confidence = confidence.coerceIn(0.0, 1.0)
        )
    }
    
    private fun calculateRiskScore(scores: Scores, features: FeatureVector): Int {
        var score = 0
        
        score += (scores.adScore * 50).toInt()
        score += (scores.trackerScore * 40).toInt()
        score += (scores.suspiciousScore * 30).toInt()
        score -= (scores.safeScore * 30).toInt()
        
        return score.coerceIn(0, 100)
    }
    
    private fun determineThreatType(scores: Scores, features: FeatureVector): ThreatType {
        if (scores.confidence < 0.3) return ThreatType.SAFE
        
        return when {
            scores.adScore >= scores.trackerScore && scores.adScore >= scores.suspiciousScore -> ThreatType.AD
            scores.trackerScore >= scores.suspiciousScore -> ThreatType.TRACKER
            scores.suspiciousScore > 0 -> ThreatType.SUSPICIOUS
            else -> ThreatType.UNKNOWN
        }
    }
    
    private fun collectReasons(scores: Scores, features: FeatureVector): List<String> {
        val reasons = mutableListOf<String>()
        
        if (features.hasAdKeywords) reasons.add("ad_keyword")
        if (config.matchesAdPath(features.url)) reasons.add("ad_path")
        if (features.hasTrackerKeywords) reasons.add("tracker_keyword")
        if (features.hasSuspiciousKeywords) reasons.add("suspicious_content")
        if (features.port in config.patterns.suspiciousPorts) reasons.add("suspicious_port:${features.port}")
        
        if (features.isSameDomain) reasons.add("same_domain")
        if (features.isSameRootDomain) reasons.add("same_root_domain")
        if (features.isTrustedDomain) reasons.add("trusted_domain")
        if (features.isImageResource) reasons.add("image_resource")
        if (features.isCdnResource) reasons.add("cdn_resource")
        
        return reasons.distinct()
    }
    
    private fun updateDomainHistory(domain: String, isSafe: Boolean) {
        if (domain.isEmpty()) return
        
        domainHistory.compute(domain) { _, history ->
            if (history == null) {
                DomainHistory(
                    domain = domain,
                    visitCount = 1,
                    safeCount = if (isSafe) 1 else 0,
                    lastVisit = System.currentTimeMillis()
                )
            } else {
                history.copy(
                    visitCount = history.visitCount + 1,
                    safeCount = history.safeCount + if (isSafe) 1 else 0,
                    lastVisit = System.currentTimeMillis()
                )
            }
        }
    }
    
    private data class Scores(
        val adScore: Double,
        val trackerScore: Double,
        val suspiciousScore: Double,
        val safeScore: Double,
        val confidence: Double
    )
    
    private data class DomainHistory(
        val domain: String,
        val visitCount: Int,
        val safeCount: Int,
        val lastVisit: Long
    )
    
    companion object {
        @Volatile
        private var instance: MultiDimensionalFeatureDetector? = null
        
        fun getInstance(context: Context): MultiDimensionalFeatureDetector {
            return instance ?: synchronized(this) {
                instance ?: MultiDimensionalFeatureDetector(
                    AdBlockerConfig.getInstance(context)
                ).also { instance = it }
            }
        }
    }
}
