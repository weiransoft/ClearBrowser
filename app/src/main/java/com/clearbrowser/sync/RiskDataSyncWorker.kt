package com.clearbrowser.sync

import android.content.Context
import androidx.work.*
import com.clearbrowser.ClearBrowserApp
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class RiskDataSyncWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        DebugLog.d(LogTags.SYNC_WORKER) { "Starting risk data sync worker" }
        
        return@withContext try {
            val app = applicationContext as ClearBrowserApp
            val syncService = RiskDataSyncService(
                context = applicationContext,
                riskDataSourceDao = app.database.riskDataSourceDao(),
                maliciousDomainDao = app.database.maliciousDomainDao()
            )
            
            syncService.initializeDefaultSources()
            
            val results = syncService.syncAllSources()
            
            val successCount = results.count { it.success }
            val totalRecords = results.sumOf { it.count }
            
            DebugLog.d(LogTags.SYNC_WORKER) { 
                "Sync completed: $successCount/${results.size} sources, $totalRecords records"
            }
            
            if (successCount > 0) {
                Result.success(
                    workDataOf(
                        "success_count" to successCount,
                        "total_records" to totalRecords
                    )
                )
            } else {
                DebugLog.w(LogTags.SYNC_WORKER) { "No sources synced successfully, retrying" }
                Result.retry()
            }
        } catch (e: Exception) {
            DebugLog.e(LogTags.SYNC_WORKER, "Sync worker failed", e)
            Result.failure(workDataOf("error" to (e.message ?: "Unknown error")))
        }
    }

    companion object {
        const val WORK_NAME = "risk_data_sync"
        const val WORK_TAG = "sync"
        
        fun schedulePeriodic(context: Context, intervalHours: Long = 24) {
            DebugLog.d(LogTags.SYNC_WORKER) { "Scheduling periodic sync every $intervalHours hours" }
            
            val workRequest = PeriodicWorkRequestBuilder<RiskDataSyncWorker>(
                intervalHours, TimeUnit.HOURS
            )
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .setRequiresBatteryNotLow(true)
                        .setRequiresDeviceIdle(true)
                        .build()
                )
                .setBackoffCriteria(
                    BackoffPolicy.LINEAR,
                    WorkRequest.MIN_BACKOFF_MILLIS,
                    TimeUnit.MILLISECONDS
                )
                .addTag(WORK_TAG)
                .build()
            
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                workRequest
            )
            
            DebugLog.d(LogTags.SYNC_WORKER) { "Periodic sync scheduled successfully" }
        }
        
        fun syncNow(context: Context): java.util.UUID {
            DebugLog.d(LogTags.SYNC_WORKER) { "Starting immediate sync" }
            
            val workRequest = OneTimeWorkRequestBuilder<RiskDataSyncWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .addTag(WORK_TAG)
                .build()
            
            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME + "_immediate",
                ExistingWorkPolicy.REPLACE,
                workRequest
            )
            
            DebugLog.d(LogTags.SYNC_WORKER) { "Immediate sync enqueued: ${workRequest.id}" }
            
            return workRequest.id
        }
        
        fun cancelSync(context: Context) {
            DebugLog.d(LogTags.SYNC_WORKER) { "Cancelling sync work" }
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
