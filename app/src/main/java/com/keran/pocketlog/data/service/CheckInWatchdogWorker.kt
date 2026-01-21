package com.keran.pocketlog.data.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.keran.pocketlog.data.local.AppConfigManager
import kotlinx.coroutines.flow.first
import java.util.Calendar

class CheckInWatchdogWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override suspend fun doWork(): Result {
        Log.d("WatchdogWorker", "看门狗开始检查...")
        val context = applicationContext
        val configManager = AppConfigManager(context)
        
        try {
            val config = configManager.configFlow.first()
            
            if (!config.autoCheckInEnabled) {
                Log.d("WatchdogWorker", "自动签到已禁用，跳过检查")
                return Result.success()
            }
            
            // 优化: 检查闹钟是否存在
            val alarmExists = checkIfAlarmExists()
            Log.d("WatchdogWorker", "闹钟存在性检查结果: $alarmExists")
            
            if (!alarmExists) {
                Log.w("WatchdogWorker", "检测到闹钟丢失，正在重新调度...")
                // 重新调度闹钟
                CheckInScheduler(context).scheduleDailyCheckIn(config)
                Log.d("WatchdogWorker", "闹钟已从看门狗重新调度")
            } else {
                Log.d("WatchdogWorker", "闹钟正常，无需重新调度")
                
                // 可选: 检查闹钟时间是否正确（防止时间漂移）
                val nextAlarmTime = getNextAlarmTime()
                val expectedTime = calculateExpectedAlarmTime(config)
                
                if (nextAlarmTime > 0 && kotlin.math.abs(nextAlarmTime - expectedTime) > 5 * 60 * 1000) {
                    Log.w("WatchdogWorker", "检测到闹钟时间异常，正在重新调度...")
                    Log.d("WatchdogWorker", "当前闹钟时间: ${Calendar.getInstance().apply { timeInMillis = nextAlarmTime }.time}")
                    Log.d("WatchdogWorker", "期望闹钟时间: ${Calendar.getInstance().apply { timeInMillis = expectedTime }.time}")
                    CheckInScheduler(context).scheduleDailyCheckIn(config)
                }
            }
            
            return Result.success()
        } catch (e: Exception) {
            Log.e("WatchdogWorker", "看门狗执行时发生错误", e)
            // 对于可重试的错误，返回Result.retry()
            return if (isRetryableError(e)) {
                Log.d("WatchdogWorker", "错误可重试，将在稍后重试")
                Result.retry()
            } else {
                Log.e("WatchdogWorker", "错误不可重试，标记为失败")
                Result.failure()
            }
        }
    }
    
    /**
     * 检查是否存在活跃的签到闹钟
     */
    private fun checkIfAlarmExists(): Boolean {
        return try {
            val intent = Intent(applicationContext, AutoCheckInService::class.java).apply {
                action = ACTION_CHECK_IN
            }

            val pendingIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(
                    applicationContext,
                    CHECK_IN_REQUEST_CODE,
                    intent,
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                PendingIntent.getService(
                    applicationContext,
                    CHECK_IN_REQUEST_CODE,
                    intent,
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
            }

            pendingIntent != null
        } catch (e: Exception) {
            Log.e("WatchdogWorker", "检查闹钟存在性时发生错误", e)
            false
        }
    }
    
    /**
     * 获取下一个闹钟时间（如果可能）
     */
    private fun getNextAlarmTime(): Long {
        return try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                alarmManager.nextAlarmClock?.triggerTime ?: 0L
            } else {
                // 对于较老的Android版本，无法直接获取下一个闹钟时间
                0L
            }
        } catch (e: Exception) {
            Log.e("WatchdogWorker", "获取下一个闹钟时间时发生错误", e)
            0L
        }
    }
    
    /**
     * 计算期望的闹钟时间
     */
    private fun calculateExpectedAlarmTime(config: com.keran.pocketlog.data.model.AppConfig): Long {
        val parts = config.autoCheckInTime.split(":")
        if (parts.size != 2) return 0L
        
        val hour = parts[0].toIntOrNull() ?: 7
        val minute = parts[1].toIntOrNull() ?: 0
        
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        
        // 如果时间已过，设置为明天
        if (calendar.timeInMillis <= System.currentTimeMillis()) {
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }
        
        return calendar.timeInMillis
    }
    
    /**
     * 判断错误是否可重试
     */
    private fun isRetryableError(e: Exception): Boolean {
        // 网络相关错误、临时性错误可重试
        return e is java.net.SocketTimeoutException ||
               e is java.net.UnknownHostException ||
               e.message?.contains("timeout", ignoreCase = true) == true ||
               e.message?.contains("temporary", ignoreCase = true) == true
    }

    companion object {
        private const val ACTION_CHECK_IN = "com.keran.pocketlog.ACTION_CHECK_IN"
        private const val CHECK_IN_REQUEST_CODE = 1001
    }
}
