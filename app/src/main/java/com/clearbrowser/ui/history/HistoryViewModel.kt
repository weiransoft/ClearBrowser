package com.clearbrowser.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearbrowser.data.database.entity.HistoryEntity
import com.clearbrowser.data.repository.HistoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val historyRepository: HistoryRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val _isLoading = MutableStateFlow(false)
    
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    val historyItems: StateFlow<List<HistoryAdapter.HistoryItem>> = searchQuery
        .debounce(300)
        .flatMapLatest { query ->
            if (query.isBlank()) {
                historyRepository.getRecentHistory(100)
            } else {
                historyRepository.searchHistory("%$query%", 50)
            }.map { entities ->
                entities.map { it.toHistoryItem() }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun deleteHistoryItem(item: HistoryAdapter.HistoryItem) {
        viewModelScope.launch {
            historyRepository.deleteByUrl(item.url)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            _isLoading.value = true
            historyRepository.deleteAll()
            _isLoading.value = false
        }
    }
}

fun HistoryEntity.toHistoryItem(): HistoryAdapter.HistoryItem {
    return HistoryAdapter.HistoryItem(
        id = id,
        url = url,
        title = title,
        visitedAt = visitedAt
    )
}
