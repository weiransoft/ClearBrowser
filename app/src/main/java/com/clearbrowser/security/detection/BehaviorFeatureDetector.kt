package com.clearbrowser.security.detection

import android.content.Context
import com.clearbrowser.data.database.entity.BehaviorRuleEntity
import com.clearbrowser.data.repository.BehaviorRuleRepository
import com.clearbrowser.security.config.AdBlockerConfig
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

class BehaviorFeatureDetector(
    private val context: Context
) {
    
    private val config: AdBlockerConfig by lazy { AdBlockerConfig.getInstance(context) }
    private val ruleRepository: BehaviorRuleRepository by lazy { BehaviorRuleRepository.getInstance(context) }
    
    private var urlPatterns: List<BehaviorRuleEntity> = emptyList()
    private var portRules: List<BehaviorRuleEntity> = emptyList()
    private var tldRules: List<BehaviorRuleEntity> = emptyList()
    private var classPatterns: List<BehaviorRuleEntity> = emptyList()
    private var semanticWords: List<String> = emptyList()
    private var standardTags: List<String> = emptyList()
    private var adScriptPatterns: List<String> = emptyList()
    private var scriptConfig: JSONObject? = null
    
    private var isInitialized = false
    
    data class NavigationAnalysis(
        val riskScore: Int,
        val confidence: Float,
        val reasons: List<String>,
        val shouldBlock: Boolean
    )
    
    suspend fun initialize() {
        if (isInitialized) return
        
        withContext(Dispatchers.IO) {
            try {
                ruleRepository.initializeDefaultRules(context)
                
                val rules = ruleRepository.getAllEnabledRules()
                urlPatterns = rules.filter { it.ruleType == BehaviorRuleEntity.TYPE_URL_PATTERN }
                portRules = rules.filter { it.ruleType == BehaviorRuleEntity.TYPE_PORT }
                tldRules = rules.filter { it.ruleType == BehaviorRuleEntity.TYPE_TLD }
                classPatterns = rules.filter { it.ruleType == BehaviorRuleEntity.TYPE_CLASS_PATTERN }
                
                loadScriptConfig()
                
                isInitialized = true
                DebugLog.d(LogTags.SECURITY) { 
                    "BehaviorFeatureDetector initialized: ${rules.size} rules, ${semanticWords.size} semantic words" 
                }
            } catch (e: Exception) {
                DebugLog.e(LogTags.SECURITY, "Failed to initialize BehaviorFeatureDetector", e)
            }
        }
    }
    
    private fun loadScriptConfig() {
        try {
            val json = context.assets.open("config/behavior_scripts.json").bufferedReader().use { it.readText() }
            scriptConfig = JSONObject(json)
            
            val wordsArray = scriptConfig?.optJSONArray("semanticWords")
            semanticWords = (0 until (wordsArray?.length() ?: 0)).mapNotNull { wordsArray?.optString(it) }
            
            val tagsArray = scriptConfig?.optJSONArray("standardTags")
            standardTags = (0 until (tagsArray?.length() ?: 0)).mapNotNull { tagsArray?.optString(it) }
            
            val patternsArray = scriptConfig?.optJSONArray("adScriptPatterns")
            adScriptPatterns = (0 until (patternsArray?.length() ?: 0)).mapNotNull { patternsArray?.optString(it) }
        } catch (e: Exception) {
            DebugLog.w(LogTags.SECURITY) { "Failed to load script config: ${e.message}" }
            semanticWords = getDefaultSemanticWords()
            standardTags = getDefaultStandardTags()
        }
    }
    
    fun analyzeNavigation(url: String?, eventType: String?): NavigationAnalysis {
        if (url.isNullOrEmpty()) {
            return NavigationAnalysis(0, 0f, emptyList(), false)
        }
        
        val reasons = mutableListOf<String>()
        var riskScore = 0
        
        for (rule in portRules) {
            if (url.contains(":${rule.pattern}")) {
                riskScore += rule.riskScore
                reasons.add("suspicious_port_${rule.pattern}")
            }
        }
        
        for (rule in urlPatterns) {
            try {
                val regex = Regex(rule.pattern, RegexOption.IGNORE_CASE)
                if (regex.containsMatchIn(url)) {
                    riskScore += rule.riskScore
                    reasons.add(rule.ruleKey)
                }
            } catch (e: Exception) {
                DebugLog.w(LogTags.SECURITY) { "Invalid regex pattern: ${rule.pattern}" }
            }
        }
        
        for (rule in tldRules) {
            if (url.contains(rule.pattern)) {
                riskScore += rule.riskScore
                reasons.add("suspicious_tld")
                break
            }
        }
        
        if (eventType in listOf("touchend", "touchstart")) {
            riskScore += 15
            reasons.add("touch_navigation")
        }
        
        riskScore = minOf(riskScore, 100)
        val confidence = if (reasons.isNotEmpty()) minOf(reasons.size * 0.2f + riskScore * 0.01f, 1.0f) else 0f
        
        return NavigationAnalysis(
            riskScore = riskScore,
            confidence = confidence,
            reasons = reasons,
            shouldBlock = riskScore >= config.thresholds.blockRiskScore
        )
    }
    
    fun getProtectionScript(): String {
        val cfg = config.behaviorDetection
        val portsPattern = portRules.joinToString("|") { it.pattern }
        val tldsArray = tldRules.joinToString("', '") { it.pattern }
        val semanticWordsArray = semanticWords.joinToString("', '")
        val standardTagsArray = standardTags.joinToString("', '")
        val adPatternsArray = adScriptPatterns.joinToString("', '")
        
        return buildProtectionScript(cfg, portsPattern, tldsArray, semanticWordsArray, standardTagsArray, adPatternsArray)
    }
    
    private fun buildProtectionScript(
        cfg: com.clearbrowser.security.config.AdBlockerConfig.BehaviorDetectionConfig,
        portsPattern: String,
        tldsArray: String,
        semanticWordsArray: String,
        standardTagsArray: String,
        adPatternsArray: String
    ): String {
        return """
(function() {
    if (window._cbBehaviorProtection) return;
    window._cbBehaviorProtection = true;
    
    var BehaviorConfig = {
        MIN_OPACITY_THRESHOLD: ${cfg.minOpacityThreshold},
        MIN_ZINDEX_FOR_OVERLAY: ${cfg.minZindexForOverlay},
        MAX_ZINDEX_FOR_LEGITIMATE: ${cfg.maxZindexForLegitimate},
        MAX_BATCH_COUNT: ${cfg.maxBatchCount},
        RAPID_NAV_THRESHOLD: ${cfg.rapidNavThreshold},
        MIN_OPACITY_FOR_LEGITIMATE: ${cfg.minOpacityForLegitimate},
        SUSPICIOUS_PORT_PATTERN: /:(${portsPattern})\b/,
        SUSPICIOUS_TLDS: ['${tldsArray}'],
        SEMANTIC_WORDS: ['${semanticWordsArray}'],
        STANDARD_TAGS: ['${standardTagsArray}'],
        AD_SCRIPT_PATTERNS: ['${adPatternsArray}'],
        AD_SCORE_THRESHOLD: 60
    };
    
    var navigationLog = [];
    var maxLogSize = 10;
    var elementCreationLog = {};
    var classUsageLog = {};
    
    function isSemanticClassName(className) {
        if (!className) return false;
        var lower = className.toLowerCase();
        for (var i = 0; i < BehaviorConfig.SEMANTIC_WORDS.length; i++) {
            if (lower.indexOf(BehaviorConfig.SEMANTIC_WORDS[i]) !== -1) return true;
        }
        if (/^[a-z]+$/.test(lower) && lower.length <= 15) return true;
        if (/^[a-z]+(-[a-z]+)+$/.test(lower)) return true;
        if (/^[a-z]+(_[a-z]+)+$/.test(lower)) return true;
        return false;
    }
    
    function isRandomClassName(className) {
        if (!className || typeof className !== 'string') return false;
        if (isSemanticClassName(className)) return false;
        var lower = className.toLowerCase();
        if (/^[a-z]{8,12}$/.test(lower)) {
            var hasVowel = /[aeiou]/.test(lower);
            var hasConsonantCluster = /[^aeiou]{3,}/.test(lower);
            if (!hasVowel || hasConsonantCluster) return true;
        }
        if (/^[a-z]{6,12}_[a-z]$/i.test(className)) return true;
        return false;
    }
    
    function isStandardTag(tagName) {
        if (!tagName) return false;
        return BehaviorConfig.STANDARD_TAGS.indexOf(tagName.toLowerCase()) !== -1;
    }
    
    function isAdScript(url) {
        if (!url) return false;
        var urlLower = url.toLowerCase();
        for (var i = 0; i < BehaviorConfig.AD_SCRIPT_PATTERNS.length; i++) {
            try {
                var pattern = new RegExp(BehaviorConfig.AD_SCRIPT_PATTERNS[i], 'i');
                if (pattern.test(urlLower)) return true;
            } catch(e) {}
        }
        return false;
    }
    
    function calculateAdScore(el) {
        if (!el || !el.tagName) return { score: 0, reasons: [] };
        var tagName = el.tagName.toLowerCase();
        if (!isStandardTag(tagName)) return { score: 50, reasons: ['non_standard_tag'] };
        if (['script', 'style', 'link', 'meta', 'head', 'html'].indexOf(tagName) !== -1) return { score: 0, reasons: [] };
        
        var score = 0;
        var reasons = [];
        var className = (el.className || '').toString();
        
        if (className && isRandomClassName(className)) {
            score += 30;
            reasons.push('random_class');
        }
        
        try {
            var computedStyle = window.getComputedStyle(el);
            var position = computedStyle.position;
            var opacity = parseFloat(computedStyle.opacity);
            var zIndex = parseInt(computedStyle.zIndex) || 0;
            
            if (position === 'fixed' || position === 'absolute') {
                if (opacity > 0 && opacity < BehaviorConfig.MIN_OPACITY_THRESHOLD) {
                    if (zIndex >= BehaviorConfig.MIN_ZINDEX_FOR_OVERLAY && zIndex < BehaviorConfig.MAX_ZINDEX_FOR_LEGITIMATE) {
                        var rect = el.getBoundingClientRect();
                        if (rect.width >= 50 && rect.height >= 50 && isRandomClassName(className)) {
                            score += 40;
                            reasons.push('suspicious_overlay');
                        }
                    }
                }
            }
        } catch(e) {}
        
        return { score: Math.min(score, 100), reasons: reasons };
    }
    
    function isClickjackingElement(el) {
        if (!el || !el.tagName) return false;
        if (!isStandardTag(el.tagName.toLowerCase())) return true;
        if (['a', 'button', 'input', 'select', 'textarea', 'label'].indexOf(el.tagName.toLowerCase()) !== -1) return false;
        
        var className = (el.className || '').toString();
        if (isSemanticClassName(className)) return false;
        
        try {
            var style = window.getComputedStyle(el);
            var position = style.position;
            var opacity = parseFloat(style.opacity);
            var display = style.display;
            var visibility = style.visibility;
            var zIndex = parseInt(style.zIndex) || 0;
            
            if (display === 'none' || visibility === 'hidden') return false;
            if (opacity >= BehaviorConfig.MIN_OPACITY_FOR_LEGITIMATE) return false;
            
            if (position === 'fixed' || position === 'absolute') {
                if (opacity > 0 && opacity < BehaviorConfig.MIN_OPACITY_THRESHOLD) {
                    if (zIndex >= BehaviorConfig.MIN_ZINDEX_FOR_OVERLAY && zIndex < BehaviorConfig.MAX_ZINDEX_FOR_LEGITIMATE) {
                        var rect = el.getBoundingClientRect();
                        if (rect.width >= 50 && rect.height >= 50 && isRandomClassName(className)) return true;
                    }
                }
            }
        } catch(e) {}
        
        return false;
    }
    
    function removeElement(el, reason) {
        if (!el || !el.parentNode) return;
        try {
            console.log('[ClearBrowser] Removing: ' + reason + ' - ' + el.tagName);
            el.parentNode.removeChild(el);
        } catch(e) {}
    }
    
    function scanAndRemove() {
        var allElements = document.querySelectorAll('*');
        for (var i = 0; i < allElements.length; i++) {
            var el = allElements[i];
            var tagName = el.tagName ? el.tagName.toLowerCase() : '';
            if (['a', 'button', 'input', 'script', 'style', 'link', 'meta'].indexOf(tagName) !== -1) continue;
            
            var className = (el.className || '').toString();
            if (isSemanticClassName(className)) continue;
            
            if (isClickjackingElement(el)) {
                removeElement(el, 'clickjacking');
                continue;
            }
            
            var adResult = calculateAdScore(el);
            if (adResult.score >= BehaviorConfig.AD_SCORE_THRESHOLD) {
                removeElement(el, 'ad:' + adResult.reasons.join(','));
            }
        }
    }
    
    function monitorDOM() {
        var observer = new MutationObserver(function(mutations) {
            mutations.forEach(function(mutation) {
                if (mutation.type === 'childList') {
                    mutation.addedNodes.forEach(function(node) {
                        if (!node || !node.tagName) return;
                        var tagName = node.tagName.toLowerCase();
                        if (['script', 'style', 'link', 'meta'].indexOf(tagName) !== -1) return;
                        
                        var className = (node.className || '').toString();
                        if (isSemanticClassName(className)) return;
                        
                        if (isClickjackingElement(node)) {
                            removeElement(node, 'clickjacking');
                            return;
                        }
                        
                        var adResult = calculateAdScore(node);
                        if (adResult.score >= BehaviorConfig.AD_SCORE_THRESHOLD) {
                            removeElement(node, 'ad:' + adResult.reasons.join(','));
                        }
                    });
                }
            });
        });
        
        observer.observe(document.documentElement || document.body, {
            childList: true,
            subtree: true,
            attributes: true,
            attributeFilter: ['class', 'style']
        });
    }
    
    var _originalOpen = window.open;
    window.open = function(url, target, features) {
        if (isAdScript(url)) {
            console.log('[ClearBrowser] Blocked window.open: ' + url);
            return null;
        }
        return _originalOpen.call(window, url, target, features);
    };
    
    var _originalFetch = window.fetch;
    window.fetch = function(url, options) {
        var urlStr = (typeof url === 'string') ? url : (url.url || '');
        if (isAdScript(urlStr)) {
            console.log('[ClearBrowser] Blocked fetch: ' + urlStr);
            return Promise.resolve(new Response('', { status: 200 }));
        }
        return _originalFetch.call(window, url, options);
    };
    
    var _originalXHROpen = XMLHttpRequest.prototype.open;
    XMLHttpRequest.prototype.open = function(method, url) {
        if (isAdScript(url)) {
            console.log('[ClearBrowser] Blocked XHR: ' + url);
            this._blocked = true;
            return;
        }
        return _originalXHROpen.apply(this, arguments);
    };
    
    var _originalXHRSend = XMLHttpRequest.prototype.send;
    XMLHttpRequest.prototype.send = function() {
        if (this._blocked) return;
        return _originalXHRSend.apply(this, arguments);
    };
    
    var _originalAppendChild = Element.prototype.appendChild;
    Element.prototype.appendChild = function(child) {
        if (child && child.nodeType === 1 && child.tagName === 'SCRIPT') {
            var src = child.src || '';
            if (isAdScript(src)) {
                console.log('[ClearBrowser] Blocked script append: ' + src);
                return child;
            }
        }
        return _originalAppendChild.call(this, child);
    };
    
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', function() {
            scanAndRemove();
            monitorDOM();
        });
    } else {
        scanAndRemove();
        monitorDOM();
    }
    
    setInterval(scanAndRemove, 5000);
    console.log('[ClearBrowser] Behavior protection activated');
})();
        """.trimIndent()
    }
    
    private fun getDefaultSemanticWords(): List<String> {
        return listOf(
            "header", "footer", "nav", "main", "content", "sidebar", "widget",
            "button", "title", "article", "section", "container", "wrapper",
            "image", "video", "player", "control", "panel", "modal", "dialog",
            "menu", "dropdown", "tab", "list", "item", "card", "grid", "form",
            "input", "search", "logo", "icon", "avatar", "profile", "user",
            "login", "settings", "config", "home", "about", "contact", "help",
            "error", "warning", "success", "loading", "progress", "status"
        )
    }
    
    private fun getDefaultStandardTags(): List<String> {
        return listOf(
            "html", "head", "body", "div", "span", "p", "a", "img", "ul", "ol", "li",
            "table", "tr", "td", "th", "form", "input", "button", "select", "textarea",
            "label", "h1", "h2", "h3", "h4", "h5", "h6", "iframe", "video", "audio",
            "canvas", "svg", "header", "footer", "nav", "main", "section", "article",
            "aside", "script", "style", "link", "meta", "title"
        )
    }
}
