package com.clearbrowser.security.whitelist

import android.content.Context
import com.clearbrowser.data.database.AppDatabase
import com.clearbrowser.data.database.entity.WhitelistEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

object SiteWhitelistManager {
    
    private const val TYPE_AD_BLOCKER_DISABLED = 10
    
    val DEFAULT_WHITELIST = listOf(
        "bing.com",
        "google.com",
        "google.com.hk",
        "baidu.com",
        "github.com",
        "stackoverflow.com",
        "zhihu.com",
        "weibo.com",
        "taobao.com",
        "tmall.com",
        "jd.com",
        "bilibili.com",
        "youtube.com",
        "twitter.com",
        "x.com",
        "facebook.com",
        "instagram.com",
        "linkedin.com",
        "reddit.com",
        "wikipedia.org",
        "amazon.com",
        "microsoft.com",
        "apple.com",
        "netflix.com",
        "spotify.com",
        "qq.com",
        "163.com",
        "sina.com.cn",
        "sohu.com",
        "toutiao.com",
        "douban.com",
        "csdn.net",
        "juejin.cn",
        "segmentfault.com",
        "cnblogs.com",
        "oschina.net",
        "infoq.cn"
    )
    
    private val initialized = AtomicBoolean(false)
    private val whitelistCache = ConcurrentHashMap<String, Boolean>()
    private val doubleTlds = setOf(
        "co.uk", "com.cn", "net.cn", "org.cn", "ac.uk", "gov.uk",
        "co.jp", "ne.jp", "or.jp", "com.hk", "edu.hk", "gov.hk"
    )
    private val initMutex = Mutex()
    
    suspend fun initialize(context: Context) {
        if (initialized.get()) return
        
        initMutex.withLock {
            if (initialized.get()) return
            
            val dao = AppDatabase.getInstance(context).whitelistDao()
            val existingWhitelist = dao.getByType(TYPE_AD_BLOCKER_DISABLED)
            
            if (existingWhitelist.isEmpty()) {
                DEFAULT_WHITELIST.forEach { domain ->
                    dao.insert(
                        WhitelistEntity(
                            domain = domain,
                            whitelistType = TYPE_AD_BLOCKER_DISABLED,
                            createdAt = System.currentTimeMillis()
                        )
                    )
                    whitelistCache[domain] = true
                }
            } else {
                existingWhitelist.forEach { entity ->
                    whitelistCache[entity.domain] = true
                }
            }
            
            initialized.set(true)
        }
    }
    
    suspend fun isAdBlockerDisabled(context: Context, url: String?): Boolean {
        if (url.isNullOrEmpty()) return false
        
        return try {
            val domain = extractDomain(url) ?: return false
            
            if (whitelistCache.containsKey(domain)) {
                return true
            }
            
            val parentDomain = extractParentDomain(domain)
            if (parentDomain != null && whitelistCache.containsKey(parentDomain)) {
                return true
            }
            
            withContext(Dispatchers.IO) {
                val dao = AppDatabase.getInstance(context).whitelistDao()
                
                if (dao.isWhitelisted(domain, TYPE_AD_BLOCKER_DISABLED)) {
                    whitelistCache[domain] = true
                    return@withContext true
                }
                
                if (parentDomain != null && dao.isWhitelisted(parentDomain, TYPE_AD_BLOCKER_DISABLED)) {
                    whitelistCache[parentDomain] = true
                    return@withContext true
                }
                
                false
            }
        } catch (e: Exception) {
            false
        }
    }
    
    suspend fun addToWhitelist(context: Context, domain: String) {
        val normalizedDomain = domain.lowercase().trim()
        if (normalizedDomain.isEmpty()) return
        
        withContext(Dispatchers.IO) {
            val dao = AppDatabase.getInstance(context).whitelistDao()
            dao.insert(
                WhitelistEntity(
                    domain = normalizedDomain,
                    whitelistType = TYPE_AD_BLOCKER_DISABLED,
                    createdAt = System.currentTimeMillis()
                )
            )
            whitelistCache[normalizedDomain] = true
        }
    }
    
    suspend fun removeFromWhitelist(context: Context, domain: String) {
        val normalizedDomain = domain.lowercase().trim()
        
        withContext(Dispatchers.IO) {
            val dao = AppDatabase.getInstance(context).whitelistDao()
            val entities = dao.getByType(TYPE_AD_BLOCKER_DISABLED)
            entities.find { it.domain == normalizedDomain }?.let { entity ->
                dao.delete(entity)
                whitelistCache.remove(normalizedDomain)
            }
        }
    }
    
    fun getWhitelistFlow(context: Context): Flow<List<String>> {
        val dao = AppDatabase.getInstance(context).whitelistDao()
        return dao.getAll().map { entities ->
            entities.filter { it.whitelistType == TYPE_AD_BLOCKER_DISABLED }
                .map { it.domain }
        }
    }
    
    suspend fun getWhitelist(context: Context): List<String> {
        return withContext(Dispatchers.IO) {
            val dao = AppDatabase.getInstance(context).whitelistDao()
            dao.getByType(TYPE_AD_BLOCKER_DISABLED).map { it.domain }
        }
    }
    
    fun refreshCache() {
        whitelistCache.clear()
    }
    
    private fun extractDomain(url: String): String? {
        return try {
            val uri = URI(url)
            var host = uri.host ?: return null
            
            if (host.startsWith("www.")) {
                host = host.substring(4)
            }
            host.lowercase()
        } catch (e: Exception) {
            null
        }
    }
    
    private fun extractParentDomain(domain: String): String? {
        val parts = domain.split(".")
        
        if (parts.size < 2) return null
        
        if (parts.size >= 3) {
            val lastTwo = "${parts[parts.size - 2]}.${parts[parts.size - 1]}"
            if (lastTwo in doubleTlds) {
                if (parts.size >= 4) {
                    return parts.takeLast(3).joinToString(".")
                }
                return null
            }
        }
        
        return if (parts.size > 2) {
            parts.takeLast(2).joinToString(".")
        } else {
            null
        }
    }
}
