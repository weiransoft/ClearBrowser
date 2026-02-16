package com.clearbrowser.util

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale
import java.util.regex.Pattern

object UrlUtils {

    private const val HTTP_PREFIX = "http://"
    private const val HTTPS_PREFIX = "https://"
    private const val WWW_PREFIX = "www."
    
    private val DOMAIN_PATTERN = Pattern.compile(
        "^(?:https?://)?(?:www\\.)?([^/]+)",
        Pattern.CASE_INSENSITIVE
    )
    
    private val IP_PATTERN = Pattern.compile(
        "^((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$"
    )

    fun extractDomain(url: String?): String? {
        if (url.isNullOrBlank()) return null
        
        return try {
            val uri = URI(url)
            var host = uri.host ?: uri.authority
            
            if (host.isNullOrBlank()) {
                val matcher = DOMAIN_PATTERN.matcher(url)
                if (matcher.find()) {
                    host = matcher.group(1)
                }
            }
            
            host?.lowercase(Locale.getDefault())?.removePrefix(WWW_PREFIX)
        } catch (e: Exception) {
            DebugLog.w(LogTags.NETWORK) { "Failed to extract domain from: $url" }
            null
        }
    }

    fun extractRootDomain(url: String?): String? {
        val domain = extractDomain(url) ?: return null
        
        val parts = domain.split(".")
        return when {
            parts.size >= 2 -> {
                val lastTwo = parts.takeLast(2).joinToString(".")
                if (isKnownTld(parts)) {
                    parts.takeLast(3).joinToString(".")
                } else {
                    lastTwo
                }
            }
            else -> domain
        }
    }

    private fun isKnownTld(parts: List<String>): Boolean {
        val doubleTlds = setOf("co.uk", "com.cn", "net.cn", "org.cn", "ac.uk", "gov.uk", "co.jp", "ne.jp", "or.jp")
        if (parts.size >= 3) {
            val lastTwo = "${parts[parts.size - 2]}.${parts[parts.size - 1]}"
            return lastTwo in doubleTlds
        }
        return false
    }

    fun hashUrl(url: String): String {
        return try {
            val md = MessageDigest.getInstance("SHA-256")
            val bytes = md.digest(url.toByteArray(Charsets.UTF_8))
            bytes.joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            url.hashCode().toString()
        }
    }

    fun hashUrlShort(url: String): String {
        return hashUrl(url).take(16)
    }

    fun isSameDomain(url1: String?, url2: String?): Boolean {
        if (url1.isNullOrBlank() || url2.isNullOrBlank()) return false
        
        val domain1 = extractDomain(url1) ?: return false
        val domain2 = extractDomain(url2) ?: return false
        
        return domain1 == domain2
    }

    fun isSameRootDomain(url1: String?, url2: String?): Boolean {
        if (url1.isNullOrBlank() || url2.isNullOrBlank()) return false
        
        val domain1 = extractRootDomain(url1) ?: return false
        val domain2 = extractRootDomain(url2) ?: return false
        
        return domain1 == domain2
    }

    fun isSubdomainOf(subdomainUrl: String?, parentUrl: String?): Boolean {
        if (subdomainUrl.isNullOrBlank() || parentUrl.isNullOrBlank()) return false
        
        val subDomain = extractDomain(subdomainUrl) ?: return false
        val parentDomain = extractDomain(parentUrl) ?: return false
        
        return subDomain == parentDomain || subDomain.endsWith(".$parentDomain")
    }

    fun normalizeUrl(url: String): String {
        var normalized = url.trim()
        
        if (!normalized.startsWith(HTTP_PREFIX) && !normalized.startsWith(HTTPS_PREFIX)) {
            normalized = "$HTTPS_PREFIX$normalized"
        }
        
        normalized = normalized.trimEnd('/')
        
        return normalized.lowercase(Locale.getDefault())
    }

    fun isHttpUrl(url: String?): Boolean {
        return url?.lowercase()?.startsWith(HTTP_PREFIX) == true
    }

    fun isHttpsUrl(url: String?): Boolean {
        return url?.lowercase()?.startsWith(HTTPS_PREFIX) == true
    }

    fun isIpAddress(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        return IP_PATTERN.matcher(host).matches()
    }

    fun isLocalUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        
        val lower = url.lowercase()
        return lower.startsWith("file://") ||
               lower.startsWith("content://") ||
               lower.startsWith("about:") ||
               lower.contains("localhost") ||
               lower.contains("127.0.0.1") ||
               lower.contains("0.0.0.0") ||
               lower.contains("::1")
    }

    fun isDataUrl(url: String?): Boolean {
        return url?.lowercase()?.startsWith("data:") == true
    }

    fun isJavascriptUrl(url: String?): Boolean {
        return url?.lowercase()?.startsWith("javascript:") == true
    }

    fun getUrlPath(url: String?): String {
        if (url.isNullOrBlank()) return "/"
        
        return try {
            val uri = URI(url)
            uri.path ?: "/"
        } catch (e: Exception) {
            "/"
        }
    }

    fun getUrlQuery(url: String?): Map<String, String> {
        if (url.isNullOrBlank()) return emptyMap()
        
        return try {
            val uri = URI(url)
            val query = uri.query ?: return emptyMap()
            
            query.split("&")
                .mapNotNull { param ->
                    val parts = param.split("=", limit = 2)
                    if (parts.size == 2) {
                        parts[0] to URLDecoder.decode(parts[1], "UTF-8")
                    } else if (parts.size == 1 && parts[0].isNotEmpty()) {
                        parts[0] to ""
                    } else {
                        null
                    }
                }
                .toMap()
        } catch (e: Exception) {
            emptyMap()
        }
    }

    fun buildUrl(baseUrl: String, params: Map<String, String>): String {
        if (params.isEmpty()) return baseUrl
        
        val separator = if (baseUrl.contains("?")) "&" else "?"
        val queryString = params.entries
            .joinToString("&") { (key, value) ->
                "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
            }
        
        return "$baseUrl$separator$queryString"
    }

    fun isInternationalDomain(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        
        val domain = extractDomain(url) ?: return false
        
        val internationalTlds = setOf(
            "com", "org", "net", "io", "co", "ai", "dev", "app", "tech",
            "github.com", "gitlab.com", "bitbucket.org",
            "google.com", "googleapis.com", "gstatic.com",
            "facebook.com", "twitter.com", "instagram.com",
            "youtube.com", "youtu.be", "vimeo.com",
            "amazon.com", "cloudfront.net", "akamai.net",
            "microsoft.com", "azure.com", "office.com"
        )
        
        val rootDomain = extractRootDomain(url) ?: return false
        
        return internationalTlds.any { domain.endsWith(it) || rootDomain == it }
    }

    fun getTld(url: String?): String? {
        val domain = extractDomain(url) ?: return null
        val parts = domain.split(".")
        return if (parts.isNotEmpty()) parts.last() else null
    }

    fun isChineseDomain(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        
        val domain = extractDomain(url) ?: return false
        
        val chineseTlds = setOf("cn", "com.cn", "net.cn", "org.cn", "gov.cn", "edu.cn")
        val chineseDomains = setOf(
            "baidu.com", "taobao.com", "jd.com", "tmall.com", "alipay.com",
            "weibo.com", "zhihu.com", "bilibili.com", "douyin.com",
            "qq.com", "163.com", "126.com", "sina.com.cn", "sohu.com",
            "ctrip.com", "qunar.com", "meituan.com", "ele.me",
            "pinduoduo.com", "xiaohongshu.com", "eastmoney.com"
        )
        
        return chineseTlds.any { domain.endsWith(it) } ||
               chineseDomains.any { domain == it || domain.endsWith(".$it") }
    }

    fun classifyUrl(url: String?): UrlClassification {
        if (url.isNullOrBlank()) return UrlClassification.UNKNOWN
        
        val lower = url.lowercase()
        
        if (isLocalUrl(url)) return UrlClassification.LOCAL
        if (isJavascriptUrl(url)) return UrlClassification.SCRIPT
        if (isDataUrl(url)) return UrlClassification.DATA
        
        val domain = extractDomain(url) ?: return UrlClassification.UNKNOWN
        
        return when {
            lower.contains("/ad") || lower.contains("/ads") || 
            lower.contains("/adv") || lower.contains("/banner") ||
            lower.contains("doubleclick") || lower.contains("googlesyndication") -> UrlClassification.AD
            
            lower.contains("analytics") || lower.contains("tracking") ||
            lower.contains("pixel") || lower.contains("beacon") -> UrlClassification.TRACKER
            
            lower.contains("api/") || lower.contains("/api") -> UrlClassification.API
            
            lower.contains(".js") || lower.contains("script") -> UrlClassification.SCRIPT_RESOURCE
            lower.contains(".css") || lower.contains("style") -> UrlClassification.STYLE
            lower.contains(".png") || lower.contains(".jpg") || lower.contains(".gif") || 
            lower.contains(".webp") || lower.contains("image") -> UrlClassification.IMAGE
            lower.contains(".mp4") || lower.contains(".webm") || lower.contains("video") -> UrlClassification.VIDEO
            lower.contains(".woff") || lower.contains(".ttf") || lower.contains("font") -> UrlClassification.FONT
            
            else -> UrlClassification.CONTENT
        }
    }

    enum class UrlClassification {
        LOCAL, SCRIPT, DATA, AD, TRACKER, API, 
        SCRIPT_RESOURCE, STYLE, IMAGE, VIDEO, FONT, 
        CONTENT, UNKNOWN
    }
}
