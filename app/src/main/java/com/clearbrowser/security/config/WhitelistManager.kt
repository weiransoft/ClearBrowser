package com.clearbrowser.security.config

import android.content.Context
import com.clearbrowser.data.database.entity.WhitelistEntity
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import com.clearbrowser.util.UrlUtils
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern

object WhitelistManager {
    
    private const val TAG = "WhitelistManager"
    
    enum class WhitelistType {
        DOMAIN,
        DOMAIN_PATTERN,
        REGEX,
        URL_PREFIX,
        RESOURCE_TYPE
    }
    
    enum class WhitelistSource {
        SYSTEM,
        USER,
        REMOTE,
        AUTO_LEARNED
    }
    
    data class WhitelistEntry(
        val id: String,
        val pattern: String,
        val type: WhitelistType,
        val source: WhitelistSource,
        val description: String = "",
        val createdAt: Long = System.currentTimeMillis(),
        val expiryAt: Long? = null,
        val hitCount: Int = 0,
        val lastHitAt: Long? = null
    )
    
    private val entries = ConcurrentHashMap<String, WhitelistEntry>()
    private val domainCache = ConcurrentHashMap<String, Boolean>()
    private val patternCache = ConcurrentHashMap<Pattern, WhitelistEntry>()
    
    private var config: AdBlockerConfig? = null
    
    fun initialize(context: Context) {
        config = AdBlockerConfig.getInstance(context)
        loadSystemWhitelist()
        DebugLog.d(LogTags.AD_BLOCKER) { "WhitelistManager initialized with ${entries.size} entries" }
    }
    
    private fun loadSystemWhitelist() {
        val cfg = config ?: return
        
        cfg.whitelist.imageDomains.forEach { domain ->
            addEntry(WhitelistEntry(
                id = "img_$domain",
                pattern = domain,
                type = WhitelistType.DOMAIN_PATTERN,
                source = WhitelistSource.SYSTEM,
                description = "Image CDN domain"
            ))
        }
        
        cfg.whitelist.trustedDomains.forEach { domain ->
            addEntry(WhitelistEntry(
                id = "trusted_$domain",
                pattern = domain,
                type = WhitelistType.DOMAIN_PATTERN,
                source = WhitelistSource.SYSTEM,
                description = "Trusted domain"
            ))
        }
        
        cfg.whitelist.cdnPatterns.forEach { pattern ->
            addEntry(WhitelistEntry(
                id = "cdn_${pattern.replace("[^a-zA-Z0-9]".toRegex(), "_")}",
                pattern = pattern,
                type = WhitelistType.DOMAIN_PATTERN,
                source = WhitelistSource.SYSTEM,
                description = "CDN pattern"
            ))
        }
    }
    
    fun addEntry(entry: WhitelistEntry) {
        entries[entry.id] = entry
        
        when (entry.type) {
            WhitelistType.REGEX -> {
                try {
                    val pattern = Pattern.compile(entry.pattern, Pattern.CASE_INSENSITIVE)
                    patternCache[pattern] = entry
                } catch (e: Exception) {
                    DebugLog.e(LogTags.AD_BLOCKER) { "Invalid regex pattern: ${entry.pattern}" }
                }
            }
            WhitelistType.DOMAIN, WhitelistType.DOMAIN_PATTERN -> {
                domainCache.clear()
            }
            else -> {}
        }
        
        DebugLog.v(LogTags.AD_BLOCKER) { "Added whitelist entry: ${entry.id}" }
    }
    
    fun removeEntry(id: String) {
        entries.remove(id)?.let { entry ->
            if (entry.type == WhitelistType.REGEX) {
                patternCache.entries.removeIf { it.value.id == id }
            }
            domainCache.clear()
        }
    }
    
    fun isWhitelisted(
        url: String,
        pageUrl: String? = null,
        resourceType: String? = null
    ): Boolean {
        val cfg = config ?: return false
        
        try {
            val uri = URI(url)
            val host = uri.host?.lowercase() ?: return false
            val path = uri.path?.lowercase() ?: ""
            
            if (isDomainWhitelisted(host)) {
                return true
            }
            
            if (cfg.isImageDomain(host) && cfg.isImageResource(url)) {
                return true
            }
            
            if (cfg.isTrustedDomain(host)) {
                if (cfg.isCriticalResource(url) || cfg.isImageResource(url)) {
                    return true
                }
            }
            
            if (pageUrl != null && isSearchEngineLink(url, pageUrl, cfg)) {
                return true
            }
            
            if (cfg.isCdnResource(host) && cfg.isImageResource(url)) {
                return true
            }
            
            if (pageUrl != null && isSameDomainResource(url, pageUrl, cfg)) {
                return true
            }
            
            if (isPatternMatched(url)) {
                return true
            }
            
            entries.values.forEach { entry ->
                if (isExpired(entry)) return@forEach
                
                when (entry.type) {
                    WhitelistType.DOMAIN -> {
                        if (host == entry.pattern.lowercase()) {
                            updateHitStats(entry.id)
                            return true
                        }
                    }
                    WhitelistType.DOMAIN_PATTERN -> {
                        if (host == entry.pattern.lowercase() || 
                            host.endsWith(".${entry.pattern.lowercase()}")) {
                            updateHitStats(entry.id)
                            return true
                        }
                    }
                    WhitelistType.URL_PREFIX -> {
                        if (url.startsWith(entry.pattern, ignoreCase = true)) {
                            updateHitStats(entry.id)
                            return true
                        }
                    }
                    else -> {}
                }
            }
            
        } catch (e: Exception) {
            DebugLog.v(LogTags.AD_BLOCKER) { "Error checking whitelist: ${e.message}" }
        }
        
        return false
    }
    
    private fun isDomainWhitelisted(domain: String): Boolean {
        return domainCache.getOrPut(domain) {
            entries.values.any { entry ->
                !isExpired(entry) && when (entry.type) {
                    WhitelistType.DOMAIN -> domain == entry.pattern.lowercase()
                    WhitelistType.DOMAIN_PATTERN -> {
                        domain == entry.pattern.lowercase() || 
                        domain.endsWith(".${entry.pattern.lowercase()}")
                    }
                    else -> false
                }
            }
        }
    }
    
    private fun isPatternMatched(url: String): Boolean {
        patternCache.forEach { (pattern, entry) ->
            if (!isExpired(entry) && pattern.matcher(url).matches()) {
                updateHitStats(entry.id)
                return true
            }
        }
        return false
    }
    
    private fun isSameDomainResource(url: String, pageUrl: String, config: AdBlockerConfig): Boolean {
        val urlDomain = UrlUtils.extractDomain(url) ?: return false
        val pageDomain = UrlUtils.extractDomain(pageUrl) ?: return false
        
        if (urlDomain == pageDomain) {
            if (config.isCriticalResource(url) || config.isImageResource(url)) {
                return true
            }
        }
        
        val urlRootDomain = UrlUtils.extractRootDomain(url) ?: return false
        val pageRootDomain = UrlUtils.extractRootDomain(pageUrl) ?: return false
        
        if (urlRootDomain == pageRootDomain) {
            if (config.isCriticalResource(url)) {
                return true
            }
        }
        
        return false
    }
    
    private fun isSearchEngineLink(url: String, pageUrl: String, config: AdBlockerConfig): Boolean {
        try {
            val pageUri = URI(pageUrl)
            val pageHost = pageUri.host?.lowercase() ?: return false
            val pageRootDomain = UrlUtils.extractRootDomain(pageUrl) ?: return false
            
            val isSearchEngine = config.whitelist.searchEngines.any { 
                pageHost == it || pageHost.endsWith(".$it") || pageRootDomain == it
            }
            
            if (!isSearchEngine) return false
            
            val urlUri = URI(url)
            val urlHost = urlUri.host?.lowercase() ?: return false
            val urlPath = urlUri.path?.lowercase() ?: ""
            val urlRootDomain = UrlUtils.extractRootDomain(url) ?: ""
            
            if (urlHost == pageHost || urlRootDomain == pageRootDomain) {
                return true
            }
            
            val isNormalLink = config.whitelist.normalLinkPatterns.any { 
                urlPath.startsWith(it) || urlPath.contains(it) 
            }
            
            if (isNormalLink && config.isTrustedDomain(urlHost)) {
                return true
            }
            
        } catch (e: Exception) {
            return false
        }
        
        return false
    }
    
    private fun isExpired(entry: WhitelistEntry): Boolean {
        return entry.expiryAt?.let { it < System.currentTimeMillis() } ?: false
    }
    
    private fun updateHitStats(id: String) {
        entries[id]?.let { entry ->
            entries[id] = entry.copy(
                hitCount = entry.hitCount + 1,
                lastHitAt = System.currentTimeMillis()
            )
        }
    }
    
    fun addUserWhitelist(domain: String, description: String = ""): WhitelistEntry {
        val entry = WhitelistEntry(
            id = "user_${System.currentTimeMillis()}",
            pattern = domain.lowercase().trim(),
            type = WhitelistType.DOMAIN_PATTERN,
            source = WhitelistSource.USER,
            description = description
        )
        addEntry(entry)
        return entry
    }
    
    fun addAutoLearnedWhitelist(domain: String, reason: String): WhitelistEntry {
        val entry = WhitelistEntry(
            id = "auto_${System.currentTimeMillis()}",
            pattern = domain.lowercase().trim(),
            type = WhitelistType.DOMAIN_PATTERN,
            source = WhitelistSource.AUTO_LEARNED,
            description = "Auto-learned: $reason",
            expiryAt = System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000
        )
        addEntry(entry)
        return entry
    }
    
    fun getAllEntries(): List<WhitelistEntry> = entries.values.toList()
    
    fun getUserEntries(): List<WhitelistEntry> = entries.values
        .filter { it.source == WhitelistSource.USER }
        .sortedByDescending { it.createdAt }
    
    fun getStats(): WhitelistStats {
        val now = System.currentTimeMillis()
        val activeEntries = entries.values.count { !isExpired(it) }
        val expiredEntries = entries.size - activeEntries
        
        return WhitelistStats(
            totalEntries = entries.size,
            activeEntries = activeEntries,
            expiredEntries = expiredEntries,
            systemEntries = entries.values.count { it.source == WhitelistSource.SYSTEM },
            userEntries = entries.values.count { it.source == WhitelistSource.USER },
            autoLearnedEntries = entries.values.count { it.source == WhitelistSource.AUTO_LEARNED },
            totalHits = entries.values.sumOf { it.hitCount }
        )
    }
    
    data class WhitelistStats(
        val totalEntries: Int,
        val activeEntries: Int,
        val expiredEntries: Int,
        val systemEntries: Int,
        val userEntries: Int,
        val autoLearnedEntries: Int,
        val totalHits: Int
    )
}
