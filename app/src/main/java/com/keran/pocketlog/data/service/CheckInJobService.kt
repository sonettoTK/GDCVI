package com.keran.pocketlog.data.service

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.util.Log
import com.keran.pocketlog.data.local.AppConfigManager
import com.keran.pocketlog.data.model.AppConfig
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.Date

/**
 * JobScheduler 备用调度服务
 * 当 AlarmManager 失效时，作为备用机制确保签到执行
 */
class CheckInJobService : JobService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        Log.d("CheckInJobService", "JobScheduler 触发检查")
        
        serviceScope.launch {
            try {
                val configManager = AppConfigManager(applicationContext)
                val config = configManager.configFlow.first()
                
                if (!config.autoCheckInEnabled) {
                    Log.d("CheckInJobService", "自动签到已禁用")
                    jobFinished(params, false)
                    return@launch
                }
                
                val currentTime = System.currentTimeMillis()
                val nextCheckInTime = config.nextScheduledCheckInTime
                
                // 检查是否应该执行签到（时间窗口内）
                if (nextCheckInTime > 0 && 
                    currentTime >= nextCheckInTime - 2 * 60 * 1000L && // 提前2分钟
                    currentTime <= nextCheckInTime + 10 * 60 * 1000L   // 延后10分钟
                ) {
                    Log.d("CheckInJobService", "时间窗口匹配，启动签到服务")
                    // 启动签到服务
                    AutoCheckInService.ensureNotificationChannel(applicationContext)
                    val intent = android.content.Intent(applicationContext, AutoCheckInService::class.java).apply {
                        action = "com.keran.pocketlog.ACTION_CHECK_IN"
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        startForegroundService(intent)
                    } else {
                        startService(intent)
                    }
                } else {
                    Log.d("CheckInJobService", "时间窗口不匹配，跳过执行")
                    // 重新调度 JobScheduler
                    scheduleBackupJob(applicationContext, config)
                }
            } catch (e: Exception) {
                Log.e("CheckInJobService", "Job执行出错", e)
            } finally {
                jobFinished(params, false)
            }
        }
        
        return true // 异步执行
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        Log.d("CheckInJobService", "Job被停止")
        return true // 重新调度
    }

    companion object {
        private const val JOB_ID = 1001
        private const val TAG = "CheckInJobService"

        /**
         * 调度备用 Job
         */
        fun scheduleBackupJob(context: Context, config: AppConfig) {
            if (!config.autoCheckInEnabled) {
                cancelBackupJob(context)
                return
            }

            val jobScheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
            
            // 计算延迟时间
            val currentTime = System.currentTimeMillis()
            val nextCheckInTime = config.nextScheduledCheckInTime
            
            if (nextCheckInTime <= 0 || nextCheckInTime <= currentTime) {
                Log.d(TAG, "无效的签到时间，取消Job调度")
                return
            }
            
            // 设置在签到时间前2分钟触发，最晚延后15分钟（放宽窗口降低CPU占用）
            val delayMillis = (nextCheckInTime - currentTime - 2 * 60 * 1000L).coerceAtLeast(0)
            val deadlineMillis = delayMillis + 17 * 60 * 1000L // 17分钟窗口
            
            val componentName = ComponentName(context, CheckInJobService::class.java)
            
            val builder = JobInfo.Builder(JOB_ID, componentName).apply {
                setMinimumLatency(delayMillis)
                setOverrideDeadline(deadlineMillis)
                setRequiredNetworkType(JobInfo.NETWORK_TYPE_NONE)
                setRequiresCharging(false)
                setRequiresDeviceIdle(false)
                setPersisted(true) // 设备重启后保留
            }
            
            // Android N+ 设置额外约束
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                // 设置最大执行延迟
            }
            
            val result = jobScheduler.schedule(builder.build())
            if (result == JobScheduler.RESULT_SUCCESS) {
                Log.d(TAG, "备用Job调度成功，延迟: ${delayMillis / 1000}秒，截止时间: ${deadlineMillis / 1000}秒")
            } else {
                Log.e(TAG, "备用Job调度失败")
            }
        }

        /**
         * 取消备用 Job
         */
        fun cancelBackupJob(context: Context) {
            val jobScheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
            jobScheduler.cancel(JOB_ID)
            Log.d(TAG, "备用Job已取消")
        }

        /**
         * 检查 Job 是否已调度
         */
        fun isJobScheduled(context: Context): Boolean {
            val jobScheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
            return jobScheduler.allPendingJobs.any { it.id == JOB_ID }
        }
    }
}
