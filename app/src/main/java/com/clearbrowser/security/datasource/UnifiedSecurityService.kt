package com.clearbrowser.security.datasource

import android.content.Context
import com.clearbrowser.security.config.ApiKeyManager
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UnifiedSecurityService(
    private val context: Context
) {
    
    private val safeBrowsingService by lazy { SafeBrowsingService.getInstance(context) }
    private val domesticSecurityService by lazy { DomesticSecurityService.getInstance(context) }
    private val localRuleService by lazy { LocalRuleService.getInstance(context) }
    private val apiKeyManager by lazy { ApiKeyManager.getInstance(context) }
    
    data class UnifiedCheckResult(
        val url: String,
        val isSafe: Boolean,
        val riskLevel: Int,
        val riskDescription: String,
        val threats: List<String>,
        val sources: List<String>,
        val shouldBlock: Boolean
    )
    
    data class ApiConfig(
        val googleSafeBrowsingKey: String? = null,
        val threatBookKey: String? = null,
        val key360: String? = null,
        val preferDomestic: Boolean = true,
        val useLocalFallback: Boolean = true,
        val skipApiKeyServices: Boolean = true
    ) {
        companion object {
            fun fromManager(manager: ApiKeyManager): ApiConfig {
                return ApiConfig(
                    threatBookKey = if (false) manager.getApiKey(ApiKeyManager.SERVICE_THREATBOOK) else null,
                    key360 = if (false) manager.getApiKey(ApiKeyManager.SERVICE_360) else null,
                    googleSafeBrowsingKey = if (false) manager.getApiKey(ApiKeyManager.SERVICE_GOOGLE) else null,
                    preferDomestic = true,
                    useLocalFallback = true,
                    skipApiKeyServices = true
                )
            }
        }
    }
    
    suspend fun checkUrl(
        url: String,
        config: ApiConfig = ApiConfig.fromManager(ApiKeyManager.getInstance(context))
    ): UnifiedCheckResult {
        return withContext(Dispatchers.IO) {
            DebugLog.d(LogTags.SECURITY) { "Checking URL: $url" }
            
            val results = mutableListOf<Pair<String, Int>>()
            val threats = mutableListOf<String>()
            val sources = mutableListOf<String>()
            var hasApiResult = false
            
            if (config.preferDomestic) {
                config.threatBookKey?.let { key ->
                    if (key.isNotEmpty()) {
                        try {
                            val result = domesticSecurityService.checkUrlWithThreatBook(url, key)
                            results.add(result.source to result.riskLevel)
                            sources.add(result.source)
                            if (!result.isSafe) {
                                threats.addAll(result.threats.map { it.description })
                            }
                            hasApiResult = true
                        } catch (e: Exception) {
                            DebugLog.w(LogTags.SECURITY) { "ThreatBook check failed: ${e.message}" }
                        }
                    }
                }
                
                config.key360?.let { key ->
                    if (key.isNotEmpty()) {
                        try {
                            val result = domesticSecurityService.checkUrlWith360(url, key)
                            results.add(result.source to result.riskLevel)
                            sources.add(result.source)
                            if (!result.isSafe) {
                                threats.addAll(result.threats.map { it.description })
                            }
                            hasApiResult = true
                        } catch (e: Exception) {
                            DebugLog.w(LogTags.SECURITY) { "360 check failed: ${e.message}" }
                        }
                    }
                }
            }
            
            config.googleSafeBrowsingKey?.let { key ->
                if (key.isNotEmpty()) {
                    try {
                        val result = safeBrowsingService.checkUrl(url, key)
                        results.add("GoogleSafeBrowsing" to result.riskLevel)
                        sources.add("GoogleSafeBrowsing")
                        if (!result.isSafe) {
                            threats.add(result.threatDescription)
                        }
                        hasApiResult = true
                    } catch (e: Exception) {
                        DebugLog.w(LogTags.SECURITY) { "Google Safe Browsing check failed: ${e.message}" }
                    }
                }
            }
            
            if (!config.preferDomestic) {
                config.threatBookKey?.let { key ->
                    if (key.isNotEmpty()) {
                        try {
                            val result = domesticSecurityService.checkUrlWithThreatBook(url, key)
                            results.add(result.source to result.riskLevel)
                            sources.add(result.source)
                            if (!result.isSafe) {
                                threats.addAll(result.threats.map { it.description })
                            }
                            hasApiResult = true
                        } catch (e: Exception) {
                            DebugLog.w(LogTags.SECURITY) { "ThreatBook check failed: ${e.message}" }
                        }
                    }
                }
            }
            
            if (config.useLocalFallback || !hasApiResult) {
                try {
                    val localResult = localRuleService.checkUrl(url)
                    results.add(localResult.source to localResult.riskLevel)
                    sources.add(localResult.source)
                    if (!localResult.isSafe) {
                        threats.addAll(localResult.threats)
                    }
                } catch (e: Exception) {
                    DebugLog.w(LogTags.SECURITY) { "Local rule check failed: ${e.message}" }
                }
            }
            
            val maxRiskLevel = if (results.isEmpty()) 0 else results.maxOf { it.second }
            val isSafe = maxRiskLevel < 40
            val shouldBlock = maxRiskLevel >= 80
            
            val riskDescription = when {
                maxRiskLevel >= 80 -> "危险：检测到严重安全威胁"
                maxRiskLevel >= 60 -> "警告：检测到潜在安全风险"
                maxRiskLevel >= 40 -> "注意：存在可疑内容"
                maxRiskLevel >= 20 -> "提示：建议谨慎访问"
                else -> "安全：未检测到威胁"
            }
            
            DebugLog.d(LogTags.SECURITY) { 
                "URL check result: $url -> risk=$maxRiskLevel, safe=$isSafe, block=$shouldBlock, sources=$sources" 
            }
            
            UnifiedCheckResult(
                url = url,
                isSafe = isSafe,
                riskLevel = maxRiskLevel,
                riskDescription = riskDescription,
                threats = threats.distinct(),
                sources = sources.distinct(),
                shouldBlock = shouldBlock
            )
        }
    }
    
    suspend fun checkUrls(
        urls: List<String>,
        config: ApiConfig = ApiConfig.fromManager(ApiKeyManager.getInstance(context))
    ): List<UnifiedCheckResult> {
        return withContext(Dispatchers.IO) {
            urls.map { url -> checkUrl(url, config) }
        }
    }
    
    fun getRiskLevelColor(riskLevel: Int): Int {
        return when {
            riskLevel >= 80 -> android.graphics.Color.parseColor("#D32F2F")
            riskLevel >= 60 -> android.graphics.Color.parseColor("#F57C00")
            riskLevel >= 40 -> android.graphics.Color.parseColor("#FFA000")
            riskLevel >= 20 -> android.graphics.Color.parseColor("#FBC02D")
            else -> android.graphics.Color.parseColor("#388E3C")
        }
    }
    
    fun getRiskLevelText(riskLevel: Int): String {
        return when {
            riskLevel >= 80 -> "危险"
            riskLevel >= 60 -> "警告"
            riskLevel >= 40 -> "注意"
            riskLevel >= 20 -> "提示"
            else -> "安全"
        }
    }
    
    companion object {
        @Volatile
        private var INSTANCE: UnifiedSecurityService? = null
        
        fun getInstance(context: Context): UnifiedSecurityService {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: UnifiedSecurityService(context).also { INSTANCE = it }
            }
        }
    }
}
