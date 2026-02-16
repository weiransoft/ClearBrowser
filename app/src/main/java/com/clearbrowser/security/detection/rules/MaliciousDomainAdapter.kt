package com.clearbrowser.security.detection.rules

import com.clearbrowser.security.detection.ThreatDetectionEngine
import java.util.regex.Pattern

class MaliciousDomainAdapter : RuleAdapter {
    
    override val sourceName: String = "malicious_domains"
    
    private val ipAddressPattern = Pattern.compile("^(\\d{1,3}\\.){3}\\d{1,3}$")
    private val domainPattern = Pattern.compile("^[a-zA-Z0-9]([a-zA-Z0-9-]*[a-zA-Z0-9])?(\\.[a-zA-Z0-9]([a-zA-Z0-9-]*[a-zA-Z0-9])?)*$")
    
    private val phishingKeywords = setOf(
        "login", "signin", "account", "verify", "secure", "update",
        "confirm", "password", "banking", "paypal", "amazon", "apple",
        "microsoft", "google", "facebook", "netflix", "twitter"
    )
    
    private val malwareKeywords = setOf(
        "crack", "warez", "keygen", "patch", "serial", "torrent",
        "pirate", "download", "free", "hack", "cheat"
    )
    
    private val suspiciousTlds = setOf(
        ".xyz", ".top", ".club", ".win", ".loan", ".click", ".link",
        ".work", ".tk", ".ml", ".ga", ".cf", ".gq", ".pw", ".cc"
    )
    
    override fun canAdapt(ruleText: String): Boolean {
        val trimmed = ruleText.trim()
        
        if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("//")) {
            return false
        }
        
        if (trimmed.contains("/") || trimmed.contains(":") || trimmed.contains(" ")) {
            return false
        }
        
        return domainPattern.matcher(trimmed).matches() || ipAddressPattern.matcher(trimmed).matches()
    }
    
    override fun extractFeatures(ruleText: String): List<ExtractedFeature> {
        val features = mutableListOf<ExtractedFeature>()
        val domain = ruleText.trim().lowercase()
        
        if (domain.isEmpty()) return features
        
        val threatType = inferThreatType(domain)
        
        features.add(ExtractedFeature(
            name = "malicious_domain",
            value = domain,
            weight = 60,
            threatType = threatType,
            source = sourceName,
            category = ExtractedFeature.FeatureCategory.DOMAIN
        ))
        
        if (ipAddressPattern.matcher(domain).matches()) {
            features.add(ExtractedFeature(
                name = "ip_address",
                value = domain,
                weight = 25,
                threatType = ThreatDetectionEngine.ThreatType.MALICIOUS_LINK,
                source = sourceName,
                category = ExtractedFeature.FeatureCategory.DOMAIN
            ))
        } else {
            extractDomainFeatures(domain, features, threatType)
        }
        
        return features
    }
    
    private fun extractDomainFeatures(
        domain: String, 
        features: MutableList<ExtractedFeature>,
        threatType: ThreatDetectionEngine.ThreatType
    ) {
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
        if (tld in suspiciousTlds) {
            features.add(ExtractedFeature(
                name = "suspicious_tld",
                value = tld,
                weight = 30,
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
        
        val randomPattern = Pattern.compile("^[a-z]{10,15}$")
        if (parts.isNotEmpty() && randomPattern.matcher(parts[0]).matches()) {
            features.add(ExtractedFeature(
                name = "random_subdomain",
                value = parts[0],
                weight = 20,
                threatType = ThreatDetectionEngine.ThreatType.SUSPICIOUS_SCRIPT,
                source = sourceName,
                category = ExtractedFeature.FeatureCategory.DOMAIN
            ))
        }
        
        extractKeywordFeatures(domain, features)
    }
    
    private fun extractKeywordFeatures(domain: String, features: MutableList<ExtractedFeature>) {
        for (keyword in phishingKeywords) {
            if (domain.contains(keyword)) {
                features.add(ExtractedFeature(
                    name = "phishing_keyword_$keyword",
                    value = keyword,
                    weight = 25,
                    threatType = ThreatDetectionEngine.ThreatType.PHISHING,
                    source = sourceName,
                    category = ExtractedFeature.FeatureCategory.KEYWORD
                ))
                break
            }
        }
        
        for (keyword in malwareKeywords) {
            if (domain.contains(keyword)) {
                features.add(ExtractedFeature(
                    name = "malware_keyword_$keyword",
                    value = keyword,
                    weight = 30,
                    threatType = ThreatDetectionEngine.ThreatType.MALWARE,
                    source = sourceName,
                    category = ExtractedFeature.FeatureCategory.KEYWORD
                ))
                break
            }
        }
        
        val brandImpersonation = detectBrandImpersonation(domain)
        if (brandImpersonation != null) {
            features.add(ExtractedFeature(
                name = "brand_impersonation",
                value = brandImpersonation,
                weight = 35,
                threatType = ThreatDetectionEngine.ThreatType.PHISHING,
                source = sourceName,
                category = ExtractedFeature.FeatureCategory.KEYWORD
            ))
        }
    }
    
    private fun detectBrandImpersonation(domain: String): String? {
        val brands = mapOf(
            "paypal" to listOf("paypa1", "paypai", "paypol", "paypl"),
            "amazon" to listOf("amaz0n", "arnazon", "amazn"),
            "apple" to listOf("app1e", "applle", "appl3"),
            "google" to listOf("goog1e", "googie", "googl"),
            "microsoft" to listOf("micros0ft", "microsof", "microsoft"),
            "facebook" to listOf("faceb00k", "facebooke", "facebok"),
            "netflix" to listOf("netf1ix", "netfliix", "netflx")
        )
        
        for ((brand, variations) in brands) {
            for (variation in variations) {
                if (domain.contains(variation)) {
                    return "$brand (detected as: $variation)"
                }
            }
        }
        
        return null
    }
    
    private fun inferThreatType(domain: String): ThreatDetectionEngine.ThreatType {
        for (keyword in phishingKeywords) {
            if (domain.contains(keyword)) {
                return ThreatDetectionEngine.ThreatType.PHISHING
            }
        }
        
        for (keyword in malwareKeywords) {
            if (domain.contains(keyword)) {
                return ThreatDetectionEngine.ThreatType.MALWARE
            }
        }
        
        if (detectBrandImpersonation(domain) != null) {
            return ThreatDetectionEngine.ThreatType.PHISHING
        }
        
        return ThreatDetectionEngine.ThreatType.MALICIOUS_LINK
    }
    
    override fun toDetectionPattern(ruleText: String): DetectionPattern? {
        val domain = ruleText.trim().lowercase()
        
        if (domain.isEmpty()) return null
        
        val threatType = inferThreatType(domain)
        
        return if (ipAddressPattern.matcher(domain).matches()) {
            DetectionPattern(
                pattern = domain,
                isRegex = false,
                matchType = DetectionPattern.MatchType.DOMAIN_EXACT,
                threatType = threatType,
                confidence = 0.95f
            )
        } else {
            DetectionPattern(
                pattern = domain,
                isRegex = false,
                matchType = DetectionPattern.MatchType.DOMAIN_EXACT,
                threatType = threatType,
                confidence = 0.9f
            )
        }
    }
    
    override fun getRuleType(ruleText: String): RuleAnalysisResult.RuleType {
        return RuleAnalysisResult.RuleType.DOMAIN_BLACKLIST
    }
}
