package com.keran.pocketlog.data.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.keran.pocketlog.MainActivity
import com.keran.pocketlog.R
import kotlinx.coroutines.*

/**
 * 辅助服务 - 与 KeepAliveService 形成双服务保活
 * 当一个服务被杀死时，另一个服务会尝试重新启动它
 */
class HelperService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, createNotification())
        
        // 启动主保活服务
        startKeepAliveService()
        
        // 定期检查并重启主保活服务
        serviceScope.launch {
            while (isActive) {
                delay(30_000) // 每30秒检查一次
                startKeepAliveService()
            }
        }
        
        return START_STICKY
    }
    
    private fun startKeepAliveService() {
        try {
            KeepAliveService.start(this)
            Log.d("HelperService", "已启动/检查 KeepAliveService")
        } catch (e: Exception) {
            Log.e("HelperService", "启动 KeepAliveService 失败", e)
        }
    }

    private fun createNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("签到守护运行中")
            .setContentText("双重保障确保自动签到不被中断")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "辅助守护服务"
            val descriptionText = "双重保活机制的辅助服务"
            val importance = NotificationManager.IMPORTANCE_MIN
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
                setShowBadge(false)
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        // 尝试重新启动自己
        try {
            start(this)
        } catch (e: Exception) {
            Log.e("HelperService", "自启动失败", e)
        }
    }

    companion object {
        private const val NOTIFICATION_ID = 998
        private const val CHANNEL_ID = "helper_service_channel"

        fun start(context: Context) {
            val intent = Intent(context, HelperService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, HelperService::class.java)
            context.stopService(intent)
        }
    }
}
