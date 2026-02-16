package com.clearbrowser.config

import android.content.Context
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import java.io.InputStreamReader

data class SecurityConfig(
    @SerializedName("adBlocker") val adBlocker: AdBlockerConfig = AdBlockerConfig(),
    @SerializedName("trackingBlocker") val trackingBlocker: TrackingBlockerConfig = TrackingBlockerConfig(),
    @SerializedName("maliciousDetector") val maliciousDetector: MaliciousDetectorConfig = MaliciousDetectorConfig(),
    @SerializedName("pageLoad") val pageLoad: PageLoadConfig = PageLoadConfig(),
    @SerializedName("domainSpecific") val domainSpecific: Map<String, DomainConfig> = emptyMap()
)

data class AdBlockerConfig(
    @SerializedName("globalAdPatterns") val globalAdPatterns: List<String> = emptyList(),
    @SerializedName("adKeywords") val adKeywords: List<String> = emptyList(),
    @SerializedName("whitelistKeywords") val whitelistKeywords: List<String> = emptyList()
)

data class TrackingBlockerConfig(
    @SerializedName("analyticsDomains") val analyticsDomains: List<String> = emptyList(),
    @SerializedName("socialTrackers") val socialTrackers: List<String> = emptyList(),
    @SerializedName("advertisingDomains") val advertisingDomains: List<String> = emptyList()
)

data class MaliciousDetectorConfig(
    @SerializedName("suspiciousPatterns") val suspiciousPatterns: List<String> = emptyList(),
    @SerializedName("suspiciousPorts") val suspiciousPorts: List<Int> = emptyList()
)

data class PageLoadConfig(
    @SerializedName("defaultTimeout") val defaultTimeout: Long = 30000L,
    @SerializedName("internationalTimeout") val internationalTimeout: Long = 60000L,
    @SerializedName("maxRetryCount") val maxRetryCount: Int = 3,
    @SerializedName("retryDelay") val retryDelay: Long = 1000L
)

data class DomainConfig(
    @SerializedName("adPatterns") val adPatterns: List<String> = emptyList(),
    @SerializedName("trackerPatterns") val trackerPatterns: List<String> = emptyList(),
    @SerializedName("whitelistPatterns") val whitelistPatterns: List<String> = emptyList()
)

object ConfigLoader {
    
    private const val CONFIG_FILE = "config/security_config.json"
    
    @Volatile
    private var config: SecurityConfig? = null
    
    private val gson = Gson()
    
    fun loadConfig(context: Context): SecurityConfig {
        return config ?: synchronized(this) {
            config ?: loadConfigFromAssets(context).also { config = it }
        }
    }
    
    private fun loadConfigFromAssets(context: Context): SecurityConfig {
        return try {
            val inputStream = context.assets.open(CONFIG_FILE)
            val reader = InputStreamReader(inputStream)
            val loadedConfig = gson.fromJson(reader, SecurityConfig::class.java)
            reader.close()
            inputStream.close()
            
            DebugLog.d(LogTags.APP) { 
                "Security config loaded: ${loadedConfig.adBlocker.globalAdPatterns.size} ad patterns, " +
                "${loadedConfig.trackingBlocker.analyticsDomains.size} analytics domains"
            }
            
            loadedConfig
        } catch (e: Exception) {
            DebugLog.e(LogTags.APP, "Failed to load security config, using defaults", e)
            SecurityConfig()
        }
    }
    
    fun getAdBlockerConfig(context: Context): AdBlockerConfig {
        return loadConfig(context).adBlocker
    }
    
    fun getTrackingBlockerConfig(context: Context): TrackingBlockerConfig {
        return loadConfig(context).trackingBlocker
    }
    
    fun getMaliciousDetectorConfig(context: Context): MaliciousDetectorConfig {
        return loadConfig(context).maliciousDetector
    }
    
    fun getPageLoadConfig(context: Context): PageLoadConfig {
        return loadConfig(context).pageLoad
    }
    
    fun getDomainConfig(context: Context, domain: String): DomainConfig? {
        return loadConfig(context).domainSpecific[domain]
    }
    
    fun reloadConfig(context: Context): SecurityConfig {
        config = null
        return loadConfig(context)
    }
}
