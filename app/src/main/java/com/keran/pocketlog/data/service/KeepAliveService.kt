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
 * 优化：降低检查频率，减少CPU占用
 */
class KeepAliveService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lastHelperCheckTime = 0L
    private var lastHelperStartTime = 0L
    private val CHECK_INTERVAL = 5 * 60 * 1000L // 5分钟检查一次（从30秒延长）
    private val START_COOLDOWN = 10 * 1000L // 启动冷却时间10秒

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
        
        // 定期检查辅助服务（降低频率）
        serviceScope.launch {
            while (isActive) {
                delay(CHECK_INTERVAL)
                checkAndStartHelperService()
            }
        }
        
        return START_STICKY
    }
    
    private fun startHelperService() {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastHelperStartTime < START_COOLDOWN) {
            return // 冷却期内，避免重复启动
        }
        
        try {
            HelperService.start(this)
            lastHelperStartTime = currentTime
            Log.d("KeepAliveService", "已启动 HelperService")
        } catch (e: Exception) {
            Log.e("KeepAliveService", "启动 HelperService 失败", e)
        }
    }
    
    private fun checkAndStartHelperService() {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastHelperCheckTime < CHECK_INTERVAL) {
            return // 避免频繁检查
        }
        lastHelperCheckTime = currentTime
        
        // 检查HelperService是否运行
        if (!isServiceRunning(HelperService::class.java.name)) {
            Log.d("KeepAliveService", "检测到HelperService未运行，正在启动...")
            startHelperService()
        }
    }
    
    private fun isServiceRunning(serviceClassName: String): Boolean {
        val manager = getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        return manager.getRunningServices(Integer.MAX_VALUE).any { 
            it.service.className == serviceClassName 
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
        // 延迟重启，避免立即重启导致的循环
        serviceScope.launch {
            delay(5000) // 5秒后重启
            try {
                start(this@KeepAliveService)
            } catch (e: Exception) {
                Log.e("KeepAliveService", "延迟重启失败", e)
            }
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
