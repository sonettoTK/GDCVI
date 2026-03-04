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
    suspend fun scheduleDailyCheckIn(config: AppConfig, forceNextDay: Boolean = false) {
        Log.d("CheckInScheduler", "开始调度每日签到，配置: enabled=${config.autoCheckInEnabled}, time=${config.autoCheckInTime}, forceNextDay=$forceNextDay")

        // Ensure watchdog is running
        startWatchdog()

        // 使用改进的时间计算方法
        val alarmTime = calculateAlarmTime(config, forceNextDay)
        
        // 核心修复：如果重新计算的时间与已保存的下一次执行时间非常接近（说明是恢复调度），
        // 且不需要更新随机延迟，则复用已保存的时间，避免因重新计算导致时间变化。
        // 这里的"接近"判定为同一天（24小时内）
        val currentTime = System.currentTimeMillis()
        val savedTime = config.nextScheduledCheckInTime
        
        // 判断是否是恢复调度：
        // 1. 不是强制调度明天
        // 2. 已保存的时间是未来的有效时间
        // 3. 重新计算的时间和已保存的时间在同一天（避免跨天逻辑冲突）
        // 4. 随机延迟已启用（否则时间本来就是固定的）
        val isRestoring = !forceNextDay &&
                          savedTime > currentTime && 
                          config.isRandomDelayEnabled &&
                          Math.abs(alarmTime - savedTime) < 24 * 60 * 60 * 1000L
                          
        val finalAlarmTime = if (isRestoring) {
            Log.d("CheckInScheduler", "检测到有效的未来计划，复用现有时间: ${Date(savedTime)}")
            savedTime
        } else {
            alarmTime
        }

        val calendar = Calendar.getInstance().apply {
            timeInMillis = finalAlarmTime
        }

        // 判断是否需要重新生成随机延迟（跨天的情况，且不是恢复调度）
        // 如果是恢复调度，我们不想改变任何东西
        val needsNewRandomDelay = !isRestoring && 
                                  config.isRandomDelayEnabled && 
                                  config.isCustomDelayEnabled && 
                                  config.customDelayMinutes > 0 &&
                                  (finalAlarmTime > config.nextScheduledCheckInTime || config.nextScheduledCheckInTime <= 0)

        // 生成新的随机延迟（如果需要）
        val newRandomDelay = if (needsNewRandomDelay) {
            val maxDelay = (config.customDelayMinutes * 60 * 1000L).coerceAtMost(2 * 60 * 60 * 1000L)
            Random.nextLong(0, maxDelay + 1)
        } else {
            config.randomDelayMillis
        }

        // 只有当时间改变或需要更新随机延迟时才更新配置
        if (finalAlarmTime != config.nextScheduledCheckInTime || newRandomDelay != config.randomDelayMillis) {
            try {
                configManager.updateConfig(config.copy(
                    nextScheduledCheckInTime = finalAlarmTime,
                    randomDelayMillis = newRandomDelay
                ))
                Log.d("CheckInScheduler", "已更新下一次签到时间: ${Date(finalAlarmTime)}, 随机延迟: ${newRandomDelay}ms")
            } catch (e: Exception) {
                Log.e("CheckInScheduler", "保存下一次签到时间失败", e)
            }
        } else {
             Log.d("CheckInScheduler", "配置未变更，跳过数据库更新")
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

        if (isExactAllowed) {
            try {
                // 优先使用 setAlarmClock，因为它在 Doze 模式下具有最强的唤醒能力
                // 特别是对于跨天长时间等待的情况，这是最可靠的方式
                alarmManager.setAlarmClock(
                    AlarmClockInfo(calendar.timeInMillis, showIntent),
                    operation
                )
                Log.d("CheckInScheduler", "Scheduled via setAlarmClock for: ${calendar.time}")
            } catch (e: Exception) {
                Log.e("CheckInScheduler", "Alarm scheduling failed, fallback to JobScheduler", e)
                // 失败时使用 JobScheduler 作为备用
                CheckInJobService.scheduleBackupJob(context, config.copy(nextScheduledCheckInTime = finalAlarmTime))
            }
        } else {
            // 没有精确闹钟权限，使用 JobScheduler 作为备用方案
            Log.d("CheckInScheduler", "No exact alarm permission, using JobScheduler as fallback")
            CheckInJobService.scheduleBackupJob(context, config.copy(nextScheduledCheckInTime = finalAlarmTime))
        }
    }
    
    /**
     * 尝试恢复已有的调度，如果不存在或已过期则重新调度
     * 用于开机启动或应用冷启动时，避免改变已确定的随机延迟时间
     */
    suspend fun tryRestoreSchedule(config: AppConfig) {
        val currentTime = System.currentTimeMillis()
        if (config.nextScheduledCheckInTime > currentTime) {
            Log.d("CheckInScheduler", "尝试恢复已有调度: ${Date(config.nextScheduledCheckInTime)}")
            // 调用 scheduleDailyCheckIn，内部逻辑会识别并复用这个时间
            scheduleDailyCheckIn(config)
        } else {
            Log.d("CheckInScheduler", "已有调度已过期或不存在，重新调度")
            scheduleDailyCheckIn(config)
        }
    }

    fun cancelCheckIn() {
        Log.d("CheckInScheduler", "取消签到调度和看门狗")
        
        // Cancel WorkManager watchdog
        WorkManager.getInstance(context).cancelUniqueWork(WATCHDOG_WORK_NAME)

        cancelCheckInAlarmOnly()
        
        // 取消备用 JobScheduler
        CheckInJobService.cancelBackupJob(context)
        
        // 清除保存的签到时间和随机延迟
        kotlinx.coroutines.runBlocking {
            try {
                val config = configManager.configFlow.first()
                configManager.updateConfig(config.copy(
                    nextScheduledCheckInTime = 0L,
                    randomDelayMillis = 0L
                ))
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

        // 使用动态检查间隔：在签到时间前后使用高频检查（5分钟），其他时间低频检查（30分钟）
        val initialDelay = calculateNextCheckDelay()
        
        val watchdogRequest = OneTimeWorkRequestBuilder<CheckInWatchdogWorker>()
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .addTag(WATCHDOG_WORK_NAME)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            WATCHDOG_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            watchdogRequest
        )
        Log.d("CheckInScheduler", "看门狗任务已入队，初始延迟: ${initialDelay / 1000}秒")
    }
    
    /**
     * 计算下一次看门狗检查的延迟时间
     * 策略：在签到时间前后10-15分钟窗口内使用5分钟间隔，其他时间使用30分钟间隔
     */
    private fun calculateNextCheckDelay(): Long {
        val nextCheckInTime = try {
            val config = kotlinx.coroutines.runBlocking {
                configManager.configFlow.first()
            }
            config.nextScheduledCheckInTime
        } catch (e: Exception) {
            Log.e("CheckInScheduler", "获取签到时间失败", e)
            return 30 * 60 * 1000L
        }
        
        val currentTime = System.currentTimeMillis()
        
        if (nextCheckInTime <= 0) {
            // 没有设置签到时间，使用默认30分钟
            return 30 * 60 * 1000L
        }
        
        val timeUntilCheckIn = nextCheckInTime - currentTime
        val highFrequencyWindowBefore = 10 * 60 * 1000L // 签到前10分钟
        val highFrequencyWindowAfter = 5 * 60 * 1000L // 签到后5分钟
        val shortInterval = 5 * 60 * 1000L // 高频检查间隔5分钟
        val longInterval = 30 * 60 * 1000L // 低频检查间隔30分钟
        
        return when {
            // 签到前10分钟内：使用5分钟间隔
            timeUntilCheckIn in 1..highFrequencyWindowBefore -> shortInterval
            
            // 签到后5分钟内：使用5分钟间隔
            timeUntilCheckIn in -highFrequencyWindowAfter..0 -> shortInterval
            
            // 签到前10-30分钟：调整到签到前10分钟检查
            timeUntilCheckIn in (highFrequencyWindowBefore + 1)..(30 * 60 * 1000L) -> timeUntilCheckIn - highFrequencyWindowBefore
            
            // 签到前超过30分钟：使用30分钟间隔
            timeUntilCheckIn > 30 * 60 * 1000L -> longInterval
            
            // 签到已过超过5分钟：使用30分钟间隔
            timeUntilCheckIn < -highFrequencyWindowAfter -> longInterval
            
            // 其他情况：默认30分钟
            else -> longInterval
        }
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
     * 使用持久化的随机延迟值，确保冷启动后签到时间不变
     */
    private fun calculateAlarmTime(config: AppConfig, forceNextDay: Boolean = false): Long {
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

        // 如果强制调度明天，先加一天
        if (forceNextDay) {
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }

        // 计算延迟
        var delayMillis = 0L
        if (config.isCustomDelayEnabled && config.customDelayMinutes > 0) {
            val maxDelay = (config.customDelayMinutes * 60 * 1000L).coerceAtMost(2 * 60 * 60 * 1000L) // 最多2小时
            delayMillis = if (config.isRandomDelayEnabled) {
                // 如果是强制调度明天，或者之前没有保存过延迟，或者保存的延迟是0，则生成新的
                // 否则尝试复用（但在 forceNextDay 情况下通常应该生成新的，除非你想每天都一样？）
                // 为了随机性，forceNextDay 时应该生成新的
                if (!forceNextDay && config.randomDelayMillis > 0) {
                    config.randomDelayMillis
                } else {
                    // 生成新的随机延迟
                    Random.nextLong(0, maxDelay + 1)
                }
            } else {
                config.customDelayMinutes * 60 * 1000L
            }
        }

        // 检查加上延迟后是否会跨天 (仅针对非 forceNextDay 的情况，forceNextDay 已经跨天了)
        val targetTimeToday = calendar.timeInMillis + delayMillis
        
        if (!forceNextDay) {
             val endOfToday = Calendar.getInstance().apply {
                timeInMillis = currentTime
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }.timeInMillis

            if (targetTimeToday > endOfToday) {
                // 延迟会导致跨天，设置为明天的目标时间
                calendar.add(Calendar.DAY_OF_YEAR, 1)
                // 跨天时需要重新生成延迟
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
            
            // 如果目标时间已过
            // 只有当过期时间超过 1 小时，才推迟到明天
            if (calendar.timeInMillis + delayMillis <= currentTime) {
                if (calendar.timeInMillis + delayMillis <= currentTime - 60 * 60 * 1000L) {
                    calendar.add(Calendar.DAY_OF_YEAR, 1)
                    // 跨天时需要重新生成延迟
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
            }
        }

        val finalTime = calendar.timeInMillis + delayMillis
        Log.d("CheckInScheduler", "计算闹钟时间: forceNextDay=$forceNextDay, base=${calendar.time}, delay=${delayMillis}ms, final=${Date(finalTime)}")
        return finalTime
    }
}
