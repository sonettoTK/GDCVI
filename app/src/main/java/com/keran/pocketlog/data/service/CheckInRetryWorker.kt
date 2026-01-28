package com.keran.pocketlog.data.service

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.keran.pocketlog.data.local.AppConfigManager
import com.keran.pocketlog.data.local.AppDatabase
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 签到重试 Worker
 * 用于在签到完成后检查是否所有账号都成功，如果有失败的则重试
 */
class CheckInRetryWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        Log.d("CheckInRetryWorker", "开始检查签到结果...")
        val context = applicationContext
        
        try {
            val database = AppDatabase.getDatabase(context)
            val accountDao = database.accountDao()
            val configManager = AppConfigManager(context)
            val config = configManager.configFlow.first()
            
            // 获取所有账号
            val accounts = accountDao.getAllAccounts().first()
            
            if (accounts.isEmpty()) {
                Log.d("CheckInRetryWorker", "没有账号需要检查")
                return Result.success()
            }
            
            // 检查今天是否已经重置过统计
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            if (config.lastResetDate != today) {
                Log.d("CheckInRetryWorker", "新的一天，跳过重试检查")
                return Result.success()
            }
            
            // 找出失败的账号
            val failedAccounts = accounts.filter { 
                it.status.name == "FAILURE" || it.status.name == "ERROR" || it.lastCheckInTime == "执行失败"
            }
            
            if (failedAccounts.isEmpty()) {
                Log.d("CheckInRetryWorker", "所有账号签到成功，无需重试")
                return Result.success()
            }
            
            Log.w("CheckInRetryWorker", "发现 ${failedAccounts.size} 个失败账号，启动重试...")
            
            // 启动自动签到服务进行重试
            AutoCheckInService.ensureNotificationChannel(context)
            val intent = android.content.Intent(context, AutoCheckInService::class.java).apply {
                action = "com.keran.pocketlog.ACTION_CHECK_IN_RETRY"
            }
            
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            
            return Result.success()
        } catch (e: Exception) {
            Log.e("CheckInRetryWorker", "检查签到结果时出错", e)
            return Result.retry()
        }
    }
}
