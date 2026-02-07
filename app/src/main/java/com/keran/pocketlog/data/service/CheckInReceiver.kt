package com.keran.pocketlog.data.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.keran.pocketlog.data.local.AppConfigManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class CheckInReceiver : BroadcastReceiver() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        Log.d("CheckInReceiver", "Received intent: $action")

        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                Log.d("CheckInReceiver", "Rescheduling alarms after boot/update")
                val pendingResult = goAsync()
                scope.launch {
                    try {
                        val configManager = AppConfigManager(context.applicationContext)
                        val config = configManager.configFlow.first()
                        if (config.autoCheckInEnabled) {
                            // 使用 tryRestoreSchedule 避免改变已存在的随机延迟时间
                            CheckInScheduler(context.applicationContext).tryRestoreSchedule(config)
                            Log.d("CheckInReceiver", "Successfully restored daily check-in")
                        }
                    } catch (e: Exception) {
                        Log.e("CheckInReceiver", "Failed to reschedule check-in", e)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}
