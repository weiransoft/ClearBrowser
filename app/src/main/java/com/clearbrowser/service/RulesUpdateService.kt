package com.clearbrowser.service

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.clearbrowser.ClearBrowserApp
import com.clearbrowser.R
import com.clearbrowser.data.database.entity.FilterRuleEntity
import com.clearbrowser.data.database.entity.MaliciousUrlEntity
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class RulesUpdateService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    private val adBlockRuleSources = listOf(
        RuleSource("easylist", "https://easylist-downloads.adblockplus.org/easylist.txt", RuleType.AD_BLOCK),
        RuleSource("easyprivacy", "https://easylist-downloads.adblockplus.org/easyprivacy.txt", RuleType.PRIVACY),
        RuleSource("fanboy-annoyance", "https://easylist-downloads.adblockplus.org/fanboy-annoyance.txt", RuleType.ANNOYANCE),
        RuleSource("fanboy-social", "https://easylist-downloads.adblockplus.org/fanboy-social.txt", RuleType.SOCIAL),
        RuleSource("adguard-base", "https://filters.adtidy.org/extension/chromium/filters/2.txt", RuleType.AD_BLOCK),
        RuleSource("adguard-tracking", "https://filters.adtidy.org/extension/chromium/filters/3.txt", RuleType.PRIVACY),
        RuleSource("adguard-annoyances", "https://filters.adtidy.org/extension/chromium/filters/14.txt", RuleType.ANNOYANCE)
    )

    private val maliciousDomainSources = listOf(
        RuleSource("malwaredomains", "https://mirror1.malwaredomains.com/files/justdomains", RuleType.MALICIOUS),
        RuleSource("phishing-army", "https://phishing.army/download/phishing_army_blocklist_extended.txt", RuleType.MALICIOUS),
        RuleSource("urlhaus", "https://urlhaus.abuse.ch/downloads/hostfile/", RuleType.MALICIOUS),
        RuleSource("spam404", "https://raw.githubusercontent.com/Dawsey21/Lists/main/main-blacklist.txt", RuleType.MALICIOUS),
        RuleSource("stevenblack-hosts", "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts", RuleType.MALICIOUS)
    )

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        DebugLog.d(LogTags.RULES_UPDATE) { "RulesUpdateService started" }
        
        val notification = createNotification("正在更新规则库...")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID, 
                notification, 
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        
        serviceScope.launch {
            try {
                updateAllRules()
            } catch (e: Exception) {
                DebugLog.e(LogTags.RULES_UPDATE, "Failed to update rules", e)
            } finally {
                stopSelf(startId)
            }
        }
        
        return START_NOT_STICKY
    }

    private suspend fun updateAllRules() {
        DebugLog.d(LogTags.RULES_UPDATE) { "Starting rules update" }
        
        val startTime = System.currentTimeMillis()
        val database = ClearBrowserApp.instance.database
        val filterRuleDao = database.filterRuleDao()
        val maliciousUrlDao = database.maliciousUrlDao()
        
        var totalAdBlockRules = 0
        var totalMaliciousDomains = 0
        
        updateNotification("正在下载广告拦截规则...")
        
        adBlockRuleSources.forEach { source ->
            try {
                DebugLog.d(LogTags.RULES_UPDATE) { "Updating adblock rules from ${source.name}" }
                
                val rules = downloadAdBlockRules(source.url)
                if (rules.isNotEmpty()) {
                    filterRuleDao.deleteByList(source.name)
                    
                    val entities = rules.map { ruleText ->
                        FilterRuleEntity(
                            ruleText = ruleText,
                            ruleType = getRuleType(ruleText),
                            listName = source.name
                        )
                    }
                    
                    filterRuleDao.insertAll(entities)
                    totalAdBlockRules += entities.size
                    
                    DebugLog.d(LogTags.RULES_UPDATE) { 
                        "Updated ${entities.size} adblock rules from ${source.name}"
                    }
                }
            } catch (e: Exception) {
                DebugLog.e(LogTags.RULES_UPDATE, "Failed to update ${source.name}", e)
            }
        }
        
        updateNotification("正在下载恶意域名数据库...")
        
        maliciousDomainSources.forEach { source ->
            try {
                DebugLog.d(LogTags.RULES_UPDATE) { "Updating malicious domains from ${source.name}" }
                
                val domains = downloadMaliciousDomains(source.url)
                if (domains.isNotEmpty()) {
                    val entities = domains.map { domain ->
                        MaliciousUrlEntity(
                            urlHash = hashUrl(domain),
                            url = domain,
                            threatType = MaliciousUrlEntity.THREAT_MALWARE,
                            riskScore = 80
                        )
                    }
                    
                    maliciousUrlDao.insertAll(entities)
                    totalMaliciousDomains += entities.size
                    
                    DebugLog.d(LogTags.RULES_UPDATE) { 
                        "Updated ${entities.size} malicious domains from ${source.name}"
                    }
                }
            } catch (e: Exception) {
                DebugLog.e(LogTags.RULES_UPDATE, "Failed to update malicious domains from ${source.name}", e)
            }
        }
        
        val duration = System.currentTimeMillis() - startTime
        val message = buildString {
            append("广告规则: $totalAdBlockRules 条\n")
            append("恶意域名: $totalMaliciousDomains 条")
        }
        updateNotification(message)
        
        DebugLog.d(LogTags.RULES_UPDATE) { 
            "Rules update completed in ${DebugLog.formatDuration(duration)}: $totalAdBlockRules adblock rules, $totalMaliciousDomains malicious domains"
        }
        
        ClearBrowserApp.instance.adBlockerEngine.loadRules()
        ClearBrowserApp.instance.maliciousLinkDetector.loadBlacklist()
        
        saveLastUpdateTime()
    }

    private fun downloadAdBlockRules(url: String): List<String> {
        DebugLog.d(LogTags.NETWORK) { "Downloading adblock rules: $url" }
        
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "ClearBrowser/1.0")
            .build()
        
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                DebugLog.w(LogTags.NETWORK) { "Failed to download rules from $url: ${response.code}" }
                return emptyList()
            }
            
            val body = response.body?.string() ?: return emptyList()
            val rules = body.lines()
                .filter { line -> 
                    line.isNotBlank() && 
                    !line.startsWith("!") && 
                    !line.startsWith("[") &&
                    !line.startsWith("#") &&
                    line.length < 500
                }
                .distinct()
            
            DebugLog.d(LogTags.NETWORK) { "Downloaded ${rules.size} rules from $url" }
            rules
        }
    }

    private fun downloadMaliciousDomains(url: String): List<String> {
        DebugLog.d(LogTags.NETWORK) { "Downloading malicious domains: $url" }
        
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "ClearBrowser/1.0")
            .build()
        
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                DebugLog.w(LogTags.NETWORK) { "Failed to download malicious domains from $url: ${response.code}" }
                return emptyList()
            }
            
            val body = response.body?.string() ?: return emptyList()
            val domains = body.lines()
                .map { line -> line.trim() }
                .filter { line ->
                    line.isNotBlank() &&
                    !line.startsWith("#") &&
                    !line.startsWith("127.0.0.1") &&
                    !line.startsWith("0.0.0.0") &&
                    !line.startsWith("::1") &&
                    line.contains(".") &&
                    !line.contains("localhost") &&
                    line.length < 100
                }
                .map { line ->
                    if (line.contains(" ") || line.contains("\t")) {
                        line.substringAfterLast(" ").substringAfterLast("\t")
                    } else {
                        line
                    }
                }
                .filter { it.contains(".") }
                .distinct()
            
            DebugLog.d(LogTags.NETWORK) { "Downloaded ${domains.size} domains from $url" }
            domains
        }
    }

    private fun getRuleType(ruleText: String): Int {
        return when {
            ruleText.contains("##+js(") -> FilterRuleEntity.TYPE_SCRIPT
            ruleText.contains("##") -> FilterRuleEntity.TYPE_CSS
            else -> FilterRuleEntity.TYPE_URL
        }
    }

    private fun hashUrl(url: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest(url.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun createNotification(contentText: String): Notification {
        return NotificationCompat.Builder(this, ClearBrowserApp.CHANNEL_RULES_UPDATE)
            .setContentTitle(getString(R.string.notification_channel_rules_update))
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_refresh)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(100, 0, true)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(message: String) {
        val notification = NotificationCompat.Builder(this, ClearBrowserApp.CHANNEL_RULES_UPDATE)
            .setContentTitle(getString(R.string.notification_channel_rules_update))
            .setContentText(message)
            .setSmallIcon(R.drawable.ic_refresh)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(0, 0, false)
            .setOngoing(false)
            .build()
        
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun saveLastUpdateTime() {
        val prefs = getSharedPreferences("rules_update", Context.MODE_PRIVATE)
        prefs.edit().putLong("last_update", System.currentTimeMillis()).apply()
        DebugLog.d(LogTags.RULES_UPDATE) { "Last update time saved" }
    }

    data class RuleSource(
        val name: String,
        val url: String,
        val type: RuleType
    )

    enum class RuleType {
        AD_BLOCK,
        PRIVACY,
        ANNOYANCE,
        SOCIAL,
        MALICIOUS
    }

    companion object {
        private const val NOTIFICATION_ID = 1001
        
        const val ACTION_UPDATE_RULES = "com.clearbrowser.action.UPDATE_RULES"
        
        fun start(context: Context) {
            DebugLog.d(LogTags.RULES_UPDATE) { "Starting RulesUpdateService" }
            val intent = Intent(context, RulesUpdateService::class.java)
            intent.action = ACTION_UPDATE_RULES
            context.startForegroundService(intent)
        }
        
        fun getLastUpdateTime(context: Context): Long {
            val prefs = context.getSharedPreferences("rules_update", Context.MODE_PRIVATE)
            return prefs.getLong("last_update", 0)
        }
        
        fun shouldUpdate(context: Context): Boolean {
            val lastUpdate = getLastUpdateTime(context)
            val oneDayMillis = 24 * 60 * 60 * 1000L
            val shouldUpdate = System.currentTimeMillis() - lastUpdate > oneDayMillis
            
            DebugLog.d(LogTags.RULES_UPDATE) { 
                "Should update: $shouldUpdate (last update: ${DebugLog.formatDuration(System.currentTimeMillis() - lastUpdate)} ago)"
            }
            
            return shouldUpdate
        }
    }
}
