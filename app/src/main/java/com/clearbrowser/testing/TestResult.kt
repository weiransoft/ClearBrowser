package com.clearbrowser.testing

data class TestResult(
    val testCase: TestCase,
    var status: TestStatus = TestStatus.PENDING,
    var duration: Long = 0,
    var details: String = "",
    var logs: MutableList<String> = mutableListOf(),
    var screenshotPath: String? = null,
    var error: Throwable? = null
)

enum class TestStatus {
    PENDING,
    RUNNING,
    PASSED,
    FAILED,
    SKIPPED
}
