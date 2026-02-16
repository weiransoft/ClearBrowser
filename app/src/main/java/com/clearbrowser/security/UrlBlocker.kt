package com.clearbrowser.security

interface UrlBlocker {
    
    fun shouldBlock(url: String): Boolean
    
    fun shouldBlock(url: String, pageUrl: String): Boolean
    
    suspend fun recordBlocked(url: String)
    
    fun getBlockedCount(): Int
    
    fun resetBlockedCount()
}
