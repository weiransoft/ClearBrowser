package com.clearbrowser.performance

import android.content.Context
import android.os.Build
import android.os.Debug
import android.os.SystemClock
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

object PerformanceMonitor {
    
    private val metrics = ConcurrentHashMap<String, Metric>()
    private val sessionStart = SystemClock.elapsedRealtime()
    
    data class Metric(
        val name: String,
        var totalCount: AtomicLong = AtomicLong(0),
        var totalTimeMs: AtomicLong = AtomicLong(0),
        var maxTimeMs: AtomicLong = AtomicLong(0),
        var minTimeMs: AtomicLong = AtomicLong(Long.MAX_VALUE),
        var errorCount: AtomicLong = AtomicLong(0)
    ) {
        val avgTimeMs: Double
            get() = if (totalCount.get() > 0) totalTimeMs.get().toDouble() / totalCount.get() else 0.0
        
        fun record(timeMs: Long, isError: Boolean = false) {
            totalCount.incrementAndGet()
            totalTimeMs.addAndGet(timeMs)
            
            var currentMax: Long
            do {
                currentMax = maxTimeMs.get()
                if (timeMs <= currentMax) break
            } while (!maxTimeMs.compareAndSet(currentMax, timeMs))
            
            var currentMin: Long
            do {
                currentMin = minTimeMs.get()
                if (timeMs >= currentMin) break
            } while (!minTimeMs.compareAndSet(currentMin, timeMs))
            
            if (isError) errorCount.incrementAndGet()
        }
        
        fun reset() {
            totalCount.set(0)
            totalTimeMs.set(0)
            maxTimeMs.set(0)
            minTimeMs.set(Long.MAX_VALUE)
            errorCount.set(0)
        }
    }
    
    inline fun <T> measure(name: String, block: () -> T): T {
        val start = SystemClock.elapsedRealtime()
        var isError = false
        try {
            return block()
        } catch (e: Exception) {
            isError = true
            throw e
        } finally {
            val elapsed = SystemClock.elapsedRealtime() - start
            recordMetric(name, elapsed, isError)
        }
    }
    
    suspend inline fun <T> measureSuspend(name: String, crossinline block: suspend () -> T): T {
        val start = SystemClock.elapsedRealtime()
        var isError = false
        try {
            return block()
        } catch (e: Exception) {
            isError = true
            throw e
        } finally {
            val elapsed = SystemClock.elapsedRealtime() - start
            recordMetric(name, elapsed, isError)
        }
    }
    
    @PublishedApi
    internal fun recordMetric(name: String, elapsed: Long, isError: Boolean) {
        getOrCreateMetric(name).record(elapsed, isError)
    }
    
    fun startTimer(name: String): Long {
        return SystemClock.elapsedRealtime()
    }
    
    fun stopTimer(name: String, startTime: Long, isError: Boolean = false) {
        val elapsed = SystemClock.elapsedRealtime() - startTime
        getOrCreateMetric(name).record(elapsed, isError)
    }
    
    private fun getOrCreateMetric(name: String): Metric {
        return metrics.getOrPut(name) { Metric(name) }
    }
    
    fun getMetric(name: String): Metric? = metrics[name]
    
    fun getAllMetrics(): Map<String, Metric> = metrics.toMap()
    
    fun getReport(): String {
        val sb = StringBuilder()
        sb.appendLine("=== Performance Report ===")
        sb.appendLine("Session Duration: ${(SystemClock.elapsedRealtime() - sessionStart) / 1000}s")
        sb.appendLine("Memory: ${Debug.getNativeHeapAllocatedSize() / 1024 / 1024}MB")
        sb.appendLine()
        
        metrics.entries.sortedByDescending { it.value.totalTimeMs.get() }.forEach { (name, metric) ->
            sb.appendLine("[$name]")
            sb.appendLine("  Count: ${metric.totalCount.get()}")
            sb.appendLine("  Total: ${metric.totalTimeMs.get()}ms")
            sb.appendLine("  Avg: ${String.format("%.2f", metric.avgTimeMs)}ms")
            sb.appendLine("  Min: ${metric.minTimeMs.get()}ms")
            sb.appendLine("  Max: ${metric.maxTimeMs.get()}ms")
            if (metric.errorCount.get() > 0) {
                sb.appendLine("  Errors: ${metric.errorCount.get()}")
            }
            sb.appendLine()
        }
        
        return sb.toString()
    }
    
    fun logReport() {
        DebugLog.d(LogTags.PERFORMANCE) { getReport() }
    }
    
    fun reset() {
        metrics.values.forEach { it.reset() }
    }
    
    fun reset(name: String) {
        metrics[name]?.reset()
    }
    
    data class MemorySnapshot(
        val timestamp: Long,
        val javaHeap: Long,
        val nativeHeap: Long,
        val totalPss: Long,
        val availableMemory: Long
    )
    
    fun captureMemorySnapshot(): MemorySnapshot {
        val memoryInfo = Debug.MemoryInfo()
        Debug.getMemoryInfo(memoryInfo)
        
        val runtime = Runtime.getRuntime()
        val javaHeap = runtime.totalMemory() - runtime.freeMemory()
        
        return MemorySnapshot(
            timestamp = System.currentTimeMillis(),
            javaHeap = javaHeap / 1024,
            nativeHeap = Debug.getNativeHeapAllocatedSize() / 1024,
            totalPss = memoryInfo.totalPss.toLong(),
            availableMemory = getAvailableMemory()
        )
    }
    
    private fun getAvailableMemory(): Long {
        return try {
            val mi = android.app.ActivityManager.MemoryInfo()
            val activityManager = android.content.Context::class.java
                .getDeclaredMethod("getSystemService", String::class.java)
                .invoke(null, android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            activityManager.getMemoryInfo(mi)
            mi.availMem / 1024
        } catch (e: Exception) {
            0L
        }
    }
    
    fun logMemoryStatus(context: Context) {
        val snapshot = captureMemorySnapshot()
        DebugLog.d(LogTags.PERFORMANCE) {
            """
            Memory Status:
            - Java Heap: ${snapshot.javaHeap / 1024}MB
            - Native Heap: ${snapshot.nativeHeap / 1024}MB
            - Total PSS: ${snapshot.totalPss / 1024}MB
            - Available: ${snapshot.availableMemory / 1024}MB
            - Low Memory: ${isLowMemory(context)}
            """.trimIndent()
        }
    }
    
    fun isLowMemory(context: Context): Boolean {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val memoryInfo = android.app.ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)
        return memoryInfo.lowMemory
    }
    
    fun getThreadInfo(): String {
        val sb = StringBuilder()
        sb.appendLine("=== Thread Info ===")
        
        val threads = Thread.getAllStackTraces().keys
        sb.appendLine("Total Threads: ${threads.size}")
        
        threads.groupBy { it.threadGroup?.name ?: "unknown" }.forEach { (group, threadList) ->
            sb.appendLine("\nGroup: $group (${threadList.size} threads)")
            threadList.sortedByDescending { it.state.ordinal }.take(10).forEach { thread ->
                sb.appendLine("  - ${thread.name}: ${thread.state} (priority: ${thread.priority})")
            }
        }
        
        return sb.toString()
    }
}
