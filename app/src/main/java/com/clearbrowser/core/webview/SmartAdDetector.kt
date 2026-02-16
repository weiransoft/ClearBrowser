package com.clearbrowser.core.webview

import android.content.Context
import android.content.SharedPreferences
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import com.clearbrowser.util.UrlUtils
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

class SmartAdDetector(private val context: Context) {

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences("smart_ad_detector", Context.MODE_PRIVATE)
    }
    
    private val domainAdPatterns = ConcurrentHashMap<String, MutableList<AdPattern>>()
    private val falsePositivePatterns = ConcurrentHashMap<String, MutableList<String>>()
    private val userFeedback = ConcurrentHashMap<String, Boolean>()
    
    init {
        loadPersistedData()
    }
    
    private fun loadPersistedData() {
        loadUserFeedback()
        loadDomainPatterns()
        loadFalsePositives()
    }
    
    private fun loadUserFeedback() {
        val feedbackJson = prefs.getString(KEY_USER_FEEDBACK, null) ?: return
        try {
            val json = JSONObject(feedbackJson)
            json.keys().forEach { key ->
                userFeedback[key] = json.getBoolean(key)
            }
            DebugLog.d(LogTags.AD_BLOCKER) { "Loaded ${userFeedback.size} user feedback entries" }
        } catch (e: Exception) {
            DebugLog.e(LogTags.AD_BLOCKER, "Failed to load user feedback", e)
        }
    }
    
    private fun loadDomainPatterns() {
        val patternsJson = prefs.getString(KEY_DOMAIN_PATTERNS, null) ?: return
        try {
            val json = JSONObject(patternsJson)
            json.keys().forEach { domain ->
                val patternsArray = json.getJSONArray(domain)
                val patterns = mutableListOf<AdPattern>()
                for (i in 0 until patternsArray.length()) {
                    val patternObj = patternsArray.getJSONObject(i)
                    patterns.add(AdPattern(
                        patternObj.getString("pattern"),
                        patternObj.getDouble("confidence"),
                        Category.valueOf(patternObj.getString("category"))
                    ))
                }
                domainAdPatterns[domain] = patterns
            }
            DebugLog.d(LogTags.AD_BLOCKER) { "Loaded domain patterns for ${domainAdPatterns.size} domains" }
        } catch (e: Exception) {
            DebugLog.e(LogTags.AD_BLOCKER, "Failed to load domain patterns", e)
        }
    }
    
    private fun loadFalsePositives() {
        val fpJson = prefs.getString(KEY_FALSE_POSITIVES, null) ?: return
        try {
            val json = JSONObject(fpJson)
            json.keys().forEach { domain ->
                val patternsArray = json.getJSONArray(domain)
                val patterns = mutableListOf<String>()
                for (i in 0 until patternsArray.length()) {
                    patterns.add(patternsArray.getString(i))
                }
                falsePositivePatterns[domain] = patterns
            }
            DebugLog.d(LogTags.AD_BLOCKER) { "Loaded false positives for ${falsePositivePatterns.size} domains" }
        } catch (e: Exception) {
            DebugLog.e(LogTags.AD_BLOCKER, "Failed to load false positives", e)
        }
    }
    
    private fun persistUserFeedback() {
        try {
            val json = JSONObject()
            userFeedback.forEach { (url, isAd) ->
                json.put(url, isAd)
            }
            prefs.edit().putString(KEY_USER_FEEDBACK, json.toString()).apply()
        } catch (e: Exception) {
            DebugLog.e(LogTags.AD_BLOCKER, "Failed to persist user feedback", e)
        }
    }
    
    private fun persistDomainPatterns() {
        try {
            val json = JSONObject()
            domainAdPatterns.forEach { (domain, patterns) ->
                val patternsArray = org.json.JSONArray()
                patterns.forEach { pattern ->
                    val patternObj = JSONObject()
                    patternObj.put("pattern", pattern.pattern)
                    patternObj.put("confidence", pattern.confidence)
                    patternObj.put("category", pattern.category.name)
                    patternsArray.put(patternObj)
                }
                json.put(domain, patternsArray)
            }
            prefs.edit().putString(KEY_DOMAIN_PATTERNS, json.toString()).apply()
        } catch (e: Exception) {
            DebugLog.e(LogTags.AD_BLOCKER, "Failed to persist domain patterns", e)
        }
    }
    
    private fun persistFalsePositives() {
        try {
            val json = JSONObject()
            falsePositivePatterns.forEach { (domain, patterns) ->
                val patternsArray = org.json.JSONArray()
                patterns.forEach { patternsArray.put(it) }
                json.put(domain, patternsArray)
            }
            prefs.edit().putString(KEY_FALSE_POSITIVES, json.toString()).apply()
        } catch (e: Exception) {
            DebugLog.e(LogTags.AD_BLOCKER, "Failed to persist false positives", e)
        }
    }
    
    private val globalAdPatterns = listOf(
        AdPattern("doubleclick.net", 1.0, Category.AD_NETWORK),
        AdPattern("googlesyndication.com", 1.0, Category.AD_NETWORK),
        AdPattern("googleadservices.com", 1.0, Category.AD_NETWORK),
        AdPattern("googleads.g.doubleclick.net", 1.0, Category.AD_NETWORK),
        AdPattern("facebook.com/tr", 0.95, Category.TRACKER),
        AdPattern("facebook.net/en_US/fbevents.js", 0.95, Category.TRACKER),
        AdPattern("analytics.google.com", 0.9, Category.ANALYTICS),
        AdPattern("google-analytics.com", 0.9, Category.ANALYTICS),
        AdPattern("googletagmanager.com", 0.85, Category.TAG_MANAGER),
        AdPattern("/ad/", 0.7, Category.AD_PATH),
        AdPattern("/ads/", 0.7, Category.AD_PATH),
        AdPattern("/adv/", 0.7, Category.AD_PATH),
        AdPattern("/banner/", 0.75, Category.BANNER),
        AdPattern("/popup/", 0.8, Category.POPUP),
        AdPattern("/popunder/", 0.85, Category.POPUP),
        AdPattern("utm_source", 0.3, Category.TRACKING_PARAM),
        AdPattern("utm_medium", 0.3, Category.TRACKING_PARAM),
        AdPattern("utm_campaign", 0.3, Category.TRACKING_PARAM),
        AdPattern("fbclid", 0.4, Category.TRACKING_PARAM),
        AdPattern("gclid", 0.4, Category.TRACKING_PARAM),
        AdPattern("msclkid", 0.4, Category.TRACKING_PARAM)
    )
    
    private val contentKeywords = listOf(
        "article", "content", "story", "news", "post", "entry",
        "chapter", "novel", "text", "main", "body"
    )
    
    private val adKeywords = listOf(
        "advertisement", "sponsored", "promo", "banner-ad",
        "ad-container", "ad-wrapper", "ad-slot"
    )

    enum class Category {
        AD_NETWORK, TRACKER, ANALYTICS, TAG_MANAGER,
        AD_PATH, BANNER, POPUP, TRACKING_PARAM, CONTENT
    }

    data class AdPattern(
        val pattern: String,
        val confidence: Double,
        val category: Category
    )

    data class DetectionResult(
        val isAd: Boolean,
        val confidence: Double,
        val category: Category?,
        val reason: String
    )

    fun detect(url: String, pageUrl: String): DetectionResult {
        val urlLower = url.lowercase()
        val domain = UrlUtils.extractDomain(pageUrl) ?: ""
        
        for (pattern in globalAdPatterns) {
            if (urlLower.contains(pattern.pattern)) {
                val adjustedConfidence = adjustConfidence(pattern.confidence, url, pageUrl)
                
                if (adjustedConfidence >= 0.7) {
                    return DetectionResult(
                        isAd = true,
                        confidence = adjustedConfidence,
                        category = pattern.category,
                        reason = "Matched pattern: ${pattern.pattern}"
                    )
                }
            }
        }
        
        val domainPatterns = domainAdPatterns[domain] ?: emptyList()
        for (pattern in domainPatterns) {
            if (urlLower.contains(pattern.pattern)) {
                return DetectionResult(
                    isAd = true,
                    confidence = pattern.confidence,
                    category = pattern.category,
                    reason = "Domain-specific pattern: ${pattern.pattern}"
                )
            }
        }
        
        val falsePositives = falsePositivePatterns[domain] ?: emptyList()
        for (fpPattern in falsePositives) {
            if (urlLower.contains(fpPattern)) {
                return DetectionResult(
                    isAd = false,
                    confidence = 0.0,
                    category = Category.CONTENT,
                    reason = "False positive pattern: $fpPattern"
                )
            }
        }
        
        if (UrlUtils.isSameDomain(url, pageUrl)) {
            val path = UrlUtils.getUrlPath(url).lowercase()
            
            for (keyword in contentKeywords) {
                if (path.contains(keyword)) {
                    return DetectionResult(
                        isAd = false,
                        confidence = 0.2,
                        category = Category.CONTENT,
                        reason = "Content path detected: $keyword"
                    )
                }
            }
        }
        
        return DetectionResult(
            isAd = false,
            confidence = 0.5,
            category = null,
            reason = "No matching pattern"
        )
    }

    private fun adjustConfidence(
        baseConfidence: Double,
        url: String,
        pageUrl: String
    ): Double {
        var confidence = baseConfidence
        
        if (UrlUtils.isSameDomain(url, pageUrl)) {
            confidence -= 0.3
        }
        
        if (UrlUtils.isSameRootDomain(url, pageUrl)) {
            confidence -= 0.2
        }
        
        val urlLower = url.lowercase()
        for (keyword in contentKeywords) {
            if (urlLower.contains(keyword)) {
                confidence -= 0.2
                break
            }
        }
        
        val path = UrlUtils.getUrlPath(url).lowercase()
        if (path.endsWith(".js") || path.endsWith(".css")) {
            if (UrlUtils.isSameDomain(url, pageUrl)) {
                confidence -= 0.4
            }
        }
        
        if (path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".gif")) {
            if (!urlLower.contains("ad") && !urlLower.contains("banner")) {
                confidence -= 0.2
            }
        }
        
        return confidence.coerceIn(0.0, 1.0)
    }

    fun addDomainPattern(domain: String, pattern: AdPattern) {
        domainAdPatterns.getOrPut(domain) { mutableListOf() }.add(pattern)
        persistDomainPatterns()
        DebugLog.d(LogTags.AD_BLOCKER) { 
            "Added domain pattern for $domain: ${pattern.pattern}" 
        }
    }

    fun addFalsePositive(domain: String, pattern: String) {
        falsePositivePatterns.getOrPut(domain) { mutableListOf() }.add(pattern)
        persistFalsePositives()
        DebugLog.d(LogTags.AD_BLOCKER) { 
            "Added false positive for $domain: $pattern" 
        }
    }

    fun recordUserFeedback(url: String, isAd: Boolean) {
        userFeedback[url] = isAd
        persistUserFeedback()
        DebugLog.d(LogTags.AD_BLOCKER) { 
            "Recorded user feedback for $url: isAd=$isAd" 
        }
    }

    fun initializeDomainPatterns() {
        addDomainPattern("weibo.com", AdPattern("ads.weibo.com", 0.95, Category.AD_NETWORK))
        addDomainPattern("weibo.com", AdPattern("t.cn", 0.3, Category.CONTENT))
        
        addDomainPattern("zhihu.com", AdPattern("zhida.zhihu.com", 0.9, Category.AD_NETWORK))
        addDomainPattern("zhihu.com", AdPattern("sugar.zhihu.com", 0.85, Category.TRACKER))
        
        addDomainPattern("bilibili.com", AdPattern("cm.bilibili.com", 0.9, Category.AD_NETWORK))
        addDomainPattern("bilibili.com", AdPattern("data.bilibili.com", 0.7, Category.ANALYTICS))
        
        addDomainPattern("taobao.com", AdPattern("atanx.alicdn.com", 0.85, Category.AD_NETWORK))
        addDomainPattern("taobao.com", AdPattern("g.alicdn.com", 0.3, Category.CONTENT))
        
        addDomainPattern("jd.com", AdPattern("c-nfa.jd.com", 0.85, Category.AD_NETWORK))
        addDomainPattern("jd.com", AdPattern("gia.jd.com", 0.8, Category.TRACKER))
        
        addDomainPattern("qq.com", AdPattern("qzs.qq.com", 0.6, Category.CONTENT))
        addDomainPattern("qq.com", AdPattern("c.l.qq.com", 0.9, Category.AD_NETWORK))
        
        addDomainPattern("douyin.com", AdPattern("log.douyin.com", 0.8, Category.ANALYTICS))
        addDomainPattern("douyin.com", AdPattern("ecom.douyin.com", 0.7, Category.AD_NETWORK))
        
        addFalsePositive("github.com", "githubassets.com")
        addFalsePositive("github.com", "githubusercontent.com")
        addFalsePositive("csdn.net", "csdnimg.cn")
        addFalsePositive("juejin.cn", "juejin.cn")
        addFalsePositive("segmentfault.com", "segmentfault.com")
        addFalsePositive("oschina.net", "oschina.net")
        addFalsePositive("infoq.cn", "infoq.cn")
        addFalsePositive("36kr.com", "36kr.com")
        addFalsePositive("huxiu.com", "huxiu.com")
        
        DebugLog.d(LogTags.AD_BLOCKER) { "Smart ad detector initialized" }
    }

    companion object {
        private const val KEY_USER_FEEDBACK = "user_feedback"
        private const val KEY_DOMAIN_PATTERNS = "domain_patterns"
        private const val KEY_FALSE_POSITIVES = "false_positives"
        
        @Volatile
        private var instance: SmartAdDetector? = null
        
        fun getInstance(context: Context): SmartAdDetector {
            return instance ?: synchronized(this) {
                instance ?: SmartAdDetector(context.applicationContext).also { 
                    instance = it 
                    it.initializeDomainPatterns()
                }
            }
        }
    }
}
