package com.clearbrowser.data.database.dao

import androidx.room.*
import com.clearbrowser.data.database.entity.MaliciousDomainEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MaliciousDomainDao {
    
    @Query("SELECT * FROM malicious_domains ORDER BY domain ASC")
    fun getAllDomains(): Flow<List<MaliciousDomainEntity>>
    
    @Query("SELECT * FROM malicious_domains ORDER BY domain ASC")
    suspend fun getAllDomainsList(): List<MaliciousDomainEntity>
    
    @Query("SELECT * FROM malicious_domains WHERE domain = :domain LIMIT 1")
    suspend fun getDomain(domain: String): MaliciousDomainEntity?
    
    @Query("SELECT * FROM malicious_domains WHERE threatType = :threatType")
    suspend fun getDomainsByThreatType(threatType: Int): List<MaliciousDomainEntity>
    
    @Query("SELECT * FROM malicious_domains WHERE sourceId = :sourceId")
    suspend fun getDomainsBySource(sourceId: String): List<MaliciousDomainEntity>
    
    @Query("SELECT EXISTS(SELECT 1 FROM malicious_domains WHERE domain = :domain)")
    suspend fun isMalicious(domain: String): Boolean
    
    @Query("SELECT * FROM malicious_domains WHERE domain IN (:domains)")
    suspend fun getMaliciousDomains(domains: List<String>): List<MaliciousDomainEntity>
    
    @Query("SELECT COUNT(*) FROM malicious_domains")
    suspend fun getCount(): Int
    
    @Query("SELECT COUNT(*) FROM malicious_domains WHERE sourceId = :sourceId")
    suspend fun getCountBySource(sourceId: String): Int
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(domain: MaliciousDomainEntity): Long
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(domains: List<MaliciousDomainEntity>)
    
    @Update
    suspend fun update(domain: MaliciousDomainEntity)
    
    @Query("DELETE FROM malicious_domains WHERE domain = :domain")
    suspend fun deleteByDomain(domain: String)
    
    @Query("DELETE FROM malicious_domains WHERE sourceId = :sourceId")
    suspend fun deleteBySource(sourceId: String)
    
    @Query("DELETE FROM malicious_domains")
    suspend fun deleteAll()
    
    @Transaction
    suspend fun replaceDomainsForSource(sourceId: String, domains: List<MaliciousDomainEntity>) {
        deleteBySource(sourceId)
        insertAll(domains)
    }
}
