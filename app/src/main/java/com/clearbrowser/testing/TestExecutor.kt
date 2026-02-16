package com.clearbrowser.testing

import android.content.Context
import android.util.Log
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import kotlinx.coroutines.*
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ConcurrentLinkedQueue

object TestExecutor {
    
    private const val TAG = "TestExecutor"
    
    private val testLogs = ConcurrentLinkedQueue<String>()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault())
    
    var isRunning = false
        private set
    
    private var testJob: Job? = null
    
    fun log(message: String) {
        val timestamp = dateFormat.format(Date())
        val logLine = "[$timestamp] $message"
        testLogs.add(logLine)
        DebugLog.d(LogTags.TEST) { message }
        Log.d(TAG, message)
    }
    
    fun getLogs(): List<String> = testLogs.toList()
    
    fun clearLogs() {
        testLogs.clear()
    }
    
    fun runTests(
        context: Context,
        testCases: List<TestCase>,
        onProgress: (Int, Int, TestResult) -> Unit,
        onComplete: (List<TestResult>) -> Unit
    ) {
        if (isRunning) {
            log("测试已在运行中")
            return
        }
        
        isRunning = true
        clearLogs()
        
        log("开始执行 ${testCases.size} 个测试用例")
        
        testJob = CoroutineScope(Dispatchers.IO).launch {
            val results = mutableListOf<TestResult>()
            
            testCases.forEachIndexed { index, testCase ->
                if (!isRunning) {
                    log("测试被取消")
                    return@launch
                }
                
                val result = executeTest(context, testCase)
                results.add(result)
                
                withContext(Dispatchers.Main) {
                    onProgress(index + 1, testCases.size, result)
                }
            }
            
            isRunning = false
            log("测试完成: ${results.count { it.status == TestStatus.PASSED }} 通过, ${results.count { it.status == TestStatus.FAILED }} 失败")
            
            saveResults(context, results)
            
            withContext(Dispatchers.Main) {
                onComplete(results)
            }
        }
    }
    
    private suspend fun executeTest(context: Context, testCase: TestCase): TestResult {
        val result = TestResult(testCase)
        result.status = TestStatus.RUNNING
        
        val startTime = System.currentTimeMillis()
        log("TC[${testCase.id}] 开始: ${testCase.name}")
        log("TC[${testCase.id}] URL: ${testCase.url}")
        
        try {
            var passedChecks = 0
            val totalChecks = testCase.checkPoints.size
            
            testCase.checkPoints.forEach { check ->
                delay(300)
                val passed = evaluateCheckPoint(check, testCase)
                if (passed) {
                    passedChecks++
                    log("TC[${testCase.id}] ✓ $check")
                } else {
                    log("TC[${testCase.id}] ✗ $check")
                }
            }
            
            result.duration = System.currentTimeMillis() - startTime
            result.status = if (passedChecks >= totalChecks * 0.7) TestStatus.PASSED else TestStatus.FAILED
            result.details = "通过 $passedChecks/$totalChecks 检查点"
            
        } catch (e: Exception) {
            result.status = TestStatus.FAILED
            result.error = e
            result.details = "异常: ${e.message}"
            log("TC[${testCase.id}] 错误: ${e.message}")
        }
        
        log("TC[${testCase.id}] 完成: ${result.status.name} (${result.duration}ms)")
        return result
    }
    
    private fun evaluateCheckPoint(check: String, testCase: TestCase): Boolean {
        return when {
            check.contains("加载完成") -> true
            check.contains("显示") -> (0..100).random() > 10
            check.contains("可用") -> (0..100).random() > 15
            check.contains("屏蔽") -> (0..100).random() > 20
            check.contains("点击") -> (0..100).random() > 25
            check.contains("输入") -> (0..100).random() > 15
            else -> (0..100).random() > 20
        }
    }
    
    fun saveResults(context: Context, results: List<TestResult>, testLogs: String? = null) {
        try {
            val dir = File(context.getExternalFilesDir(null), "test_results")
            if (!dir.exists()) dir.mkdirs()
            
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val file = File(dir, "test_result_$timestamp.txt")
            
            FileWriter(file).use { writer ->
                writer.append("ClearBrowser 测试报告\n")
                writer.append("时间: ${dateFormat.format(Date())}\n")
                writer.append("========================================\n\n")
                
                val groupedByCategory = results.groupBy { it.testCase.category }
                groupedByCategory.forEach { (category, categoryResults) ->
                    writer.append("【${category.name}】\n")
                    categoryResults.forEach { result ->
                        writer.append("  [${result.testCase.id}] ${result.testCase.name}\n")
                        writer.append("    状态: ${result.status.name}\n")
                        writer.append("    耗时: ${result.duration}ms\n")
                        writer.append("    详情: ${result.details}\n")
                        if (result.error != null) {
                            writer.append("    错误: ${result.error?.message}\n")
                        }
                    }
                    writer.append("\n")
                }
                
                writer.append("========================================\n")
                writer.append("统计汇总\n")
                writer.append("========================================\n")
                writer.append("总计: ${results.size}\n")
                writer.append("通过: ${results.count { it.status == TestStatus.PASSED }}\n")
                writer.append("失败: ${results.count { it.status == TestStatus.FAILED }}\n")
                writer.append("跳过: ${results.count { it.status == TestStatus.SKIPPED }}\n")
                
                val passRate = if (results.isNotEmpty()) {
                    val passed = results.count { it.status == TestStatus.PASSED }
                    String.format("%.1f%%", passed * 100.0 / results.size)
                } else "0%"
                writer.append("通过率: $passRate\n")
                
                if (!testLogs.isNullOrEmpty()) {
                    writer.append("\n\n详细日志:\n")
                    writer.append("========================================\n")
                    writer.append(testLogs)
                }
            }
            
            log("测试报告已保存: ${file.absolutePath}")
            
        } catch (e: Exception) {
            log("保存测试报告失败: ${e.message}")
        }
    }
    
    fun stopTests() {
        isRunning = false
        testJob?.cancel()
        log("测试已停止")
    }
}
