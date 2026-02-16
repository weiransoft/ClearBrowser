package com.clearbrowser.data.repository

import com.clearbrowser.data.database.dao.UserRuleDao
import com.clearbrowser.data.database.entity.UserRuleEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class UserRuleRepository(private val dao: UserRuleDao) {
    
    fun getAllRules(): Flow<List<UserRuleEntity>> = dao.getAllRules()
    
    fun getRulesByCategory(category: Int): Flow<List<UserRuleEntity>> = dao.getRulesByCategory(category)
    
    suspend fun getAllEnabledRules(): List<UserRuleEntity> = withContext(Dispatchers.IO) {
        dao.getAllEnabledRules()
    }
    
    suspend fun getRuleById(id: Long): UserRuleEntity? = withContext(Dispatchers.IO) {
        dao.getRuleById(id)
    }
    
    suspend fun insert(rule: UserRuleEntity): Long = withContext(Dispatchers.IO) {
        dao.insert(rule)
    }
    
    suspend fun update(rule: UserRuleEntity) = withContext(Dispatchers.IO) {
        dao.update(rule)
    }
    
    suspend fun delete(rule: UserRuleEntity) = withContext(Dispatchers.IO) {
        dao.delete(rule)
    }
    
    suspend fun deleteById(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteById(id)
    }
    
    suspend fun incrementHitCount(id: Long) = withContext(Dispatchers.IO) {
        dao.incrementHitCount(id)
    }
    
    suspend fun setEnabled(id: Long, enabled: Boolean) = withContext(Dispatchers.IO) {
        dao.setEnabled(id, enabled)
    }
}
