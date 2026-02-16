package com.clearbrowser.data.database.dao

import androidx.room.*
import com.clearbrowser.data.database.entity.MaliciousUrlEntity

@Dao
interface MaliciousUrlDao {
    
    @Query("SELECT * FROM malicious_url_cache WHERE urlHash = :urlHash")
    suspend fun getByHash(urlHash: String): MaliciousUrlEntity?
    
    @Query("SELECT * FROM malicious_url_cache WHERE url = :url")
    suspend fun getByUrl(url: String): MaliciousUrlEntity?
    
    @Query("SELECT EXISTS(SELECT 1 FROM malicious_url_cache WHERE urlHash = :urlHash AND riskScore >= :minRiskScore)")
    suspend fun isMalicious(urlHash: String, minRiskScore: Int = 50): Boolean
    
    @Query("SELECT url FROM malicious_url_cache WHERE url NOT LIKE '%/%' AND url LIKE '%.%' LIMIT :limit")
    suspend fun getDomains(limit: Int = 100000): List<String>
    
    @Query("SELECT * FROM malicious_url_cache LIMIT :limit OFFSET :offset")
    suspend fun getPaged(limit: Int, offset: Int): List<MaliciousUrlEntity>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: MaliciousUrlEntity)
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<MaliciousUrlEntity>)
    
    @Query("DELETE FROM malicious_url_cache WHERE lastChecked < :threshold")
    suspend fun deleteOldEntries(threshold: Long)
    
    @Query("DELETE FROM malicious_url_cache")
    suspend fun deleteAll()
    
    @Query("SELECT COUNT(*) FROM malicious_url_cache")
    suspend fun getCount(): Int
}
