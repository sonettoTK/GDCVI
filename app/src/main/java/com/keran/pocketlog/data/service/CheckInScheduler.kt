package com.keran.pocketlog.data.service

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.AlarmManager.AlarmClockInfo
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.keran.pocketlog.MainActivity
import java.util.Calendar

import com.keran.pocketlog.data.model.AppConfig
import kotlin.random.Random

class CheckInScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    @SuppressLint("ScheduleExactAlarm")
    fun scheduleDailyCheckIn(config: AppConfig) {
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

        val intent = Intent(context, CheckInReceiver::class.java).apply {
            action = "com.keran.pocketlog.ACTION_CHECK_IN"
        }
        
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        calendar.timeInMillis,
                        pendingIntent
                    )
                    Log.d("CheckInScheduler", "Scheduled exact check-in for: ${calendar.time}")
                } else {
                    val showIntent = PendingIntent.getActivity(
                        context,
                        REQUEST_CODE + 1,
                        Intent(context, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    alarmManager.setAlarmClock(
                        AlarmClockInfo(calendar.timeInMillis, showIntent),
                        pendingIntent
                    )
                    Log.w(
                        "CheckInScheduler",
                        "Exact alarm permission denied; scheduled via setAlarmClock for: ${calendar.time}"
                    )
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent
                )
                Log.d("CheckInScheduler", "Scheduled exact check-in (Legacy) for: ${calendar.time}")
            }
        } catch (e: SecurityException) {
            Log.e("CheckInScheduler", "Alarm scheduling failed", e)
        }
    }

    fun cancelCheckIn() {
        val intent = Intent(context, CheckInReceiver::class.java).apply {
            action = "com.keran.pocketlog.ACTION_CHECK_IN"
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        Log.d("CheckInScheduler", "Cancelled check-in schedule")
    }

    companion object {
        private const val REQUEST_CODE = 1001
    }
}
