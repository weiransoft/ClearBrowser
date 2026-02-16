package com.clearbrowser.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

class UserPreferences(private val context: Context) {
    
    companion object {
        private val AD_BLOCKER_ENABLED = booleanPreferencesKey("ad_blocker_enabled")
        private val TRACKER_BLOCKER_ENABLED = booleanPreferencesKey("tracker_blocker_enabled")
        private val MALICIOUS_DETECTOR_ENABLED = booleanPreferencesKey("malicious_detector_enabled")
        private val HIDDEN_LINK_SCANNER_ENABLED = booleanPreferencesKey("hidden_link_scanner_enabled")
        private val PRIVACY_LEVEL = intPreferencesKey("privacy_level")
        private val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        private val HOME_PAGE = stringPreferencesKey("home_page")
        private val JAVASCRIPT_ENABLED = booleanPreferencesKey("javascript_enabled")
        private val COOKIES_ENABLED = booleanPreferencesKey("cookies_enabled")
    }

    val adBlockerEnabled: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[AD_BLOCKER_ENABLED] ?: true }

    val trackerBlockerEnabled: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[TRACKER_BLOCKER_ENABLED] ?: true }

    val maliciousDetectorEnabled: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[MALICIOUS_DETECTOR_ENABLED] ?: true }

    val hiddenLinkScannerEnabled: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[HIDDEN_LINK_SCANNER_ENABLED] ?: true }

    val privacyLevel: Flow<Int> = context.dataStore.data
        .map { preferences -> preferences[PRIVACY_LEVEL] ?: 1 }

    val searchEngine: Flow<String> = context.dataStore.data
        .map { preferences -> preferences[SEARCH_ENGINE] ?: "google" }

    val homePage: Flow<String> = context.dataStore.data
        .map { preferences -> preferences[HOME_PAGE] ?: "https://www.google.com" }

    val javaScriptEnabled: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[JAVASCRIPT_ENABLED] ?: true }

    val cookiesEnabled: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[COOKIES_ENABLED] ?: true }

    suspend fun setAdBlockerEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[AD_BLOCKER_ENABLED] = enabled
        }
    }

    suspend fun setTrackerBlockerEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[TRACKER_BLOCKER_ENABLED] = enabled
        }
    }

    suspend fun setMaliciousDetectorEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[MALICIOUS_DETECTOR_ENABLED] = enabled
        }
    }

    suspend fun setHiddenLinkScannerEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[HIDDEN_LINK_SCANNER_ENABLED] = enabled
        }
    }

    suspend fun setPrivacyLevel(level: Int) {
        context.dataStore.edit { preferences ->
            preferences[PRIVACY_LEVEL] = level
        }
    }

    suspend fun setSearchEngine(engine: String) {
        context.dataStore.edit { preferences ->
            preferences[SEARCH_ENGINE] = engine
        }
    }

    suspend fun setHomePage(url: String) {
        context.dataStore.edit { preferences ->
            preferences[HOME_PAGE] = url
        }
    }

    suspend fun setJavaScriptEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[JAVASCRIPT_ENABLED] = enabled
        }
    }

    suspend fun setCookiesEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[COOKIES_ENABLED] = enabled
        }
    }
    
    fun isAdBlockerEnabled(): Boolean {
        return runCatching {
            kotlinx.coroutines.runBlocking {
                adBlockerEnabled.first()
            }
        }.getOrDefault(true)
    }
    
    fun isTrackerBlockerEnabled(): Boolean {
        return runCatching {
            kotlinx.coroutines.runBlocking {
                trackerBlockerEnabled.first()
            }
        }.getOrDefault(true)
    }
    
    fun isMaliciousDetectorEnabled(): Boolean {
        return runCatching {
            kotlinx.coroutines.runBlocking {
                maliciousDetectorEnabled.first()
            }
        }.getOrDefault(true)
    }
    
    suspend fun addBookmark(url: String, title: String) {
        context.dataStore.edit { preferences ->
            val bookmarksKey = stringPreferencesKey("bookmarks")
            val existing = preferences[bookmarksKey] ?: ""
            val newBookmark = "$url|$title"
            preferences[bookmarksKey] = if (existing.isEmpty()) newBookmark else "$existing;;$newBookmark"
        }
    }
    
    suspend fun removeBookmark(url: String) {
        context.dataStore.edit { preferences ->
            val bookmarksKey = stringPreferencesKey("bookmarks")
            val existing = preferences[bookmarksKey] ?: ""
            val filtered = existing.split(";;")
                .filter { !it.startsWith("$url|") }
                .joinToString(";;")
            preferences[bookmarksKey] = filtered
        }
    }
    
    suspend fun isBookmarked(url: String): Boolean {
        return context.dataStore.data.map { preferences ->
            val bookmarksKey = stringPreferencesKey("bookmarks")
            val existing = preferences[bookmarksKey] ?: ""
            existing.split(";;").any { it.startsWith("$url|") }
        }.first()
    }
}

private suspend fun <T> Flow<T>.first(): T {
    var result: T? = null
    collect { 
        result = it
        return@collect
    }
    return result ?: throw NoSuchElementException("Flow is empty")
}
