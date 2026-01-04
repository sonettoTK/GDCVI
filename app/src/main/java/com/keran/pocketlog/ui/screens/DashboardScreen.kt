package com.keran.pocketlog.ui.screens

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.keran.pocketlog.data.model.Account
import com.keran.pocketlog.data.model.AccountStatus
import com.keran.pocketlog.data.model.AppConfig
import com.keran.pocketlog.data.service.AutoCheckInService
import com.keran.pocketlog.ui.components.CustomTimePicker
import com.keran.pocketlog.ui.theme.*
import com.keran.pocketlog.ui.viewmodel.MainUiState
import java.util.UUID

@Composable
fun DashboardScreen(
    uiState: MainUiState,
    onRunAll: () -> Unit,
    onEditAccount: (String) -> Unit,
    onAddAccount: () -> Unit,
    onDeleteAccount: (String) -> Unit,
    onConfigUpdate: (AppConfig) -> Unit
) {
    val context = LocalContext.current
    var showDeleteDialog by remember { mutableStateOf<String?>(null) }
    var showTimePicker by remember { mutableStateOf(false) }

    // Permission request logic
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        // Handle permission result if needed
    }

    LaunchedEffect(uiState.config.autoCheckInEnabled) {
        if (!uiState.config.autoCheckInEnabled) return@LaunchedEffect

        AutoCheckInService.ensureNotificationChannel(context)

        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            )
            return@LaunchedEffect
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            val channel = manager?.getNotificationChannel(AutoCheckInService.CHANNEL_ID)
            if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) {
                context.startActivity(
                    Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        putExtra(Settings.EXTRA_CHANNEL_ID, AutoCheckInService.CHANNEL_ID)
                    }
                )
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = context.getSystemService(AlarmManager::class.java)
            if (alarmManager != null && !alarmManager.canScheduleExactAlarms()) {
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        data = Uri.parse("package:${context.packageName}")
                    }
                )
            }
        }

        val powerManager = context.getSystemService(PowerManager::class.java)
        if (powerManager != null && !powerManager.isIgnoringBatteryOptimizations(context.packageName)) {
            context.startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    data = Uri.parse("package:${context.packageName}")
                }
            )
        }
    }

    if (showDeleteDialog != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDeleteDialog = null },
            title = { Text("确认删除") },
            text = { Text("您确定要删除此账号吗？此操作无法撤销。") },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        onDeleteAccount(showDeleteDialog!!)
                        showDeleteDialog = null
                    }
                ) {
                    Text("删除", color = com.keran.pocketlog.ui.theme.ErrorRed)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showDeleteDialog = null }) {
                    Text("取消", color = com.keran.pocketlog.ui.theme.InkBlack)
                }
            }
        )
    }

    if (showTimePicker) {
        var tempTime by remember { mutableStateOf(uiState.config.autoCheckInTime) }
        var tempIsCustomDelayEnabled by remember { mutableStateOf(uiState.config.isCustomDelayEnabled) }
        var tempCustomDelayMinutes by remember { mutableStateOf(uiState.config.customDelayMinutes.toString()) }
        var tempIsRandomDelayEnabled by remember { mutableStateOf(uiState.config.isRandomDelayEnabled) }

        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("设置自动签到时间") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CustomTimePicker(
                            initialTime = uiState.config.autoCheckInTime,
                            onTimeSelected = { newTime ->
                                tempTime = newTime
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Custom Delay Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("自定义延迟", style = MaterialTheme.typography.bodyLarge)
                        androidx.compose.material3.Switch(
                            checked = tempIsCustomDelayEnabled,
                            onCheckedChange = { tempIsCustomDelayEnabled = it }
                        )
                    }

                    if (tempIsCustomDelayEnabled) {
                        Spacer(modifier = Modifier.height(8.dp))

                        androidx.compose.material3.OutlinedTextField(
                            value = tempCustomDelayMinutes,
                            onValueChange = {
                                if (it.all { char -> char.isDigit() }) {
                                    tempCustomDelayMinutes = it
                                }
                            },
                            label = { Text("延迟时间 (分钟)") },
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Random Delay Switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("随机延迟", style = MaterialTheme.typography.bodyLarge)
                            androidx.compose.material3.Switch(
                                checked = tempIsRandomDelayEnabled,
                                onCheckedChange = { tempIsRandomDelayEnabled = it }
                            )
                        }

                        Text(
                            text = if (tempIsRandomDelayEnabled)
                                "将在 0 到 ${tempCustomDelayMinutes.ifEmpty { "0" }} 分钟内随机延迟"
                            else
                                "将固定延迟 ${tempCustomDelayMinutes.ifEmpty { "0" }} 分钟",
                            style = MaterialTheme.typography.bodySmall,
                            color = com.keran.pocketlog.ui.theme.TextDim,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        val minutes = tempCustomDelayMinutes.toIntOrNull() ?: 0
                        onConfigUpdate(
                            uiState.config.copy(
                                autoCheckInTime = tempTime,
                                isCustomDelayEnabled = tempIsCustomDelayEnabled,
                                customDelayMinutes = minutes,
                                isRandomDelayEnabled = tempIsRandomDelayEnabled
                            )
                        )
                        showTimePicker = false
                    }
                ) {
                    Text("保存", color = com.keran.pocketlog.ui.theme.InkBlack)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showTimePicker = false }) {
                    Text("取消", color = com.keran.pocketlog.ui.theme.TextDim)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        // Header
        item {
            HeaderSection()
        }

        // Stats
        item {
            val totalAccounts = uiState.accounts.size
            val successCount = uiState.config.todaySuccessCount.coerceAtMost(totalAccounts)
            StatsSection(
                activeAccounts = totalAccounts,
                completedTasks = "$successCount/$totalAccounts"
            )
        }

        // Auto Check-in Section
        item {
            AutoCheckInSection(
                config = uiState.config,
                onToggle = { enabled ->
                    onConfigUpdate(uiState.config.copy(autoCheckInEnabled = enabled))
                },
                onTimeClick = { showTimePicker = true }
            )
        }

        // Run Button
        item {
            Button(
                onClick = onRunAll,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 30.dp)
                    .height(56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = InkBlack,
                    contentColor = Color.White
                ),
                shape = RectangleShape // Minimalist sharp corners
            ) {
                Text(
                    text = "执行所有待办任务",
                    style = MaterialTheme.typography.labelLarge,
                    letterSpacing = 1.sp
                )
            }
        }

        // Section Title
        item {
            SectionTitle("账号名录")
        }

        // Account List
        items(uiState.accounts) { account ->
            AccountItem(
                account = account,
                onClick = { onEditAccount(account.id) },
                onLongClick = { showDeleteDialog = account.id }
            )
        }
        
        // Add Button
        item {
             Button(
                onClick = onAddAccount,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 30.dp, vertical = 20.dp)
                    .height(50.dp)
                    .border(1.dp, InkBlack, RectangleShape),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = InkBlack
                ),
                shape = RectangleShape
            ) {
                Text(text = "+ 录入新账号")
            }
        }
    }
}

@Composable
fun HeaderSection() {
    val dateText = remember {
        val dateFormat = java.text.SimpleDateFormat("'VOL.' MM / yyyy", java.util.Locale.ENGLISH)
        dateFormat.format(java.util.Date())
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 40.dp, bottom = 20.dp, start = 30.dp, end = 30.dp)
    ) {
        Row(
            modifier = Modifier
            .fillMaxWidth()
                .border(width = 0.dp, color = Color.Transparent) // Placeholder
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = "CheckIn",
                style = MaterialTheme.typography.displaySmall, // Using Serif font from theme
                fontSize = 32.sp
            )
            Text(
                text = dateText,
                style = MaterialTheme.typography.labelSmall,
                color = TextDim,
                letterSpacing = 2.sp
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(InkBlack))
    }
}

@Composable
fun StatsSection(activeAccounts: Int, completedTasks: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 30.dp, vertical = 30.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        StatCard(
            label = "活跃账号",
            value = activeAccounts.toString().padStart(2, '0'),
            modifier = Modifier.weight(1f)
        )
        StatCard(
            label = "今日签到",
            value = completedTasks,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .border(1.dp, BorderLine)
            .background(Color.White)
            .padding(20.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextDim,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.displaySmall,
            fontSize = 32.sp
        )
    }
}

@Composable
fun AutoCheckInSection(
    config: AppConfig,
    onToggle: (Boolean) -> Unit,
    onTimeClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 30.dp, vertical = 10.dp)
            .border(1.dp, BorderLine)
            .background(Color.White)
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "每日自动签到",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (config.autoCheckInEnabled) {
                    Text(
                        text = "将在 ${config.autoCheckInTime} 执行",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkBlack,
                        modifier = Modifier.clickable { onTimeClick() }
                    )
                } else {
                    Text(
                        text = "已关闭",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextDim
                    )
                }
            }
            androidx.compose.material3.Switch(
                checked = config.autoCheckInEnabled,
                onCheckedChange = onToggle,
                colors = androidx.compose.material3.SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = InkBlack,
                    uncheckedThumbColor = InkBlack,
                    uncheckedTrackColor = Color.White,
                    uncheckedBorderColor = InkBlack
                )
            )
        }
    }
}

@Composable
fun SectionTitle(title: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 30.dp, end = 30.dp, top = 30.dp, bottom = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontSize = 18.sp
        )
        Spacer(modifier = Modifier.width(15.dp))
        Box(modifier = Modifier.weight(1f).height(1.dp).background(BorderLine))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AccountItem(account: Account, onClick: () -> Unit, onLongClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 30.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "${account.username} / ${if(account.note.isNotEmpty()) account.note else "无备注"}", 
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (account.lastCheckInTime == "从未执行") "待执行签到" else "上一次更新: ${account.lastCheckInTime}",
                style = MaterialTheme.typography.bodySmall,
                color = TextDim
            )
        }
        
        // Status Dot
        val dotColor = when(account.status) {
            AccountStatus.SUCCESS -> SageGreen
            AccountStatus.FAILURE, AccountStatus.ERROR -> Color(0xFFA04040)
            AccountStatus.RUNNING -> ClayGold
            else -> BorderLine
        }
        
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(dotColor, CircleShape)
            )
    }
    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 30.dp).height(1.dp).background(BorderLine))
}
