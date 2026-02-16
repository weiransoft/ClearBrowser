package com.clearbrowser.security.datasource

import android.content.Context
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class SafeBrowsingService(
    private val context: Context
) {
    
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    
    private val threatTypeMap = mapOf(
        "MALWARE" to "恶意软件",
        "SOCIAL_ENGINEERING" to "社交工程/钓鱼",
        "UNWANTED_SOFTWARE" to "潜在有害软件",
        "POTENTIALLY_HARMFUL_APPLICATION" to "潜在有害应用"
    )
    
    data class ThreatMatch(
        val url: String,
        val threatType: String,
        val platformType: String,
        val cacheDuration: String
    )
    
    data class CheckResult(
        val url: String,
        val isSafe: Boolean,
        val threats: List<ThreatMatch>,
        private val threatTypeMap: Map<String, String> = emptyMap()
    ) {
        val riskLevel: Int
            get() = when {
                threats.isEmpty() -> 0
                threats.any { it.threatType == "MALWARE" } -> 90
                threats.any { it.threatType == "SOCIAL_ENGINEERING" } -> 85
                threats.any { it.threatType == "POTENTIALLY_HARMFUL_APPLICATION" } -> 80
                threats.any { it.threatType == "UNWANTED_SOFTWARE" } -> 70
                else -> 50
            }
        
        val threatDescription: String
            get() = threats.joinToString(", ") { 
                threatTypeMap[it.threatType] ?: it.threatType 
            }
    }
    
    suspend fun checkUrl(url: String, apiKey: String): CheckResult {
        return withContext(Dispatchers.IO) {
            try {
                val requestBody = buildRequestBody(listOf(url))
                val request = Request.Builder()
                    .url("https://safebrowsing.googleapis.com/v4/threatMatches:find?key=$apiKey")
                    .post(requestBody.toRequestBody("application/json".toMediaType()))
                    .build()
                
                val response = client.newCall(request).execute()
                
                if (response.isSuccessful) {
                    val responseBody = response.body?.string() ?: "{}"
                    val threats = parseResponse(url, responseBody)
                    
                    CheckResult(
                        url = url,
                        isSafe = threats.isEmpty(),
                        threats = threats,
                        threatTypeMap = threatTypeMap
                    )
                } else {
                    DebugLog.w(LogTags.SECURITY) { 
                        "Safe Browsing API error: ${response.code}" 
                    }
                    CheckResult(url, true, emptyList(), threatTypeMap)
                }
            } catch (e: Exception) {
                DebugLog.e(LogTags.SECURITY, "Safe Browsing check failed", e)
                CheckResult(url, true, emptyList(), threatTypeMap)
            }
        }
    }
    
    suspend fun checkUrls(urls: List<String>, apiKey: String): List<CheckResult> {
        return withContext(Dispatchers.IO) {
            try {
                val requestBody = buildRequestBody(urls)
                val request = Request.Builder()
                    .url("https://safebrowsing.googleapis.com/v4/threatMatches:find?key=$apiKey")
                    .post(requestBody.toRequestBody("application/json".toMediaType()))
                    .build()
                
                val response = client.newCall(request).execute()
                
                if (response.isSuccessful) {
                    val responseBody = response.body?.string() ?: "{}"
                    val threatMap = parseBatchResponse(responseBody)
                    
                    urls.map { url ->
                        val threats = threatMap[url] ?: emptyList()
                        CheckResult(
                            url = url,
                            isSafe = threats.isEmpty(),
                            threats = threats,
                            threatTypeMap = threatTypeMap
                        )
                    }
                } else {
                    urls.map { CheckResult(it, true, emptyList(), threatTypeMap) }
                }
            } catch (e: Exception) {
                DebugLog.e(LogTags.SECURITY, "Batch Safe Browsing check failed", e)
                urls.map { CheckResult(it, true, emptyList(), threatTypeMap) }
            }
        }
    }
    
    private fun buildRequestBody(urls: List<String>): String {
        val json = JSONObject().apply {
            put("client", JSONObject().apply {
                put("clientId", "ClearBrowser")
                put("clientVersion", "1.0.0")
            })
            put("threatInfo", JSONObject().apply {
                put("threatTypes", JSONArray().apply {
                    put("MALWARE")
                    put("SOCIAL_ENGINEERING")
                    put("UNWANTED_SOFTWARE")
                    put("POTENTIALLY_HARMFUL_APPLICATION")
                })
                put("platformTypes", JSONArray().apply {
                    put("ANDROID")
                    put("ANY_PLATFORM")
                })
                put("threatEntryTypes", JSONArray().apply {
                    put("URL")
                })
                put("threatEntries", JSONArray().apply {
                    urls.forEach { url ->
                        put(JSONObject().apply {
                            put("url", url)
                        })
                    }
                })
            })
        }
        return json.toString()
    }
    
    private fun parseResponse(url: String, responseBody: String): List<ThreatMatch> {
        val threats = mutableListOf<ThreatMatch>()
        
        try {
            val json = JSONObject(responseBody)
            val matches = json.optJSONArray("matches") ?: return emptyList()
            
            for (i in 0 until matches.length()) {
                val match = matches.getJSONObject(i)
                val threat = match.optJSONObject("threat") ?: continue
                
                threats.add(
                    ThreatMatch(
                        url = threat.optString("url", url),
                        threatType = match.optString("threatType", "UNKNOWN"),
                        platformType = match.optString("platformType", "UNKNOWN"),
                        cacheDuration = match.optString("cacheDuration", "0s")
                    )
                )
            }
        } catch (e: Exception) {
            DebugLog.e(LogTags.SECURITY, "Failed to parse Safe Browsing response", e)
        }
        
        return threats
    }
    
    private fun parseBatchResponse(responseBody: String): Map<String, List<ThreatMatch>> {
        val threatMap = mutableMapOf<String, MutableList<ThreatMatch>>()
        
        try {
            val json = JSONObject(responseBody)
            val matches = json.optJSONArray("matches") ?: return emptyMap()
            
            for (i in 0 until matches.length()) {
                val match = matches.getJSONObject(i)
                val threat = match.optJSONObject("threat") ?: continue
                val url = threat.optString("url")
                
                if (url.isNotEmpty()) {
                    threatMap.getOrPut(url) { mutableListOf() }.add(
                        ThreatMatch(
                            url = url,
                            threatType = match.optString("threatType", "UNKNOWN"),
                            platformType = match.optString("platformType", "UNKNOWN"),
                            cacheDuration = match.optString("cacheDuration", "0s")
                        )
                    )
                }
            }
        } catch (e: Exception) {
            DebugLog.e(LogTags.SECURITY, "Failed to parse batch response", e)
        }
        
        return threatMap
    }
    
    companion object {
        @Volatile
        private var INSTANCE: SafeBrowsingService? = null
        
        fun getInstance(context: Context): SafeBrowsingService {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SafeBrowsingService(context).also { INSTANCE = it }
            }
        }
    }
}
