package com.clearbrowser.util

import android.util.Log
import com.clearbrowser.BuildConfig

object DebugLog {
    
    private const val MAX_TAG_LENGTH = 23
    
    fun formatTag(tag: String): String {
        return if (tag.length > MAX_TAG_LENGTH) {
            tag.substring(0, MAX_TAG_LENGTH)
        } else {
            tag
        }
    }
    
    fun d(tag: String, message: String) {
        if (BuildConfig.DEBUG) {
            Log.d(formatTag(tag), message)
        }
    }
    
    fun d(tag: String, message: () -> String) {
        if (BuildConfig.DEBUG) {
            Log.d(formatTag(tag), message())
        }
    }
    
    fun i(tag: String, message: String) {
        if (BuildConfig.DEBUG) {
            Log.i(formatTag(tag), message)
        }
    }
    
    fun i(tag: String, message: () -> String) {
        if (BuildConfig.DEBUG) {
            Log.i(formatTag(tag), message())
        }
    }
    
    fun w(tag: String, message: String) {
        if (BuildConfig.DEBUG) {
            Log.w(formatTag(tag), message)
        }
    }
    
    fun w(tag: String, message: () -> String) {
        if (BuildConfig.DEBUG) {
            Log.w(formatTag(tag), message())
        }
    }
    
    fun e(tag: String, message: String) {
        if (BuildConfig.DEBUG) {
            Log.e(formatTag(tag), message)
        }
    }
    
    fun e(tag: String, message: String, throwable: Throwable) {
        if (BuildConfig.DEBUG) {
            Log.e(formatTag(tag), message, throwable)
        }
    }
    
    fun e(tag: String, message: () -> String) {
        if (BuildConfig.DEBUG) {
            Log.e(formatTag(tag), message())
        }
    }
    
    fun v(tag: String, message: String) {
        if (BuildConfig.DEBUG) {
            Log.v(formatTag(tag), message)
        }
    }
    
    fun v(tag: String, message: () -> String) {
        if (BuildConfig.DEBUG) {
            Log.v(formatTag(tag), message())
        }
    }
    
    fun formatDuration(millis: Long): String {
        return when {
            millis < 1000 -> "${millis}ms"
            millis < 60000 -> String.format("%.2fs", millis / 1000.0)
            else -> String.format("%.2fm", millis / 60000.0)
        }
    }
    
    fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024 -> "${bytes}B"
            bytes < 1024 * 1024 -> String.format("%.2fKB", bytes / 1024.0)
            bytes < 1024 * 1024 * 1024 -> String.format("%.2fMB", bytes / (1024.0 * 1024))
            else -> String.format("%.2fGB", bytes / (1024.0 * 1024 * 1024))
        }
    }
    
    fun formatCount(count: Int): String {
        return when {
            count < 1000 -> count.toString()
            count < 1000000 -> String.format("%.1fK", count / 1000.0)
            else -> String.format("%.1fM", count / 1000000.0)
        }
    }
}

object LogTags {
    const val APP = "ClearBrowser"
    const val AD_BLOCKER = "AdBlocker"
    const val TRACKING = "Tracking"
    const val MALICIOUS = "Malicious"
    const val HIDDEN_LINK = "HiddenLink"
    const val WEBVIEW = "WebView"
    const val BROWSER = "Browser"
    const val SYNC = "Sync"
    const val SYNC_WORKER = "SyncWorker"
    const val RULES_UPDATE = "RulesUpdate"
    const val USER_RULE = "UserRule"
    const val UI = "UI"
    const val DATABASE = "Database"
    const val NETWORK = "Network"
    const val SECURITY = "Security"
    const val TEST = "Test"
    const val PERFORMANCE = "Performance"
}
