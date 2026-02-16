package com.clearbrowser.security.detection.rules

import com.clearbrowser.security.detection.ThreatDetectionEngine

data class ExtractedFeature(
    val name: String,
    val value: String,
    val weight: Int,
    val threatType: ThreatDetectionEngine.ThreatType,
    val source: String,
    val category: FeatureCategory
) {
    enum class FeatureCategory {
        DOMAIN,
        PATH,
        QUERY_PARAM,
        KEYWORD,
        PATTERN,
        PORT,
        TLD,
        BEHAVIOR
    }
}

data class RuleAnalysisResult(
    val ruleId: Long,
    val ruleText: String,
    val ruleType: RuleType,
    val features: List<ExtractedFeature>,
    val confidence: Float,
    val source: String
) {
    enum class RuleType {
        URL_BLOCK,
        CSS_HIDE,
        SCRIPT_INJECT,
        EXCEPTION,
        DOMAIN_BLACKLIST,
        UNKNOWN
    }
}

interface RuleAdapter {
    
    val sourceName: String
    
    fun canAdapt(ruleText: String): Boolean
    
    fun extractFeatures(ruleText: String): List<ExtractedFeature>
    
    fun toDetectionPattern(ruleText: String): DetectionPattern?
    
    fun getRuleType(ruleText: String): RuleAnalysisResult.RuleType
}

data class DetectionPattern(
    val pattern: String,
    val isRegex: Boolean,
    val matchType: MatchType,
    val threatType: ThreatDetectionEngine.ThreatType,
    val confidence: Float
) {
    enum class MatchType {
        DOMAIN_EXACT,
        DOMAIN_ANCHOR,
        DOMAIN_WILDCARD,
        PATH_CONTAINS,
        URL_REGEX,
        KEYWORD
    }
}
