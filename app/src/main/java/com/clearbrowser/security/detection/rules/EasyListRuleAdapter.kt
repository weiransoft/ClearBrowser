package com.clearbrowser.security.detection.rules

import com.clearbrowser.security.detection.ThreatDetectionEngine
import java.util.regex.Pattern

class EasyListRuleAdapter : RuleAdapter {
    
    override val sourceName: String = "easylist"
    
    private val domainAnchorPattern = Pattern.compile("^\\|\\|([^\\^*/]+)\\^?")
    private val pathPattern = Pattern.compile("\\^([^\\s]*)")
    private val wildcardPattern = Pattern.compile("\\*")
    private val cssSelectorPattern = Pattern.compile("^(.*?)##(.+)$")
    private val scriptInjectPattern = Pattern.compile("##\\+js\\(([^)]+)\\)")
    private val exceptionPattern = Pattern.compile("^@@(.+)$")
    
    private val adKeywords = setOf(
        "ad", "ads", "adv", "advert", "banner", "popup", "popunder",
        "sponsor", "promo", "affiliate", "tracking", "pixel", "beacon",
        "doubleclick", "googlesyndication", "adsense", "analytics"
    )
    
    private val trackerKeywords = setOf(
        "track", "analytic", "stat", "counter", "pixel", "beacon",
        "telemetry", "monitor", "metric", "insight"
    )
    
    private val maliciousKeywords = setOf(
        "malware", "phishing", "scam", "fraud", "hack", "crack",
        "warez", "pirate", "keygen"
    )
    
    override fun canAdapt(ruleText: String): Boolean {
        val trimmed = ruleText.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("!") || trimmed.startsWith("[")) {
            return false
        }
        
        return trimmed.startsWith("||") ||
               trimmed.startsWith("@@") ||
               trimmed.contains("##") ||
               trimmed.contains("*") ||
               trimmed.contains("^")
    }
    
    override fun extractFeatures(ruleText: String): List<ExtractedFeature> {
        val features = mutableListOf<ExtractedFeature>()
        val trimmed = ruleText.trim()
        
        val isException = trimmed.startsWith("@@")
        val workingRule = if (isException) trimmed.substring(2) else trimmed
        
        if (workingRule.contains("##")) {
            extractCssFeatures(workingRule, features)
        } else {
            extractUrlFeatures(workingRule, features)
        }
        
        return features
    }
    
    private fun extractUrlFeatures(ruleText: String, features: MutableList<ExtractedFeature>) {
        val domainMatcher = domainAnchorPattern.matcher(ruleText)
        if (domainMatcher.find()) {
            val domain = domainMatcher.group(1) ?: ""
            if (domain.isNotEmpty()) {
                val threatType = inferThreatType(domain)
                features.add(ExtractedFeature(
                    name = "domain",
                    value = domain,
                    weight = 40,
                    threatType = threatType,
                    source = sourceName,
                    category = ExtractedFeature.FeatureCategory.DOMAIN
                ))
                
                extractDomainSubFeatures(domain, features)
            }
        }
        
        val pathMatcher = pathPattern.matcher(ruleText)
        if (pathMatcher.find()) {
            val path = pathMatcher.group(1) ?: ""
            if (path.isNotEmpty() && path.length > 1) {
                features.add(ExtractedFeature(
                    name = "path",
                    value = path,
                    weight = 20,
                    threatType = ThreatDetectionEngine.ThreatType.AD,
                    source = sourceName,
                    category = ExtractedFeature.FeatureCategory.PATH
                ))
            }
        }
        
        extractKeywordFeatures(ruleText, features)
    }
    
    private fun extractDomainSubFeatures(domain: String, features: MutableList<ExtractedFeature>) {
        val parts = domain.split(".")
        
        if (parts.size > 3) {
            features.add(ExtractedFeature(
                name = "deep_subdomain",
                value = parts.size.toString(),
                weight = 15,
                threatType = ThreatDetectionEngine.ThreatType.SUSPICIOUS_SCRIPT,
                source = sourceName,
                category = ExtractedFeature.FeatureCategory.DOMAIN
            ))
        }
        
        val tld = if (parts.size >= 2) ".${parts.last()}" else ""
        val suspiciousTlds = setOf(".xyz", ".top", ".club", ".win", ".loan", ".click", ".tk", ".ml")
        if (tld in suspiciousTlds) {
            features.add(ExtractedFeature(
                name = "suspicious_tld",
                value = tld,
                weight = 25,
                threatType = ThreatDetectionEngine.ThreatType.MALICIOUS_LINK,
                source = sourceName,
                category = ExtractedFeature.FeatureCategory.TLD
            ))
        }
        
        val hexPattern = Pattern.compile("^[a-f0-9]{8,}$", Pattern.CASE_INSENSITIVE)
        if (parts.isNotEmpty() && hexPattern.matcher(parts[0]).matches()) {
            features.add(ExtractedFeature(
                name = "hex_subdomain",
                value = parts[0],
                weight = 35,
                threatType = ThreatDetectionEngine.ThreatType.HIDDEN_REDIRECT,
                source = sourceName,
                category = ExtractedFeature.FeatureCategory.DOMAIN
            ))
        }
    }
    
    private fun extractCssFeatures(ruleText: String, features: MutableList<ExtractedFeature>) {
        val cssMatcher = cssSelectorPattern.matcher(ruleText)
        if (cssMatcher.find()) {
            val domains = cssMatcher.group(1) ?: ""
            val selector = cssMatcher.group(2) ?: ""
            
            if (selector.isNotEmpty()) {
                features.add(ExtractedFeature(
                    name = "css_selector",
                    value = selector,
                    weight = 30,
                    threatType = ThreatDetectionEngine.ThreatType.AD,
                    source = sourceName,
                    category = ExtractedFeature.FeatureCategory.PATTERN
                ))
                
                extractSelectorKeywords(selector, features)
            }
            
            if (domains.isNotEmpty()) {
                features.add(ExtractedFeature(
                    name = "target_domains",
                    value = domains,
                    weight = 15,
                    threatType = ThreatDetectionEngine.ThreatType.AD,
                    source = sourceName,
                    category = ExtractedFeature.FeatureCategory.DOMAIN
                ))
            }
        }
        
        val scriptMatcher = scriptInjectPattern.matcher(ruleText)
        if (scriptMatcher.find()) {
            val scriptContent = scriptMatcher.group(1) ?: ""
            features.add(ExtractedFeature(
                name = "script_inject",
                value = scriptContent,
                weight = 35,
                threatType = ThreatDetectionEngine.ThreatType.SUSPICIOUS_SCRIPT,
                source = sourceName,
                category = ExtractedFeature.FeatureCategory.BEHAVIOR
            ))
        }
    }
    
    private fun extractSelectorKeywords(selector: String, features: MutableList<ExtractedFeature>) {
        val selectorLower = selector.lowercase()
        
        for (keyword in adKeywords) {
            if (selectorLower.contains(keyword)) {
                features.add(ExtractedFeature(
                    name = "selector_keyword_$keyword",
                    value = keyword,
                    weight = 10,
                    threatType = ThreatDetectionEngine.ThreatType.AD,
                    source = sourceName,
                    category = ExtractedFeature.FeatureCategory.KEYWORD
                ))
                break
            }
        }
    }
    
    private fun extractKeywordFeatures(ruleText: String, features: MutableList<ExtractedFeature>) {
        val ruleLower = ruleText.lowercase()
        
        for (keyword in adKeywords) {
            if (ruleLower.contains(keyword)) {
                features.add(ExtractedFeature(
                    name = "ad_keyword_$keyword",
                    value = keyword,
                    weight = 15,
                    threatType = ThreatDetectionEngine.ThreatType.AD,
                    source = sourceName,
                    category = ExtractedFeature.FeatureCategory.KEYWORD
                ))
                break
            }
        }
        
        for (keyword in trackerKeywords) {
            if (ruleLower.contains(keyword)) {
                features.add(ExtractedFeature(
                    name = "tracker_keyword_$keyword",
                    value = keyword,
                    weight = 20,
                    threatType = ThreatDetectionEngine.ThreatType.TRACKER,
                    source = sourceName,
                    category = ExtractedFeature.FeatureCategory.KEYWORD
                ))
                break
            }
        }
        
        for (keyword in maliciousKeywords) {
            if (ruleLower.contains(keyword)) {
                features.add(ExtractedFeature(
                    name = "malicious_keyword_$keyword",
                    value = keyword,
                    weight = 35,
                    threatType = ThreatDetectionEngine.ThreatType.MALICIOUS_LINK,
                    source = sourceName,
                    category = ExtractedFeature.FeatureCategory.KEYWORD
                ))
                break
            }
        }
    }
    
    private fun inferThreatType(domain: String): ThreatDetectionEngine.ThreatType {
        val domainLower = domain.lowercase()
        
        for (keyword in trackerKeywords) {
            if (domainLower.contains(keyword)) {
                return ThreatDetectionEngine.ThreatType.TRACKER
            }
        }
        
        for (keyword in maliciousKeywords) {
            if (domainLower.contains(keyword)) {
                return ThreatDetectionEngine.ThreatType.MALICIOUS_LINK
            }
        }
        
        return ThreatDetectionEngine.ThreatType.AD
    }
    
    override fun toDetectionPattern(ruleText: String): DetectionPattern? {
        val trimmed = ruleText.trim()
        if (trimmed.isEmpty()) return null
        
        val isException = trimmed.startsWith("@@")
        val workingRule = if (isException) trimmed.substring(2) else trimmed
        
        if (workingRule.contains("##")) return null
        
        val threatType = inferThreatType(workingRule)
        
        return when {
            workingRule.startsWith("||") -> {
                val domain = workingRule.substring(2).replace("^", "").replace("*", ".*")
                DetectionPattern(
                    pattern = domain,
                    isRegex = domain.contains(".*"),
                    matchType = DetectionPattern.MatchType.DOMAIN_ANCHOR,
                    threatType = threatType,
                    confidence = 0.85f
                )
            }
            workingRule.startsWith("/") && workingRule.endsWith("/") -> {
                val regex = workingRule.substring(1, workingRule.length - 1)
                DetectionPattern(
                    pattern = regex,
                    isRegex = true,
                    matchType = DetectionPattern.MatchType.URL_REGEX,
                    threatType = threatType,
                    confidence = 0.9f
                )
            }
            workingRule.contains("*") -> {
                val pattern = workingRule
                    .replace(".", "\\.")
                    .replace("*", ".*")
                    .replace("^", "[/?#]")
                DetectionPattern(
                    pattern = pattern,
                    isRegex = true,
                    matchType = DetectionPattern.MatchType.URL_REGEX,
                    threatType = threatType,
                    confidence = 0.75f
                )
            }
            else -> {
                DetectionPattern(
                    pattern = workingRule,
                    isRegex = false,
                    matchType = DetectionPattern.MatchType.KEYWORD,
                    threatType = threatType,
                    confidence = 0.7f
                )
            }
        }
    }
    
    override fun getRuleType(ruleText: String): RuleAnalysisResult.RuleType {
        val trimmed = ruleText.trim()
        
        if (trimmed.startsWith("@@")) {
            return RuleAnalysisResult.RuleType.EXCEPTION
        }
        
        if (trimmed.contains("##+js(")) {
            return RuleAnalysisResult.RuleType.SCRIPT_INJECT
        }
        
        if (trimmed.contains("##")) {
            return RuleAnalysisResult.RuleType.CSS_HIDE
        }
        
        if (trimmed.startsWith("||") || trimmed.contains("^") || trimmed.contains("*")) {
            return RuleAnalysisResult.RuleType.URL_BLOCK
        }
        
        return RuleAnalysisResult.RuleType.UNKNOWN
    }
}
