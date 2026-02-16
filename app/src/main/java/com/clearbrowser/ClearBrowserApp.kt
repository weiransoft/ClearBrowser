package com.clearbrowser

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.clearbrowser.data.database.AppDatabase
import com.clearbrowser.data.preferences.UserPreferences
import com.clearbrowser.security.adblocker.AdBlockerEngine
import com.clearbrowser.security.detection.ThreatDetectionEngine
import com.clearbrowser.security.malicious.MaliciousLinkDetector
import com.clearbrowser.security.privacy.TrackingBlocker
import com.clearbrowser.security.whitelist.SiteWhitelistManager
import com.clearbrowser.service.RulesUpdateService
import com.clearbrowser.sync.RiskDataSyncWorker
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.GlobalExceptionHandler
import com.clearbrowser.util.LogTags
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ClearBrowser Application
 * 
 * Main application class for ClearBrowser, responsible for:
 * - Initializing security modules (AdBlocker, MaliciousLinkDetector, TrackingBlocker)
 * - Setting up ThreatDetectionEngine with filter rules
 * - Scheduling risk data synchronization
 * - Creating notification channels
 * - Managing application-wide dependencies via Hilt
 * 
 * @author ClearBrowser Team
 * @since 1.0.0
 */
@HiltAndroidApp
class ClearBrowserApp : Application() {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Inject
    lateinit var database: AppDatabase
    
    @Inject
    lateinit var userPreferences: UserPreferences
    
    @Inject
    lateinit var adBlockerEngine: AdBlockerEngine
    
    @Inject
    lateinit var maliciousLinkDetector: MaliciousLinkDetector
    
    @Inject
    lateinit var trackingBlocker: TrackingBlocker

    override fun onCreate() {
        super.onCreate()
        instance = this
        
        DebugLog.d(LogTags.APP) { "ClearBrowser application starting" }
        
        GlobalExceptionHandler.init(this)

        createNotificationChannels()
        initSecurityModules()
        initRiskDataSync()
        checkAndScheduleUpdate()
    }

    /**
     * Initializes all security modules asynchronously.
     * 
     * This includes:
     * - Site whitelist manager
     * - Ad blocker engine with filter rules
     * - Malicious link detector with blacklist
     * - Tracking blocker with tracker list
     * - Threat detection engine with all rules
     */
    private fun initSecurityModules() {
        DebugLog.d(LogTags.APP) { "Initializing security modules" }
        
        applicationScope.launch {
            try {
                val startTime = System.currentTimeMillis()
                
                SiteWhitelistManager.initialize(this@ClearBrowserApp)
                
                adBlockerEngine.loadRules()
                maliciousLinkDetector.loadBlacklist()
                trackingBlocker.loadTrackers()
                
                initThreatDetectionEngine()
                
                val duration = System.currentTimeMillis() - startTime
                DebugLog.d(LogTags.APP) { 
                    "Security modules initialized successfully in ${DebugLog.formatDuration(duration)}"
                }
            } catch (e: Exception) {
                DebugLog.e(LogTags.APP, "Failed to initialize security modules", e)
            }
        }
    }
    
    /**
     * Initializes the ThreatDetectionEngine with all available rules.
     * 
     * Loads filter rules, user rules, and malicious domains from the database
     * and initializes the engine for threat detection.
     */
    private suspend fun initThreatDetectionEngine() {
        try {
            val filterRules = database.filterRuleDao().getAllEnabledRules()
            val userRules = database.userRuleDao().getAllEnabledRules()
            val maliciousDomains = database.maliciousDomainDao().getAllDomainsList()
            
            ThreatDetectionEngine.initialize(
                context = this@ClearBrowserApp,
                adBlocker = adBlockerEngine,
                maliciousDetector = maliciousLinkDetector,
                tracker = trackingBlocker,
                filterRules = filterRules,
                userRules = userRules,
                maliciousDomains = maliciousDomains
            )
            
            val stats = ThreatDetectionEngine.getRuleFeatureStats()
            DebugLog.d(LogTags.APP) { 
                "ThreatDetectionEngine initialized: features=${stats?.totalFeatures ?: 0}, " +
                "domains=${stats?.domainFeatures ?: 0}, patterns=${stats?.patterns ?: 0}"
            }
        } catch (e: Exception) {
            DebugLog.e(LogTags.APP, "Failed to initialize ThreatDetectionEngine", e)
        }
    }

    /**
     * Initializes periodic risk data synchronization.
     * 
     * Schedules a Worker to sync risk data every 24 hours.
     */
    private fun initRiskDataSync() {
        DebugLog.d(LogTags.APP) { "Initializing risk data sync" }
        
        applicationScope.launch {
            try {
                RiskDataSyncWorker.schedulePeriodic(this@ClearBrowserApp, 24)
                DebugLog.d(LogTags.APP) { "Risk data sync scheduled" }
            } catch (e: Exception) {
                DebugLog.e(LogTags.APP, "Failed to schedule risk data sync", e)
            }
        }
    }

    /**
     * Checks if rules need updating and starts the update service if necessary.
     */
    private fun checkAndScheduleUpdate() {
        applicationScope.launch {
            if (RulesUpdateService.shouldUpdate(this@ClearBrowserApp)) {
                DebugLog.d(LogTags.APP) { "Starting rules update service" }
                RulesUpdateService.start(this@ClearBrowserApp)
            } else {
                DebugLog.d(LogTags.APP) { "Rules are up to date" }
            }
        }
    }

    /**
     * Creates notification channels for Android O and above.
     * 
     * Channels created:
     * - Rules update notifications
     * - Download progress notifications
     * - Data sync notifications
     */
    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            DebugLog.d(LogTags.APP) { "Creating notification channels" }
            
            val notificationManager = getSystemService(NotificationManager::class.java)
            
            val updateChannel = NotificationChannel(
                CHANNEL_RULES_UPDATE,
                getString(R.string.notification_channel_rules_update),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_rules_update_desc)
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(updateChannel)

            val downloadChannel = NotificationChannel(
                CHANNEL_DOWNLOAD,
                getString(R.string.notification_channel_download),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_download_desc)
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(downloadChannel)
            
            val syncChannel = NotificationChannel(
                CHANNEL_SYNC,
                "数据同步",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "风险数据同步通知"
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(syncChannel)
            
            DebugLog.d(LogTags.APP) { "Notification channels created" }
        }
    }

    /**
     * Manually triggers a rules update.
     * 
     * Starts the RulesUpdateService to check for and download new rules.
     */
    fun triggerRulesUpdate() {
        DebugLog.d(LogTags.APP) { "Triggering rules update" }
        RulesUpdateService.start(this)
    }
    
    /**
     * Manually triggers a risk data synchronization.
     * 
     * Starts an immediate sync of risk data from configured sources.
     */
    fun triggerRiskDataSync() {
        DebugLog.d(LogTags.APP) { "Triggering risk data sync" }
        RiskDataSyncWorker.syncNow(this)
    }

    companion object {
        const val CHANNEL_RULES_UPDATE = "rules_update"
        const val CHANNEL_DOWNLOAD = "download"
        const val CHANNEL_SYNC = "risk_data_sync"

        lateinit var instance: ClearBrowserApp
            private set
    }
}
