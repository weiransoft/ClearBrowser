package com.clearbrowser.data.database.dao

import androidx.room.*
import com.clearbrowser.data.database.entity.RiskDataSourceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RiskDataSourceDao {
    
    @Query("SELECT * FROM risk_data_sources ORDER BY name ASC")
    fun getAllSources(): Flow<List<RiskDataSourceEntity>>
    
    @Query("SELECT * FROM risk_data_sources WHERE isEnabled = 1 ORDER BY name ASC")
    suspend fun getEnabledSources(): List<RiskDataSourceEntity>
    
    @Query("SELECT * FROM risk_data_sources WHERE autoUpdate = 1 AND isEnabled = 1")
    suspend fun getAutoUpdateSources(): List<RiskDataSourceEntity>
    
    @Query("SELECT * FROM risk_data_sources WHERE sourceId = :sourceId")
    suspend fun getSourceById(sourceId: String): RiskDataSourceEntity?
    
    @Query("SELECT * FROM risk_data_sources WHERE type = :type")
    suspend fun getSourcesByType(type: Int): List<RiskDataSourceEntity>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(source: RiskDataSourceEntity): Long
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sources: List<RiskDataSourceEntity>)
    
    @Update
    suspend fun update(source: RiskDataSourceEntity)
    
    @Query("UPDATE risk_data_sources SET lastSyncAt = :lastSyncAt, lastSyncSuccess = :success, lastSyncCount = :count, checksum = :checksum WHERE sourceId = :sourceId")
    suspend fun updateSyncStatus(sourceId: String, lastSyncAt: Long, success: Boolean, count: Int, checksum: String?)
    
    @Query("UPDATE risk_data_sources SET isEnabled = :enabled WHERE sourceId = :sourceId")
    suspend fun setEnabled(sourceId: String, enabled: Boolean)
    
    @Query("UPDATE risk_data_sources SET autoUpdate = :autoUpdate WHERE sourceId = :sourceId")
    suspend fun setAutoUpdate(sourceId: String, autoUpdate: Boolean)
    
    @Delete
    suspend fun delete(source: RiskDataSourceEntity)
    
    @Query("DELETE FROM risk_data_sources WHERE sourceId = :sourceId")
    suspend fun deleteById(sourceId: String)
    
    @Query("DELETE FROM risk_data_sources")
    suspend fun deleteAll()
}
