package com.keran.pocketlog.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.keran.pocketlog.data.local.AppConfigManager
import com.keran.pocketlog.data.local.AppDatabase
import com.keran.pocketlog.data.model.Account
import com.keran.pocketlog.data.model.AccountStatus
import com.keran.pocketlog.data.model.Address
import com.keran.pocketlog.data.model.AppConfig
import com.keran.pocketlog.data.model.LogEntry
import com.keran.pocketlog.data.model.LogType
import com.keran.pocketlog.data.service.CheckInScheduler
import com.keran.pocketlog.data.service.CheckInService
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
    val sessionCompleted: Int = 0 // 改名为 sessionCompleted，代表本次执行的进度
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

            // Check and reset daily stats
            checkAndResetDailyStats()

            // Initial data load if empty
            val currentAccounts = accountDao.getAllAccounts().first()
            if (currentAccounts.isEmpty()) {
                val initialAccounts = listOf(
                    Account(
                        username = "2301030350",
                        password = "Gdcvi260138@",
                        address = Address("广东省", "中山市", "东区", "广东省中山市东区春花墩正街27号"),
                        latitude = 22.51055,
                        longitude = 113.41746
                    ),
                    Account(
                        username = "2301030311",
                        password = "1005hsk108@",
                        address = Address("广东省", "深圳市", "龙岗区", "广东省深圳市龙岗区宝龙街道深汕路572号1楼"),
                        latitude = 22.709759,
                        longitude = 114.310362
                    ),
                    Account(
                        username = "2301270119",
                        password = "Davviid233!",
                        address = Address("广东省", "广州市", "南沙区", "广东省广州市南沙区大岗镇勇友家具"),
                        latitude = 22.80229,
                        longitude = 113.38121
                    ),
                    Account(
                        username = "2301030354",
                        password = "3687465690Zn@",
                        address = Address("广东省", "珠海市", "香洲区", "广东省珠海市香洲区前山街道永晟家居城停车场"),
                        latitude = 22.25499,
                        longitude = 113.52333
                    )
                )
                initialAccounts.forEach { accountDao.insertAccount(it) }
                addLog("检测到数据库为空，已加载初始账号", LogType.INFO)
            }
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
                
                val newStatus = if (result) AccountStatus.SUCCESS else AccountStatus.FAILURE
                if (result) {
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
                    lastCheckInTime = if (result) SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()).format(Date()) else "执行失败"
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
}
