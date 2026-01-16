package com.keran.pocketlog.data.service

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.AlarmManager.AlarmClockInfo
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.Manifest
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
        
        // 修复1: 添加SCHEDULE_EXACT_ALARM权限检查
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (context.checkSelfPermission(Manifest.permission.SCHEDULE_EXACT_ALARM) != PackageManager.PERMISSION_GRANTED) {
                Log.e("CheckInScheduler", "缺少SCHEDULE_EXACT_ALARM权限，无法设置精确闹钟")
                return
            }
        }
        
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

        // 修复2: 使用动态生成的requestCode避免PendingIntent冲突
        // 使用当前时间戳和随机数组合确保唯一性
        val requestCode = (System.currentTimeMillis().toInt() and 0xFFFF) or Random.nextInt(0x10000, 0x20000)
        Log.d("CheckInScheduler", "生成动态requestCode: $requestCode")
        
        val intent = Intent(context, CheckInReceiver::class.java).apply {
            action = "com.keran.pocketlog.ACTION_CHECK_IN"
        }
        
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        Log.d("CheckInScheduler", "创建PendingIntent成功，requestCode: $requestCode")

        // Use setAlarmClock as primary because it's the most reliable on modern Android
        val showIntent = PendingIntent.getActivity(
            context,
            requestCode + 1, // 使用相同的动态requestCode偏移
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            // Priority: setAlarmClock > setExactAndAllowWhileIdle
            alarmManager.setAlarmClock(
                AlarmClockInfo(calendar.timeInMillis, showIntent),
                pendingIntent
            )
            Log.d("CheckInScheduler", "Scheduled via setAlarmClock for: ${calendar.time}")
        } catch (e: SecurityException) {
            // Fallback for cases where exact alarm permission might be missing (though we have it)
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                pendingIntent
            )
            Log.w("CheckInScheduler", "SecurityException; fallback to setAndAllowWhileIdle")
        } catch (e: Exception) {
            Log.e("CheckInScheduler", "Alarm scheduling failed", e)
        }
    }

    fun cancelCheckIn() {
        Log.d("CheckInScheduler", "取消签到调度和看门狗")
        
        // Cancel WorkManager watchdog
        WorkManager.getInstance(context).cancelUniqueWork(WATCHDOG_WORK_NAME)
        
        // 尝试取消所有可能的PendingIntent（由于使用了动态requestCode）
        try {
            for (code in 0x10000..0x1FFFF) {
                val intent = Intent(context, CheckInReceiver::class.java).apply {
                    action = "com.keran.pocketlog.ACTION_CHECK_IN"
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    code,
                    intent,
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
                pendingIntent?.let {
                    alarmManager.cancel(it)
                    it.cancel()
                }
            }
        } catch (e: Exception) {
            Log.e("CheckInScheduler", "取消PendingIntent时发生错误", e)
        }
        
        Log.d("CheckInScheduler", "签到调度和看门狗已取消")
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
        // 移除固定的REQUEST_CODE，改为动态生成以避免冲突
        // private const val REQUEST_CODE = 1001 // 已废弃
        private const val WATCHDOG_WORK_NAME = "check_in_watchdog"
        private const val DYNAMIC_REQUEST_CODE_BASE = 0x10000 // 动态requestCode基础值
    }
}
