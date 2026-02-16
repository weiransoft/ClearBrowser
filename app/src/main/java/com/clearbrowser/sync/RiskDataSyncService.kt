package com.clearbrowser.sync

import android.content.Context
import com.clearbrowser.data.database.dao.MaliciousDomainDao
import com.clearbrowser.data.database.dao.RiskDataSourceDao
import com.clearbrowser.data.database.entity.MaliciousDomainEntity
import com.clearbrowser.data.database.entity.RiskDataSourceEntity
import com.clearbrowser.network.api.RiskDataApi
import com.clearbrowser.network.api.DataSourceType
import com.clearbrowser.network.dto.PhishTankResponse
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class SyncResult(
    val sourceId: String,
    val success: Boolean,
    val count: Int,
    val error: String? = null,
    val duration: Long = 0
)

data class SyncProgress(
    val sourceId: String,
    val sourceName: String,
    val status: SyncStatus,
    val progress: Int = 0,
    val message: String = ""
)

enum class SyncStatus {
    PENDING,
    DOWNLOADING,
    PARSING,
    SAVING,
    COMPLETED,
    FAILED
}

class RiskDataSyncService(
    private val context: Context,
    private val riskDataSourceDao: RiskDataSourceDao,
    private val maliciousDomainDao: MaliciousDomainDao
) {
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
    
    private val retrofit = Retrofit.Builder()
        .baseUrl("https://example.com/")
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
    
    private val api = retrofit.create(RiskDataApi::class.java)
    private val gson = Gson()
    
    var onProgressUpdate: ((SyncProgress) -> Unit)? = null
    
    suspend fun initializeDefaultSources() = withContext(Dispatchers.IO) {
        DebugLog.d(LogTags.SYNC) { "Initializing default data sources..." }
        
        val existingSources = riskDataSourceDao.getEnabledSources()
        val existingIds = existingSources.map { it.sourceId }.toSet()
        DebugLog.d(LogTags.SYNC) { "Found ${existingSources.size} existing sources: $existingIds" }
        
        if (existingSources.isEmpty()) {
            DebugLog.d(LogTags.SYNC) { "No existing sources, creating default sources..." }
            
            val defaultSources = RiskDataApi.DEFAULT_SOURCES.map { config ->
                DebugLog.d(LogTags.SYNC) { "Creating source: ${config.id} (${config.name})" }
                RiskDataSourceEntity(
                    sourceId = config.id,
                    name = config.name,
                    url = config.url,
                    type = config.type.ordinal,
                    isEnabled = true,
                    autoUpdate = true,
                    updateIntervalHours = config.updateIntervalHours
                )
            }
            
            riskDataSourceDao.insertAll(defaultSources)
            DebugLog.d(LogTags.SYNC) { "Initialized ${defaultSources.size} default data sources" }
        } else {
            val missingSources = RiskDataApi.DEFAULT_SOURCES.filter { it.id !in existingIds }
            if (missingSources.isNotEmpty()) {
                DebugLog.d(LogTags.SYNC) { "Adding ${missingSources.size} missing sources..." }
                val newSources = missingSources.map { config ->
                    RiskDataSourceEntity(
                        sourceId = config.id,
                        name = config.name,
                        url = config.url,
                        type = config.type.ordinal,
                        isEnabled = true,
                        autoUpdate = true,
                        updateIntervalHours = config.updateIntervalHours
                    )
                }
                riskDataSourceDao.insertAll(newSources)
            }
            DebugLog.d(LogTags.SYNC) { "All default sources already exist" }
        }
        
        val finalCount = riskDataSourceDao.getEnabledSources().size
        DebugLog.d(LogTags.SYNC) { "Final source count: $finalCount" }
    }
    
    suspend fun syncAllSources(): List<SyncResult> = withContext(Dispatchers.IO) {
        DebugLog.d(LogTags.SYNC) { "Starting sync for all sources..." }
        
        val sources = riskDataSourceDao.getAutoUpdateSources()
        DebugLog.d(LogTags.SYNC) { "Found ${sources.size} auto-update sources" }
        
        if (sources.isEmpty()) {
            DebugLog.w(LogTags.SYNC) { "No auto-update sources found, initializing defaults..." }
            initializeDefaultSources()
            val newSources = riskDataSourceDao.getAutoUpdateSources()
            DebugLog.d(LogTags.SYNC) { "After init: ${newSources.size} sources" }
            
            if (newSources.isEmpty()) {
                DebugLog.e(LogTags.SYNC) { "Still no sources after initialization!" }
                return@withContext emptyList<SyncResult>()
            }
            
            return@withContext newSources.map { source ->
                syncSource(source)
            }
        }
        
        val results = mutableListOf<SyncResult>()
        
        for (source in sources) {
            DebugLog.d(LogTags.SYNC) { "Syncing source: ${source.sourceId} (${source.name})" }
            val result = syncSource(source)
            results.add(result)
        }
        
        val successCount = results.count { it.success }
        val totalRecords = results.sumOf { it.count }
        DebugLog.d(LogTags.SYNC) { 
            "Sync completed: $successCount/${results.size} sources successful, $totalRecords total records"
        }
        
        results
    }
    
    suspend fun syncSource(source: RiskDataSourceEntity): SyncResult = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        
        DebugLog.d(LogTags.SYNC) { 
            "Starting sync for ${source.sourceId}: url=${source.url}, type=${source.type}"
        }
        
        try {
            onProgressUpdate?.invoke(SyncProgress(
                sourceId = source.sourceId,
                sourceName = source.name,
                status = SyncStatus.DOWNLOADING,
                message = "正在下载数据..."
            ))
            
            val data = downloadData(source.url)
            val dataSize = data.length
            DebugLog.d(LogTags.SYNC) { 
                "Downloaded data from ${source.url}: ${DebugLog.formatBytes(dataSize.toLong())}"
            }
            
            val checksum = calculateChecksum(data)
            DebugLog.v(LogTags.SYNC) { "Data checksum: $checksum" }
            
            if (checksum == source.checksum) {
                DebugLog.d(LogTags.SYNC) { "Data unchanged for ${source.sourceId}, skipping" }
                return@withContext SyncResult(
                    sourceId = source.sourceId,
                    success = true,
                    count = 0,
                    duration = System.currentTimeMillis() - startTime
                )
            }
            
            onProgressUpdate?.invoke(SyncProgress(
                sourceId = source.sourceId,
                sourceName = source.name,
                status = SyncStatus.PARSING,
                message = "正在解析数据..."
            ))
            
            val count = when (DataSourceType.values()[source.type]) {
                DataSourceType.MALICIOUS_DOMAINS -> parseAndSaveMaliciousDomains(source.sourceId, data)
                DataSourceType.PHISHING_URLS -> parseAndSavePhishingUrls(source.sourceId, data)
                DataSourceType.MALWARE_URLS -> parseAndSaveMalwareUrls(source.sourceId, data)
                DataSourceType.TRACKING_DOMAINS -> parseAndSaveTrackingDomains(source.sourceId, data)
                DataSourceType.AD_DOMAINS -> parseAndSaveAdDomains(source.sourceId, data)
                DataSourceType.FILTER_RULES -> parseAndSaveFilterRules(source.sourceId, data)
            }
            
            riskDataSourceDao.updateSyncStatus(
                sourceId = source.sourceId,
                lastSyncAt = System.currentTimeMillis(),
                success = true,
                count = count,
                checksum = checksum
            )
            
            val duration = System.currentTimeMillis() - startTime
            DebugLog.d(LogTags.SYNC) { 
                "Sync completed for ${source.sourceId}: $count records in ${DebugLog.formatDuration(duration)}"
            }
            
            onProgressUpdate?.invoke(SyncProgress(
                sourceId = source.sourceId,
                sourceName = source.name,
                status = SyncStatus.COMPLETED,
                message = "完成，更新 $count 条记录"
            ))
            
            SyncResult(
                sourceId = source.sourceId,
                success = true,
                count = count,
                duration = duration
            )
        } catch (e: Exception) {
            DebugLog.e(LogTags.SYNC, "Failed to sync ${source.sourceId}", e)
            
            riskDataSourceDao.updateSyncStatus(
                sourceId = source.sourceId,
                lastSyncAt = System.currentTimeMillis(),
                success = false,
                count = 0,
                checksum = null
            )
            
            onProgressUpdate?.invoke(SyncProgress(
                sourceId = source.sourceId,
                sourceName = source.name,
                status = SyncStatus.FAILED,
                message = "同步失败: ${e.message}"
            ))
            
            SyncResult(
                sourceId = source.sourceId,
                success = false,
                count = 0,
                error = e.message,
                duration = System.currentTimeMillis() - startTime
            )
        }
    }
    
    private suspend fun downloadData(url: String): String = withContext(Dispatchers.IO) {
        DebugLog.d(LogTags.NETWORK) { "Downloading: $url" }
        
        val startTime = System.currentTimeMillis()
        val request = Request.Builder()
            .url(url)
            .get()
            .build()
        
        okHttpClient.newCall(request).execute().use { response ->
            val duration = System.currentTimeMillis() - startTime
            
            if (!response.isSuccessful) {
                DebugLog.w(LogTags.NETWORK) { 
                    "Download failed: $url - HTTP ${response.code} in ${DebugLog.formatDuration(duration)}"
                }
                throw Exception("HTTP ${response.code}")
            }
            
            val body = response.body?.string() ?: throw Exception("Empty response")
            DebugLog.d(LogTags.NETWORK) { 
                "Downloaded: $url - ${DebugLog.formatBytes(body.length.toLong())} in ${DebugLog.formatDuration(duration)}"
            }
            body
        }
    }
    
    private fun calculateChecksum(data: String): String {
        val md = MessageDigest.getInstance("MD5")
        val digest = md.digest(data.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
    
    private suspend fun parseAndSaveMaliciousDomains(sourceId: String, data: String): Int {
        DebugLog.d(LogTags.SYNC) { "Parsing malicious domains for $sourceId" }
        
        val lines = data.lines()
        DebugLog.v(LogTags.SYNC) { "Total lines: ${lines.size}" }
        
        val domains = lines
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { line ->
                val domain = line.trim().lowercase()
                    .removePrefix("0.0.0.0 ")
                    .removePrefix("127.0.0.1 ")
                    .trim()
                    .split("#")[0]
                    .trim()
                
                MaliciousDomainEntity(
                    domain = domain,
                    threatType = MaliciousDomainEntity.THREAT_MALWARE,
                    sourceId = sourceId,
                    riskLevel = MaliciousDomainEntity.THREAT_RISK_LEVEL_HIGH
                )
            }
            .filter { it.domain.contains(".") && it.domain.length > 3 }
            .distinctBy { it.domain }
        
        DebugLog.d(LogTags.SYNC) { "Parsed ${domains.size} unique malicious domains" }
        
        maliciousDomainDao.replaceDomainsForSource(sourceId, domains)
        DebugLog.d(LogTags.SYNC) { "Saved ${domains.size} domains to database" }
        
        return domains.size
    }
    
    private suspend fun parseAndSavePhishingUrls(sourceId: String, data: String): Int {
        DebugLog.d(LogTags.SYNC) { "Parsing phishing URLs for $sourceId" }
        
        try {
            val type = object : TypeToken<List<PhishTankResponse>>() {}.type
            val phishingList: List<PhishTankResponse> = gson.fromJson(data, type)
            
            DebugLog.d(LogTags.SYNC) { "Parsed ${phishingList.size} phishing entries" }
            
            val domains = phishingList
                .filter { it.verified == "yes" && it.online == "yes" }
                .mapNotNull { entry ->
                    extractDomain(entry.url)?.let { domain ->
                        MaliciousDomainEntity(
                            domain = domain.lowercase(),
                            threatType = MaliciousDomainEntity.THREAT_PHISHING,
                            sourceId = sourceId,
                            riskLevel = MaliciousDomainEntity.THREAT_RISK_LEVEL_HIGH
                        )
                    }
                }
                .distinctBy { it.domain }
            
            DebugLog.d(LogTags.SYNC) { "Extracted ${domains.size} unique phishing domains" }
            
            maliciousDomainDao.replaceDomainsForSource(sourceId, domains)
            return domains.size
        } catch (e: Exception) {
            DebugLog.e(LogTags.SYNC, "Failed to parse phishing data", e)
            val domains = data.lines()
                .filter { it.isNotBlank() && !it.startsWith("#") }
                .mapNotNull { line ->
                    val url = line.trim()
                    extractDomain(url)?.let { domain ->
                        MaliciousDomainEntity(
                            domain = domain.lowercase(),
                            threatType = MaliciousDomainEntity.THREAT_PHISHING,
                            sourceId = sourceId,
                            riskLevel = MaliciousDomainEntity.THREAT_RISK_LEVEL_HIGH
                        )
                    }
                }
                .distinctBy { it.domain }
            
            maliciousDomainDao.replaceDomainsForSource(sourceId, domains)
            return domains.size
        }
    }
    
    private suspend fun parseAndSaveMalwareUrls(sourceId: String, data: String): Int {
        DebugLog.d(LogTags.SYNC) { "Parsing malware URLs for $sourceId" }
        
        try {
            val response = gson.fromJson(data, com.clearbrowser.network.dto.UrlHausResponse::class.java)
            
            val urls = response.urls ?: emptyList()
            DebugLog.d(LogTags.SYNC) { "Parsed ${urls.size} malware URL entries" }
            
            val domains = urls
                .filter { it.urlStatus == "online" }
                .mapNotNull { entry ->
                    extractDomain(entry.url)?.let { domain ->
                        MaliciousDomainEntity(
                            domain = domain.lowercase(),
                            threatType = MaliciousDomainEntity.THREAT_MALWARE,
                            sourceId = sourceId,
                            riskLevel = MaliciousDomainEntity.THREAT_RISK_LEVEL_HIGH
                        )
                    }
                }
                .distinctBy { it.domain }
            
            DebugLog.d(LogTags.SYNC) { "Extracted ${domains.size} unique malware domains" }
            
            maliciousDomainDao.replaceDomainsForSource(sourceId, domains)
            return domains.size
        } catch (e: Exception) {
            DebugLog.e(LogTags.SYNC, "Failed to parse malware data as JSON, trying text format", e)
            
            val domains = data.lines()
                .filter { it.isNotBlank() && !it.startsWith("#") }
                .mapNotNull { line ->
                    extractDomain(line.trim())?.let { domain ->
                        MaliciousDomainEntity(
                            domain = domain.lowercase(),
                            threatType = MaliciousDomainEntity.THREAT_MALWARE,
                            sourceId = sourceId,
                            riskLevel = MaliciousDomainEntity.THREAT_RISK_LEVEL_HIGH
                        )
                    }
                }
                .distinctBy { it.domain }
            
            maliciousDomainDao.replaceDomainsForSource(sourceId, domains)
            return domains.size
        }
    }
    
    private suspend fun parseAndSaveTrackingDomains(sourceId: String, data: String): Int {
        DebugLog.d(LogTags.SYNC) { "Parsing tracking domains for $sourceId" }
        
        val domains = data.lines()
            .filter { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("!") }
            .map { line ->
                val domain = line.trim().lowercase()
                    .removePrefix("||")
                    .removeSuffix("^")
                    .split("/")[0]
                    .split(":")[0]
                
                MaliciousDomainEntity(
                    domain = domain,
                    threatType = MaliciousDomainEntity.THREAT_SPAM,
                    sourceId = sourceId,
                    riskLevel = MaliciousDomainEntity.THREAT_RISK_LEVEL_MEDIUM
                )
            }
            .filter { it.domain.contains(".") }
            .distinctBy { it.domain }
        
        DebugLog.d(LogTags.SYNC) { "Parsed ${domains.size} unique tracking domains" }
        
        maliciousDomainDao.replaceDomainsForSource(sourceId, domains)
        return domains.size
    }
    
    private suspend fun parseAndSaveAdDomains(sourceId: String, data: String): Int {
        DebugLog.d(LogTags.SYNC) { "Parsing ad domains for $sourceId" }
        
        val domains = data.lines()
            .filter { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("!") }
            .map { line ->
                val domain = line.trim().lowercase()
                    .removePrefix("||")
                    .removeSuffix("^")
                    .split("/")[0]
                    .split(":")[0]
                
                MaliciousDomainEntity(
                    domain = domain,
                    threatType = MaliciousDomainEntity.THREAT_SPAM,
                    sourceId = sourceId,
                    riskLevel = MaliciousDomainEntity.THREAT_RISK_LEVEL_LOW
                )
            }
            .filter { it.domain.contains(".") }
            .distinctBy { it.domain }
        
        DebugLog.d(LogTags.SYNC) { "Parsed ${domains.size} unique ad domains" }
        
        maliciousDomainDao.replaceDomainsForSource(sourceId, domains)
        return domains.size
    }
    
    private suspend fun parseAndSaveFilterRules(sourceId: String, data: String): Int {
        DebugLog.d(LogTags.SYNC) { "Parsing filter rules for $sourceId" }
        
        val rules = data.lines()
            .filter { it.isNotBlank() && !it.startsWith("!") && !it.startsWith("#") }
            .map { it.trim() }
            .filter { rule ->
                rule.startsWith("||") || 
                rule.startsWith("*") || 
                rule.contains("##") ||
                rule.contains("##+js")
            }
        
        DebugLog.d(LogTags.SYNC) { "Parsed ${rules.size} filter rules" }
        
        return rules.size
    }
    
    private fun extractDomain(url: String): String? {
        return try {
            val uri = java.net.URI(url)
            uri.host
        } catch (e: Exception) {
            val cleaned = url
                .removePrefix("http://")
                .removePrefix("https://")
                .split("/")[0]
                .split(":")[0]
            if (cleaned.contains(".")) cleaned else null
        }
    }
    
    suspend fun getSyncStatus(): Map<String, RiskDataSourceEntity> = withContext(Dispatchers.IO) {
        val sources = riskDataSourceDao.getEnabledSources()
        DebugLog.d(LogTags.SYNC) { "Getting sync status for ${sources.size} sources" }
        sources.associateBy { it.sourceId }
    }
    
    suspend fun needsSync(): Boolean = withContext(Dispatchers.IO) {
        val sources = riskDataSourceDao.getAutoUpdateSources()
        
        if (sources.isEmpty()) {
            DebugLog.d(LogTags.SYNC) { "No sources found, needs sync" }
            return@withContext true
        }
        
        val now = System.currentTimeMillis()
        
        val needsSync = sources.any { source ->
            val needsUpdate = source.lastSyncAt == null || 
                (now - source.lastSyncAt) > (source.updateIntervalHours * 60 * 60 * 1000L)
            
            if (needsUpdate) {
                val lastSync = source.lastSyncAt?.let { 
                    DebugLog.formatDuration(now - it) 
                } ?: "never"
                DebugLog.d(LogTags.SYNC) { 
                    "Source ${source.sourceId} needs sync (last: $lastSync, interval: ${source.updateIntervalHours}h)"
                }
            }
            
            needsUpdate
        }
        
        DebugLog.d(LogTags.SYNC) { "Needs sync: $needsSync" }
        needsSync
    }
}
