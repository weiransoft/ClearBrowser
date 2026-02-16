package com.clearbrowser.security.detection.rules

import android.content.Context
import com.clearbrowser.data.database.entity.FilterRuleEntity
import com.clearbrowser.data.database.entity.MaliciousDomainEntity
import com.clearbrowser.data.database.entity.UserRuleEntity
import com.clearbrowser.performance.algorithm.OptimizedRuleMatcher
import com.clearbrowser.security.detection.ThreatDetectionEngine
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

object RuleFeatureExtractor {
    
    private const val TAG = "RuleFeatureExtractor"
    private const val BATCH_SIZE = 5000
    private const val MAX_DOMAIN_FEATURES = 50000
    private const val MAX_PATTERN_CACHE = 30000
    
    private val adapters = listOf<RuleAdapter>(
        EasyListRuleAdapter(),
        MaliciousDomainAdapter()
    )
    
    private val featureCache = ConcurrentHashMap<String, List<ExtractedFeature>>()
    private val patternCache = ConcurrentHashMap<String, DetectionPattern>()
    
    private val optimizedMatcher = OptimizedRuleMatcher()
    
    private val domainFeatures = ConcurrentHashMap<String, MutableList<ExtractedFeature>>()
    private val keywordFeatures = ConcurrentHashMap<String, MutableList<ExtractedFeature>>()
    private val tldFeatures = ConcurrentHashMap<String, MutableList<ExtractedFeature>>()
    
    private var isInitialized = false
    private var processedCount = 0
    private var useOptimizedMatcher = true
    
    suspend fun initialize(
        filterRules: List<FilterRuleEntity>,
        userRules: List<UserRuleEntity>,
        maliciousDomains: List<MaliciousDomainEntity>
    ) = withContext(Dispatchers.IO) {
        if (isInitialized) {
            DebugLog.d(LogTags.SECURITY) { "RuleFeatureExtractor already initialized" }
            return@withContext
        }
        
        val totalRules = filterRules.size + userRules.size + maliciousDomains.size
        DebugLog.d(LogTags.SECURITY) { 
            "Initializing RuleFeatureExtractor with ${filterRules.size} filter rules, ${userRules.size} user rules, ${maliciousDomains.size} malicious domains" 
        }
        
        clearCaches()
        processedCount = 0
        
        val domainBlacklist = mutableSetOf<String>()
        
        maliciousDomains.take(MAX_DOMAIN_FEATURES).forEach { domain ->
            val trimmed = domain.domain.trim().lowercase()
            if (trimmed.isNotEmpty() && trimmed.length < 50) {
                domainBlacklist.add(trimmed)
            }
        }
        
        domainBlacklist.forEach { domain ->
            val feature = ExtractedFeature(
                name = "malicious_domain",
                value = domain,
                weight = 60,
                threatType = ThreatDetectionEngine.ThreatType.MALICIOUS_LINK,
                source = "malicious_domains",
                category = ExtractedFeature.FeatureCategory.DOMAIN
            )
            indexFeature(feature)
            
            if (useOptimizedMatcher) {
                optimizedMatcher.addDomainFeature(domain, feature)
            }
        }
        
        DebugLog.d(LogTags.SECURITY) { "Indexed ${domainBlacklist.size} malicious domains" }
        
        val urlRules = filterRules.filter { 
            it.ruleType == FilterRuleEntity.TYPE_URL && !it.ruleText.startsWith("@@") 
        }.take(MAX_PATTERN_CACHE)
        
        urlRules.forEach { rule ->
            try {
                val trimmed = rule.ruleText.trim()
                if (trimmed.isNotEmpty() && !trimmed.startsWith("!")) {
                    processDomainRule(trimmed, rule.listName ?: "unknown")
                }
            } catch (e: Exception) {
                // Skip problematic rules
            }
        }
        
        DebugLog.d(LogTags.SECURITY) { "Indexed ${domainFeatures.size} domain features from filter rules" }
        
        userRules.forEach { rule ->
            try {
                processRule(rule.ruleText, "user_rule")
            } catch (e: Exception) {
                // Skip problematic rules
            }
        }
        
        if (useOptimizedMatcher) {
            optimizedMatcher.build()
            DebugLog.d(LogTags.SECURITY) { 
                "OptimizedRuleMatcher built with ${optimizedMatcher.size()} patterns" 
            }
        }
        
        isInitialized = true
        
        DebugLog.d(LogTags.SECURITY) { 
            "RuleFeatureExtractor initialized: domains=${domainFeatures.size}, keywords=${keywordFeatures.size}, tlds=${tldFeatures.size}" 
        }
    }
    
    private fun processDomainRule(ruleText: String, source: String) {
        val trimmed = ruleText.trim()
        
        if (trimmed.startsWith("||")) {
            val domain = trimmed.substring(2)
                .replace("^", "")
                .replace("*", "")
                .split("/")[0]
                .lowercase()
            
            if (domain.isNotEmpty() && domain.length < 50 && domain.contains(".")) {
                val threatType = inferThreatType(domain)
                val feature = ExtractedFeature(
                    name = "domain_rule",
                    value = domain,
                    weight = 40,
                    threatType = threatType,
                    source = source,
                    category = ExtractedFeature.FeatureCategory.DOMAIN
                )
                indexFeature(feature)
                
                if (useOptimizedMatcher) {
                    optimizedMatcher.addDomainFeature(domain, feature)
                }
            }
        } else if (trimmed.contains("*") || trimmed.contains("^")) {
            val keyword = trimmed
                .replace("*", "")
                .replace("^", "")
                .replace("|", "")
                .lowercase()
                .takeIf { it.length in 3..30 }
            
            if (keyword != null && keyword.isNotEmpty()) {
                val feature = ExtractedFeature(
                    name = "keyword_rule",
                    value = keyword,
                    weight = 30,
                    threatType = ThreatDetectionEngine.ThreatType.AD,
                    source = source,
                    category = ExtractedFeature.FeatureCategory.KEYWORD
                )
                indexFeature(feature)
                
                if (useOptimizedMatcher) {
                    optimizedMatcher.addKeywordFeature(keyword, feature)
                }
            }
        }
    }
    
    private fun inferThreatType(domain: String): ThreatDetectionEngine.ThreatType {
        val domainLower = domain.lowercase()
        
        val trackerKeywords = listOf("track", "analytic", "stat", "pixel", "beacon")
        for (keyword in trackerKeywords) {
            if (domainLower.contains(keyword)) {
                return ThreatDetectionEngine.ThreatType.TRACKER
            }
        }
        
        val adKeywords = listOf("ad", "ads", "adv", "banner", "popup", "sponsor")
        for (keyword in adKeywords) {
            if (domainLower.contains(keyword)) {
                return ThreatDetectionEngine.ThreatType.AD
            }
        }
        
        return ThreatDetectionEngine.ThreatType.AD
    }
    
    private fun processRule(ruleText: String, source: String) {
        val trimmed = ruleText.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("!") || trimmed.startsWith("[")) {
            return
        }
        
        val adapter = adapters.find { it.canAdapt(trimmed) } ?: return
        
        try {
            val features = adapter.extractFeatures(trimmed)
            if (features.isNotEmpty()) {
                featureCache[trimmed] = features
                features.forEach { indexFeature(it) }
            }
        } catch (e: Exception) {
            // Skip problematic rules
        }
    }
    
    private fun indexFeature(feature: ExtractedFeature) {
        when (feature.category) {
            ExtractedFeature.FeatureCategory.DOMAIN -> {
                if (domainFeatures.size < MAX_DOMAIN_FEATURES) {
                    domainFeatures.getOrPut(feature.value) { mutableListOf() }.add(feature)
                }
            }
            ExtractedFeature.FeatureCategory.KEYWORD -> {
                keywordFeatures.getOrPut(feature.value) { mutableListOf() }.add(feature)
            }
            ExtractedFeature.FeatureCategory.TLD -> {
                tldFeatures.getOrPut(feature.value) { mutableListOf() }.add(feature)
            }
            else -> { }
        }
    }
    
    fun analyzeUrl(url: String): ThreatAnalysis {
        if (useOptimizedMatcher && optimizedMatcher.isInitialized()) {
            return analyzeUrlOptimized(url)
        }
        
        return analyzeUrlLegacy(url)
    }
    
    private fun analyzeUrlOptimized(url: String): ThreatAnalysis {
        val result = optimizedMatcher.analyze(url)
        
        return ThreatAnalysis(
            riskScore = result.riskScore,
            confidence = if (result.reasons.isNotEmpty()) minOf(result.reasons.size * 0.1f, 1.0f) else 0f,
            threatType = result.threatType,
            reasons = result.reasons
        )
    }
    
    private fun analyzeUrlLegacy(url: String): ThreatAnalysis {
        val reasons = mutableListOf<String>()
        var totalRisk = 0
        var maxConfidence = 0f
        var detectedType = ThreatDetectionEngine.ThreatType.UNKNOWN
        
        try {
            val urlLower = url.lowercase()
            
            domainFeatures.forEach { (domain, features) ->
                if (matchesDomain(urlLower, domain)) {
                    features.forEach { feature ->
                        totalRisk += feature.weight
                        reasons.add("domain_rule:${feature.source}:${feature.name}")
                        if (feature.threatType != ThreatDetectionEngine.ThreatType.UNKNOWN) {
                            detectedType = feature.threatType
                        }
                    }
                }
            }
            
            keywordFeatures.forEach { (keyword, features) ->
                if (urlLower.contains(keyword)) {
                    features.forEach { feature ->
                        totalRisk += feature.weight
                        reasons.add("keyword_rule:${feature.source}:${feature.name}")
                    }
                }
            }
            
            tldFeatures.forEach { (tld, features) ->
                if (urlLower.contains(tld)) {
                    features.forEach { feature ->
                        totalRisk += feature.weight
                        reasons.add("tld_rule:${feature.source}:${feature.name}")
                    }
                }
            }
            
        } catch (e: Exception) {
            DebugLog.e(LogTags.SECURITY) { "Error analyzing URL: ${e.message}" }
        }
        
        val riskScore = minOf(totalRisk, 100)
        val confidence = if (reasons.isNotEmpty()) {
            minOf(reasons.size * 0.1f + maxConfidence, 1.0f)
        } else 0f
        
        return ThreatAnalysis(
            riskScore = riskScore,
            confidence = confidence,
            threatType = detectedType,
            reasons = reasons.distinct()
        )
    }
    
    fun quickCheck(url: String): Boolean {
        if (useOptimizedMatcher && optimizedMatcher.isInitialized()) {
            return optimizedMatcher.quickCheck(url)
        }
        
        val urlLower = url.lowercase()
        
        domainFeatures.keys.forEach { domain ->
            if (matchesDomain(urlLower, domain)) return true
        }
        
        keywordFeatures.keys.forEach { keyword ->
            if (urlLower.contains(keyword)) return true
        }
        
        return false
    }
    
    private fun matchesDomain(url: String, domain: String): Boolean {
        return url.contains("://$domain") ||
               url.contains(".$domain") ||
               url.contains("/$domain") ||
               url.endsWith(domain)
    }
    
    fun getFeatureStats(): FeatureStats {
        return FeatureStats(
            totalFeatures = featureCache.size,
            domainFeatures = domainFeatures.size,
            keywordFeatures = keywordFeatures.size,
            tldFeatures = tldFeatures.size,
            patterns = patternCache.size,
            optimizedPatterns = optimizedMatcher.size()
        )
    }
    
    fun clearCaches() {
        featureCache.clear()
        patternCache.clear()
        domainFeatures.clear()
        keywordFeatures.clear()
        tldFeatures.clear()
        optimizedMatcher.clear()
        isInitialized = false
        processedCount = 0
    }
    
    data class ThreatAnalysis(
        val riskScore: Int,
        val confidence: Float,
        val threatType: ThreatDetectionEngine.ThreatType,
        val reasons: List<String>
    )
    
    data class FeatureStats(
        val totalFeatures: Int,
        val domainFeatures: Int,
        val keywordFeatures: Int,
        val tldFeatures: Int,
        val patterns: Int,
        val optimizedPatterns: Int = 0
    )
}
