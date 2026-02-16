package com.clearbrowser.performance.algorithm

import com.clearbrowser.security.detection.ThreatDetectionEngine
import com.clearbrowser.security.detection.rules.ExtractedFeature
import java.util.concurrent.ConcurrentHashMap

class OptimizedRuleMatcher {
    
    private val domainTrie = DomainTrie<MutableList<FeatureWrapper>>()
    private val keywordMatcher = AhoCorasick<FeatureWrapper>()
    private val exactMatches = ConcurrentHashMap<String, MutableList<FeatureWrapper>>()
    
    private var isBuilt = false
    
    data class FeatureWrapper(
        val feature: ExtractedFeature,
        val pattern: String
    )
    
    fun addDomainFeature(domain: String, feature: ExtractedFeature) {
        val wrapper = FeatureWrapper(feature, domain)
        domainTrie.insert(domain, mutableListOf(wrapper))
    }
    
    fun addKeywordFeature(keyword: String, feature: ExtractedFeature) {
        val wrapper = FeatureWrapper(feature, keyword)
        keywordMatcher.addPattern(keyword.lowercase(), wrapper)
    }
    
    fun addExactMatch(pattern: String, feature: ExtractedFeature) {
        val wrapper = FeatureWrapper(feature, pattern)
        exactMatches.getOrPut(pattern.lowercase()) { mutableListOf() }.add(wrapper)
    }
    
    fun build() {
        if (!isBuilt) {
            keywordMatcher.build()
            isBuilt = true
        }
    }
    
    data class MatchResult(
        val riskScore: Int,
        val threatType: ThreatDetectionEngine.ThreatType,
        val reasons: List<String>
    )
    
    fun analyze(url: String): MatchResult {
        val reasons = mutableListOf<String>()
        var totalRisk = 0
        var detectedType = ThreatDetectionEngine.ThreatType.UNKNOWN
        
        val urlLower = url.lowercase()
        
        try {
            val uri = extractHost(urlLower)
            if (uri != null) {
                val domainMatches = domainTrie.matches(uri)
                domainMatches?.forEach { wrapper ->
                    totalRisk += wrapper.feature.weight
                    reasons.add("domain:${wrapper.feature.name}")
                    if (wrapper.feature.threatType != ThreatDetectionEngine.ThreatType.UNKNOWN) {
                        detectedType = wrapper.feature.threatType
                    }
                }
            }
            
            val keywordMatches = keywordMatcher.search(urlLower)
            keywordMatches.forEach { (_, wrapper) ->
                totalRisk += wrapper.feature.weight
                reasons.add("keyword:${wrapper.feature.name}")
            }
            
            exactMatches.forEach { (pattern, wrappers) ->
                if (urlLower.contains(pattern)) {
                    wrappers.forEach { wrapper ->
                        totalRisk += wrapper.feature.weight
                        reasons.add("exact:${wrapper.feature.name}")
                    }
                }
            }
        } catch (e: Exception) {
            // Ignore errors during matching
        }
        
        return MatchResult(
            riskScore = minOf(totalRisk, 100),
            threatType = detectedType,
            reasons = reasons.distinct()
        )
    }
    
    fun quickCheck(url: String): Boolean {
        val urlLower = url.lowercase()
        
        val host = extractHost(urlLower)
        if (host != null && domainTrie.matchesAny(host)) {
            return true
        }
        
        return keywordMatcher.containsAny(urlLower)
    }
    
    private fun extractHost(url: String): String? {
        val protocolEnd = url.indexOf("://")
        if (protocolEnd == -1) return null
        
        val rest = url.substring(protocolEnd + 3)
        val pathStart = rest.indexOf('/')
        val portStart = rest.indexOf(':')
        
        return when {
            pathStart != -1 && portStart != -1 -> rest.substring(0, minOf(pathStart, portStart))
            pathStart != -1 -> rest.substring(0, pathStart)
            portStart != -1 -> rest.substring(0, portStart)
            else -> rest
        }
    }
    
    fun clear() {
        domainTrie.clear()
        keywordMatcher.clear()
        exactMatches.clear()
        isBuilt = false
    }
    
    fun size(): Int {
        return domainTrie.size() + keywordMatcher.size() + exactMatches.size
    }
    
    fun isInitialized(): Boolean = isBuilt
}
