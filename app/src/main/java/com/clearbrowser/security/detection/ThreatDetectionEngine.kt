package com.clearbrowser.security.detection

import android.content.Context
import com.clearbrowser.data.database.entity.FilterRuleEntity
import com.clearbrowser.data.database.entity.MaliciousDomainEntity
import com.clearbrowser.data.database.entity.UserRuleEntity
import com.clearbrowser.security.adblocker.AdBlockerEngine
import com.clearbrowser.security.detection.rules.RuleFeatureExtractor
import com.clearbrowser.security.malicious.MaliciousLinkDetector
import com.clearbrowser.security.privacy.TrackingBlocker
import kotlinx.coroutines.async
import kotlinx.coroutines.Deferred

object ThreatDetectionEngine {
    
    data class ThreatResult(
        val isThreat: Boolean,
        val threatType: ThreatType,
        val riskScore: Int,
        val confidence: Float,
        val reasons: List<String>,
        val action: ThreatAction
    )
    
    enum class ThreatType {
        AD,
        TRACKER,
        MALICIOUS_LINK,
        CLICKJACKING,
        HIDDEN_REDIRECT,
        PHISHING,
        MALWARE,
        SUSPICIOUS_SCRIPT,
        UNKNOWN
    }
    
    enum class ThreatAction {
        BLOCK,
        WARN,
        ALLOW,
        SANITIZE
    }
    
    data class DetectionContext(
        val url: String,
        val pageUrl: String,
        val isMainFrame: Boolean,
        val resourceType: ResourceType,
        val timestamp: Long = System.currentTimeMillis()
    )
    
    enum class ResourceType {
        MAIN_FRAME,
        SUB_FRAME,
        SCRIPT,
        IMAGE,
        STYLESHEET,
        XHR,
        FONT,
        MEDIA,
        OTHER
    }
    
    private const val RISK_THRESHOLD_BLOCK = 70
    private const val RISK_THRESHOLD_WARN = 40
    
    private var adBlockerEngine: AdBlockerEngine? = null
    private var maliciousLinkDetector: MaliciousLinkDetector? = null
    private var trackingBlocker: TrackingBlocker? = null
    
    private val urlFeatureDetector = UrlFeatureDetector()
    private var behaviorFeatureDetector: BehaviorFeatureDetector? = null
    
    private var isInitialized = false
    private var isRuleExtractorInitialized = false
    
    suspend fun initialize(
        context: Context,
        adBlocker: AdBlockerEngine,
        maliciousDetector: MaliciousLinkDetector,
        tracker: TrackingBlocker,
        filterRules: List<FilterRuleEntity> = emptyList(),
        userRules: List<UserRuleEntity> = emptyList(),
        maliciousDomains: List<MaliciousDomainEntity> = emptyList()
    ) {
        adBlockerEngine = adBlocker
        maliciousLinkDetector = maliciousDetector
        trackingBlocker = tracker
        behaviorFeatureDetector = BehaviorFeatureDetector(context)
        isInitialized = true
        
        if (filterRules.isNotEmpty() || userRules.isNotEmpty() || maliciousDomains.isNotEmpty()) {
            RuleFeatureExtractor.initialize(filterRules, userRules, maliciousDomains)
            isRuleExtractorInitialized = true
        }
    }
    
    fun isInitialized(): Boolean = isInitialized
    
    fun analyzeUrl(context: DetectionContext): ThreatResult {
        val reasons = mutableListOf<String>()
        var totalRisk = 0
        var maxConfidence = 0f
        var detectedType = ThreatType.UNKNOWN
        
        urlFeatureDetector.analyze(context.url, context.pageUrl).let { result ->
            totalRisk += result.riskScore
            if (result.confidence > maxConfidence) {
                maxConfidence = result.confidence
                detectedType = result.type
            }
            reasons.addAll(result.reasons)
        }
        
        if (isRuleExtractorInitialized) {
            val ruleAnalysis = RuleFeatureExtractor.analyzeUrl(context.url)
            if (ruleAnalysis.riskScore > 0) {
                totalRisk += ruleAnalysis.riskScore
                maxConfidence = maxOf(maxConfidence, ruleAnalysis.confidence)
                if (ruleAnalysis.threatType != ThreatType.UNKNOWN) {
                    detectedType = ruleAnalysis.threatType
                }
                reasons.addAll(ruleAnalysis.reasons)
            }
        }
        
        adBlockerEngine?.let { engine ->
            if (engine.shouldBlock(context.url, context.pageUrl)) {
                totalRisk += 80
                maxConfidence = maxOf(maxConfidence, 0.9f)
                detectedType = ThreatType.AD
                reasons.add("ad_blocker_rule")
            }
        }
        
        trackingBlocker?.let { tracker ->
            if (tracker.shouldBlock(context.url)) {
                totalRisk += 70
                maxConfidence = maxOf(maxConfidence, 0.85f)
                if (detectedType == ThreatType.UNKNOWN) detectedType = ThreatType.TRACKER
                reasons.add("tracking_domain")
            }
        }
        
        maliciousLinkDetector?.let { detector ->
            if (detector.isMalicious(context.url)) {
                totalRisk += 90
                maxConfidence = maxOf(maxConfidence, 0.95f)
                detectedType = ThreatType.MALICIOUS_LINK
                reasons.add("malicious_database")
            }
        }
        
        val riskScore = minOf(totalRisk, 100)
        val action = when {
            riskScore >= RISK_THRESHOLD_BLOCK -> ThreatAction.BLOCK
            riskScore >= RISK_THRESHOLD_WARN -> ThreatAction.WARN
            else -> ThreatAction.ALLOW
        }
        
        return ThreatResult(
            isThreat = riskScore >= RISK_THRESHOLD_WARN,
            threatType = detectedType,
            riskScore = riskScore,
            confidence = maxConfidence,
            reasons = reasons.distinct(),
            action = action
        )
    }
    
    suspend fun analyzeUrlParallel(context: DetectionContext): ThreatResult = kotlinx.coroutines.coroutineScope {
        val reasons = mutableListOf<String>()
        var totalRisk = 0
        var maxConfidence = 0f
        var detectedType = ThreatType.UNKNOWN
        
        val deferredResults = async(kotlinx.coroutines.Dispatchers.Default) {
            urlFeatureDetector.analyze(context.url, context.pageUrl)
        }
        
        val deferredRuleAnalysis: kotlinx.coroutines.Deferred<RuleFeatureExtractor.ThreatAnalysis>? = if (isRuleExtractorInitialized) {
            async(kotlinx.coroutines.Dispatchers.Default) { RuleFeatureExtractor.analyzeUrl(context.url) }
        } else null
        
        val deferredAdBlock: kotlinx.coroutines.Deferred<Boolean>? = if (adBlockerEngine != null) {
            async(kotlinx.coroutines.Dispatchers.Default) { adBlockerEngine!!.shouldBlock(context.url, context.pageUrl) }
        } else null
        
        val deferredTracker: kotlinx.coroutines.Deferred<Boolean>? = if (trackingBlocker != null) {
            async(kotlinx.coroutines.Dispatchers.Default) { trackingBlocker!!.shouldBlock(context.url) }
        } else null
        
        val deferredMalicious: kotlinx.coroutines.Deferred<Boolean>? = if (maliciousLinkDetector != null) {
            async(kotlinx.coroutines.Dispatchers.Default) { maliciousLinkDetector!!.isMalicious(context.url) }
        } else null
        
        val urlResult = deferredResults.await()
        totalRisk += urlResult.riskScore
        if (urlResult.confidence > maxConfidence) {
            maxConfidence = urlResult.confidence
            detectedType = urlResult.type
        }
        reasons.addAll(urlResult.reasons)
        
        deferredRuleAnalysis?.await()?.let { ruleAnalysis ->
            if (ruleAnalysis.riskScore > 0) {
                totalRisk += ruleAnalysis.riskScore
                maxConfidence = maxOf(maxConfidence, ruleAnalysis.confidence)
                if (ruleAnalysis.threatType != ThreatType.UNKNOWN) {
                    detectedType = ruleAnalysis.threatType
                }
                reasons.addAll(ruleAnalysis.reasons)
            }
        }
        
        if (deferredAdBlock?.await() == true) {
            totalRisk += 80
            maxConfidence = maxOf(maxConfidence, 0.9f)
            detectedType = ThreatType.AD
            reasons.add("ad_blocker_rule")
        }
        
        if (deferredTracker?.await() == true) {
            totalRisk += 70
            maxConfidence = maxOf(maxConfidence, 0.85f)
            if (detectedType == ThreatType.UNKNOWN) detectedType = ThreatType.TRACKER
            reasons.add("tracking_domain")
        }
        
        if (deferredMalicious?.await() == true) {
            totalRisk += 90
            maxConfidence = maxOf(maxConfidence, 0.95f)
            detectedType = ThreatType.MALICIOUS_LINK
            reasons.add("malicious_database")
        }
        
        val riskScore = minOf(totalRisk, 100)
        val action = when {
            riskScore >= RISK_THRESHOLD_BLOCK -> ThreatAction.BLOCK
            riskScore >= RISK_THRESHOLD_WARN -> ThreatAction.WARN
            else -> ThreatAction.ALLOW
        }
        
        ThreatResult(
            isThreat = riskScore >= RISK_THRESHOLD_WARN,
            threatType = detectedType,
            riskScore = riskScore,
            confidence = maxConfidence,
            reasons = reasons.distinct(),
            action = action
        )
    }
    
    fun analyzeNavigation(url: String, eventType: String?): ThreatResult {
        val detector = behaviorFeatureDetector ?: return ThreatResult(
            isThreat = false,
            threatType = ThreatType.UNKNOWN,
            riskScore = 0,
            confidence = 0f,
            reasons = emptyList(),
            action = ThreatAction.ALLOW
        )
        val navResult = detector.analyzeNavigation(url, eventType)
        return ThreatResult(
            isThreat = navResult.shouldBlock,
            threatType = ThreatType.SUSPICIOUS_SCRIPT,
            riskScore = navResult.riskScore,
            confidence = navResult.confidence,
            reasons = navResult.reasons,
            action = if (navResult.shouldBlock) ThreatAction.BLOCK else ThreatAction.ALLOW
        )
    }
    
    fun getClickjackingProtectionScript(): String {
        return behaviorFeatureDetector?.getProtectionScript() ?: ""
    }
    
    fun getRuleFeatureStats(): RuleFeatureExtractor.FeatureStats? {
        return if (isRuleExtractorInitialized) {
            RuleFeatureExtractor.getFeatureStats()
        } else null
    }
}
