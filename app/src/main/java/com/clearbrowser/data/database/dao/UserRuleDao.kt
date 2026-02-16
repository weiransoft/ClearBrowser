package com.clearbrowser.data.database.dao

import androidx.room.*
import com.clearbrowser.data.database.entity.UserRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserRuleDao {
    
    @Query("SELECT * FROM user_rules ORDER BY createdAt DESC")
    fun getAllRules(): Flow<List<UserRuleEntity>>
    
    @Query("SELECT * FROM user_rules WHERE category = :category ORDER BY createdAt DESC")
    fun getRulesByCategory(category: Int): Flow<List<UserRuleEntity>>
    
    @Query("SELECT * FROM user_rules WHERE isEnabled = 1")
    suspend fun getAllEnabledRules(): List<UserRuleEntity>
    
    @Query("SELECT * FROM user_rules WHERE ruleType = :type AND isEnabled = 1")
    suspend fun getRulesByType(type: Int): List<UserRuleEntity>
    
    @Query("SELECT * FROM user_rules WHERE id = :id")
    suspend fun getRuleById(id: Long): UserRuleEntity?
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: UserRuleEntity): Long
    
    @Update
    suspend fun update(rule: UserRuleEntity)
    
    @Delete
    suspend fun delete(rule: UserRuleEntity)
    
    @Query("DELETE FROM user_rules WHERE id = :id")
    suspend fun deleteById(id: Long)
    
    @Query("UPDATE user_rules SET hitCount = hitCount + 1, lastHitAt = :timestamp WHERE id = :id")
    suspend fun incrementHitCount(id: Long, timestamp: Long = System.currentTimeMillis())
    
    @Query("UPDATE user_rules SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)
    
    @Query("SELECT COUNT(*) FROM user_rules")
    fun getRuleCount(): Flow<Int>
}
