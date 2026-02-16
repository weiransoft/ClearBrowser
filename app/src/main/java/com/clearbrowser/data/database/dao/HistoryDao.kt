package com.clearbrowser.data.database.dao

import androidx.room.*
import com.clearbrowser.data.database.entity.HistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    
    @Query("SELECT * FROM history ORDER BY visitedAt DESC LIMIT :limit")
    fun getRecent(limit: Int = 100): Flow<List<HistoryEntity>>
    
    @Query("SELECT * FROM history WHERE url = :url ORDER BY visitedAt DESC LIMIT 1")
    suspend fun getByUrl(url: String): HistoryEntity?
    
    @Query("SELECT * FROM history WHERE title LIKE :query OR url LIKE :query ORDER BY visitedAt DESC LIMIT :limit")
    fun search(query: String, limit: Int = 20): Flow<List<HistoryEntity>>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(history: HistoryEntity): Long
    
    @Update
    suspend fun update(history: HistoryEntity)
    
    @Delete
    suspend fun delete(history: HistoryEntity)
    
    @Query("DELETE FROM history WHERE url = :url")
    suspend fun deleteByUrl(url: String)
    
    @Query("DELETE FROM history WHERE visitedAt < :threshold")
    suspend fun deleteOlderThan(threshold: Long)
    
    @Query("DELETE FROM history")
    suspend fun deleteAll()
    
    @Query("SELECT DISTINCT url FROM history WHERE url LIKE :prefix ORDER BY visitedAt DESC LIMIT :limit")
    suspend fun getAutoCompleteSuggestions(prefix: String, limit: Int = 5): List<String>
}
