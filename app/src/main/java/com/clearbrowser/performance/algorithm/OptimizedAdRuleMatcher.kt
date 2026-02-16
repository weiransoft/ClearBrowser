package com.clearbrowser.performance.algorithm

import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Matcher
import java.util.regex.Pattern

class OptimizedAdRuleMatcher {
    
    private val exactRules = ConcurrentHashMap<String, Boolean>()
    private val domainRules = DomainTrie<Boolean>()
    private val keywordMatcher = AhoCorasick<String>()
    private val regexRules = ConcurrentHashMap<String, CompiledRegex>()
    
    private val domainPatterns = ConcurrentHashMap<String, Pattern>()
    
    data class CompiledRegex(
        val pattern: Pattern,
        val matcherCache: ThreadLocal<Matcher>
    )
    
    fun addExactRule(pattern: String) {
        exactRules[pattern.lowercase()] = true
    }
    
    fun addDomainRule(domain: String) {
        val cleanDomain = domain
            .replace("^", "")
            .replace("*", "")
            .lowercase()
        
        if (cleanDomain.isNotEmpty()) {
            domainRules.insert(cleanDomain, true)
        }
    }
    
    fun addKeywordRule(keyword: String) {
        val cleanKeyword = keyword.lowercase().trim()
        if (cleanKeyword.length >= 3) {
            keywordMatcher.addPattern(cleanKeyword, cleanKeyword)
        }
    }
    
    fun addRegexRule(pattern: String, regex: Pattern) {
        regexRules[pattern] = CompiledRegex(
            pattern = regex,
            matcherCache = ThreadLocal.withInitial { regex.matcher("") }
        )
    }
    
    fun build() {
        keywordMatcher.build()
    }
    
    fun shouldBlock(url: String): Boolean {
        val urlLower = url.lowercase()
        
        if (checkExactMatch(urlLower)) return true
        
        if (checkDomainMatch(urlLower)) return true
        
        if (checkKeywordMatch(urlLower)) return true
        
        if (checkRegexMatch(url)) return true
        
        return false
    }
    
    private fun checkExactMatch(urlLower: String): Boolean {
        for (pattern in exactRules.keys) {
            if (urlLower.contains(pattern)) {
                return true
            }
        }
        return false
    }
    
    private fun checkDomainMatch(urlLower: String): Boolean {
        val host = extractHost(urlLower) ?: return false
        return domainRules.matchesAny(host)
    }
    
    private fun checkKeywordMatch(urlLower: String): Boolean {
        return keywordMatcher.containsAny(urlLower)
    }
    
    private fun checkRegexMatch(url: String): Boolean {
        for ((_, compiled) in regexRules) {
            try {
                val matcher = compiled.matcherCache.get()
                matcher.reset(url)
                if (matcher.matches()) {
                    return true
                }
            } catch (e: Exception) {
                // Ignore regex errors
            }
        }
        return false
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
        }.lowercase()
    }
    
    fun clear() {
        exactRules.clear()
        domainRules.clear()
        keywordMatcher.clear()
        regexRules.clear()
        domainPatterns.clear()
    }
    
    fun size(): Int {
        return exactRules.size + domainRules.size() + keywordMatcher.size() + regexRules.size
    }
    
    fun getStats(): Map<String, Int> {
        return mapOf(
            "exactRules" to exactRules.size,
            "domainRules" to domainRules.size(),
            "keywordRules" to keywordMatcher.size(),
            "regexRules" to regexRules.size
        )
    }
}
