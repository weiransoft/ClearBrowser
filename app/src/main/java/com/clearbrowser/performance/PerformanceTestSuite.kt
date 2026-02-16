package com.clearbrowser.performance

import android.content.Context
import android.util.Log
import com.clearbrowser.security.adblocker.AdBlockerEngine
import com.clearbrowser.security.detection.ThreatDetectionEngine
import com.clearbrowser.security.detection.UrlFeatureDetector
import com.clearbrowser.security.datasource.LocalRuleService
import com.clearbrowser.security.datasource.UnifiedSecurityService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class PerformanceTestSuite(
    private val context: Context
) {
    
    data class TestResult(
        val testName: String,
        val iterations: Int,
        val totalTimeMs: Long,
        val avgTimeMs: Double,
        val minTimeMs: Long,
        val maxTimeMs: Long,
        val opsPerSecond: Double,
        val errors: Int,
        val memoryBeforeKB: Long,
        val memoryAfterKB: Long,
        val memoryDeltaKB: Long
    )
    
    data class SuiteResult(
        val suiteName: String,
        val results: List<TestResult>,
        val totalDurationMs: Long,
        val passed: Boolean
    )
    
    private val testUrls = listOf(
        "https://www.google.com",
        "https://www.baidu.com",
        "https://www.taobao.com",
        "https://www.jd.com",
        "https://www.sina.com.cn",
        "https://www.qq.com",
        "https://www.163.com",
        "https://www.sohu.com",
        "https://www.zhihu.com",
        "https://www.bilibili.com",
        "https://ads.google.com/ads.js",
        "https://analytics.google.com/analytics.js",
        "https://tracker.example.com/track.gif",
        "https://malware-test.com/evil.exe",
        "https://phishing-test.com/login.php",
        "https://cdn.jsdelivr.net/npm/vue@3.0.0/dist/vue.global.min.js",
        "https://fonts.googleapis.com/css?family=Roboto",
        "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js",
        "https://connect.facebook.net/en_US/fbevents.js",
        "https://static.hotjar.com/c/hotjar-123.js"
    )
    
    private val maliciousUrls = listOf(
        "http://malware-test.com/download.exe",
        "http://phishing-test.com/verify-account.html",
        "http://scam-test.com/prize-winner.php",
        "http://fake-bank.com/login.html",
        "http://crypto-miner.com/miner.js"
    )
    
    suspend fun runFullSuite(): SuiteResult {
        return withContext(Dispatchers.Default) {
            val startTime = System.currentTimeMillis()
            val results = mutableListOf<TestResult>()
            
            results.add(testUrlFeatureDetector())
            results.add(testAdBlockerEngine())
            results.add(testThreatDetection())
            results.add(testLocalRuleService())
            results.add(testUnifiedSecurityService())
            results.add(testParallelDetection())
            results.add(testMemoryPerformance())
            
            val totalDuration = System.currentTimeMillis() - startTime
            val passed = results.all { it.errors == 0 }
            
            SuiteResult(
                suiteName = "Full Performance Suite",
                results = results,
                totalDurationMs = totalDuration,
                passed = passed
            )
        }
    }
    
    suspend fun testUrlFeatureDetector(iterations: Int = 1000): TestResult {
        return runTest("UrlFeatureDetector", iterations) {
            val detector = UrlFeatureDetector()
            testUrls.forEach { url ->
                detector.analyze(url, "https://www.example.com")
            }
        }
    }
    
    suspend fun testAdBlockerEngine(iterations: Int = 500): TestResult {
        return runTest("AdBlockerEngine", iterations) {
            val engine = AdBlockerEngine.getInstance(context)
            testUrls.forEach { url ->
                engine.shouldBlock(url, "https://www.example.com")
            }
        }
    }
    
    suspend fun testThreatDetection(iterations: Int = 500): TestResult {
        return runTest("ThreatDetection", iterations) {
            testUrls.forEach { url ->
                ThreatDetectionEngine.analyzeUrl(
                    ThreatDetectionEngine.DetectionContext(
                        url = url,
                        pageUrl = "https://www.example.com",
                        isMainFrame = false,
                        resourceType = ThreatDetectionEngine.ResourceType.OTHER
                    )
                )
            }
        }
    }
    
    suspend fun testLocalRuleService(iterations: Int = 1000): TestResult {
        return runTest("LocalRuleService", iterations) {
            val service = LocalRuleService.getInstance(context)
            testUrls.forEach { url ->
                service.checkUrl(url)
            }
        }
    }
    
    suspend fun testUnifiedSecurityService(iterations: Int = 500): TestResult {
        return runTest("UnifiedSecurityService", iterations) {
            val service = UnifiedSecurityService.getInstance(context)
            testUrls.forEach { url ->
                service.checkUrl(url)
            }
        }
    }
    
    suspend fun testParallelDetection(iterations: Int = 200): TestResult {
        return runTest("ParallelDetection", iterations) {
            coroutineScope {
                val deferred = testUrls.map { url ->
                    async(Dispatchers.Default) {
                        val service = UnifiedSecurityService.getInstance(context)
                        service.checkUrl(url)
                    }
                }
                deferred.awaitAll()
            }
        }
    }
    
    suspend fun testMemoryPerformance(iterations: Int = 100): TestResult {
        return runTest("MemoryPerformance", iterations) {
            val list = mutableListOf<String>()
            repeat(1000) {
                list.add("test-string-$it-${System.nanoTime()}")
            }
            list.clear()
            System.gc()
        }
    }
    
    private suspend fun runTest(
        testName: String,
        iterations: Int,
        block: suspend () -> Unit
    ): TestResult {
        return withContext(Dispatchers.Default) {
            val memoryBefore = PerformanceMonitor.captureMemorySnapshot().javaHeap
            val times = mutableListOf<Long>()
            var errors = 0
            
            repeat(5) {
                block()
            }
            
            repeat(iterations) {
                val start = System.nanoTime()
                try {
                    block()
                } catch (e: Exception) {
                    errors++
                }
                val elapsed = (System.nanoTime() - start) / 1_000_000
                times.add(elapsed)
            }
            
            val memoryAfter = PerformanceMonitor.captureMemorySnapshot().javaHeap
            
            TestResult(
                testName = testName,
                iterations = iterations,
                totalTimeMs = times.sum(),
                avgTimeMs = times.average(),
                minTimeMs = times.minOrNull() ?: 0,
                maxTimeMs = times.maxOrNull() ?: 0,
                opsPerSecond = if (times.sum() > 0) iterations * 1000.0 / times.sum() else 0.0,
                errors = errors,
                memoryBeforeKB = memoryBefore,
                memoryAfterKB = memoryAfter,
                memoryDeltaKB = memoryAfter - memoryBefore
            )
        }
    }
    
    fun runConcurrencyTest(threadCount: Int = 10, iterationsPerThread: Int = 100): Map<String, Any> {
        val executor = Executors.newFixedThreadPool(threadCount)
        val latch = CountDownLatch(threadCount)
        val errors = AtomicInteger(0)
        val totalOps = AtomicInteger(0)
        
        val startTime = System.currentTimeMillis()
        
        repeat(threadCount) {
            executor.submit {
                try {
                    val service = LocalRuleService.getInstance(context)
                    kotlinx.coroutines.runBlocking {
                        repeat(iterationsPerThread) {
                            testUrls.forEach { url ->
                                service.checkUrl(url)
                                totalOps.incrementAndGet()
                            }
                        }
                    }
                } catch (e: Exception) {
                    errors.incrementAndGet()
                } finally {
                    latch.countDown()
                }
            }
        }
        
        latch.await(60, TimeUnit.SECONDS)
        val duration = System.currentTimeMillis() - startTime
        executor.shutdown()
        
        return mapOf(
            "threads" to threadCount,
            "iterationsPerThread" to iterationsPerThread,
            "totalOps" to totalOps.get(),
            "errors" to errors.get(),
            "durationMs" to duration,
            "opsPerSecond" to (totalOps.get() * 1000.0 / duration)
        )
    }
    
    fun generateReport(result: SuiteResult): String {
        val sb = StringBuilder()
        sb.appendLine("=" .repeat(60))
        sb.appendLine("Performance Test Report: ${result.suiteName}")
        sb.appendLine("=" .repeat(60))
        sb.appendLine("Total Duration: ${result.totalDurationMs}ms")
        sb.appendLine("Status: ${if (result.passed) "PASSED" else "FAILED"}")
        sb.appendLine()
        
        result.results.forEach { test ->
            sb.appendLine("-" .repeat(40))
            sb.appendLine("Test: ${test.testName}")
            sb.appendLine("  Iterations: ${test.iterations}")
            sb.appendLine("  Total Time: ${test.totalTimeMs}ms")
            sb.appendLine("  Avg Time: ${String.format("%.3f", test.avgTimeMs)}ms")
            sb.appendLine("  Min Time: ${test.minTimeMs}ms")
            sb.appendLine("  Max Time: ${test.maxTimeMs}ms")
            sb.appendLine("  Ops/sec: ${String.format("%.1f", test.opsPerSecond)}")
            sb.appendLine("  Errors: ${test.errors}")
            sb.appendLine("  Memory Delta: ${test.memoryDeltaKB}KB")
        }
        
        sb.appendLine()
        sb.appendLine("=" .repeat(60))
        
        return sb.toString()
    }
    
    companion object {
        private const val TAG = "PerformanceTest"
        
        @Volatile
        private var INSTANCE: PerformanceTestSuite? = null
        
        fun getInstance(context: Context): PerformanceTestSuite {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PerformanceTestSuite(context).also { INSTANCE = it }
            }
        }
    }
}
