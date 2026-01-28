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
import java.util.Date

/**
 * 优化的看门狗Worker - 降低检查频率，减少CPU占用
 */
class CheckInWatchdogWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override suspend fun doWork(): Result {
        Log.d("WatchdogWorker", "看门狗开始检查...")
        val context = applicationContext
        val configManager = AppConfigManager(context)
        val scheduler = CheckInScheduler(context)
        
        try {
            val config = configManager.configFlow.first()
            
            if (!config.autoCheckInEnabled) {
                Log.d("WatchdogWorker", "自动签到已禁用，跳过检查")
                return Result.success()
            }
            
            val currentTime = System.currentTimeMillis()
            val savedNextCheckInTime = config.nextScheduledCheckInTime
            
            Log.d("WatchdogWorker", "当前时间: ${Date(currentTime)}, 保存的签到时间: ${if (savedNextCheckInTime > 0) Date(savedNextCheckInTime) else "未设置"}")
            
            // 检查1：如果保存的签到时间已过，说明闹钟没有触发，需要重新调度
            if (savedNextCheckInTime > 0 && currentTime > savedNextCheckInTime + 5 * 60 * 1000L) {
                // 给5分钟的缓冲时间
                Log.w("WatchdogWorker", "检测到签到时间已过但闹钟未触发，重新调度...")
                scheduler.scheduleDailyCheckIn(config)
                scheduleNextCheck(scheduler)
                return Result.success()
            }
            
            // 检查2：检查AlarmManager中是否真的设置了闹钟（Android S+）
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val nextAlarm = alarmManager.nextAlarmClock
                if (nextAlarm == null || nextAlarm.triggerTime <= currentTime) {
                    Log.w("WatchdogWorker", "AlarmManager中没有有效的闹钟，重新调度...")
                    scheduler.scheduleDailyCheckIn(config)
                    scheduleNextCheck(scheduler)
                    return Result.success()
                }
                
                // 检查闹钟时间是否与保存的时间相差太大（超过10分钟）
                if (savedNextCheckInTime > 0) {
                    val timeDiff = kotlin.math.abs(nextAlarm.triggerTime - savedNextCheckInTime)
                    if (timeDiff > 10 * 60 * 1000L) {
                        Log.w("WatchdogWorker", "闹钟时间与保存时间相差过大(${timeDiff / 60000}分钟)，重新调度...")
                        scheduler.scheduleDailyCheckIn(config)
                        scheduleNextCheck(scheduler)
                        return Result.success()
                    }
                }
                
                Log.d("WatchdogWorker", "闹钟检查正常，下次触发: ${Date(nextAlarm.triggerTime)}")
            } else {
                // Android S以下版本，使用PendingIntent检查
                val alarmExists = checkIfAlarmExists()
                if (!alarmExists) {
                    Log.w("WatchdogWorker", "检测到闹钟丢失，正在重新调度...")
                    scheduler.scheduleDailyCheckIn(config)
                    scheduleNextCheck(scheduler)
                    return Result.success()
                }
                
                // 检查保存的时间是否合理
                if (savedNextCheckInTime > 0) {
                    val expectedTime = calculateExpectedAlarmTime(config)
                    val timeDiff = kotlin.math.abs(savedNextCheckInTime - expectedTime)
                    if (timeDiff > 10 * 60 * 1000L && currentTime < savedNextCheckInTime) {
                        // 时间漂移较大，但还没到时间，重新调度
                        Log.w("WatchdogWorker", "检测到时间漂移(${timeDiff / 60000}分钟)，重新调度...")
                        scheduler.scheduleDailyCheckIn(config)
                        scheduleNextCheck(scheduler)
                        return Result.success()
                    }
                }
                
                Log.d("WatchdogWorker", "闹钟检查正常")
            }
            
            // 检查3：如果保存的时间为0（异常情况），重新调度
            if (savedNextCheckInTime <= 0) {
                Log.w("WatchdogWorker", "保存的签到时间无效，重新调度...")
                scheduler.scheduleDailyCheckIn(config)
                scheduleNextCheck(scheduler)
                return Result.success()
            }
            
            Log.d("WatchdogWorker", "所有检查通过，无需操作")
            scheduleNextCheck(scheduler)
            return Result.success()
        } catch (e: Exception) {
            Log.e("WatchdogWorker", "看门狗执行时发生错误", e)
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
     * 调度下一次看门狗检查
     */
    private fun scheduleNextCheck(scheduler: CheckInScheduler) {
        scheduler.startWatchdogOnly()
    }
    
    /**
     * 检查是否存在活跃的签到闹钟（通过PendingIntent）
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
     * 计算期望的闹钟时间（用于对比检查）
     * 考虑持久化的随机延迟值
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
        
        // 计算延迟
        var delayMillis = 0L
        if (config.isCustomDelayEnabled && config.customDelayMinutes > 0) {
            delayMillis = if (config.isRandomDelayEnabled) {
                // 使用持久化的随机延迟值
                config.randomDelayMillis
            } else {
                config.customDelayMinutes * 60 * 1000L
            }
        }
        
        // 如果时间已过，设置为明天
        if (calendar.timeInMillis + delayMillis <= System.currentTimeMillis()) {
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }
        
        return calendar.timeInMillis + delayMillis
    }
    
    /**
     * 判断错误是否可重试
     */
    private fun isRetryableError(e: Exception): Boolean {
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
