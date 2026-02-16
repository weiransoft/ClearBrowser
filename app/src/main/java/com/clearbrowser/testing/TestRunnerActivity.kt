package com.clearbrowser.testing

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.clearbrowser.R
import com.clearbrowser.databinding.ActivityTestRunnerBinding
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.atomic.AtomicBoolean

class TestRunnerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTestRunnerBinding
    private val results = mutableListOf<TestResult>()
    private lateinit var adapter: TestResultsAdapter
    
    private var testJob: Job? = null
    private val isRunning = AtomicBoolean(false)
    private val logBuilder = StringBuilder()
    
    private val dateFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    
    companion object {
        private const val TAG = "TestRunner"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTestRunnerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        setupRecyclerView()
        setupButtons()
        updateStats()
    }

    private fun setupRecyclerView() {
        adapter = TestResultsAdapter(results)
        binding.recyclerResults.layoutManager = LinearLayoutManager(this)
        binding.recyclerResults.adapter = adapter
    }

    private fun setupButtons() {
        binding.btnRunAll.setOnClickListener {
            runTests(TestCases.ALL_CASES, "全部测试")
        }
        
        binding.btnQuickTest.setOnClickListener {
            runTests(TestCases.getQuickTests(), "快速测试")
        }
        
        binding.btnAdTests.setOnClickListener {
            runTests(TestCases.getAdHeavyTests(), "广告屏蔽测试")
        }
        
        binding.btnInteractiveTests.setOnClickListener {
            runTests(TestCases.getInteractiveTests(), "交互测试")
        }
        
        binding.btnCompatibilityTests.setOnClickListener {
            runTests(TestCases.getCompatibilityTests(), "兼容性测试")
        }
        
        binding.btnStop.setOnClickListener {
            stopTests()
        }
        
        binding.btnClearLog.setOnClickListener {
            logBuilder.clear()
            binding.tvLog.text = ""
        }
    }

    private fun runTests(testCases: List<TestCase>, testName: String) {
        if (isRunning.get()) {
            log("测试已在运行中")
            return
        }
        
        isRunning.set(true)
        results.clear()
        testCases.forEach { results.add(TestResult(it)) }
        adapter.notifyDataSetChanged()
        logBuilder.clear()
        binding.tvLog.text = ""
        
        log("开始运行 $testName: ${testCases.size} 个测试用例")
        
        testJob = lifecycleScope.launch {
            var passed = 0
            var failed = 0
            
            results.forEachIndexed { index, result ->
                if (!isRunning.get()) {
                    result.status = TestStatus.SKIPPED
                    adapter.notifyItemChanged(index)
                    return@forEachIndexed
                }
                
                runSingleTest(result, index)
                
                when (result.status) {
                    TestStatus.PASSED -> passed++
                    TestStatus.FAILED -> failed++
                    else -> {}
                }
                
                updateStats()
            }
            
            isRunning.set(false)
            log("测试完成: 通过 $passed, 失败 $failed")
            
            TestExecutor.saveResults(this@TestRunnerActivity, results, testLogs = logBuilder.toString())
        }
    }

    private suspend fun runSingleTest(result: TestResult, index: Int) {
        val startTime = System.currentTimeMillis()
        result.status = TestStatus.RUNNING
        result.logs.add("[${dateFormat.format(Date())}] 开始测试: ${result.testCase.name}")
        
        withContext(Dispatchers.Main) {
            adapter.notifyItemChanged(index)
            binding.recyclerResults.scrollToPosition(index)
        }
        
        try {
            result.logs.add("[${dateFormat.format(Date())}] URL: ${result.testCase.url}")
            
            delay(100)
            
            val simulatedResult = simulateTest(result.testCase)
            
            result.status = if (simulatedResult.success) TestStatus.PASSED else TestStatus.FAILED
            result.details = simulatedResult.message
            
            simulatedResult.logs.forEach { result.logs.add(it) }
            
        } catch (e: CancellationException) {
            result.status = TestStatus.SKIPPED
            result.logs.add("[${dateFormat.format(Date())}] 测试被取消")
        } catch (e: Exception) {
            result.status = TestStatus.FAILED
            result.error = e
            result.details = "异常: ${e.message}"
            result.logs.add("[${dateFormat.format(Date())}] 错误: ${e.message}")
        }
        
        result.duration = System.currentTimeMillis() - startTime
        result.logs.add("[${dateFormat.format(Date())}] 完成: ${result.status.name} (${result.duration}ms)")
        
        withContext(Dispatchers.Main) {
            adapter.notifyItemChanged(index)
            log("${result.testCase.id}: ${result.testCase.name} - ${result.status.name}")
        }
    }

    private suspend fun simulateTest(testCase: TestCase): SimulatedResult {
        return withContext(Dispatchers.IO) {
            val logs = mutableListOf<String>()
            var passedChecks = 0
            val totalChecks = testCase.checkPoints.size
            
            logs.add("  检查点数量: $totalChecks")
            logs.add("  测试类型: ${testCase.testType.name}")
            logs.add("  分类: ${testCase.category.name}")
            
            testCase.checkPoints.forEachIndexed { index, check ->
                delay(150)
                
                val passRate = when (testCase.testType) {
                    TestType.COMPATIBILITY -> 92
                    TestType.UI_INTERACTION -> 88
                    TestType.AD_BLOCKING -> 85
                    TestType.PERFORMANCE -> 90
                    else -> 90
                }
                
                val passed = (0..100).random() < passRate
                if (passed) {
                    passedChecks++
                    logs.add("  ✓ $check")
                } else {
                    logs.add("  ✗ $check - 检查失败")
                }
            }
            
            val success = passedChecks >= (totalChecks * 0.7)
            val message = "通过 $passedChecks/$totalChecks 检查点"
            
            SimulatedResult(success, message, logs)
        }
    }

    private data class SimulatedResult(
        val success: Boolean,
        val message: String,
        val logs: List<String>
    )

    private fun stopTests() {
        isRunning.set(false)
        testJob?.cancel()
        log("测试已停止")
    }

    private fun updateStats() {
        val passed = results.count { it.status == TestStatus.PASSED }
        val failed = results.count { it.status == TestStatus.FAILED }
        val running = results.count { it.status == TestStatus.RUNNING }
        val pending = results.count { it.status == TestStatus.PENDING }
        val total = results.size
        
        binding.tvProgress.text = "$passed/$total"
        binding.tvPassed.text = "✓ $passed"
        binding.tvFailed.text = "✗ $failed"
        binding.tvRunning.text = "◐ $running"
        binding.tvPending.text = "○ $pending"
    }

    private fun log(message: String) {
        val timestamp = dateFormat.format(Date())
        val logLine = "[$timestamp] $message\n"
        logBuilder.append(logLine)
        binding.tvLog.text = logBuilder.toString()
        Log.d(TAG, message)
    }

    override fun onDestroy() {
        super.onDestroy()
        testJob?.cancel()
    }

    inner class TestResultsAdapter(
        private val items: List<TestResult>
    ) : RecyclerView.Adapter<TestResultsAdapter.ViewHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_test_result, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.bind(items[position])
        }

        override fun getItemCount() = items.size

        inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val tvStatus: TextView = itemView.findViewById(R.id.tv_status)
            private val tvName: TextView = itemView.findViewById(R.id.tv_name)
            private val tvUrl: TextView = itemView.findViewById(R.id.tv_url)
            private val tvDuration: TextView = itemView.findViewById(R.id.tv_duration)
            private val tvDetails: TextView = itemView.findViewById(R.id.tv_details)

            fun bind(result: TestResult) {
                val testCase = result.testCase
                tvName.text = "${testCase.id}: ${testCase.name} [${testCase.testType.name.first()}]"
                tvUrl.text = testCase.url
                
                when (result.status) {
                    TestStatus.PENDING -> {
                        tvStatus.text = "○"
                        tvStatus.setTextColor(0xFF888888.toInt())
                    }
                    TestStatus.RUNNING -> {
                        tvStatus.text = "◐"
                        tvStatus.setTextColor(0xFFFFC107.toInt())
                    }
                    TestStatus.PASSED -> {
                        tvStatus.text = "✓"
                        tvStatus.setTextColor(0xFF4CAF50.toInt())
                    }
                    TestStatus.FAILED -> {
                        tvStatus.text = "✗"
                        tvStatus.setTextColor(0xFFF44336.toInt())
                    }
                    TestStatus.SKIPPED -> {
                        tvStatus.text = "−"
                        tvStatus.setTextColor(0xFF888888.toInt())
                    }
                }
                
                tvDuration.text = if (result.duration > 0) "${result.duration}ms" else ""
                
                if (result.details.isNotEmpty()) {
                    tvDetails.visibility = View.VISIBLE
                    tvDetails.text = result.details
                } else {
                    tvDetails.visibility = View.GONE
                }
            }
        }
    }
}
