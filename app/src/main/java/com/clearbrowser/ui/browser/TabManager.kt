package com.clearbrowser.ui.browser

import android.content.Context
import android.graphics.Bitmap
import android.webkit.WebView
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

data class TabInfo(
    val id: String,
    var url: String,
    var title: String,
    var favicon: Bitmap? = null,
    var preview: Bitmap? = null,
    var createdAt: Long = System.currentTimeMillis(),
    var lastAccessedAt: Long = System.currentTimeMillis()
)

class TabManager(private val context: Context) {
    
    private val tabs = ConcurrentHashMap<String, TabInfo>()
    private var activeTabId: String? = null
    private val lock = ReentrantLock()
    
    var onTabAdded: ((TabInfo) -> Unit)? = null
    var onTabRemoved: ((String) -> Unit)? = null
    var onTabActivated: ((TabInfo) -> Unit)? = null
    var onTabUpdated: ((TabInfo) -> Unit)? = null
    
    fun createTab(url: String = "about:blank"): TabInfo = lock.withLock {
        val tabId = java.util.UUID.randomUUID().toString()
        val tab = TabInfo(
            id = tabId,
            url = url,
            title = "新标签页"
        )
        tabs[tabId] = tab
        activeTabId = tabId
        onTabAdded?.invoke(tab)
        return tab
    }
    
    fun removeTab(tabId: String): TabInfo? = lock.withLock {
        val tab = tabs.remove(tabId)
        if (tab != null) {
            onTabRemoved?.invoke(tabId)
            
            if (activeTabId == tabId) {
                activeTabId = if (tabs.isNotEmpty()) {
                    tabs.keys.first()
                } else {
                    null
                }
                activeTabId?.let { tabs[it]?.let { tab -> onTabActivated?.invoke(tab) } }
            }
        }
        return tab
    }
    
    fun getTab(tabId: String): TabInfo? = lock.withLock { tabs[tabId] }
    
    fun getActiveTab(): TabInfo? = lock.withLock { activeTabId?.let { tabs[it] } }
    
    fun activateTab(tabId: String): TabInfo? = lock.withLock {
        val tab = tabs[tabId]
        if (tab != null) {
            activeTabId = tabId
            tab.lastAccessedAt = System.currentTimeMillis()
            onTabActivated?.invoke(tab)
        }
        return tab
    }
    
    fun updateTab(tabId: String, url: String? = null, title: String? = null, favicon: Bitmap? = null, preview: Bitmap? = null) = lock.withLock {
        tabs[tabId]?.let { tab ->
            url?.let { tab.url = it }
            title?.let { tab.title = it }
            favicon?.let { tab.favicon = it }
            preview?.let { tab.preview = it }
            tab.lastAccessedAt = System.currentTimeMillis()
            onTabUpdated?.invoke(tab)
        }
    }
    
    fun getAllTabs(): List<TabInfo> = lock.withLock { tabs.values.sortedByDescending { it.lastAccessedAt } }
    
    fun getTabCount(): Int = lock.withLock { tabs.size }
    
    fun clearAllTabs() = lock.withLock {
        tabs.clear()
        activeTabId = null
    }
    
    fun hasTabs(): Boolean = lock.withLock { tabs.isNotEmpty() }
    
    companion object {
        @Volatile
        private var instance: TabManager? = null
        
        fun getInstance(context: Context): TabManager {
            return instance ?: synchronized(this) {
                instance ?: TabManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
