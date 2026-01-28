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
 * 主保活服务 - 与 HelperService 形成双服务保活
 */
class KeepAliveService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = createNotification()
        startForeground(NOTIFICATION_ID, notification)
        
        // 启动辅助服务
        startHelperService()
        
        // 定期检查并重启辅助服务
        serviceScope.launch {
            while (isActive) {
                delay(30_000) // 每30秒检查一次
                startHelperService()
            }
        }
        
        return START_STICKY
    }
    
    private fun startHelperService() {
        try {
            HelperService.start(this)
            Log.d("KeepAliveService", "已启动/检查 HelperService")
        } catch (e: Exception) {
            Log.e("KeepAliveService", "启动 HelperService 失败", e)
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
            .setContentTitle("超级保活模式已开启")
            .setContentText("正在守护后台自动签到任务...")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "后台守护服务"
            val descriptionText = "用于确保后台任务不被系统杀死的守护进程"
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
            Log.e("KeepAliveService", "自启动失败", e)
        }
    }

    companion object {
        private const val NOTIFICATION_ID = 999
        private const val CHANNEL_ID = "keep_alive_channel"

        fun start(context: Context) {
            val intent = Intent(context, KeepAliveService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, KeepAliveService::class.java)
            context.stopService(intent)
        }
    }
}
