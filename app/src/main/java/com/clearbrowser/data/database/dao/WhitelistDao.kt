package com.clearbrowser.data.database.dao

import androidx.room.*
import com.clearbrowser.data.database.entity.WhitelistEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WhitelistDao {
    
    @Query("SELECT * FROM whitelist")
    fun getAll(): Flow<List<WhitelistEntity>>
    
    @Query("SELECT * FROM whitelist WHERE whitelistType = :type")
    suspend fun getByType(type: Int): List<WhitelistEntity>
    
    @Query("SELECT EXISTS(SELECT 1 FROM whitelist WHERE domain = :domain)")
    suspend fun isWhitelisted(domain: String): Boolean
    
    @Query("SELECT EXISTS(SELECT 1 FROM whitelist WHERE domain = :domain AND whitelistType = :type)")
    suspend fun isWhitelisted(domain: String, type: Int): Boolean
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: WhitelistEntity): Long
    
    @Delete
    suspend fun delete(entity: WhitelistEntity)
    
    @Query("DELETE FROM whitelist WHERE domain = :domain")
    suspend fun deleteByDomain(domain: String)
    
    @Query("DELETE FROM whitelist")
    suspend fun deleteAll()
}
