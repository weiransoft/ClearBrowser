package com.clearbrowser.data.database.dao

import androidx.room.*
import com.clearbrowser.data.database.entity.BlockStatisticsEntity
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.*

@Dao
interface BlockStatisticsDao {
    
    @Query("SELECT * FROM block_statistics WHERE date = :date")
    suspend fun getByDate(date: String): BlockStatisticsEntity?
    
    @Query("SELECT * FROM block_statistics ORDER BY date DESC LIMIT :limit")
    fun getRecentStatistics(limit: Int = 7): Flow<List<BlockStatisticsEntity>>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(statistics: BlockStatisticsEntity)
    
    @Update
    suspend fun update(statistics: BlockStatisticsEntity)
    
    @Query("UPDATE block_statistics SET adsBlocked = adsBlocked + 1 WHERE date = :date")
    suspend fun incrementAdsBlocked(date: String)
    
    @Query("UPDATE block_statistics SET trackersBlocked = trackersBlocked + 1 WHERE date = :date")
    suspend fun incrementTrackersBlocked(date: String)
    
    @Query("UPDATE block_statistics SET threatsBlocked = threatsBlocked + 1 WHERE date = :date")
    suspend fun incrementThreatsBlocked(date: String)
    
    @Query("UPDATE block_statistics SET popupsBlocked = popupsBlocked + 1 WHERE date = :date")
    suspend fun incrementPopupsBlocked(date: String)
    
    @Transaction
    suspend fun recordAdBlocked() {
        val today = getCurrentDate()
        val existing = getByDate(today)
        if (existing == null) {
            insert(BlockStatisticsEntity(date = today, adsBlocked = 1))
        } else {
            incrementAdsBlocked(today)
        }
    }
    
    @Transaction
    suspend fun recordTrackerBlocked() {
        val today = getCurrentDate()
        val existing = getByDate(today)
        if (existing == null) {
            insert(BlockStatisticsEntity(date = today, trackersBlocked = 1))
        } else {
            incrementTrackersBlocked(today)
        }
    }
    
    @Transaction
    suspend fun recordThreatBlocked() {
        val today = getCurrentDate()
        val existing = getByDate(today)
        if (existing == null) {
            insert(BlockStatisticsEntity(date = today, threatsBlocked = 1))
        } else {
            incrementThreatsBlocked(today)
        }
    }
    
    @Query("SELECT SUM(adsBlocked) FROM block_statistics")
    fun getTotalAdsBlocked(): Flow<Int?>
    
    @Query("SELECT SUM(trackersBlocked) FROM block_statistics")
    fun getTotalTrackersBlocked(): Flow<Int?>
    
    @Query("SELECT SUM(threatsBlocked) FROM block_statistics")
    fun getTotalThreatsBlocked(): Flow<Int?>
    
    companion object {
        private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        
        fun getCurrentDate(): String = dateFormat.format(Date())
    }
}
