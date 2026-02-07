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
            
            // 检查1：如果保存的签到时间已过，说明闹钟没有触发，立即补签
            if (savedNextCheckInTime > 0 && currentTime > savedNextCheckInTime) {
                // 如果超过了5分钟，记录警告
                if (currentTime > savedNextCheckInTime + 5 * 60 * 1000L) {
                    Log.w("WatchdogWorker", "检测到签到时间已过(${Date(savedNextCheckInTime)})但未执行，立即启动补签...")
                } else {
                    Log.d("WatchdogWorker", "签到时间刚过，确保服务启动...")
                }
                
                // 直接启动服务进行补签
                val intent = Intent(context, AutoCheckInService::class.java).apply {
                    action = "com.keran.pocketlog.ACTION_CHECK_IN"
                }
                
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(intent)
                    } else {
                        context.startService(intent)
                    }
                    Log.d("WatchdogWorker", "补签服务已启动")
                } catch (e: Exception) {
                    Log.e("WatchdogWorker", "启动补签服务失败", e)
                }
                
                // 同时也调度下一次检查，确保服务执行期间看门狗存活
                scheduleNextCheck(scheduler)
                return Result.success()
            }
            
            // 检查2：检查AlarmManager中是否真的设置了闹钟（统一使用PendingIntent检查）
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
                // 允许1分钟的计算误差
                val timeDiff = kotlin.math.abs(savedNextCheckInTime - expectedTime)
                // 只有当时间差异非常大（超过1小时）且还没到时间时，才认为是异常
                // 注意：如果 expectedTime 是明天，而 savedNextCheckInTime 是今天（未过），这可能是合法的（比如还没跨天）
                // 所以这里的检查要小心。
                
                // 简单起见，只要闹钟存在且时间还没到，我们就不管它。
                // 除非 savedNextCheckInTime 已经是过去式（上面已经处理了）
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
