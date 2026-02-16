package com.clearbrowser.security.adblocker

import android.content.Context
import com.clearbrowser.ClearBrowserApp
import com.clearbrowser.data.database.entity.FilterRuleEntity
import com.clearbrowser.data.database.entity.UserRuleEntity
import com.clearbrowser.data.repository.FilterRuleRepository
import com.clearbrowser.data.repository.UserRuleRepository
import com.clearbrowser.performance.algorithm.OptimizedAdRuleMatcher
import com.clearbrowser.security.UrlBlocker
import com.clearbrowser.security.config.AdBlockerConfig
import com.clearbrowser.security.config.WhitelistManager
import com.clearbrowser.security.detection.MultiDimensionalFeatureDetector
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.Serializable
import java.net.URI
import org.json.JSONObject
import org.json.JSONArray
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.regex.Pattern

class AdBlockerEngine private constructor(
    private val context: Context
) : UrlBlocker {
    
    private val filterRuleRepository: FilterRuleRepository by lazy {
        FilterRuleRepository(ClearBrowserApp.instance.database.filterRuleDao())
    }
    
    private val userRuleRepository: UserRuleRepository by lazy {
        UserRuleRepository(ClearBrowserApp.instance.database.userRuleDao())
    }

    private val urlRules = ConcurrentHashMap<String, UrlRule>()
    private val cosmeticRules = ConcurrentHashMap<String, MutableList<CosmeticRule>>()
    private val scriptRules = ConcurrentHashMap<String, MutableList<String>>()
    private val exceptionRules = ConcurrentHashMap<String, ExceptionRule>()
    
    private val optimizedMatcher = OptimizedAdRuleMatcher()
    private var useOptimizedMatcher = true
    
    private val blockedCount = AtomicInteger(0)
    
    private var lastLoadTime: Long = 0
    private var rulesHash: String? = null
    
    private val config: AdBlockerConfig by lazy { AdBlockerConfig.getInstance(context) }
    private val whitelistManager: WhitelistManager by lazy { WhitelistManager }
    private val featureDetector: MultiDimensionalFeatureDetector by lazy { 
        MultiDimensionalFeatureDetector.getInstance(context) 
    }
    
    private var isInitialized = false

    suspend fun loadRules() = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        try {
            DebugLog.d(LogTags.AD_BLOCKER) { "Loading adblock rules..." }
            
            if (!isInitialized) {
                whitelistManager.initialize(context)
                isInitialized = true
            }
            
            val filterRules = filterRuleRepository.getAllEnabledRules()
            DebugLog.d(LogTags.AD_BLOCKER) { "Loaded ${filterRules.size} filter rules from database" }
            
            val userRules = userRuleRepository.getAllEnabledRules()
            DebugLog.d(LogTags.AD_BLOCKER) { "Loaded ${userRules.size} user rules from database" }
            
            val currentHash = calculateRulesHash(filterRules, userRules)
            
            if (currentHash == rulesHash && urlRules.isNotEmpty()) {
                DebugLog.d(LogTags.AD_BLOCKER) { "Rules unchanged, skipping reload" }
                return@withContext
            }
            
            val cacheFile = File(context.cacheDir, "adblock_rules.cache")
            if (cacheFile.exists() && tryLoadFromCache(cacheFile, currentHash)) {
                rulesHash = currentHash
                lastLoadTime = System.currentTimeMillis()
                val duration = System.currentTimeMillis() - startTime
                DebugLog.d(LogTags.AD_BLOCKER) { 
                    "Rules loaded from cache: ${urlRules.size} URL rules in ${DebugLog.formatDuration(duration)}"
                }
                return@withContext
            }
            
            urlRules.clear()
            cosmeticRules.clear()
            scriptRules.clear()
            exceptionRules.clear()
            optimizedMatcher.clear()
            
            parseRules(filterRules)
            parseUserRules(userRules)
            
            if (useOptimizedMatcher) {
                optimizedMatcher.build()
                DebugLog.d(LogTags.AD_BLOCKER) { 
                    "Optimized matcher built: ${optimizedMatcher.getStats()}" 
                }
            }
            
            rulesHash = currentHash
            lastLoadTime = System.currentTimeMillis()
            
            saveToCache(cacheFile, currentHash)
            
            val duration = System.currentTimeMillis() - startTime
            DebugLog.d(LogTags.AD_BLOCKER) { 
                "Rules loaded: ${urlRules.size} URL rules, ${cosmeticRules.size} cosmetic rules, " +
                "${scriptRules.size} script rules, ${exceptionRules.size} exception rules " +
                "in ${DebugLog.formatDuration(duration)}"
            }
        } catch (e: Exception) {
            DebugLog.e(LogTags.AD_BLOCKER, "Failed to load rules", e)
        }
    }
    
    private fun calculateRulesHash(
        filterRules: List<FilterRuleEntity>,
        userRules: List<UserRuleEntity>
    ): String {
        val filterHash = filterRules.sumOf { it.id.hashCode().toLong() }
        val userHash = userRules.sumOf { it.id.hashCode().toLong() }
        return "${filterHash}_${userHash}_${filterRules.size}_${userRules.size}"
    }
    
    private fun tryLoadFromCache(cacheFile: File, expectedHash: String): Boolean {
        return try {
            ObjectInputStream(cacheFile.inputStream()).use { ois ->
                val cachedHash = ois.readObject() as? String ?: return false
                if (cachedHash != expectedHash) return false
                
                @Suppress("UNCHECKED_CAST")
                val cachedUrlRules = ois.readObject() as? ConcurrentHashMap<String, UrlRule> ?: return false
                val cachedExceptionRules = ois.readObject() as? ConcurrentHashMap<String, ExceptionRule> ?: return false
                
                urlRules.putAll(cachedUrlRules)
                exceptionRules.putAll(cachedExceptionRules)
                
                DebugLog.d(LogTags.AD_BLOCKER) { "Cache loaded: ${urlRules.size} URL rules" }
                true
            }
        } catch (e: Exception) {
            DebugLog.w(LogTags.AD_BLOCKER) { "Failed to load cache: ${e.message}" }
            false
        }
    }
    
    private fun saveToCache(cacheFile: File, hash: String) {
        try {
            ObjectOutputStream(cacheFile.outputStream()).use { oos ->
                oos.writeObject(hash)
                oos.writeObject(urlRules)
                oos.writeObject(exceptionRules)
            }
            DebugLog.d(LogTags.AD_BLOCKER) { "Cache saved: ${urlRules.size} URL rules" }
        } catch (e: Exception) {
            DebugLog.w(LogTags.AD_BLOCKER) { "Failed to save cache: ${e.message}" }
        }
    }

    private fun parseRules(rules: List<FilterRuleEntity>) {
        var urlCount = 0
        var cssCount = 0
        var scriptCount = 0
        
        rules.forEach { entity ->
            try {
                when (entity.ruleType) {
                    FilterRuleEntity.TYPE_URL -> { parseUrlRule(entity.ruleText); urlCount++ }
                    FilterRuleEntity.TYPE_CSS -> { parseCosmeticRule(entity.ruleText); cssCount++ }
                    FilterRuleEntity.TYPE_SCRIPT -> { parseScriptRule(entity.ruleText); scriptCount++ }
                }
            } catch (e: Exception) {
                DebugLog.w(LogTags.AD_BLOCKER) { "Failed to parse rule: ${entity.ruleText}" }
            }
        }
        
        DebugLog.d(LogTags.AD_BLOCKER) { "Parsed filter rules: $urlCount URL, $cssCount CSS, $scriptCount script" }
    }

    private fun parseUserRules(rules: List<UserRuleEntity>) {
        var urlCount = 0
        var cssCount = 0
        var scriptCount = 0
        
        rules.forEach { entity ->
            try {
                when (entity.ruleType) {
                    UserRuleEntity.TYPE_URL -> { parseUrlRule(entity.ruleText); urlCount++ }
                    UserRuleEntity.TYPE_CSS -> { parseCosmeticRule(entity.ruleText, entity.domain); cssCount++ }
                    UserRuleEntity.TYPE_SCRIPT -> { parseScriptRule(entity.ruleText); scriptCount++ }
                }
            } catch (e: Exception) {
                DebugLog.w(LogTags.AD_BLOCKER) { "Failed to parse user rule: ${entity.ruleText}" }
            }
        }
        
        DebugLog.d(LogTags.AD_BLOCKER) { "Parsed user rules: $urlCount URL, $cssCount CSS, $scriptCount script" }
    }

    private fun parseUrlRule(ruleText: String) {
        if (ruleText.startsWith("@@")) {
            val exceptionRule = ExceptionRule(ruleText.substring(2))
            exceptionRules[exceptionRule.pattern] = exceptionRule
            return
        }
        
        val urlRule = UrlRule(ruleText)
        urlRules[urlRule.pattern] = urlRule
        
        if (useOptimizedMatcher) {
            when {
                ruleText.startsWith("||") -> {
                    val domain = ruleText.substring(2)
                        .replace("^", "")
                        .replace("*", "")
                    optimizedMatcher.addDomainRule(domain)
                }
                ruleText.contains("*") -> {
                    val keyword = ruleText
                        .replace("*", "")
                        .replace("^", "")
                        .replace("|", "")
                        .trim()
                    if (keyword.length >= 3) {
                        optimizedMatcher.addKeywordRule(keyword)
                    }
                }
                else -> {
                    if (ruleText.length >= 3 && !ruleText.startsWith("/")) {
                        optimizedMatcher.addExactRule(ruleText)
                    }
                }
            }
        }
    }

    private fun parseCosmeticRule(ruleText: String, domain: String? = null) {
        if (!ruleText.contains("##")) return
        
        val parts = ruleText.split("##", limit = 2)
        if (parts.size != 2) return
        
        val domains = parts[0].split(",")
        val selector = parts[1]
        
        val cosmeticRule = CosmeticRule(
            domains = domains.filter { it.isNotEmpty() },
            selector = selector,
            sourceDomain = domain
        )
        
        domains.forEach { domainKey ->
            val key = domainKey.ifEmpty { "*" }
            cosmeticRules.getOrPut(key) { mutableListOf() }.add(cosmeticRule)
        }
        
        if (domains.isEmpty()) {
            cosmeticRules.getOrPut("*") { mutableListOf() }.add(cosmeticRule)
        }
    }

    private fun parseScriptRule(ruleText: String) {
        if (!ruleText.contains("##+js(")) return
        
        val scriptMatch = Pattern.compile("""##\+js\(([^)]+)\)""").matcher(ruleText)
        if (scriptMatch.find()) {
            val scriptContent = scriptMatch.group(1)
            val domain = ruleText.substringBefore("##")
            
            if (scriptContent != null) {
                val script = generateScriptFromRule(scriptContent)
                scriptRules.getOrPut(domain.ifEmpty { "*" }) { mutableListOf() }.add(script)
            }
        }
    }

    private fun generateScriptFromRule(scriptContent: String): String {
        val parts = scriptContent.split(",").map { it.trim() }
        
        return when (parts.getOrNull(0)) {
            "no-xhr-if" -> {
                val pattern = parts.getOrNull(1) ?: ""
                """
                    (function() {
                        var originalXHR = window.XMLHttpRequest;
                        window.XMLHttpRequest = function() {
                            var xhr = new originalXHR();
                            var originalOpen = xhr.open;
                            xhr.open = function(method, url) {
                                if (url && url.includes('$pattern')) {
                                    return;
                                }
                                return originalOpen.apply(this, arguments);
                            };
                            return xhr;
                        };
                    })();
                """.trimIndent()
            }
            "no-window-open-if" -> {
                val pattern = parts.getOrNull(1) ?: ""
                """
                    (function() {
                        var originalOpen = window.open;
                        window.open = function(url) {
                            if (url && url.includes('$pattern')) {
                                return null;
                            }
                            return originalOpen.apply(this, arguments);
                        };
                    })();
                """.trimIndent()
            }
            "acis" -> {
                """
                    (function() {
                        var originalAddEventListener = EventTarget.prototype.addEventListener;
                        EventTarget.prototype.addEventListener = function(type, listener, options) {
                            if (type === 'click' || type === 'touchstart') {
                                return;
                            }
                            return originalAddEventListener.apply(this, arguments);
                        };
                    })();
                """.trimIndent()
            }
            else -> ""
        }
    }

    override fun shouldBlock(url: String): Boolean {
        if (isException(url)) {
            DebugLog.v(LogTags.AD_BLOCKER) { "URL allowed by exception rule: $url" }
            return false
        }
        
        if (whitelistManager.isWhitelisted(url)) {
            DebugLog.v(LogTags.AD_BLOCKER) { "URL allowed by whitelist: $url" }
            return false
        }
        
        if (useOptimizedMatcher && optimizedMatcher.shouldBlock(url)) {
            val result = featureDetector.analyze(
                url, 
                "", 
                MultiDimensionalFeatureDetector.ResourceType.OTHER
            )
            if (result.confidence >= config.thresholds.adConfidence) {
                DebugLog.d(LogTags.AD_BLOCKER) { "Blocking URL (optimized): $url (confidence: ${result.confidence})" }
                return true
            }
        }
        
        for ((_, rule) in urlRules) {
            if (rule.matches(url)) {
                val result = featureDetector.analyze(
                    url, 
                    "", 
                    MultiDimensionalFeatureDetector.ResourceType.OTHER
                )
                if (result.confidence >= config.thresholds.adConfidence) {
                    DebugLog.d(LogTags.AD_BLOCKER) { "Blocking URL: $url (confidence: ${result.confidence})" }
                    return true
                }
            }
        }
        
        if (config.matchesAdPath(url)) {
            DebugLog.d(LogTags.AD_BLOCKER) { "Blocking URL by ad path: $url" }
            return true
        }
        
        return false
    }
    
    override fun shouldBlock(url: String, pageUrl: String): Boolean {
        if (isException(url)) {
            DebugLog.v(LogTags.AD_BLOCKER) { "URL allowed by exception rule: $url" }
            return false
        }
        
        if (whitelistManager.isWhitelisted(url, pageUrl)) {
            DebugLog.v(LogTags.AD_BLOCKER) { "URL allowed by whitelist: $url" }
            return false
        }
        
        val result = featureDetector.analyze(
            url,
            pageUrl,
            MultiDimensionalFeatureDetector.ResourceType.OTHER
        )
        
        if (result.confidence >= config.thresholds.adConfidence) {
            DebugLog.d(LogTags.AD_BLOCKER) { 
                "Blocking URL: $url (confidence: ${result.confidence}, reasons: ${result.reasons})" 
            }
            return true
        }
        
        for ((_, rule) in urlRules) {
            if (rule.matches(url)) {
                if (result.confidence >= 0.5) {
                    DebugLog.d(LogTags.AD_BLOCKER) { "Blocking URL by rule match: $url" }
                    return true
                }
            }
        }
        
        return false
    }
    
    private fun isSameDomainResource(url: String, pageUrl: String): Boolean {
        return try {
            val urlDomain = com.clearbrowser.util.UrlUtils.extractDomain(url)
            val pageDomain = com.clearbrowser.util.UrlUtils.extractDomain(pageUrl)
            urlDomain != null && pageDomain != null && urlDomain == pageDomain
        } catch (e: Exception) {
            false
        }
    }

    private fun isException(url: String): Boolean {
        for ((_, rule) in exceptionRules) {
            if (rule.matches(url)) {
                return true
            }
        }
        return false
    }

    fun getCosmeticFilters(domain: String): List<String> {
        val filters = mutableListOf<String>()
        
        cosmeticRules["*"]?.forEach { rule ->
            if (rule.matches(domain)) {
                filters.add(rule.selector)
            }
        }
        
        cosmeticRules[domain]?.forEach { rule ->
            filters.add(rule.selector)
        }
        
        val result = filters.distinct()
        DebugLog.v(LogTags.AD_BLOCKER) { "Cosmetic filters for $domain: ${result.size} selectors" }
        return result
    }

    fun getInjectionScripts(domain: String): List<String> {
        val scripts = mutableListOf<String>()
        
        scriptRules["*"]?.let { scripts.addAll(it) }
        scriptRules[domain]?.let { scripts.addAll(it) }
        
        DebugLog.v(LogTags.AD_BLOCKER) { "Injection scripts for $domain: ${scripts.size} scripts" }
        return scripts
    }

    override suspend fun recordBlocked(url: String) = withContext(Dispatchers.IO) {
        blockedCount.incrementAndGet()
        ClearBrowserApp.instance.database.blockStatisticsDao().recordAdBlocked()
    }
    
    override fun getBlockedCount(): Int = blockedCount.get()
    
    override fun resetBlockedCount() {
        blockedCount.set(0)
    }

    fun addUserRule(ruleText: String, type: Int, category: Int, domain: String? = null) {
        scope.launch {
            DebugLog.d(LogTags.AD_BLOCKER) { "Adding user rule: $ruleText (type=$type, category=$category)" }
            
            val rule = UserRuleEntity(
                ruleText = ruleText,
                ruleType = type,
                category = category,
                domain = domain
            )
            userRuleRepository.insert(rule)
            
            when (type) {
                UserRuleEntity.TYPE_URL -> parseUrlRule(ruleText)
                UserRuleEntity.TYPE_CSS -> parseCosmeticRule(ruleText, domain)
                UserRuleEntity.TYPE_SCRIPT -> parseScriptRule(ruleText)
            }
            
            DebugLog.d(LogTags.AD_BLOCKER) { "User rule added successfully" }
        }
    }

    data class UrlRule(val pattern: String) : Serializable {
        companion object {
            private const val serialVersionUID: Long = 1L
        }
        
        private val regex: Pattern?
        
        init {
            regex = if (pattern.startsWith("/") && pattern.endsWith("/")) {
                Pattern.compile(pattern.substring(1, pattern.length - 1))
            } else if (pattern.startsWith("||")) {
                val escaped = pattern
                    .substring(2)
                    .replace(".", "\\.")
                    .replace("*", ".*")
                    .replace("^", "[/?#]")
                Pattern.compile(".*$escaped.*", Pattern.CASE_INSENSITIVE)
            } else if (pattern.contains("*")) {
                val escaped = pattern
                    .replace(".", "\\.")
                    .replace("*", ".*")
                    .replace("^", "[/?#]")
                Pattern.compile(".*$escaped.*", Pattern.CASE_INSENSITIVE)
            } else {
                null
            }
        }
        
        fun matches(url: String): Boolean {
            return when {
                regex != null -> regex.matcher(url).matches()
                pattern.startsWith("||") -> {
                    val domain = pattern.substring(2).replace("^", "")
                    url.contains(domain, ignoreCase = true)
                }
                else -> url.contains(pattern, ignoreCase = true)
            }
        }
    }

    data class CosmeticRule(
        val domains: List<String>,
        val selector: String,
        val sourceDomain: String? = null
    ) {
        fun matches(currentDomain: String): Boolean {
            if (domains.isEmpty() || domains.contains("*")) return true
            
            return domains.any { domain ->
                if (domain.startsWith("~")) {
                    !currentDomain.contains(domain.substring(1))
                } else {
                    currentDomain.contains(domain)
                }
            }
        }
    }

    data class ExceptionRule(val pattern: String) : Serializable {
        companion object {
            private const val serialVersionUID: Long = 1L
        }
        
        fun matches(url: String): Boolean {
            return url.contains(pattern, ignoreCase = true)
        }
    }

    companion object {
        private val scope = CoroutineScope(Dispatchers.IO)
        
        @Volatile
        private var instance: AdBlockerEngine? = null
        
        fun getInstance(context: Context): AdBlockerEngine {
            return instance ?: synchronized(this) {
                instance ?: AdBlockerEngine(context.applicationContext).also { 
                    instance = it
                    DebugLog.d(LogTags.AD_BLOCKER) { "AdBlockerEngine instance created" }
                }
            }
        }
    }
}
