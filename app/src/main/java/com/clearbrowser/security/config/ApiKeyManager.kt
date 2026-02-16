package com.clearbrowser.security.config

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags

class ApiKeyManager(
    private val context: Context
) {
    
    private val masterKey: MasterKey by lazy {
        MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
    }
    
    private val encryptedPrefs: SharedPreferences by lazy {
        EncryptedSharedPreferences.create(
            context,
            "secure_api_keys",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }
    
    data class ApiKeyConfig(
        val threatBookKey: String? = null,
        val key360: String? = null,
        val googleSafeBrowsingKey: String? = null,
        val virusTotalKey: String? = null
    ) {
        val hasAnyKey: Boolean
            get() = !threatBookKey.isNullOrEmpty() || 
                    !key360.isNullOrEmpty() || 
                    !googleSafeBrowsingKey.isNullOrEmpty() ||
                    !virusTotalKey.isNullOrEmpty()
        
        val availableServices: List<String>
            get() = mutableListOf<String>().apply {
                if (!threatBookKey.isNullOrEmpty()) add("微步在线")
                if (!key360.isNullOrEmpty()) add("360安全检测")
                if (!googleSafeBrowsingKey.isNullOrEmpty()) add("Google安全浏览")
                if (!virusTotalKey.isNullOrEmpty()) add("VirusTotal")
            }
    }
    
    fun saveApiKey(serviceId: String, apiKey: String) {
        try {
            encryptedPrefs.edit()
                .putString("key_$serviceId", apiKey)
                .apply()
            DebugLog.d(LogTags.SECURITY) { "API key saved for: $serviceId" }
        } catch (e: Exception) {
            DebugLog.e(LogTags.SECURITY, "Failed to save API key", e)
        }
    }
    
    fun getApiKey(serviceId: String): String? {
        return try {
            encryptedPrefs.getString("key_$serviceId", null)
        } catch (e: Exception) {
            DebugLog.e(LogTags.SECURITY, "Failed to get API key", e)
            null
        }
    }
    
    fun removeApiKey(serviceId: String) {
        try {
            encryptedPrefs.edit()
                .remove("key_$serviceId")
                .apply()
            DebugLog.d(LogTags.SECURITY) { "API key removed for: $serviceId" }
        } catch (e: Exception) {
            DebugLog.e(LogTags.SECURITY, "Failed to remove API key", e)
        }
    }
    
    fun getConfig(): ApiKeyConfig {
        return ApiKeyConfig(
            threatBookKey = getApiKey(SERVICE_THREATBOOK),
            key360 = getApiKey(SERVICE_360),
            googleSafeBrowsingKey = getApiKey(SERVICE_GOOGLE),
            virusTotalKey = getApiKey(SERVICE_VIRUSTOTAL)
        )
    }
    
    fun hasKey(serviceId: String): Boolean {
        return !getApiKey(serviceId).isNullOrEmpty()
    }
    
    fun clearAllKeys() {
        try {
            encryptedPrefs.edit().clear().apply()
            DebugLog.d(LogTags.SECURITY) { "All API keys cleared" }
        } catch (e: Exception) {
            DebugLog.e(LogTags.SECURITY, "Failed to clear API keys", e)
        }
    }
    
    companion object {
        const val SERVICE_THREATBOOK = "threatbook"
        const val SERVICE_360 = "360"
        const val SERVICE_GOOGLE = "google_safebrowsing"
        const val SERVICE_VIRUSTOTAL = "virustotal"
        
        val SERVICE_INFO = mapOf(
            SERVICE_THREATBOOK to ServiceInfo(
                id = SERVICE_THREATBOOK,
                name = "微步在线",
                description = "国内威胁情报服务，支持域名和IP检测",
                signUpUrl = "https://x.threatbook.cn/",
                apiKeyUrl = "https://x.threatbook.cn/personalCenter",
                freeQuota = "1000次/天",
                features = listOf("域名检测", "IP检测", "威胁标签", "置信度评分")
            ),
            SERVICE_360 to ServiceInfo(
                id = SERVICE_360,
                name = "360安全检测",
                description = "360安全大脑URL检测服务",
                signUpUrl = "https://www.chinaz.net/",
                apiKeyUrl = "https://www.chinaz.net/user/api",
                freeQuota = "按量付费",
                features = listOf("URL检测", "域名拦截状态")
            ),
            SERVICE_GOOGLE to ServiceInfo(
                id = SERVICE_GOOGLE,
                name = "Google安全浏览",
                description = "Google官方安全浏览API",
                signUpUrl = "https://console.cloud.google.com/",
                apiKeyUrl = "https://console.cloud.google.com/apis/credentials",
                freeQuota = "10000次/天",
                features = listOf("URL检测", "实时威胁情报")
            ),
            SERVICE_VIRUSTOTAL to ServiceInfo(
                id = SERVICE_VIRUSTOTAL,
                name = "VirusTotal",
                description = "多引擎病毒检测服务",
                signUpUrl = "https://www.virustotal.com/",
                apiKeyUrl = "https://www.virustotal.com/gui/user-apikey",
                freeQuota = "500次/天",
                features = listOf("多引擎检测", "URL分析", "文件扫描")
            )
        )
        
        @Volatile
        private var INSTANCE: ApiKeyManager? = null
        
        fun getInstance(context: Context): ApiKeyManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ApiKeyManager(context).also { INSTANCE = it }
            }
        }
    }
    
    data class ServiceInfo(
        val id: String,
        val name: String,
        val description: String,
        val signUpUrl: String,
        val apiKeyUrl: String,
        val freeQuota: String,
        val features: List<String>
    )
}
