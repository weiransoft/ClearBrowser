package com.clearbrowser.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.clearbrowser.data.database.entity.ConfigEntryEntity

@Dao
interface ConfigDao {
    
    @Query("SELECT * FROM config_entries WHERE configKey = :key LIMIT 1")
    suspend fun getConfig(key: String): ConfigEntryEntity?
    
    @Query("SELECT * FROM config_entries WHERE category = :category")
    suspend fun getConfigsByCategory(category: String): List<ConfigEntryEntity>
    
    @Query("SELECT * FROM config_entries")
    suspend fun getAllConfigs(): List<ConfigEntryEntity>
    
    @Query("SELECT configValue FROM config_entries WHERE configKey = :key LIMIT 1")
    suspend fun getConfigValue(key: String): String?
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(config: ConfigEntryEntity): Long
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(configs: List<ConfigEntryEntity>)
    
    @Update
    suspend fun update(config: ConfigEntryEntity)
    
    @Query("UPDATE config_entries SET configValue = :value, updatedAt = :timestamp WHERE configKey = :key")
    suspend fun updateValue(key: String, value: String, timestamp: Long = System.currentTimeMillis())
    
    @Query("DELETE FROM config_entries WHERE configKey = :key")
    suspend fun delete(key: String)
    
    @Query("DELETE FROM config_entries WHERE category = :category")
    suspend fun deleteByCategory(category: String)
    
    @Query("DELETE FROM config_entries")
    suspend fun deleteAll()
    
    @Query("SELECT COUNT(*) FROM config_entries")
    suspend fun getCount(): Int
    
    @Query("SELECT EXISTS(SELECT 1 FROM config_entries WHERE configKey = :key LIMIT 1)")
    suspend fun exists(key: String): Boolean
    
    @Query("SELECT * FROM config_entries WHERE category IN (:categories)")
    suspend fun getConfigsByCategories(categories: List<String>): List<ConfigEntryEntity>
}
