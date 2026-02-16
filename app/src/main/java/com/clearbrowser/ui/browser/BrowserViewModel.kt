package com.clearbrowser.ui.browser

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearbrowser.data.preferences.UserPreferences
import com.clearbrowser.security.adblocker.AdBlockerEngine
import com.clearbrowser.security.malicious.MaliciousLinkDetector
import com.clearbrowser.security.privacy.TrackingBlocker
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BrowserUiState(
    val url: String = "",
    val title: String = "",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecure: Boolean = true,
    val blockedAdsCount: Int = 0,
    val blockedTrackersCount: Int = 0,
    val blockedThreatsCount: Int = 0,
    val errorMessage: String? = null,
    val isBookmark: Boolean = false,
    val isReadingMode: Boolean = false
)

@HiltViewModel
class BrowserViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userPreferences: UserPreferences,
    private val adBlockerEngine: AdBlockerEngine,
    private val maliciousLinkDetector: MaliciousLinkDetector,
    private val trackingBlocker: TrackingBlocker
) : ViewModel() {

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    private val _blockedAdsCount = MutableStateFlow(0)
    private val _blockedTrackersCount = MutableStateFlow(0)
    private val _blockedThreatsCount = MutableStateFlow(0)

    fun loadUrl(url: String) {
        DebugLog.d(LogTags.BROWSER) { "Loading URL: $url" }
        _uiState.value = _uiState.value.copy(
            url = url,
            isLoading = true,
            progress = 0,
            errorMessage = null
        )
    }

    fun onUrlChanged(url: String) {
        _uiState.value = _uiState.value.copy(url = url)
    }

    fun onTitleChanged(title: String) {
        _uiState.value = _uiState.value.copy(title = title)
    }

    fun onProgressChanged(progress: Int) {
        _uiState.value = _uiState.value.copy(
            progress = progress,
            isLoading = progress < 100
        )
    }

    fun onPageFinished(url: String) {
        DebugLog.d(LogTags.BROWSER) { "Page finished: $url" }
        _uiState.value = _uiState.value.copy(
            isLoading = false,
            progress = 100,
            blockedAdsCount = _blockedAdsCount.value,
            blockedTrackersCount = _blockedTrackersCount.value,
            blockedThreatsCount = _blockedThreatsCount.value
        )
        checkBookmark(url)
    }

    fun onPageStarted(url: String) {
        DebugLog.d(LogTags.BROWSER) { "Page started: $url" }
        _blockedAdsCount.value = 0
        _blockedTrackersCount.value = 0
        _blockedThreatsCount.value = 0
        _uiState.value = _uiState.value.copy(
            isLoading = true,
            progress = 0,
            blockedAdsCount = 0,
            blockedTrackersCount = 0,
            blockedThreatsCount = 0
        )
    }

    fun onError(error: String) {
        DebugLog.e(LogTags.BROWSER) { "Page error: $error" }
        _uiState.value = _uiState.value.copy(
            isLoading = false,
            errorMessage = error
        )
    }

    fun onNavigationStateChanged(canGoBack: Boolean, canGoForward: Boolean) {
        _uiState.value = _uiState.value.copy(
            canGoBack = canGoBack,
            canGoForward = canGoForward
        )
    }

    fun onAdBlocked(url: String) {
        _blockedAdsCount.value += 1
        DebugLog.v(LogTags.BROWSER) { "Ad blocked: $url (total: ${_blockedAdsCount.value})" }
    }

    fun onTrackerBlocked(url: String) {
        _blockedTrackersCount.value += 1
        DebugLog.v(LogTags.BROWSER) { "Tracker blocked: $url (total: ${_blockedTrackersCount.value})" }
    }

    fun onThreatBlocked(url: String) {
        _blockedThreatsCount.value += 1
        DebugLog.w(LogTags.BROWSER) { "Threat blocked: $url (total: ${_blockedThreatsCount.value})" }
    }

    fun toggleReadingMode() {
        val currentState = _uiState.value.isReadingMode
        _uiState.value = _uiState.value.copy(isReadingMode = !currentState)
        DebugLog.d(LogTags.BROWSER) { "Reading mode: ${!currentState}" }
    }

    fun toggleBookmark() {
        val url = _uiState.value.url
        if (url.isBlank()) return

        viewModelScope.launch {
            try {
                val isCurrentlyBookmarked = _uiState.value.isBookmark
                if (isCurrentlyBookmarked) {
                    userPreferences.removeBookmark(url)
                    _uiState.value = _uiState.value.copy(isBookmark = false)
                    DebugLog.d(LogTags.BROWSER) { "Bookmark removed: $url" }
                } else {
                    val title = _uiState.value.title.ifEmpty { url }
                    userPreferences.addBookmark(url, title)
                    _uiState.value = _uiState.value.copy(isBookmark = true)
                    DebugLog.d(LogTags.BROWSER) { "Bookmark added: $url" }
                }
            } catch (e: Exception) {
                DebugLog.e(LogTags.BROWSER, "Failed to toggle bookmark", e)
            }
        }
    }

    private fun checkBookmark(url: String) {
        viewModelScope.launch {
            try {
                val isBookmark = userPreferences.isBookmarked(url)
                _uiState.value = _uiState.value.copy(isBookmark = isBookmark)
            } catch (e: Exception) {
                DebugLog.e(LogTags.BROWSER, "Failed to check bookmark", e)
            }
        }
    }

    fun getBlockedStats(): Triple<Int, Int, Int> {
        return Triple(
            _blockedAdsCount.value,
            _blockedTrackersCount.value,
            _blockedThreatsCount.value
        )
    }

    fun clearBlockedStats() {
        _blockedAdsCount.value = 0
        _blockedTrackersCount.value = 0
        _blockedThreatsCount.value = 0
        _uiState.value = _uiState.value.copy(
            blockedAdsCount = 0,
            blockedTrackersCount = 0,
            blockedThreatsCount = 0
        )
    }

    fun isAdBlockerEnabled(): Boolean {
        return userPreferences.isAdBlockerEnabled()
    }

    fun isTrackerBlockerEnabled(): Boolean {
        return userPreferences.isTrackerBlockerEnabled()
    }

    fun isMaliciousDetectorEnabled(): Boolean {
        return userPreferences.isMaliciousDetectorEnabled()
    }
}
