package com.clearbrowser.security.config

import android.content.Context
import com.clearbrowser.data.database.AppDatabase
import com.clearbrowser.data.database.entity.ConfigEntryEntity
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ConfigRepository(private val context: Context) {
    
    private val configDao by lazy { AppDatabase.getInstance(context).configDao() }
    
    suspend fun getString(key: String, defaultValue: String = ""): String {
        return withContext(Dispatchers.IO) {
            configDao.getConfigValue(key) ?: defaultValue
        }
    }
    
    suspend fun getStringSet(key: String, defaultValue: Set<String> = emptySet()): Set<String> {
        return withContext(Dispatchers.IO) {
            val value = configDao.getConfigValue(key) ?: return@withContext defaultValue
            if (value.isEmpty()) defaultValue else value.split("|||").toSet()
        }
    }
    
    suspend fun getInt(key: String, defaultValue: Int = 0): Int {
        return withContext(Dispatchers.IO) {
            val value = configDao.getConfigValue(key) ?: return@withContext defaultValue
            value.toIntOrNull() ?: defaultValue
        }
    }
    
    suspend fun getLong(key: String, defaultValue: Long = 0L): Long {
        return withContext(Dispatchers.IO) {
            val value = configDao.getConfigValue(key) ?: return@withContext defaultValue
            value.toLongOrNull() ?: defaultValue
        }
    }
    
    suspend fun getDouble(key: String, defaultValue: Double = 0.0): Double {
        return withContext(Dispatchers.IO) {
            val value = configDao.getConfigValue(key) ?: return@withContext defaultValue
            value.toDoubleOrNull() ?: defaultValue
        }
    }
    
    suspend fun getBoolean(key: String, defaultValue: Boolean = false): Boolean {
        return withContext(Dispatchers.IO) {
            val value = configDao.getConfigValue(key) ?: return@withContext defaultValue
            value == "true"
        }
    }
    
    suspend fun getIntSet(key: String, defaultValue: Set<Int> = emptySet()): Set<Int> {
        return withContext(Dispatchers.IO) {
            val value = configDao.getConfigValue(key) ?: return@withContext defaultValue
            if (value.isEmpty()) defaultValue else value.split("|||").mapNotNull { it.toIntOrNull() }.toSet()
        }
    }
    
    suspend fun putString(key: String, value: String, category: String, description: String? = null) {
        withContext(Dispatchers.IO) {
            configDao.insert(ConfigEntryEntity(
                configKey = key,
                configValue = value,
                configType = ConfigEntryEntity.TYPE_STRING,
                category = category,
                description = description
            ))
        }
    }
    
    suspend fun putStringSet(key: String, value: Set<String>, category: String, description: String? = null) {
        withContext(Dispatchers.IO) {
            configDao.insert(ConfigEntryEntity(
                configKey = key,
                configValue = value.joinToString("|||"),
                configType = ConfigEntryEntity.TYPE_STRING_SET,
                category = category,
                description = description
            ))
        }
    }
    
    suspend fun putInt(key: String, value: Int, category: String, description: String? = null) {
        withContext(Dispatchers.IO) {
            configDao.insert(ConfigEntryEntity(
                configKey = key,
                configValue = value.toString(),
                configType = ConfigEntryEntity.TYPE_INT,
                category = category,
                description = description
            ))
        }
    }
    
    suspend fun putLong(key: String, value: Long, category: String, description: String? = null) {
        withContext(Dispatchers.IO) {
            configDao.insert(ConfigEntryEntity(
                configKey = key,
                configValue = value.toString(),
                configType = ConfigEntryEntity.TYPE_LONG,
                category = category,
                description = description
            ))
        }
    }
    
    suspend fun putDouble(key: String, value: Double, category: String, description: String? = null) {
        withContext(Dispatchers.IO) {
            configDao.insert(ConfigEntryEntity(
                configKey = key,
                configValue = value.toString(),
                configType = ConfigEntryEntity.TYPE_DOUBLE,
                category = category,
                description = description
            ))
        }
    }
    
    suspend fun putBoolean(key: String, value: Boolean, category: String, description: String? = null) {
        withContext(Dispatchers.IO) {
            configDao.insert(ConfigEntryEntity(
                configKey = key,
                configValue = if (value) "true" else "false",
                configType = ConfigEntryEntity.TYPE_BOOLEAN,
                category = category,
                description = description
            ))
        }
    }
    
    suspend fun putIntSet(key: String, value: Set<Int>, category: String, description: String? = null) {
        withContext(Dispatchers.IO) {
            configDao.insert(ConfigEntryEntity(
                configKey = key,
                configValue = value.joinToString("|||"),
                configType = ConfigEntryEntity.TYPE_INT_SET,
                category = category,
                description = description
            ))
        }
    }
    
    suspend fun isInitialized(): Boolean {
        return withContext(Dispatchers.IO) {
            configDao.getCount() > 0
        }
    }
    
    suspend fun initializeDefaults() {
        withContext(Dispatchers.IO) {
            if (configDao.getCount() > 0) {
                DebugLog.d(LogTags.AD_BLOCKER) { "Config already initialized" }
                return@withContext
            }
            
            DebugLog.d(LogTags.AD_BLOCKER) { "Initializing default config values" }
            
            val defaults = mutableListOf<ConfigEntryEntity>()
            
            defaults.addAll(getKeywordDefaults())
            defaults.addAll(getWhitelistDefaults())
            defaults.addAll(getPatternDefaults())
            defaults.addAll(getThresholdDefaults())
            defaults.addAll(getPenaltyDefaults())
            defaults.addAll(getResourceDefaults())
            defaults.addAll(getJsDetectionDefaults())
            defaults.addAll(getImageDetectionDefaults())
            defaults.addAll(getBehaviorDetectionDefaults())
            
            configDao.insertAll(defaults)
            DebugLog.d(LogTags.AD_BLOCKER) { "Initialized ${defaults.size} config entries" }
        }
    }
    
    private fun getKeywordDefaults(): List<ConfigEntryEntity> {
        val category = ConfigEntryEntity.CATEGORY_KEYWORDS
        return listOf(
            createStringSetEntry("keywords.adKeywords", setOf(
                "doubleclick", "googlesyndication", "googletag", "adsense",
                "pagead", "adserv", "adclick", "adview", "adtrack",
                "bannerad", "popupad", "popunder", "affiliate",
                "sponsor", "promo-box", "ad-container"
            ), category, "广告关键词"),
            createStringSetEntry("keywords.adPathPatterns", setOf(
                "/ad/", "/ads/", "/adv/", "/banner/", "/popup/", "/popunder/",
                "/advert/", "/advertising/", "/adserver/", "/addelivery/"
            ), category, "广告路径模式"),
            createStringSetEntry("keywords.safePatterns", setOf(
                "/admin", "/address", "/adapt", "/add/", "/adjust",
                "/advanced", "/advice", "/advisor", "/advent", "/adventure",
                "/advocate", "/advantage", "/adjacent", "/adjustment"
            ), category, "安全路径模式"),
            createStringSetEntry("keywords.trackerKeywords", setOf(
                "analytics", "tracking", "pixel", "beacon", "tongji", "cnzz",
                "stat.", "counter", "telemetry", "mixpanel", "amplitude"
            ), category, "追踪器关键词"),
            createStringSetEntry("keywords.maliciousKeywords", setOf(
                "malware", "phishing", "scam", "fraud", "hack", "crack", "warez",
                "pirate", "keygen", "serial", "patch", "activat"
            ), category, "恶意关键词")
        )
    }
    
    private fun getWhitelistDefaults(): List<ConfigEntryEntity> {
        val category = ConfigEntryEntity.CATEGORY_WHITELIST
        return listOf(
            createStringSetEntry("whitelist.imageDomains", setOf(
                "ts1.tc.mm.bing.net", "ts2.tc.mm.bing.net", "ts3.tc.mm.bing.net", "ts4.tc.mm.bing.net",
                "th.bing.net", "r.bing.com", "cn.bing.com", "www.bing.com",
                "images.unsplash.com", "cdn.pixabay.com", "live.staticflickr.com",
                "i.imgur.com", "i.redd.it", "preview.redd.it",
                "pbs.twimg.com", "media.licdn.com", "twimg.com",
                "lh3.googleusercontent.com", "lh4.googleusercontent.com",
                "lh5.googleusercontent.com", "lh6.googleusercontent.com",
                "avatars.githubusercontent.com", "user-images.githubusercontent.com",
                "githubassets.com", "githubusercontent.com",
                "cdn.cloudflare.com", "images.ctfassets.net",
                "m.media-amazon.com", "images-na.ssl-images-amazon.com",
                "alicdn.com", "taobaocdn.com", "tmall.com"
            ), category, "图片域名白名单"),
            createStringSetEntry("whitelist.trustedDomains", setOf(
                "google.com", "googleapis.com", "googleusercontent.com", "gstatic.com",
                "facebook.com", "fbcdn.net", "twitter.com", "twimg.com",
                "microsoft.com", "msn.com", "live.com", "office.com", "bing.com",
                "apple.com", "icloud.com", "amazon.com", "amazonaws.com",
                "cloudflare.com", "cloudfront.net", "akamai.net",
                "baidu.com", "qq.com", "taobao.com", "tmall.com",
                "jd.com", "weibo.com", "zhihu.com", "csdn.net", "juejin.cn",
                "github.com", "githubusercontent.com", "githubassets.com",
                "sina.com.cn", "sohu.com", "163.com", "126.com",
                "bilibili.com", "douyin.com", "xiaohongshu.com"
            ), category, "可信域名"),
            createStringSetEntry("whitelist.cdnPatterns", setOf(
                ".cdn.", ".static.", ".assets.", "-cdn-", "-static-",
                "cdn.jsdelivr.net", "unpkg.com", "cdnjs.cloudflare.com"
            ), category, "CDN模式"),
            createStringSetEntry("whitelist.contentPatterns", setOf(
                "/article/", "/content/", "/post/", "/news/", "/story/",
                "/blog/", "/entry/", "/chapter/", "/novel/", "/text/",
                "/main/", "/body/", "/page/", "/view/", "/detail/"
            ), category, "内容路径模式"),
            createStringSetEntry("whitelist.normalLinkPatterns", setOf(
                "/search", "/results", "/click", "/go", "/link", "/url",
                "/redirect", "/jump", "/goto", "/ref", "/referral",
                "/a/", "/out/", "/external/", "/visit/"
            ), category, "正常链接模式"),
            createStringSetEntry("whitelist.searchEngines", setOf(
                "bing.com", "google.com", "google.com.hk", "baidu.com",
                "sogou.com", "so.com", "yandex.com", "duckduckgo.com",
                "search.yahoo.com", "yahoo.com"
            ), category, "搜索引擎")
        )
    }
    
    private fun getPatternDefaults(): List<ConfigEntryEntity> {
        val category = ConfigEntryEntity.CATEGORY_PATTERNS
        return listOf(
            createIntSetEntry("patterns.suspiciousPorts", setOf(8007, 8008, 8888, 9000, 9999), category, "可疑端口"),
            createStringSetEntry("patterns.suspiciousTlds", setOf(
                ".xyz", ".top", ".club", ".win", ".loan", ".click", ".link", ".work",
                ".tk", ".ml", ".ga", ".cf", ".gq", ".pw"
            ), category, "可疑顶级域名"),
            createStringSetEntry("patterns.redirectKeywords", setOf(
                "redirect=", "goto=", "forward=", "jump=", "redir=", "url=",
                "target=", "dest=", "nexturl=", "return=", "continue="
            ), category, "重定向关键词"),
            createStringSetEntry("patterns.suspiciousJsPatterns", setOf(
                "/cc/", "/adserver", "/adscript", "/adjs", "/adv.",
                "advertising", "adservice", "advertising.js", "ads.js"
            ), category, "可疑JS模式"),
            createBooleanEntry("patterns.punycodeDetection", true, category, "Punycode检测"),
            createIntEntry("patterns.hexSubdomainMinLength", 12, category, "十六进制子域名最小长度"),
            createIntEntry("patterns.suspiciousPathMinLength", 24, category, "可疑路径最小长度")
        )
    }
    
    private fun getThresholdDefaults(): List<ConfigEntryEntity> {
        val category = ConfigEntryEntity.CATEGORY_THRESHOLDS
        return listOf(
            createIntEntry("thresholds.blockRiskScore", 70, category, "拦截风险分数阈值"),
            createIntEntry("thresholds.warnRiskScore", 40, category, "警告风险分数阈值"),
            createDoubleEntry("thresholds.adConfidence", 0.75, category, "广告置信度阈值"),
            createIntEntry("thresholds.suspiciousPatternCount", 3, category, "可疑模式数量阈值"),
            createIntEntry("thresholds.maxUrlLength", 200, category, "最大URL长度"),
            createIntEntry("thresholds.maxQueryLength", 100, category, "最大查询字符串长度")
        )
    }
    
    private fun getPenaltyDefaults(): List<ConfigEntryEntity> {
        val category = ConfigEntryEntity.CATEGORY_PENALTIES
        return listOf(
            createDoubleEntry("penalties.sameDomain", 0.3, category, "同域名惩罚"),
            createDoubleEntry("penalties.sameRootDomain", 0.2, category, "同根域名惩罚"),
            createDoubleEntry("penalties.contentKeyword", 0.2, category, "内容关键词惩罚"),
            createDoubleEntry("penalties.jsCssSameDomain", 0.4, category, "JS/CSS同域名惩罚"),
            createDoubleEntry("penalties.imageFile", 0.2, category, "图片文件惩罚"),
            createDoubleEntry("penalties.trustedDomain", 0.5, category, "可信域名惩罚"),
            createDoubleEntry("penalties.cdnResource", 0.3, category, "CDN资源惩罚")
        )
    }
    
    private fun getResourceDefaults(): List<ConfigEntryEntity> {
        val category = ConfigEntryEntity.CATEGORY_RESOURCES
        return listOf(
            createStringSetEntry("resources.criticalExtensions", setOf(
                ".css", ".js", ".woff", ".woff2", ".ttf", ".eot", ".otf",
                ".json", ".xml", ".svg", ".webp", ".avif"
            ), category, "关键资源扩展名"),
            createStringSetEntry("resources.imageExtensions", setOf(
                ".jpg", ".jpeg", ".png", ".gif", ".webp", ".avif", ".svg", ".ico", ".bmp"
            ), category, "图片扩展名"),
            createStringSetEntry("resources.mediaExtensions", setOf(
                ".mp4", ".webm", ".mp3", ".wav", ".ogg", ".m4a", ".flac"
            ), category, "媒体扩展名"),
            createStringSetEntry("resources.documentExtensions", setOf(
                ".pdf", ".doc", ".docx", ".xls", ".xlsx", ".ppt", ".pptx"
            ), category, "文档扩展名")
        )
    }
    
    private fun getJsDetectionDefaults(): List<ConfigEntryEntity> {
        val category = ConfigEntryEntity.CATEGORY_JS_DETECTION
        return listOf(
            createStringSetEntry("jsDetection.adJsKeywords", setOf(
                "/ad", "/ads", "/adv", "/banner", "/popup",
                "doubleclick", "googlesyndication", "googleadservices",
                "facebook.com/tr", "analytics.js", "ga.js", "gtag"
            ), category, "广告JS关键词"),
            createStringSetEntry("jsDetection.suspiciousJsKeywords", setOf(
                "/cc/", "/adserver", "/adscript", "/adjs", "/adv.",
                "advertising", "adservice"
            ), category, "可疑JS关键词"),
            createStringSetEntry("jsDetection.suspiciousJsTlds", setOf(
                ".xyz/", ".top/", ".club/", ".win/", ".click/"
            ), category, "可疑JS顶级域名"),
            createBooleanEntry("jsDetection.enablePunycodeDetection", true, category, "启用Punycode检测")
        )
    }
    
    private fun getImageDetectionDefaults(): List<ConfigEntryEntity> {
        val category = ConfigEntryEntity.CATEGORY_IMAGE_DETECTION
        return listOf(
            createStringSetEntry("imageDetection.safeImageKeywords", setOf(
                "logo", "icon", "avatar", "favicon", "header", "footer",
                "nav", "thumb", "cover", "background", "qrcode"
            ), category, "安全图片关键词"),
            createStringSetEntry("imageDetection.adImageKeywords", setOf(
                "/ad/", "/ads/", "/adv/", "/banner/", "/popup/",
                "doubleclick", "googlesyndication", "googleadservices",
                "adserver", "advertising", "affiliate", "promo", "sponsor",
                "tracking", "pixel.", "beacon", "counter", "stats.", "analytics."
            ), category, "广告图片关键词"),
            createStringSetEntry("imageDetection.trustedImageDomains", setOf(
                "bing.com", "bing.net", "microsoft.com", "th.bing.net", "r.bing.com"
            ), category, "可信图片域名"),
            createStringSetEntry("imageDetection.safeImageExceptions", setOf(
                "adbanner", "ad-logo", "ad_icon"
            ), category, "安全图片例外")
        )
    }
    
    private fun getBehaviorDetectionDefaults(): List<ConfigEntryEntity> {
        val category = ConfigEntryEntity.CATEGORY_BEHAVIOR_DETECTION
        return listOf(
            createDoubleEntry("behaviorDetection.minOpacityThreshold", 0.15, category, "最小透明度阈值"),
            createIntEntry("behaviorDetection.minZindexForOverlay", 5, category, "覆盖层最小z-index"),
            createIntEntry("behaviorDetection.maxZindexForLegitimate", 9990, category, "合法元素最大z-index"),
            createIntEntry("behaviorDetection.maxBatchCount", 15, category, "最大批量创建数量"),
            createIntEntry("behaviorDetection.rapidNavThreshold", 500, category, "快速导航阈值(ms)"),
            createIntSetEntry("behaviorDetection.suspiciousPorts", setOf(8007, 8008, 8080, 8888, 2087, 2082, 2083, 2086, 2081, 2088), category, "可疑端口"),
            createStringSetEntry("behaviorDetection.suspiciousTlds", setOf(
                ".xyz", ".top", ".club", ".win", ".loan", ".click", ".link", ".work", ".tk", ".ml"
            ), category, "可疑顶级域名"),
            createStringSetEntry("behaviorDetection.whitelistTags", setOf(
                "a", "button", "input", "select", "textarea", "label",
                "li", "span", "div", "section", "article", "nav",
                "header", "footer", "main", "aside", "h1", "h2", "h3",
                "p", "img", "figure", "figcaption", "ul", "ol", "dl"
            ), category, "白名单标签"),
            createStringSetEntry("behaviorDetection.whitelistPatterns", setOf(
                "nav", "menu", "header", "footer", "sidebar",
                "content", "main", "article", "post", "entry",
                "button", "btn", "link", "item", "list", "card",
                "search", "form", "input", "result", "title",
                "bing", "google", "baidu", "search"
            ), category, "白名单模式"),
            createDoubleEntry("behaviorDetection.minOpacityForLegitimate", 0.9, category, "合法元素最小透明度")
        )
    }
    
    private fun createStringSetEntry(key: String, value: Set<String>, category: String, description: String): ConfigEntryEntity {
        return ConfigEntryEntity(
            configKey = key,
            configValue = value.joinToString("|||"),
            configType = ConfigEntryEntity.TYPE_STRING_SET,
            category = category,
            description = description
        )
    }
    
    private fun createIntSetEntry(key: String, value: Set<Int>, category: String, description: String): ConfigEntryEntity {
        return ConfigEntryEntity(
            configKey = key,
            configValue = value.joinToString("|||"),
            configType = ConfigEntryEntity.TYPE_INT_SET,
            category = category,
            description = description
        )
    }
    
    private fun createIntEntry(key: String, value: Int, category: String, description: String): ConfigEntryEntity {
        return ConfigEntryEntity(
            configKey = key,
            configValue = value.toString(),
            configType = ConfigEntryEntity.TYPE_INT,
            category = category,
            description = description
        )
    }
    
    private fun createDoubleEntry(key: String, value: Double, category: String, description: String): ConfigEntryEntity {
        return ConfigEntryEntity(
            configKey = key,
            configValue = value.toString(),
            configType = ConfigEntryEntity.TYPE_DOUBLE,
            category = category,
            description = description
        )
    }
    
    private fun createBooleanEntry(key: String, value: Boolean, category: String, description: String): ConfigEntryEntity {
        return ConfigEntryEntity(
            configKey = key,
            configValue = if (value) "true" else "false",
            configType = ConfigEntryEntity.TYPE_BOOLEAN,
            category = category,
            description = description
        )
    }
    
    companion object {
        @Volatile
        private var instance: ConfigRepository? = null
        
        fun getInstance(context: Context): ConfigRepository {
            return instance ?: synchronized(this) {
                instance ?: ConfigRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
