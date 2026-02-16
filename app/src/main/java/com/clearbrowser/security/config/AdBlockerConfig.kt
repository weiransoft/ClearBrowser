package com.clearbrowser.security.config

import android.content.Context
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import kotlinx.coroutines.runBlocking

data class AdBlockerConfig(
    val version: String = "2.0.0",
    val lastUpdated: Long = System.currentTimeMillis(),
    
    val keywords: KeywordConfig = KeywordConfig(),
    val whitelist: WhitelistConfig = WhitelistConfig(),
    val patterns: PatternConfig = PatternConfig(),
    val thresholds: ThresholdConfig = ThresholdConfig(),
    val penalties: PenaltyConfig = PenaltyConfig(),
    val resourceTypes: ResourceTypeConfig = ResourceTypeConfig(),
    val jsDetection: JsDetectionConfig = JsDetectionConfig(),
    val imageDetection: ImageDetectionConfig = ImageDetectionConfig(),
    val behaviorDetection: BehaviorDetectionConfig = BehaviorDetectionConfig()
) {
    data class KeywordConfig(
        val adKeywords: Set<String> = emptySet(),
        val adPathPatterns: Set<String> = emptySet(),
        val safePatterns: Set<String> = emptySet(),
        val trackerKeywords: Set<String> = emptySet(),
        val maliciousKeywords: Set<String> = emptySet()
    )
    
    data class WhitelistConfig(
        val imageDomains: Set<String> = emptySet(),
        val trustedDomains: Set<String> = emptySet(),
        val cdnPatterns: Set<String> = emptySet(),
        val contentPatterns: Set<String> = emptySet(),
        val normalLinkPatterns: Set<String> = emptySet(),
        val searchEngines: Set<String> = emptySet()
    )
    
    data class PatternConfig(
        val suspiciousPorts: Set<Int> = emptySet(),
        val suspiciousTlds: Set<String> = emptySet(),
        val redirectKeywords: Set<String> = emptySet(),
        val suspiciousJsPatterns: Set<String> = emptySet(),
        val punycodeDetection: Boolean = true,
        val hexSubdomainMinLength: Int = 12,
        val suspiciousPathMinLength: Int = 24
    )
    
    data class ThresholdConfig(
        val blockRiskScore: Int = 70,
        val warnRiskScore: Int = 40,
        val adConfidence: Double = 0.75,
        val suspiciousPatternCount: Int = 3,
        val maxUrlLength: Int = 200,
        val maxQueryLength: Int = 100
    )
    
    data class PenaltyConfig(
        val sameDomain: Double = 0.3,
        val sameRootDomain: Double = 0.2,
        val contentKeyword: Double = 0.2,
        val jsCssSameDomain: Double = 0.4,
        val imageFile: Double = 0.2,
        val trustedDomain: Double = 0.5,
        val cdnResource: Double = 0.3
    )
    
    data class ResourceTypeConfig(
        val criticalExtensions: Set<String> = emptySet(),
        val imageExtensions: Set<String> = emptySet(),
        val mediaExtensions: Set<String> = emptySet(),
        val documentExtensions: Set<String> = emptySet()
    )
    
    data class JsDetectionConfig(
        val adJsKeywords: Set<String> = emptySet(),
        val suspiciousJsKeywords: Set<String> = emptySet(),
        val suspiciousJsTlds: Set<String> = emptySet(),
        val enablePunycodeDetection: Boolean = true
    )
    
    data class ImageDetectionConfig(
        val safeImageKeywords: Set<String> = emptySet(),
        val adImageKeywords: Set<String> = emptySet(),
        val trustedImageDomains: Set<String> = emptySet(),
        val safeImageExceptions: Set<String> = emptySet()
    )
    
    data class BehaviorDetectionConfig(
        val minOpacityThreshold: Double = 0.15,
        val minZindexForOverlay: Int = 5,
        val maxZindexForLegitimate: Int = 9990,
        val maxBatchCount: Int = 15,
        val rapidNavThreshold: Int = 500,
        val suspiciousPorts: Set<Int> = emptySet(),
        val suspiciousTlds: Set<String> = emptySet(),
        val whitelistTags: Set<String> = emptySet(),
        val whitelistPatterns: Set<String> = emptySet(),
        val minOpacityForLegitimate: Double = 0.9
    )
    
    companion object {
        @Volatile
        private var instance: AdBlockerConfig? = null
        
        fun getInstance(context: Context): AdBlockerConfig {
            return instance ?: synchronized(this) {
                instance ?: loadFromDatabase(context).also { instance = it }
            }
        }
        
        private fun loadFromDatabase(context: Context): AdBlockerConfig {
            val repo = ConfigRepository.getInstance(context)
            
            return runBlocking {
                repo.initializeDefaults()
                
                AdBlockerConfig(
                    version = "2.0.0",
                    lastUpdated = System.currentTimeMillis(),
                    keywords = KeywordConfig(
                        adKeywords = repo.getStringSet("keywords.adKeywords"),
                        adPathPatterns = repo.getStringSet("keywords.adPathPatterns"),
                        safePatterns = repo.getStringSet("keywords.safePatterns"),
                        trackerKeywords = repo.getStringSet("keywords.trackerKeywords"),
                        maliciousKeywords = repo.getStringSet("keywords.maliciousKeywords")
                    ),
                    whitelist = WhitelistConfig(
                        imageDomains = repo.getStringSet("whitelist.imageDomains"),
                        trustedDomains = repo.getStringSet("whitelist.trustedDomains"),
                        cdnPatterns = repo.getStringSet("whitelist.cdnPatterns"),
                        contentPatterns = repo.getStringSet("whitelist.contentPatterns"),
                        normalLinkPatterns = repo.getStringSet("whitelist.normalLinkPatterns"),
                        searchEngines = repo.getStringSet("whitelist.searchEngines")
                    ),
                    patterns = PatternConfig(
                        suspiciousPorts = repo.getIntSet("patterns.suspiciousPorts"),
                        suspiciousTlds = repo.getStringSet("patterns.suspiciousTlds"),
                        redirectKeywords = repo.getStringSet("patterns.redirectKeywords"),
                        suspiciousJsPatterns = repo.getStringSet("patterns.suspiciousJsPatterns"),
                        punycodeDetection = repo.getBoolean("patterns.punycodeDetection", true),
                        hexSubdomainMinLength = repo.getInt("patterns.hexSubdomainMinLength", 12),
                        suspiciousPathMinLength = repo.getInt("patterns.suspiciousPathMinLength", 24)
                    ),
                    thresholds = ThresholdConfig(
                        blockRiskScore = repo.getInt("thresholds.blockRiskScore", 70),
                        warnRiskScore = repo.getInt("thresholds.warnRiskScore", 40),
                        adConfidence = repo.getDouble("thresholds.adConfidence", 0.75),
                        suspiciousPatternCount = repo.getInt("thresholds.suspiciousPatternCount", 3),
                        maxUrlLength = repo.getInt("thresholds.maxUrlLength", 200),
                        maxQueryLength = repo.getInt("thresholds.maxQueryLength", 100)
                    ),
                    penalties = PenaltyConfig(
                        sameDomain = repo.getDouble("penalties.sameDomain", 0.3),
                        sameRootDomain = repo.getDouble("penalties.sameRootDomain", 0.2),
                        contentKeyword = repo.getDouble("penalties.contentKeyword", 0.2),
                        jsCssSameDomain = repo.getDouble("penalties.jsCssSameDomain", 0.4),
                        imageFile = repo.getDouble("penalties.imageFile", 0.2),
                        trustedDomain = repo.getDouble("penalties.trustedDomain", 0.5),
                        cdnResource = repo.getDouble("penalties.cdnResource", 0.3)
                    ),
                    resourceTypes = ResourceTypeConfig(
                        criticalExtensions = repo.getStringSet("resources.criticalExtensions"),
                        imageExtensions = repo.getStringSet("resources.imageExtensions"),
                        mediaExtensions = repo.getStringSet("resources.mediaExtensions"),
                        documentExtensions = repo.getStringSet("resources.documentExtensions")
                    ),
                    jsDetection = JsDetectionConfig(
                        adJsKeywords = repo.getStringSet("jsDetection.adJsKeywords"),
                        suspiciousJsKeywords = repo.getStringSet("jsDetection.suspiciousJsKeywords"),
                        suspiciousJsTlds = repo.getStringSet("jsDetection.suspiciousJsTlds"),
                        enablePunycodeDetection = repo.getBoolean("jsDetection.enablePunycodeDetection", true)
                    ),
                    imageDetection = ImageDetectionConfig(
                        safeImageKeywords = repo.getStringSet("imageDetection.safeImageKeywords"),
                        adImageKeywords = repo.getStringSet("imageDetection.adImageKeywords"),
                        trustedImageDomains = repo.getStringSet("imageDetection.trustedImageDomains"),
                        safeImageExceptions = repo.getStringSet("imageDetection.safeImageExceptions")
                    ),
                    behaviorDetection = BehaviorDetectionConfig(
                        minOpacityThreshold = repo.getDouble("behaviorDetection.minOpacityThreshold", 0.15),
                        minZindexForOverlay = repo.getInt("behaviorDetection.minZindexForOverlay", 5),
                        maxZindexForLegitimate = repo.getInt("behaviorDetection.maxZindexForLegitimate", 9990),
                        maxBatchCount = repo.getInt("behaviorDetection.maxBatchCount", 15),
                        rapidNavThreshold = repo.getInt("behaviorDetection.rapidNavThreshold", 500),
                        suspiciousPorts = repo.getIntSet("behaviorDetection.suspiciousPorts"),
                        suspiciousTlds = repo.getStringSet("behaviorDetection.suspiciousTlds"),
                        whitelistTags = repo.getStringSet("behaviorDetection.whitelistTags"),
                        whitelistPatterns = repo.getStringSet("behaviorDetection.whitelistPatterns"),
                        minOpacityForLegitimate = repo.getDouble("behaviorDetection.minOpacityForLegitimate", 0.9)
                    )
                ).also {
                    DebugLog.d(LogTags.AD_BLOCKER) { "Loaded config from database: version ${it.version}" }
                }
            }
        }
        
        fun reload(context: Context): AdBlockerConfig {
            instance = null
            return getInstance(context)
        }
        
        suspend fun updateConfig(context: Context, key: String, value: String) {
            val repo = ConfigRepository.getInstance(context)
            val category = key.substringBefore(".")
            repo.putString(key, value, category)
            instance = null
        }
        
        suspend fun updateConfig(context: Context, key: String, value: Set<String>) {
            val repo = ConfigRepository.getInstance(context)
            val category = key.substringBefore(".")
            repo.putStringSet(key, value, category)
            instance = null
        }
        
        suspend fun updateConfig(context: Context, key: String, value: Int) {
            val repo = ConfigRepository.getInstance(context)
            val category = key.substringBefore(".")
            repo.putInt(key, value, category)
            instance = null
        }
        
        suspend fun updateConfig(context: Context, key: String, value: Boolean) {
            val repo = ConfigRepository.getInstance(context)
            val category = key.substringBefore(".")
            repo.putBoolean(key, value, category)
            instance = null
        }
        
        suspend fun updateConfig(context: Context, key: String, value: Double) {
            val repo = ConfigRepository.getInstance(context)
            val category = key.substringBefore(".")
            repo.putDouble(key, value, category)
            instance = null
        }
    }
    
    fun isImageDomain(domain: String): Boolean {
        return whitelist.imageDomains.any { 
            domain == it || domain.endsWith(".$it") 
        }
    }
    
    fun isTrustedDomain(domain: String): Boolean {
        return whitelist.trustedDomains.any { 
            domain == it || domain.endsWith(".$it") 
        }
    }
    
    fun isCdnResource(url: String): Boolean {
        val urlLower = url.lowercase()
        return whitelist.cdnPatterns.any { urlLower.contains(it) }
    }
    
    fun isContentPath(path: String): Boolean {
        val pathLower = path.lowercase()
        return whitelist.contentPatterns.any { pathLower.contains(it) }
    }
    
    fun isCriticalResource(url: String): Boolean {
        val urlLower = url.lowercase()
        return resourceTypes.criticalExtensions.any { urlLower.endsWith(it) }
    }
    
    fun isImageResource(url: String): Boolean {
        val urlLower = url.lowercase()
        return resourceTypes.imageExtensions.any { urlLower.endsWith(it) }
    }
    
    fun matchesAdKeyword(url: String): Boolean {
        val urlLower = url.lowercase()
        
        if (keywords.safePatterns.any { urlLower.contains(it) }) {
            return false
        }
        
        return keywords.adKeywords.any { urlLower.contains(it) }
    }
    
    fun matchesAdPath(url: String): Boolean {
        val urlLower = url.lowercase()
        
        if (keywords.safePatterns.any { urlLower.contains(it) }) {
            return false
        }
        
        return keywords.adPathPatterns.any { urlLower.contains(it) }
    }
    
    fun isAdJs(url: String): Boolean {
        val urlLower = url.lowercase()
        return jsDetection.adJsKeywords.any { urlLower.contains(it) }
    }
    
    fun isSuspiciousJs(url: String): Boolean {
        val urlLower = url.lowercase()
        return jsDetection.suspiciousJsKeywords.any { urlLower.contains(it) } ||
               jsDetection.suspiciousJsTlds.any { urlLower.contains(it) }
    }
    
    fun isSafeImage(url: String): Boolean {
        val urlLower = url.lowercase()
        
        if (imageDetection.safeImageExceptions.any { urlLower.contains(it) }) {
            return false
        }
        
        return imageDetection.safeImageKeywords.any { urlLower.contains(it) }
    }
    
    fun isAdImage(url: String): Boolean {
        val urlLower = url.lowercase()
        return imageDetection.adImageKeywords.any { urlLower.contains(it) }
    }
    
    fun isTrustedImageDomain(domain: String): Boolean {
        return imageDetection.trustedImageDomains.any { 
            domain == it || domain.endsWith(".$it") || domain.contains(it)
        }
    }
    
    fun isWhitelistTag(tagName: String): Boolean {
        return behaviorDetection.whitelistTags.contains(tagName.lowercase())
    }
    
    fun isWhitelistPattern(className: String, id: String): Boolean {
        val classLower = className.lowercase()
        val idLower = id.lowercase()
        return behaviorDetection.whitelistPatterns.any { 
            classLower.contains(it) || idLower.contains(it) 
        }
    }
}
