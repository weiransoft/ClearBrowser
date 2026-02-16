package com.clearbrowser.util

import android.content.Context
import android.os.Process
import com.clearbrowser.BuildConfig
import java.io.File
import java.io.FileWriter
import java.io.PrintWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

object GlobalExceptionHandler : Thread.UncaughtExceptionHandler {

    private const val TAG = "ExceptionHandler"
    
    private var defaultHandler: Thread.UncaughtExceptionHandler? = null
    private var context: Context? = null
    private val isHandling = AtomicBoolean(false)
    
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.getDefault())

    fun init(context: Context) {
        this.context = context.applicationContext
        defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler(this)
        DebugLog.d(LogTags.APP) { "Global exception handler initialized" }
    }

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        if (!isHandling.compareAndSet(false, true)) {
            DebugLog.w(LogTags.APP) { "Already handling an exception, skipping" }
            return
        }
        
        DebugLog.e(LogTags.APP, "Uncaught exception in thread: ${thread.name}", throwable)
        
        try {
            saveCrashReport(throwable)
        } catch (e: Exception) {
            DebugLog.e(LogTags.APP, "Failed to save crash report", e)
        }
        
        isHandling.set(false)
        
        defaultHandler?.uncaughtException(thread, throwable) ?: run {
            Process.killProcess(Process.myPid())
            System.exit(1)
        }
    }

    private fun saveCrashReport(throwable: Throwable) {
        val ctx = context ?: return
        
        try {
            val crashDir = File(ctx.getExternalFilesDir(null), "crash_reports")
            if (!crashDir.exists()) {
                crashDir.mkdirs()
            }
            
            val timestamp = dateFormat.format(Date())
            val crashFile = File(crashDir, "crash_$timestamp.txt")
            
            FileWriter(crashFile).use { writer ->
                PrintWriter(writer).use { pw ->
                    pw.println("=== ClearBrowser Crash Report ===")
                    pw.println("Time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault()).format(Date())}")
                    pw.println("Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                    pw.println("Build Type: ${if (BuildConfig.DEBUG) "Debug" else "Release"}")
                    pw.println()
                    pw.println("=== Device Info ===")
                    pw.println("Android: ${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT})")
                    pw.println("Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
                    pw.println()
                    pw.println("=== Exception ===")
                    pw.println("Thread: ${Thread.currentThread().name}")
                    pw.println()
                    throwable.printStackTrace(pw)
                    pw.println()
                    pw.println("=== Stack Trace ===")
                    
                    val stackTrace = Thread.currentThread().stackTrace
                    stackTrace.forEach { element ->
                        pw.println("    at $element")
                    }
                }
            }
            
            DebugLog.d(LogTags.APP) { "Crash report saved: ${crashFile.absolutePath}" }
            
        } catch (e: Exception) {
            DebugLog.e(LogTags.APP, "Failed to write crash report", e)
        }
    }

    fun getCrashReports(): List<File> {
        val ctx = context ?: return emptyList()
        val crashDir = File(ctx.getExternalFilesDir(null), "crash_reports")
        
        if (!crashDir.exists()) return emptyList()
        
        return crashDir.listFiles()
            ?.filter { it.name.startsWith("crash_") && it.name.endsWith(".txt") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun clearCrashReports() {
        val ctx = context ?: return
        val crashDir = File(ctx.getExternalFilesDir(null), "crash_reports")
        
        if (crashDir.exists()) {
            crashDir.listFiles()?.forEach { it.delete() }
            DebugLog.d(LogTags.APP) { "Crash reports cleared" }
        }
    }

    fun getLastCrashReport(): File? {
        return getCrashReports().firstOrNull()
    }
}
