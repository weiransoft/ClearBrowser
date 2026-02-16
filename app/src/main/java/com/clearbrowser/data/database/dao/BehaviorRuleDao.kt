package com.clearbrowser.data.database.dao

import androidx.room.*
import com.clearbrowser.data.database.entity.BehaviorRuleEntity
import com.clearbrowser.data.database.entity.ScriptRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BehaviorRuleDao {
    
    @Query("SELECT * FROM behavior_rules WHERE isEnabled = 1")
    suspend fun getAllEnabledRules(): List<BehaviorRuleEntity>
    
    @Query("SELECT * FROM behavior_rules WHERE ruleType = :type AND isEnabled = 1")
    suspend fun getRulesByType(type: String): List<BehaviorRuleEntity>
    
    @Query("SELECT * FROM behavior_rules WHERE ruleKey = :key")
    suspend fun getRuleByKey(key: String): BehaviorRuleEntity?
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: BehaviorRuleEntity)
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rules: List<BehaviorRuleEntity>)
    
    @Update
    suspend fun update(rule: BehaviorRuleEntity)
    
    @Delete
    suspend fun delete(rule: BehaviorRuleEntity)
    
    @Query("DELETE FROM behavior_rules")
    suspend fun deleteAll()
    
    @Query("SELECT COUNT(*) FROM behavior_rules")
    suspend fun getCount(): Int
}

@Dao
interface ScriptRuleDao {
    
    @Query("SELECT * FROM script_rules WHERE isEnabled = 1 ORDER BY priority ASC")
    suspend fun getAllEnabledScripts(): List<ScriptRuleEntity>
    
    @Query("SELECT * FROM script_rules WHERE scriptType = :type AND isEnabled = 1 ORDER BY priority ASC")
    suspend fun getScriptsByType(type: String): List<ScriptRuleEntity>
    
    @Query("SELECT * FROM script_rules WHERE ruleName = :name")
    suspend fun getScriptByName(name: String): ScriptRuleEntity?
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(script: ScriptRuleEntity)
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(scripts: List<ScriptRuleEntity>)
    
    @Update
    suspend fun update(script: ScriptRuleEntity)
    
    @Delete
    suspend fun delete(script: ScriptRuleEntity)
    
    @Query("DELETE FROM script_rules")
    suspend fun deleteAll()
    
    @Query("SELECT COUNT(*) FROM script_rules")
    suspend fun getCount(): Int
    
    @Query("SELECT * FROM script_rules WHERE isEnabled = 1 ORDER BY priority ASC")
    fun getAllEnabledScriptsFlow(): Flow<List<ScriptRuleEntity>>
}
