package com.clearbrowser.data.repository

import com.clearbrowser.data.database.dao.FilterRuleDao
import com.clearbrowser.data.database.entity.FilterRuleEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class FilterRuleRepository(private val dao: FilterRuleDao) {
    
    suspend fun getAllEnabledRules(): List<FilterRuleEntity> = withContext(Dispatchers.IO) {
        dao.getAllEnabledRules()
    }
    
    suspend fun getRulesByType(type: Int): List<FilterRuleEntity> = withContext(Dispatchers.IO) {
        dao.getRulesByType(type)
    }
    
    suspend fun getRulesByList(listName: String): List<FilterRuleEntity> = withContext(Dispatchers.IO) {
        dao.getRulesByList(listName)
    }
    
    suspend fun insert(rule: FilterRuleEntity): Long = withContext(Dispatchers.IO) {
        dao.insert(rule)
    }
    
    suspend fun insertAll(rules: List<FilterRuleEntity>) = withContext(Dispatchers.IO) {
        dao.insertAll(rules)
    }
    
    suspend fun update(rule: FilterRuleEntity) = withContext(Dispatchers.IO) {
        dao.update(rule)
    }
    
    suspend fun delete(rule: FilterRuleEntity) = withContext(Dispatchers.IO) {
        dao.delete(rule)
    }
    
    suspend fun deleteByList(listName: String) = withContext(Dispatchers.IO) {
        dao.deleteByList(listName)
    }
    
    suspend fun deleteAll() = withContext(Dispatchers.IO) {
        dao.deleteAll()
    }
}
