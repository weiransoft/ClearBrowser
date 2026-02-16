package com.clearbrowser.data.database.dao

import androidx.room.*
import com.clearbrowser.data.database.entity.FilterRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FilterRuleDao {
    
    @Query("SELECT * FROM filter_rules WHERE isEnabled = 1")
    suspend fun getAllEnabledRules(): List<FilterRuleEntity>
    
    @Query("SELECT * FROM filter_rules WHERE ruleType = :type AND isEnabled = 1")
    suspend fun getRulesByType(type: Int): List<FilterRuleEntity>
    
    @Query("SELECT * FROM filter_rules WHERE listName = :listName AND isEnabled = 1")
    suspend fun getRulesByList(listName: String): List<FilterRuleEntity>
    
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(rule: FilterRuleEntity): Long
    
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(rules: List<FilterRuleEntity>)
    
    @Update
    suspend fun update(rule: FilterRuleEntity)
    
    @Delete
    suspend fun delete(rule: FilterRuleEntity)
    
    @Query("DELETE FROM filter_rules WHERE listName = :listName")
    suspend fun deleteByList(listName: String)
    
    @Query("DELETE FROM filter_rules")
    suspend fun deleteAll()
    
    @Query("SELECT COUNT(*) FROM filter_rules")
    fun getRuleCount(): Flow<Int>
    
    @Query("SELECT COUNT(*) FROM filter_rules WHERE isEnabled = 1")
    suspend fun getEnabledCount(): Int
}
