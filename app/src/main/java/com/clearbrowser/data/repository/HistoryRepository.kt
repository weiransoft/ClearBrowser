package com.clearbrowser.data.repository

import com.clearbrowser.data.database.dao.HistoryDao
import com.clearbrowser.data.database.entity.HistoryEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HistoryRepository @Inject constructor(
    private val historyDao: HistoryDao
) {
    fun getRecentHistory(limit: Int = 100): Flow<List<HistoryEntity>> {
        return historyDao.getRecent(limit)
    }

    fun searchHistory(query: String, limit: Int = 20): Flow<List<HistoryEntity>> {
        return historyDao.search(query, limit)
    }

    suspend fun addHistory(url: String, title: String?) {
        val history = HistoryEntity(url = url, title = title)
        historyDao.insert(history)
    }

    suspend fun deleteByUrl(url: String) {
        historyDao.deleteByUrl(url)
    }

    suspend fun deleteAll() {
        historyDao.deleteAll()
    }

    suspend fun deleteOlderThan(threshold: Long) {
        historyDao.deleteOlderThan(threshold)
    }

    suspend fun getAutoCompleteSuggestions(prefix: String, limit: Int = 5): List<String> {
        return historyDao.getAutoCompleteSuggestions(prefix, limit)
    }
}
