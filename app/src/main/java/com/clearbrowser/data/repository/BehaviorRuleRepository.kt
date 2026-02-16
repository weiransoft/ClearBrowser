package com.clearbrowser.data.repository

import android.content.Context
import com.clearbrowser.data.database.AppDatabase
import com.clearbrowser.data.database.entity.BehaviorRuleEntity
import com.clearbrowser.data.database.entity.ScriptRuleEntity
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BehaviorRuleRepository(
    private val behaviorRuleDao: com.clearbrowser.data.database.dao.BehaviorRuleDao,
    private val scriptRuleDao: com.clearbrowser.data.database.dao.ScriptRuleDao
) {
    
    suspend fun getAllEnabledRules(): List<BehaviorRuleEntity> {
        return behaviorRuleDao.getAllEnabledRules()
    }
    
    suspend fun getRulesByType(type: String): List<BehaviorRuleEntity> {
        return behaviorRuleDao.getRulesByType(type)
    }
    
    suspend fun getScriptsByType(type: String): List<ScriptRuleEntity> {
        return scriptRuleDao.getScriptsByType(type)
    }
    
    suspend fun insertRule(rule: BehaviorRuleEntity) {
        behaviorRuleDao.insert(rule)
    }
    
    suspend fun insertScript(script: ScriptRuleEntity) {
        scriptRuleDao.insert(script)
    }
    
    suspend fun initializeDefaultRules(context: Context) {
        withContext(Dispatchers.IO) {
            val existingCount = behaviorRuleDao.getCount()
            if (existingCount > 0) {
                DebugLog.d(LogTags.SECURITY) { "Behavior rules already initialized: $existingCount rules" }
                return@withContext
            }
            
            val defaultRules = getDefaultRules()
            behaviorRuleDao.insertAll(defaultRules)
            
            val defaultScripts = getDefaultScripts()
            scriptRuleDao.insertAll(defaultScripts)
            
            DebugLog.d(LogTags.SECURITY) { 
                "Initialized ${defaultRules.size} behavior rules and ${defaultScripts.size} scripts" 
            }
        }
    }
    
    private fun getDefaultRules(): List<BehaviorRuleEntity> {
        return listOf(
            BehaviorRuleEntity(
                ruleKey = "suspicious_port_8007",
                ruleType = BehaviorRuleEntity.TYPE_PORT,
                pattern = "8007",
                riskScore = 50,
                description = "Suspicious port 8007"
            ),
            BehaviorRuleEntity(
                ruleKey = "suspicious_port_8008",
                ruleType = BehaviorRuleEntity.TYPE_PORT,
                pattern = "8008",
                riskScore = 50,
                description = "Suspicious port 8008"
            ),
            BehaviorRuleEntity(
                ruleKey = "suspicious_port_8080",
                ruleType = BehaviorRuleEntity.TYPE_PORT,
                pattern = "8080",
                riskScore = 50,
                description = "Suspicious port 8080"
            ),
            BehaviorRuleEntity(
                ruleKey = "suspicious_port_8888",
                ruleType = BehaviorRuleEntity.TYPE_PORT,
                pattern = "8888",
                riskScore = 50,
                description = "Suspicious port 8888"
            ),
            BehaviorRuleEntity(
                ruleKey = "suspicious_tld_tk",
                ruleType = BehaviorRuleEntity.TYPE_TLD,
                pattern = ".tk",
                riskScore = 35,
                description = "Suspicious TLD .tk"
            ),
            BehaviorRuleEntity(
                ruleKey = "suspicious_tld_ml",
                ruleType = BehaviorRuleEntity.TYPE_TLD,
                pattern = ".ml",
                riskScore = 35,
                description = "Suspicious TLD .ml"
            ),
            BehaviorRuleEntity(
                ruleKey = "suspicious_tld_ga",
                ruleType = BehaviorRuleEntity.TYPE_TLD,
                pattern = ".ga",
                riskScore = 35,
                description = "Suspicious TLD .ga"
            ),
            BehaviorRuleEntity(
                ruleKey = "suspicious_tld_cf",
                ruleType = BehaviorRuleEntity.TYPE_TLD,
                pattern = ".cf",
                riskScore = 35,
                description = "Suspicious TLD .cf"
            ),
            BehaviorRuleEntity(
                ruleKey = "suspicious_tld_gq",
                ruleType = BehaviorRuleEntity.TYPE_TLD,
                pattern = ".gq",
                riskScore = 35,
                description = "Suspicious TLD .gq"
            ),
            BehaviorRuleEntity(
                ruleKey = "url_pattern_date",
                ruleType = BehaviorRuleEntity.TYPE_URL_PATTERN,
                pattern = "\\d{1,2}[dD]\\d+[a-f0-9]+",
                riskScore = 40,
                description = "Date pattern in URL"
            ),
            BehaviorRuleEntity(
                ruleKey = "url_pattern_hex_subdomain",
                ruleType = BehaviorRuleEntity.TYPE_URL_PATTERN,
                pattern = "[/\\.]([a-f0-9]{10,})\\.",
                riskScore = 45,
                description = "Hex subdomain pattern"
            ),
            BehaviorRuleEntity(
                ruleKey = "class_pattern_random",
                ruleType = BehaviorRuleEntity.TYPE_CLASS_PATTERN,
                pattern = "^[a-z]{6,12}_[a-z]$",
                riskScore = 30,
                description = "Random class name pattern"
            )
        )
    }
    
    private fun getDefaultScripts(): List<ScriptRuleEntity> {
        return listOf(
            ScriptRuleEntity(
                ruleName = "core_protection",
                scriptType = ScriptRuleEntity.TYPE_PROTECTION,
                scriptContent = "CORE_PROTECTION_SCRIPT",
                priority = 0
            ),
            ScriptRuleEntity(
                ruleName = "ad_detection",
                scriptType = ScriptRuleEntity.TYPE_DETECTION,
                scriptContent = "AD_DETECTION_SCRIPT",
                priority = 1
            ),
            ScriptRuleEntity(
                ruleName = "clickjack_removal",
                scriptType = ScriptRuleEntity.TYPE_REMOVAL,
                scriptContent = "CLICKJACK_REMOVAL_SCRIPT",
                priority = 2
            ),
            ScriptRuleEntity(
                ruleName = "mutation_monitor",
                scriptType = ScriptRuleEntity.TYPE_MONITOR,
                scriptContent = "MUTATION_MONITOR_SCRIPT",
                priority = 3
            )
        )
    }
    
    companion object {
        @Volatile
        private var INSTANCE: BehaviorRuleRepository? = null
        
        fun getInstance(context: Context): BehaviorRuleRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: BehaviorRuleRepository(
                    AppDatabase.getInstance(context).behaviorRuleDao(),
                    AppDatabase.getInstance(context).scriptRuleDao()
                ).also { INSTANCE = it }
            }
        }
    }
}
