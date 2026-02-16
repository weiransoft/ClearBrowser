package com.clearbrowser.security.datasource

import android.content.Context
import com.clearbrowser.data.database.AppDatabase
import com.clearbrowser.data.database.entity.MaliciousDomainEntity
import com.clearbrowser.data.database.entity.MaliciousUrlEntity
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class ThreatDataSyncService(
    private val context: Context
) {
    
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
    
    private val database = AppDatabase.getInstance(context)
    
    data class SyncResult(
        val sourceId: String,
        val success: Boolean,
        val recordsProcessed: Int,
        val recordsAdded: Int,
        val recordsUpdated: Int,
        val error: String? = null
    )
    
    suspend fun syncSource(source: ThreatDataSource): SyncResult {
        return withContext(Dispatchers.IO) {
            try {
                DebugLog.d(LogTags.SYNC) { "Starting sync for: ${source.name}" }
                
                val data = fetchData(source)
                if (data.isNullOrEmpty()) {
                    return@withContext SyncResult(
                        sourceId = source.id,
                        success = false,
                        recordsProcessed = 0,
                        recordsAdded = 0,
                        recordsUpdated = 0,
                        error = "No data received"
                    )
                }
                
                val result = when (source.format) {
                    ThreatDataSource.DataFormat.JSON -> processJsonData(source, data)
                    ThreatDataSource.DataFormat.TEXT -> processTextData(source, data)
                    ThreatDataSource.DataFormat.CSV -> processCsvData(source, data)
                    ThreatDataSource.DataFormat.API -> processApiData(source, data)
                }
                
                DebugLog.d(LogTags.SYNC) { 
                    "Sync completed for ${source.name}: ${result.recordsAdded} added, ${result.recordsUpdated} updated" 
                }
                
                result
            } catch (e: Exception) {
                DebugLog.e(LogTags.SYNC, "Sync failed for ${source.name}", e)
                SyncResult(
                    sourceId = source.id,
                    success = false,
                    recordsProcessed = 0,
                    recordsAdded = 0,
                    recordsUpdated = 0,
                    error = e.message
                )
            }
        }
    }
    
    private fun fetchData(source: ThreatDataSource): String? {
        return try {
            val request = Request.Builder()
                .url(source.url)
                .build()
            
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    response.body?.string()
                } else {
                    DebugLog.w(LogTags.SYNC) { 
                        "Failed to fetch ${source.name}: ${response.code}" 
                    }
                    null
                }
            }
        } catch (e: Exception) {
            DebugLog.e(LogTags.SYNC, "Fetch error for ${source.name}", e)
            null
        }
    }
    
    private suspend fun processJsonData(source: ThreatDataSource, data: String): SyncResult {
        var processed = 0
        var added = 0
        var updated = 0
        
        try {
            val json = JSONObject(data)
            val urls = json.optJSONArray("urls") ?: return SyncResult(
                sourceId = source.id,
                success = true,
                recordsProcessed = 0,
                recordsAdded = 0,
                recordsUpdated = 0
            )
            
            for (i in 0 until urls.length()) {
                val item = urls.optJSONObject(i) ?: continue
                val url = item.optString("url")
                if (url.isNullOrEmpty()) continue
                
                processed++
                
                val urlHash = hashUrl(url)
                val entity = MaliciousUrlEntity(
                    urlHash = urlHash,
                    url = url,
                    threatType = mapThreatType(source.type),
                    riskScore = 80
                )
                
                try {
                    database.maliciousUrlDao().insert(entity)
                    added++
                } catch (e: Exception) {
                    updated++
                }
            }
        } catch (e: Exception) {
            DebugLog.e(LogTags.SYNC, "JSON parsing error", e)
        }
        
        return SyncResult(
            sourceId = source.id,
            success = true,
            recordsProcessed = processed,
            recordsAdded = added,
            recordsUpdated = updated
        )
    }
    
    private suspend fun processTextData(source: ThreatDataSource, data: String): SyncResult {
        var processed = 0
        var added = 0
        var updated = 0
        
        val lines = data.lines().filter { line ->
            line.isNotBlank() && 
            !line.startsWith("#") && 
            !line.startsWith("!") &&
            !line.startsWith("[") &&
            !line.startsWith("@@")
        }
        
        for (line in lines) {
            processed++
            
            val cleanLine = line.trim()
            if (cleanLine.isEmpty()) continue
            
            when (source.type) {
                ThreatDataSource.DataSourceType.PHISHING,
                ThreatDataSource.DataSourceType.MALWARE -> {
                    val url = extractUrl(cleanLine)
                    if (url != null) {
                        val urlHash = hashUrl(url)
                        val entity = MaliciousUrlEntity(
                            urlHash = urlHash,
                            url = url,
                            threatType = mapThreatType(source.type),
                            riskScore = 80
                        )
                        
                        try {
                            database.maliciousUrlDao().insert(entity)
                            added++
                        } catch (e: Exception) {
                            updated++
                        }
                    }
                }
                ThreatDataSource.DataSourceType.FRAUD -> {
                    val domain = extractDomain(cleanLine)
                    if (domain != null) {
                        val entity = MaliciousDomainEntity(
                            domain = domain,
                            threatType = MaliciousDomainEntity.THREAT_SCAM,
                            sourceId = source.id,
                            riskLevel = 85
                        )
                        
                        try {
                            database.maliciousDomainDao().insert(entity)
                            added++
                        } catch (e: Exception) {
                            updated++
                        }
                    }
                }
                else -> {}
            }
        }
        
        return SyncResult(
            sourceId = source.id,
            success = true,
            recordsProcessed = processed,
            recordsAdded = added,
            recordsUpdated = updated
        )
    }
    
    private suspend fun processCsvData(source: ThreatDataSource, data: String): SyncResult {
        var processed = 0
        var added = 0
        var updated = 0
        
        val lines = data.lines().drop(1)
        
        for (line in lines) {
            if (line.isBlank()) continue
            processed++
            
            val parts = line.split(",")
            if (parts.isEmpty()) continue
            
            val url = parts[0].trim().removeSurrounding("\"")
            if (url.isEmpty()) continue
            
            val urlHash = hashUrl(url)
            val entity = MaliciousUrlEntity(
                urlHash = urlHash,
                url = url,
                threatType = mapThreatType(source.type),
                riskScore = 80
            )
            
            try {
                database.maliciousUrlDao().insert(entity)
                added++
            } catch (e: Exception) {
                updated++
            }
        }
        
        return SyncResult(
            sourceId = source.id,
            success = true,
            recordsProcessed = processed,
            recordsAdded = added,
            recordsUpdated = updated
        )
    }
    
    private fun processApiData(source: ThreatDataSource, data: String): SyncResult {
        return SyncResult(
            sourceId = source.id,
            success = true,
            recordsProcessed = 0,
            recordsAdded = 0,
            recordsUpdated = 0
        )
    }
    
    private fun mapThreatType(type: ThreatDataSource.DataSourceType): Int {
        return when (type) {
            ThreatDataSource.DataSourceType.PHISHING -> MaliciousUrlEntity.THREAT_PHISHING
            ThreatDataSource.DataSourceType.MALWARE -> MaliciousUrlEntity.THREAT_MALWARE
            ThreatDataSource.DataSourceType.FRAUD -> MaliciousUrlEntity.THREAT_HARMFUL
            else -> MaliciousUrlEntity.THREAT_MALWARE
        }
    }
    
    private fun hashUrl(url: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest(url.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
    
    private fun extractUrl(line: String): String? {
        val patterns = listOf(
            Regex("""https?://[^\s]+"""),
            Regex("""^[\w.-]+\.[a-z]{2,}(/.*)?$""")
        )
        
        for (pattern in patterns) {
            val match = pattern.find(line)
            if (match != null) {
                return match.value.trim()
            }
        }
        
        return null
    }
    
    private fun extractDomain(line: String): String? {
        val parts = line.split(Regex("""\s+"""))
        if (parts.size >= 2) {
            val domain = parts[1].trim()
            if (domain.contains(".") && !domain.startsWith("#")) {
                return domain
            }
        }
        
        val domainPattern = Regex("""^[\w.-]+\.[a-z]{2,}$""")
        val match = domainPattern.find(line.trim())
        return match?.value
    }
    
    suspend fun syncAllSources(): List<SyncResult> {
        return withContext(Dispatchers.IO) {
            ThreatDataSources.DEFAULT_SOURCES.map { source ->
                syncSource(source)
            }
        }
    }
    
    companion object {
        @Volatile
        private var INSTANCE: ThreatDataSyncService? = null
        
        fun getInstance(context: Context): ThreatDataSyncService {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ThreatDataSyncService(context).also { INSTANCE = it }
            }
        }
    }
}
