package com.keran.pocketlog.data.service

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.keran.pocketlog.data.local.AppConfigManager
import kotlinx.coroutines.flow.first

class CheckInWatchdogWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        Log.d("WatchdogWorker", "Watchdog checking in...")
        val context = applicationContext
        val configManager = AppConfigManager(context)
        
        try {
            val config = configManager.configFlow.first()
            if (config.autoCheckInEnabled) {
                // Re-schedule the alarm to ensure it exists
                CheckInScheduler(context).scheduleDailyCheckIn(config)
                Log.d("WatchdogWorker", "Rescheduled alarm from watchdog")
            }
            return Result.success()
        } catch (e: Exception) {
            Log.e("WatchdogWorker", "Error in watchdog", e)
            return Result.retry()
        }
    }
}
