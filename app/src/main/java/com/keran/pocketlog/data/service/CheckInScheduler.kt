package com.keran.pocketlog.data.service

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.AlarmManager.AlarmClockInfo
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.work.*
import com.keran.pocketlog.MainActivity
import com.keran.pocketlog.data.local.AppConfigManager
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.Date
import java.util.concurrent.TimeUnit

import com.keran.pocketlog.data.model.AppConfig
import kotlin.random.Random

class CheckInScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val configManager = AppConfigManager(context)

    @SuppressLint("ScheduleExactAlarm")
    suspend fun scheduleDailyCheckIn(config: AppConfig) {
        Log.d("CheckInScheduler", "开始调度每日签到，配置: enabled=${config.autoCheckInEnabled}, time=${config.autoCheckInTime}")

        // Ensure watchdog is running
        startWatchdog()

        // 使用改进的时间计算方法
        val alarmTime = calculateAlarmTime(config)
        val calendar = Calendar.getInstance().apply {
            timeInMillis = alarmTime
        }

        // 保存下一次签到时间到配置中（用于看门狗检查）
        try {
            configManager.updateConfig(config.copy(nextScheduledCheckInTime = alarmTime))
            Log.d("CheckInScheduler", "已保存下一次签到时间: ${Date(alarmTime)}")
        } catch (e: Exception) {
            Log.e("CheckInScheduler", "保存下一次签到时间失败", e)
        }

        cancelCheckInAlarmOnly()

        val operation = requireNotNull(createCheckInOperationPendingIntent(PendingIntent.FLAG_UPDATE_CURRENT))
        val showIntent = PendingIntent.getActivity(
            context,
            CHECK_IN_SHOW_REQUEST_CODE,
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val isExactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        Log.d(
            "CheckInScheduler",
            "闹钟策略: exactAllowed=$isExactAllowed, triggerAt=${calendar.time}, currentTime=${Date()}"
        )

        try {
            if (isExactAllowed) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    operation
                )
                Log.d("CheckInScheduler", "Scheduled via setExactAndAllowWhileIdle for: ${calendar.time}")
            } else {
                alarmManager.setAlarmClock(
                    AlarmClockInfo(calendar.timeInMillis, showIntent),
                    operation
                )
                Log.d("CheckInScheduler", "Scheduled via setAlarmClock for: ${calendar.time}")
            }
        } catch (e: SecurityException) {
            try {
                alarmManager.setAlarmClock(
                    AlarmClockInfo(calendar.timeInMillis, showIntent),
                    operation
                )
                Log.w("CheckInScheduler", "SecurityException; fallback to setAlarmClock")
            } catch (inner: Exception) {
                Log.e("CheckInScheduler", "Alarm scheduling failed", inner)
            }
        } catch (e: Exception) {
            Log.e("CheckInScheduler", "Alarm scheduling failed", e)
        }
        
        // 调度备用 JobScheduler
        CheckInJobService.scheduleBackupJob(context, config.copy(nextScheduledCheckInTime = alarmTime))
    }

    fun cancelCheckIn() {
        Log.d("CheckInScheduler", "取消签到调度和看门狗")
        
        // Cancel WorkManager watchdog
        WorkManager.getInstance(context).cancelUniqueWork(WATCHDOG_WORK_NAME)

        cancelCheckInAlarmOnly()
        
        // 取消备用 JobScheduler
        CheckInJobService.cancelBackupJob(context)
        
        // 清除保存的签到时间
        kotlinx.coroutines.runBlocking {
            try {
                val config = configManager.configFlow.first()
                configManager.updateConfig(config.copy(nextScheduledCheckInTime = 0L))
            } catch (e: Exception) {
                Log.e("CheckInScheduler", "清除签到时间失败", e)
            }
        }
        
        Log.d("CheckInScheduler", "签到调度和看门狗已取消")
    }

    private fun cancelCheckInAlarmOnly() {
        try {
            val pendingIntent = createCheckInOperationPendingIntent(PendingIntent.FLAG_NO_CREATE)
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        } catch (e: Exception) {
            Log.e("CheckInScheduler", "取消PendingIntent时发生错误", e)
        }
    }

    private fun createCheckInOperationPendingIntent(flags: Int): PendingIntent? {
        val baseFlags = flags or PendingIntent.FLAG_IMMUTABLE
        val intent = Intent(context, AutoCheckInService::class.java).apply {
            action = ACTION_CHECK_IN
        }

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PendingIntent.getForegroundService(context, CHECK_IN_REQUEST_CODE, intent, baseFlags)
        } else {
            PendingIntent.getService(context, CHECK_IN_REQUEST_CODE, intent, baseFlags)
        }
    }

    private fun startWatchdog() {
        Log.d("CheckInScheduler", "启动看门狗服务")
        startWatchdogOnly()
    }
    
    fun startWatchdogOnly() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
            .build()

        // 优化：延长检查间隔到30分钟，降低CPU占用
        val watchdogRequest = PeriodicWorkRequestBuilder<CheckInWatchdogWorker>(
            30, TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .addTag(WATCHDOG_WORK_NAME)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WATCHDOG_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            watchdogRequest
        )
        Log.d("CheckInScheduler", "看门狗任务已入队，检查间隔: 30分钟")
    }

    companion object {
        private const val ACTION_CHECK_IN = "com.keran.pocketlog.ACTION_CHECK_IN"
        private const val CHECK_IN_REQUEST_CODE = 1001
        private const val CHECK_IN_SHOW_REQUEST_CODE = 1002
        const val WATCHDOG_WORK_NAME = "check_in_watchdog"
    }

    /**
     * 计算闹钟时间
     * 修复：正确处理跨天情况，确保闹钟设置在正确的时间点
     */
    private fun calculateAlarmTime(config: AppConfig): Long {
        val parts = config.autoCheckInTime.split(":")
        if (parts.size != 2) return System.currentTimeMillis() + 24 * 60 * 60 * 1000L
        
        val hour = parts[0].toIntOrNull() ?: 7
        val minute = parts[1].toIntOrNull() ?: 0

        val calendar = Calendar.getInstance()
        val currentTime = System.currentTimeMillis()
        
        // 设置目标时间（今天）
        calendar.set(Calendar.HOUR_OF_DAY, hour)
        calendar.set(Calendar.MINUTE, minute)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)

        // 计算延迟
        var delayMillis = 0L
        if (config.isCustomDelayEnabled && config.customDelayMinutes > 0) {
            val maxDelay = (config.customDelayMinutes * 60 * 1000L).coerceAtMost(2 * 60 * 60 * 1000L) // 最多2小时
            delayMillis = if (config.isRandomDelayEnabled) {
                Random.nextLong(0, maxDelay + 1)
            } else {
                config.customDelayMinutes * 60 * 1000L
            }
        }

        // 检查加上延迟后是否会跨天
        val targetTimeToday = calendar.timeInMillis + delayMillis
        val endOfToday = Calendar.getInstance().apply {
            timeInMillis = currentTime
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis

        if (targetTimeToday > endOfToday) {
            // 延迟会导致跨天，设置为明天的目标时间（不加延迟，明天再处理延迟）
            calendar.add(Calendar.DAY_OF_YEAR, 1)
            // 明天的延迟重新计算
            if (config.isCustomDelayEnabled && config.customDelayMinutes > 0) {
                val maxDelay = (config.customDelayMinutes * 60 * 1000L).coerceAtMost(2 * 60 * 60 * 1000L)
                delayMillis = if (config.isRandomDelayEnabled) {
                    Random.nextLong(0, maxDelay + 1)
                } else {
                    config.customDelayMinutes * 60 * 1000L
                }
            } else {
                delayMillis = 0L
            }
        }

        // 如果目标时间已过（且没有跨天问题），设置为明天
        if (calendar.timeInMillis + delayMillis <= currentTime) {
            calendar.add(Calendar.DAY_OF_YEAR, 1)
            // 明天的延迟重新计算
            if (config.isCustomDelayEnabled && config.customDelayMinutes > 0) {
                val maxDelay = (config.customDelayMinutes * 60 * 1000L).coerceAtMost(2 * 60 * 60 * 1000L)
                delayMillis = if (config.isRandomDelayEnabled) {
                    Random.nextLong(0, maxDelay + 1)
                } else {
                    config.customDelayMinutes * 60 * 1000L
                }
            } else {
                delayMillis = 0L
            }
        }

        val finalTime = calendar.timeInMillis + delayMillis
        Log.d("CheckInScheduler", "计算闹钟时间: base=${calendar.time}, delay=${delayMillis}ms, final=${Date(finalTime)}")
        return finalTime
    }
}
