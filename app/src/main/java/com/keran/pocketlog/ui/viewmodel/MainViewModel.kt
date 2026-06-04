package com.keran.pocketlog.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.keran.pocketlog.data.local.AppConfigManager
import com.keran.pocketlog.data.local.AppDatabase
import com.keran.pocketlog.data.local.ConfigExporter
import com.keran.pocketlog.data.local.ConfigImporter
import com.keran.pocketlog.data.model.Account
import com.keran.pocketlog.data.model.AccountStatus
import com.keran.pocketlog.data.model.AppConfig
import com.keran.pocketlog.data.model.LogEntry
import com.keran.pocketlog.data.model.LogType
import com.keran.pocketlog.data.service.CheckInScheduler
import com.keran.pocketlog.data.service.CheckInService
import com.keran.pocketlog.data.service.CheckInResult
import com.keran.pocketlog.data.service.KeepAliveService
import com.keran.pocketlog.data.service.HelperService
import com.keran.pocketlog.data.service.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MainUiState(
    val accounts: List<Account> = emptyList(),
    val logs: List<LogEntry> = emptyList(),
    val config: AppConfig = AppConfig(),
    val isRunning: Boolean = false,
    val totalTasks: Int = 0,
    val sessionCompleted: Int = 0 
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val checkInService = CheckInService()
    private val database = AppDatabase.getDatabase(application)
    private val accountDao = database.accountDao()
    private val configManager = AppConfigManager(application)
    private val scheduler = CheckInScheduler(application)

    init {
        viewModelScope.launch {
            // Observe accounts from database
            launch {
                accountDao.getAllAccounts().collectLatest { accounts ->
                    _uiState.update { it.copy(accounts = accounts, totalTasks = accounts.size) }
                }
            }

            // Observe config from DataStore
            launch {
                configManager.configFlow.collectLatest { config ->
                    _uiState.update { it.copy(config = config) }
                }
            }

            // Ensure scheduler is active if enabled
            val currentConfig = configManager.configFlow.first()

            // Restore keep-alive service if enabled
            if (currentConfig.isKeepAliveEnabled) {
                KeepAliveService.start(getApplication())
                HelperService.start(getApplication())
            }

            if (currentConfig.autoCheckInEnabled) {
                // 使用 tryRestoreSchedule 避免改变已存在的随机延迟时间
                scheduler.tryRestoreSchedule(currentConfig)
            }

            // Check and reset daily stats
            checkAndResetDailyStats()
        }
        
        addLog("系统初始化完成", LogType.INFO)
    }

    fun addLog(message: String, type: LogType = LogType.INFO) {
        val entry = LogEntry(message = message, type = type)
        _uiState.update { 
            it.copy(logs = it.logs + entry)
        }
    }
    
    // Logger interface implementation
    private val logger = object : Logger {
        override fun log(message: String, type: LogType) {
            addLog(message, type)
        }
    }

    fun runAllTasks() {
        if (_uiState.value.isRunning) return
        
        _uiState.update { it.copy(isRunning = true, sessionCompleted = 0, logs = emptyList()) }
        addLog("开始执行批量签到任务...", LogType.INFO)

        viewModelScope.launch(Dispatchers.IO) {
            val accounts = _uiState.value.accounts
            val config = _uiState.value.config
            
            // Reset status (Not persisting running status as it's transient)
            val resetAccounts = accounts.map { it.copy(status = AccountStatus.RUNNING) }
            _uiState.update { it.copy(accounts = resetAccounts) }

            var sessionSuccessCount = 0
            
            accounts.forEachIndexed { index, account ->
                addLog("正在启动任务 [${index + 1}/${accounts.size}]: ${account.username}", LogType.INFO)
                
                val result = checkInService.sign_in(account, config.offsetRange, logger)
                
                val newStatus = if (result.isSuccess) AccountStatus.SUCCESS else AccountStatus.FAILURE
                if (result.isSuccess) {
                    sessionSuccessCount++
                    // Increment persistent daily success count only if it doesn't exceed total tasks
                    val currentConfig = configManager.configFlow.first()
                    val totalAccounts = _uiState.value.accounts.size
                    if (currentConfig.todaySuccessCount < totalAccounts) {
                        configManager.updateConfig(currentConfig.copy(
                            todaySuccessCount = (currentConfig.todaySuccessCount + 1).coerceAtMost(totalAccounts)
                        ))
                    }
                }
                
                // Update account status in memory and DB
                val updatedAccount = account.copy(
                    status = newStatus,
                    lastCheckInTime = if (result.isSuccess) result.lastCheckInTime else "执行失败",
                    checkInCount = if (result.isSuccess) result.checkInCount else account.checkInCount
                )
                
                accountDao.insertAccount(updatedAccount) // Persist last check in time and status

                _uiState.update { state ->
                    state.copy(sessionCompleted = state.sessionCompleted + 1)
                }
            }
            
            addLog("所有任务执行完毕。成功: $sessionSuccessCount, 失败: ${accounts.size - sessionSuccessCount}", if (sessionSuccessCount == accounts.size) LogType.SUCCESS else LogType.WARNING)
            _uiState.update { it.copy(isRunning = false) }
        }
    }

    private suspend fun checkAndResetDailyStats() {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val currentConfig = configManager.configFlow.first()
        
        if (currentConfig.lastResetDate != today) {
            configManager.updateConfig(currentConfig.copy(
                todaySuccessCount = 0,
                lastResetDate = today
            ))
            addLog("新的一天，已重置签到统计", LogType.INFO)
        }
    }

    fun updateConfig(newConfig: AppConfig) {
        viewModelScope.launch {
            val oldConfig = configManager.configFlow.first()
            configManager.updateConfig(newConfig)
            
            // Handle scheduler changes
            if (newConfig.autoCheckInEnabled) {
                if (!oldConfig.autoCheckInEnabled || 
                    oldConfig.autoCheckInTime != newConfig.autoCheckInTime ||
                    oldConfig.isCustomDelayEnabled != newConfig.isCustomDelayEnabled ||
                    oldConfig.customDelayMinutes != newConfig.customDelayMinutes ||
                    oldConfig.isRandomDelayEnabled != newConfig.isRandomDelayEnabled
                ) {
                    scheduler.scheduleDailyCheckIn(newConfig)
                    addLog("已开启/更新每日自动签到: ${newConfig.autoCheckInTime}", LogType.INFO)
                }
            } else if (oldConfig.autoCheckInEnabled) {
                scheduler.cancelCheckIn()
                addLog("已关闭每日自动签到", LogType.WARNING)
            }
            
            addLog("配置已持久化保存", LogType.INFO)
        }
    }

    fun updateAccount(updatedAccount: Account) {
        viewModelScope.launch {
            accountDao.insertAccount(updatedAccount)
            addLog("账号 ${updatedAccount.username} 信息已保存", LogType.INFO)
        }
    }
    
    fun addAccount(newAccount: Account) {
        viewModelScope.launch {
            accountDao.insertAccount(newAccount)
            addLog("添加并保存新账号: ${newAccount.username}", LogType.INFO)
        }
    }

    fun deleteAccount(accountId: String) {
        viewModelScope.launch {
            accountDao.deleteAccountById(accountId)
            addLog("已从数据库删除账号", LogType.WARNING)
        }
    }

    fun importConfig(inputStream: java.io.InputStream) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                addLog("正在导入配置文件...", LogType.INFO)
                val importer = ConfigImporter()
                val (offsetRange, accounts) = importer.parse(inputStream)

                // 更新 AppConfig
                val currentConfig = configManager.configFlow.first()
                if (currentConfig.offsetRange != offsetRange) {
                    configManager.updateConfig(currentConfig.copy(offsetRange = offsetRange))
                    addLog("全局抖动范围已更新为: $offsetRange", LogType.INFO)
                }

                // 更新 Accounts
                var addedCount = 0
                var updatedCount = 0
                
                val existingAccounts = accountDao.getAllAccounts().first()
                
                accounts.forEach { newAccount ->
                    val existing = existingAccounts.find { it.username == newAccount.username }
                    if (existing != null) {
                        // 保留原有 ID 和状态，只更新信息
                        val updated = newAccount.copy(
                            id = existing.id,
                            status = existing.status,
                            lastCheckInTime = existing.lastCheckInTime,
                            checkInCount = existing.checkInCount
                        )
                        accountDao.insertAccount(updated)
                        updatedCount++
                    } else {
                        accountDao.insertAccount(newAccount)
                        addedCount++
                    }
                }
                
                addLog("配置导入完成。新增: $addedCount, 更新: $updatedCount", LogType.SUCCESS)
                
            } catch (e: Exception) {
                e.printStackTrace()
                addLog("导入配置失败: ${e.message}", LogType.ERROR)
            } finally {
                try {
                    inputStream.close()
                } catch (e: Exception) {
                    // ignore
                }
            }
        }
    }

    fun exportConfigToDeeplink(): String {
        val exporter = ConfigExporter()
        val accounts = _uiState.value.accounts
        val config = _uiState.value.config
        return exporter.exportToDeeplink(accounts, config)
    }

    fun importConfigFromDeeplink(deeplink: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                addLog("正在从链接导入配置...", LogType.INFO)
                val exporter = ConfigExporter()
                val (offsetRange, accounts) = exporter.parseDeeplink(deeplink)

                // 更新 AppConfig
                val currentConfig = configManager.configFlow.first()
                if (currentConfig.offsetRange != offsetRange) {
                    configManager.updateConfig(currentConfig.copy(offsetRange = offsetRange))
                    addLog("全局抖动范围已更新为: $offsetRange", LogType.INFO)
                }

                // 更新 Accounts
                var addedCount = 0
                var updatedCount = 0
                
                val existingAccounts = accountDao.getAllAccounts().first()
                
                accounts.forEach { newAccount ->
                    val existing = existingAccounts.find { it.username == newAccount.username }
                    if (existing != null) {
                        val updated = newAccount.copy(
                            id = existing.id,
                            status = existing.status,
                            lastCheckInTime = existing.lastCheckInTime,
                            checkInCount = existing.checkInCount
                        )
                        accountDao.insertAccount(updated)
                        updatedCount++
                    } else {
                        accountDao.insertAccount(newAccount)
                        addedCount++
                    }
                }
                
                addLog("配置导入完成。新增: $addedCount, 更新: $updatedCount", LogType.SUCCESS)
                
            } catch (e: Exception) {
                e.printStackTrace()
                addLog("导入配置失败: ${e.message}", LogType.ERROR)
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // 清空所有账号
                accountDao.deleteAllAccounts()
                
                // 重置配置到默认值
                val defaultConfig = AppConfig()
                configManager.updateConfig(defaultConfig)
                
                // 清空日志
                _uiState.update { it.copy(logs = emptyList()) }
                
                addLog("所有数据已清空", LogType.WARNING)
            } catch (e: Exception) {
                e.printStackTrace()
                addLog("清空数据失败: ${e.message}", LogType.ERROR)
            }
        }
    }
}
