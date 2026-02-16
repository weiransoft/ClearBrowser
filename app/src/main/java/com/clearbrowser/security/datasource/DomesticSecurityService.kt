package com.clearbrowser.security.datasource

import android.content.Context
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class DomesticSecurityService(
    private val context: Context
) {
    
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    
    data class ThreatInfo(
        val severity: String,
        val confidence: Int,
        val tags: List<String>,
        val description: String
    )
    
    data class CheckResult(
        val url: String,
        val isSafe: Boolean,
        val riskLevel: Int,
        val threats: List<ThreatInfo>,
        val source: String
    ) {
        val riskDescription: String
            get() = when {
                riskLevel >= 80 -> "高风险"
                riskLevel >= 60 -> "中风险"
                riskLevel >= 40 -> "低风险"
                riskLevel >= 20 -> "可疑"
                else -> "安全"
            }
    }
    
    suspend fun checkUrlWithThreatBook(url: String, apiKey: String): CheckResult {
        return withContext(Dispatchers.IO) {
            try {
                val domain = extractDomain(url) ?: return@withContext createSafeResult(url, "ThreatBook")
                
                val request = Request.Builder()
                    .url("https://api.threatbook.cn/v3/domain/query?apikey=$apiKey&resource=$domain")
                    .build()
                
                val response = client.newCall(request).execute()
                
                if (response.isSuccessful) {
                    val responseBody = response.body?.string() ?: "{}"
                    parseThreatBookResponse(url, responseBody)
                } else {
                    DebugLog.w(LogTags.SECURITY) { "ThreatBook API error: ${response.code}" }
                    createSafeResult(url, "ThreatBook")
                }
            } catch (e: Exception) {
                DebugLog.e(LogTags.SECURITY, "ThreatBook check failed", e)
                createSafeResult(url, "ThreatBook")
            }
        }
    }
    
    suspend fun checkIpWithThreatBook(ip: String, apiKey: String): CheckResult {
        return withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url("https://api.threatbook.cn/v3/scene/ip_reputation?apikey=$apiKey&resource=$ip")
                    .build()
                
                val response = client.newCall(request).execute()
                
                if (response.isSuccessful) {
                    val responseBody = response.body?.string() ?: "{}"
                    parseThreatBookIpResponse(ip, responseBody)
                } else {
                    DebugLog.w(LogTags.SECURITY) { "ThreatBook IP API error: ${response.code}" }
                    createSafeResult(ip, "ThreatBook")
                }
            } catch (e: Exception) {
                DebugLog.e(LogTags.SECURITY, "ThreatBook IP check failed", e)
                createSafeResult(ip, "ThreatBook")
            }
        }
    }
    
    suspend fun checkUrlWith360(url: String, apiKey: String): CheckResult {
        return withContext(Dispatchers.IO) {
            try {
                val encodedUrl = java.net.URLEncoder.encode(url, "UTF-8")
                val request = Request.Builder()
                    .url("https://openapi.chinaz.net/v1/1029/check_360?url=$encodedUrl&APIKey=$apiKey&ChinazVer=1.0")
                    .build()
                
                val response = client.newCall(request).execute()
                
                if (response.isSuccessful) {
                    val responseBody = response.body?.string() ?: "{}"
                    parse360Response(url, responseBody)
                } else {
                    DebugLog.w(LogTags.SECURITY) { "360 API error: ${response.code}" }
                    createSafeResult(url, "360")
                }
            } catch (e: Exception) {
                DebugLog.e(LogTags.SECURITY, "360 check failed", e)
                createSafeResult(url, "360")
            }
        }
    }
    
    private fun parseThreatBookResponse(url: String, responseBody: String): CheckResult {
        try {
            val json = JSONObject(responseBody)
            val responseCode = json.optInt("response_code", -1)
            
            if (responseCode != 0) {
                return createSafeResult(url, "ThreatBook")
            }
            
            val data = json.optJSONObject("data") ?: return createSafeResult(url, "ThreatBook")
            val domainInfo = data.optJSONObject(extractDomain(url) ?: "") ?: return createSafeResult(url, "ThreatBook")
            
            val severity = domainInfo.optString("severity", "safe")
            val confidence = domainInfo.optInt("confidence", 0)
            val judgments = domainInfo.optJSONArray("judgments") ?: return createSafeResult(url, "ThreatBook")
            
            val tags = mutableListOf<String>()
            for (i in 0 until judgments.length()) {
                tags.add(judgments.getString(i))
            }
            
            val riskLevel = when (severity.lowercase()) {
                "critical" -> 95
                "high" -> 85
                "medium" -> 65
                "low" -> 40
                "info" -> 20
                else -> 0
            }
            
            return CheckResult(
                url = url,
                isSafe = riskLevel < 40,
                riskLevel = riskLevel,
                threats = listOf(
                    ThreatInfo(
                        severity = severity,
                        confidence = confidence,
                        tags = tags,
                        description = tags.joinToString(", ")
                    )
                ),
                source = "ThreatBook"
            )
        } catch (e: Exception) {
            DebugLog.e(LogTags.SECURITY, "Failed to parse ThreatBook response", e)
            return createSafeResult(url, "ThreatBook")
        }
    }
    
    private fun parseThreatBookIpResponse(ip: String, responseBody: String): CheckResult {
        try {
            val json = JSONObject(responseBody)
            val responseCode = json.optInt("response_code", -1)
            
            if (responseCode != 0) {
                return createSafeResult(ip, "ThreatBook")
            }
            
            val data = json.optJSONObject("data") ?: return createSafeResult(ip, "ThreatBook")
            val ipInfo = data.optJSONObject(ip) ?: return createSafeResult(ip, "ThreatBook")
            
            val severity = ipInfo.optString("severity", "safe")
            val judgments = ipInfo.optJSONArray("judgments") ?: return createSafeResult(ip, "ThreatBook")
            
            val tags = mutableListOf<String>()
            for (i in 0 until judgments.length()) {
                tags.add(judgments.getString(i))
            }
            
            val riskLevel = when (severity.lowercase()) {
                "critical" -> 95
                "high" -> 85
                "medium" -> 65
                "low" -> 40
                "info" -> 20
                else -> 0
            }
            
            return CheckResult(
                url = ip,
                isSafe = riskLevel < 40,
                riskLevel = riskLevel,
                threats = listOf(
                    ThreatInfo(
                        severity = severity,
                        confidence = 80,
                        tags = tags,
                        description = tags.joinToString(", ")
                    )
                ),
                source = "ThreatBook"
            )
        } catch (e: Exception) {
            DebugLog.e(LogTags.SECURITY, "Failed to parse ThreatBook IP response", e)
            return createSafeResult(ip, "ThreatBook")
        }
    }
    
    private fun parse360Response(url: String, responseBody: String): CheckResult {
        try {
            val json = JSONObject(responseBody)
            val statu = json.optString("statu", "true")
            val msg = json.optString("msg", "")
            val reason = json.optString("reason", "")
            
            val isSafe = statu == "true"
            val riskLevel = if (isSafe) 0 else 80
            
            return CheckResult(
                url = url,
                isSafe = isSafe,
                riskLevel = riskLevel,
                threats = if (isSafe) emptyList() else listOf(
                    ThreatInfo(
                        severity = "high",
                        confidence = 80,
                        tags = listOf("malicious"),
                        description = reason.ifEmpty { msg }
                    )
                ),
                source = "360"
            )
        } catch (e: Exception) {
            DebugLog.e(LogTags.SECURITY, "Failed to parse 360 response", e)
            return createSafeResult(url, "360")
        }
    }
    
    private fun createSafeResult(url: String, source: String): CheckResult {
        return CheckResult(
            url = url,
            isSafe = true,
            riskLevel = 0,
            threats = emptyList(),
            source = source
        )
    }
    
    private fun extractDomain(url: String): String? {
        return try {
            val uri = java.net.URI(url)
            uri.host
        } catch (e: Exception) {
            val pattern = Regex("""^https?://([^/]+)""")
            pattern.find(url)?.groupValues?.getOrNull(1)
        }
    }
    
    suspend fun checkUrlMultiSource(url: String, threatBookKey: String? = null, key360: String? = null): CheckResult {
        return withContext(Dispatchers.IO) {
            val results = mutableListOf<CheckResult>()
            
            threatBookKey?.let {
                results.add(checkUrlWithThreatBook(url, it))
            }
            
            key360?.let {
                results.add(checkUrlWith360(url, it))
            }
            
            if (results.isEmpty()) {
                return@withContext createSafeResult(url, "None")
            }
            
            val maxRisk = results.maxByOrNull { it.riskLevel } ?: createSafeResult(url, "None")
            
            if (maxRisk.riskLevel >= 60) {
                maxRisk
            } else {
                results.firstOrNull { !it.isSafe } ?: maxRisk
            }
        }
    }
    
    companion object {
        @Volatile
        private var INSTANCE: DomesticSecurityService? = null
        
        fun getInstance(context: Context): DomesticSecurityService {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: DomesticSecurityService(context).also { INSTANCE = it }
            }
        }
    }
}
