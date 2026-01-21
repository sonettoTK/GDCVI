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
import java.util.Calendar
import java.util.concurrent.TimeUnit

import com.keran.pocketlog.data.model.AppConfig
import kotlin.random.Random

class CheckInScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    @SuppressLint("ScheduleExactAlarm")
    fun scheduleDailyCheckIn(config: AppConfig) {
        Log.d("CheckInScheduler", "开始调度每日签到，配置: enabled=${config.autoCheckInEnabled}, time=${config.autoCheckInTime}")

        // Ensure watchdog is running
        startWatchdog()

        // Parse time string (HH:mm)
        val parts = config.autoCheckInTime.split(":")
        if (parts.size != 2) return
        
        val hour = parts[0].toIntOrNull() ?: 7
        val minute = parts[1].toIntOrNull() ?: 0

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // If time has passed for today, schedule for tomorrow
        if (calendar.timeInMillis <= System.currentTimeMillis()) {
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }

        // Apply delay
        if (config.isCustomDelayEnabled) {
            val delayMillis = if (config.isRandomDelayEnabled) {
                val maxDelay = (config.customDelayMinutes * 60 * 1000L).coerceAtLeast(1)
                Random.nextLong(0, maxDelay)
            } else {
                config.customDelayMinutes * 60 * 1000L
            }
            calendar.timeInMillis += delayMillis
            Log.d("CheckInScheduler", "Scheduled with delay: ${delayMillis / 1000}s. Final time: ${calendar.time}")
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
            "闹钟策略: exactAllowed=$isExactAllowed, triggerAt=${calendar.time}"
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
    }

    fun cancelCheckIn() {
        Log.d("CheckInScheduler", "取消签到调度和看门狗")
        
        // Cancel WorkManager watchdog
        WorkManager.getInstance(context).cancelUniqueWork(WATCHDOG_WORK_NAME)

        cancelCheckInAlarmOnly()
        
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
        
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
            .build()

        // 修复3: 将检查间隔从1小时缩短到30分钟以提高可靠性
        val watchdogRequest = PeriodicWorkRequestBuilder<CheckInWatchdogWorker>(
            30, TimeUnit.MINUTES // 从1小时改为30分钟
        )
            .setConstraints(constraints)
            .addTag(WATCHDOG_WORK_NAME) // 添加标签便于管理
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WATCHDOG_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE, // 使用UPDATE确保配置更新
            watchdogRequest
        )
        Log.d("CheckInScheduler", "看门狗任务已入队，检查间隔: 30分钟")
    }

    companion object {
        private const val ACTION_CHECK_IN = "com.keran.pocketlog.ACTION_CHECK_IN"
        private const val CHECK_IN_REQUEST_CODE = 1001
        private const val CHECK_IN_SHOW_REQUEST_CODE = 1002
        private const val WATCHDOG_WORK_NAME = "check_in_watchdog"
    }
}
