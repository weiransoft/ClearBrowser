package com.clearbrowser.data.repository

import com.clearbrowser.data.database.dao.MaliciousDomainDao
import com.clearbrowser.data.database.dao.RiskDataSourceDao
import com.clearbrowser.data.database.entity.MaliciousDomainEntity
import com.clearbrowser.data.database.entity.RiskDataSourceEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class RiskDataSourceRepository(private val dao: RiskDataSourceDao) {
    
    fun getAllSources(): Flow<List<RiskDataSourceEntity>> = dao.getAllSources()
    
    suspend fun getEnabledSources(): List<RiskDataSourceEntity> = withContext(Dispatchers.IO) {
        dao.getEnabledSources()
    }
    
    suspend fun getAutoUpdateSources(): List<RiskDataSourceEntity> = withContext(Dispatchers.IO) {
        dao.getAutoUpdateSources()
    }
    
    suspend fun getSourceById(sourceId: String): RiskDataSourceEntity? = withContext(Dispatchers.IO) {
        dao.getSourceById(sourceId)
    }
    
    suspend fun insert(source: RiskDataSourceEntity): Long = withContext(Dispatchers.IO) {
        dao.insert(source)
    }
    
    suspend fun insertAll(sources: List<RiskDataSourceEntity>) = withContext(Dispatchers.IO) {
        dao.insertAll(sources)
    }
    
    suspend fun update(source: RiskDataSourceEntity) = withContext(Dispatchers.IO) {
        dao.update(source)
    }
    
    suspend fun updateSyncStatus(sourceId: String, lastSyncAt: Long, success: Boolean, count: Int, checksum: String?) = 
        withContext(Dispatchers.IO) {
            dao.updateSyncStatus(sourceId, lastSyncAt, success, count, checksum)
        }
    
    suspend fun setEnabled(sourceId: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        dao.setEnabled(sourceId, enabled)
    }
    
    suspend fun setAutoUpdate(sourceId: String, autoUpdate: Boolean) = withContext(Dispatchers.IO) {
        dao.setAutoUpdate(sourceId, autoUpdate)
    }
    
    suspend fun delete(source: RiskDataSourceEntity) = withContext(Dispatchers.IO) {
        dao.delete(source)
    }
}

class MaliciousDomainRepository(private val dao: MaliciousDomainDao) {
    
    fun getAllDomains(): Flow<List<MaliciousDomainEntity>> = dao.getAllDomains()
    
    suspend fun getDomain(domain: String): MaliciousDomainEntity? = withContext(Dispatchers.IO) {
        dao.getDomain(domain)
    }
    
    suspend fun isMalicious(domain: String): Boolean = withContext(Dispatchers.IO) {
        dao.isMalicious(domain.lowercase())
    }
    
    suspend fun getMaliciousDomains(domains: List<String>): List<MaliciousDomainEntity> = withContext(Dispatchers.IO) {
        dao.getMaliciousDomains(domains.map { it.lowercase() })
    }
    
    suspend fun getCount(): Int = withContext(Dispatchers.IO) {
        dao.getCount()
    }
    
    suspend fun insert(domain: MaliciousDomainEntity): Long = withContext(Dispatchers.IO) {
        dao.insert(domain)
    }
    
    suspend fun insertAll(domains: List<MaliciousDomainEntity>) = withContext(Dispatchers.IO) {
        dao.insertAll(domains)
    }
    
    suspend fun replaceDomainsForSource(sourceId: String, domains: List<MaliciousDomainEntity>) = withContext(Dispatchers.IO) {
        dao.replaceDomainsForSource(sourceId, domains)
    }
    
    suspend fun deleteBySource(sourceId: String) = withContext(Dispatchers.IO) {
        dao.deleteBySource(sourceId)
    }
}
