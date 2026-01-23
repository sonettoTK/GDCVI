package com.keran.pocketlog.data.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.keran.pocketlog.R
import com.keran.pocketlog.MainActivity
import com.keran.pocketlog.data.local.AccountDao
import com.keran.pocketlog.data.local.AppConfigManager
import com.keran.pocketlog.data.local.AppDatabase
import com.keran.pocketlog.data.model.AccountStatus
import com.keran.pocketlog.data.model.LogType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AutoCheckInService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var accountDao: AccountDao
    private lateinit var configManager: AppConfigManager
    private val checkInService = CheckInService()

    override fun onCreate() {
        super.onCreate()
        val db = AppDatabase.getDatabase(applicationContext)
        accountDao = db.accountDao()
        configManager = AppConfigManager(applicationContext)
        ensureNotificationChannel(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, createNotification("正在准备自动签到..."))

        serviceScope.launch {
            try {
                performCheckIn()
            } catch (e: Exception) {
                Log.e(TAG, "Error performing auto check-in", e)
                updateNotification("自动签到执行出错")
            } finally {
                // Reschedule for next day
                val config = configManager.configFlow.first()
                if (config.autoCheckInEnabled) {
                    CheckInScheduler(applicationContext).scheduleDailyCheckIn(config)
                }
                stopForeground(true)
                stopSelf()
            }
        }

        return START_STICKY
    }

    private suspend fun performCheckIn() {
        val accounts = accountDao.getAllAccounts().first()
        val config = configManager.configFlow.first()
        
        if (accounts.isEmpty()) {
            updateNotification("没有可执行的账号")
            return
        }

        var successCount = 0
        var failCount = 0

        // Reset status for running
        accounts.forEach { account ->
             accountDao.insertAccount(account.copy(status = AccountStatus.RUNNING))
        }

        accounts.forEachIndexed { index, account ->
            updateNotification("正在执行: ${account.username} (${index + 1}/${accounts.size})")
            
            // Re-use the logic from CheckInService
            // Note: We need a dummy logger here or simple logcat logger
            val logger = object : Logger {
                override fun log(message: String, type: LogType) {
                    Log.d(TAG, "[${account.username}] $message")
                }
            }

            val result = checkInService.sign_in(account, config.offsetRange, logger)
            
            val newStatus = if (result.isSuccess) AccountStatus.SUCCESS else AccountStatus.FAILURE
            if (result.isSuccess) successCount++ else failCount++

            val updatedAccount = account.copy(
                status = newStatus,
                lastCheckInTime = if (result.isSuccess) result.lastCheckInTime else "执行失败",
                checkInCount = if (result.isSuccess) result.checkInCount else account.checkInCount
            )
            accountDao.insertAccount(updatedAccount)
        }

        // Update daily stats
        val totalAccounts = accounts.size
        val newCount = (config.todaySuccessCount + successCount).coerceAtMost(totalAccounts)
        configManager.updateConfig(config.copy(todaySuccessCount = newCount))

        updateNotification("自动签到完成: 成功 $successCount, 失败 $failCount", true)
    }

    private fun createNotification(content: String): Notification {
        val contentIntent = android.app.PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("PocketLog 自动签到")
            .setContentText(content)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(contentIntent)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(content: String, isFinal: Boolean = false) {
        val contentIntent = android.app.PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("PocketLog 自动签到")
            .setContentText(content)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(contentIntent)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOngoing(!isFinal)
            .setAutoCancel(isFinal)
            .build()
        
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, notification)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        private const val TAG = "AutoCheckInService"
        const val CHANNEL_ID = "auto_check_in_channel_v3"
        private const val NOTIFICATION_ID = 1001

        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "自动签到",
                    NotificationManager.IMPORTANCE_HIGH
                )
                channel.description = "显示自动签到执行进度"
                channel.enableVibration(true)
                channel.setShowBadge(false)
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.createNotificationChannel(channel)
            }
        }
    }
}
