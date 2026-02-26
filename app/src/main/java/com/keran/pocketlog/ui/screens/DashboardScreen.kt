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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.keran.pocketlog.R
import com.keran.pocketlog.data.model.Account
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.keran.pocketlog.data.model.AccountStatus
import com.keran.pocketlog.data.model.AppConfig
import com.keran.pocketlog.data.service.AutoCheckInService
import com.keran.pocketlog.ui.components.CustomTimePicker
import com.keran.pocketlog.ui.theme.*
import com.keran.pocketlog.ui.viewmodel.MainUiState

import com.keran.pocketlog.AutoCheckInSettingsActivity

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
            title = { Text("确认删除", fontWeight = FontWeight.Bold) },
            text = { Text("确定要删除这个账号吗？此操作无法撤销。") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog?.let(onDeleteAccount)
                        showDeleteDialog = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SoftRed)
                ) {
                    Text("删除", color = Color.White)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showDeleteDialog = null }) {
                    Text("取消", color = TextSecondary)
                }
            },
            containerColor = Color.White,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftBg),
        contentPadding = PaddingValues(bottom = 120.dp) // Adjusted for new nav bar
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
                onTimeClick = {
                    context.startActivity(Intent(context, AutoCheckInSettingsActivity::class.java))
                }
            )
        }

        // Run Button
        item {
            Button(
                onClick = onRunAll,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .height(60.dp)
                    .shadow(10.dp, RoundedCornerShape(20.dp), spotColor = SoftBlue.copy(alpha = 0.3f)),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SoftBlue,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(20.dp)
            ) {
                Text(
                    text = "立即执行所有任务",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Section Title
        item {
            SectionTitle("账号列表")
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
                    .padding(horizontal = 24.dp, vertical = 20.dp)
                    .height(56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = SoftBlue
                ),
                shape = RoundedCornerShape(20.dp),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
            ) {
                Text(text = "+ 录入新账号", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun HeaderSection() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 50.dp, bottom = 20.dp, start = 24.dp, end = 24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "概览",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text(
                text = "欢迎回来，美好的一天！",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
        // Avatar Placeholder
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(IconBgBlue, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .background(SoftBlue, CircleShape)
            )
        }
    }
}

@Composable
fun StatsSection(activeAccounts: Int, completedTasks: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        StatCard(
            label = "活跃账号",
            value = activeAccounts.toString().padStart(2, '0'),
            iconColor = SoftBlue,
            bgColor = IconBgBlue,
            modifier = Modifier.weight(1f)
        )
        StatCard(
            label = "今日签到",
            value = completedTasks,
            iconColor = SoftGreen,
            bgColor = IconBgGreen,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun StatCard(
    label: String, 
    value: String, 
    iconColor: Color, 
    bgColor: Color, 
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .shadow(5.dp, RoundedCornerShape(20.dp), spotColor = Color(0x05000000))
            .background(Color.White, RoundedCornerShape(20.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .background(bgColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(text = value, fontWeight = FontWeight.Bold, color = iconColor, fontSize = 18.sp)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            fontWeight = FontWeight.Bold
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
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp)
            .shadow(5.dp, RoundedCornerShape(20.dp), spotColor = Color(0x05000000))
            .background(Color.White, RoundedCornerShape(20.dp))
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { onTimeClick() }
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(IconBgBlue, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_schedule_24dp),
                        contentDescription = null,
                        tint = SoftBlue,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = "每日自动签到",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (config.autoCheckInEnabled) {
                            Text(
                                text = "将在 ${config.autoCheckInTime} 执行",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftBlue
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Set time",
                                tint = SoftBlue,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Text(
                                text = "已关闭",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
            
            androidx.compose.material3.Switch(
                checked = config.autoCheckInEnabled,
                onCheckedChange = onToggle,
                colors = androidx.compose.material3.SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = SoftBlue,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = Color(0xFFE2E8F0),
                    uncheckedBorderColor = Color.Transparent
                )
            )
        }
        
        // 显示下次打卡时间
        if (config.autoCheckInEnabled && config.nextScheduledCheckInTime > 0) {
            Spacer(modifier = Modifier.height(12.dp))
            val nextTimeMillis = config.nextScheduledCheckInTime
            val nowMillis = System.currentTimeMillis()
            val nextTimeText = formatNextCheckInText(nextTimeMillis = nextTimeMillis, nowMillis = nowMillis)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(IconBgBlue, RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_schedule_24dp),
                        contentDescription = null,
                        tint = SoftBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = nextTimeText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

internal fun formatNextCheckInText(
    nextTimeMillis: Long,
    nowMillis: Long,
    locale: java.util.Locale = java.util.Locale.getDefault()
): String {
    val nextDate = java.util.Date(nextTimeMillis)

    val nowCal = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
    val nextCal = java.util.Calendar.getInstance().apply { timeInMillis = nextTimeMillis }
    val tomorrowCal = (nowCal.clone() as java.util.Calendar).apply { add(java.util.Calendar.DAY_OF_YEAR, 1) }

    val nowDayKey = nowCal.get(java.util.Calendar.YEAR) * 1000 + nowCal.get(java.util.Calendar.DAY_OF_YEAR)
    val nextDayKey = nextCal.get(java.util.Calendar.YEAR) * 1000 + nextCal.get(java.util.Calendar.DAY_OF_YEAR)
    val tomorrowDayKey = tomorrowCal.get(java.util.Calendar.YEAR) * 1000 + tomorrowCal.get(java.util.Calendar.DAY_OF_YEAR)

    return when {
        nextTimeMillis <= nowMillis -> {
            val sdf = java.text.SimpleDateFormat("MM-dd HH:mm", locale)
            "打卡时间已过（将补签）: ${sdf.format(nextDate)}"
        }

        nextDayKey == nowDayKey -> {
            val sdf = java.text.SimpleDateFormat("HH:mm", locale)
            "下次打卡: 今天 ${sdf.format(nextDate)}"
        }

        nextDayKey == tomorrowDayKey -> {
            val sdf = java.text.SimpleDateFormat("HH:mm", locale)
            "下次打卡: 明天 ${sdf.format(nextDate)}"
        }

        else -> {
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", locale)
            "下次打卡: ${sdf.format(nextDate)}"
        }
    }
}

@Composable
fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = TextPrimary,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AccountItem(account: Account, onClick: () -> Unit, onLongClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 6.dp)
            .shadow(2.dp, RoundedCornerShape(16.dp), spotColor = Color(0x05000000))
            .background(Color.White, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(
                        when(account.status) {
                            AccountStatus.SUCCESS -> SoftGreen
                            AccountStatus.FAILURE -> SoftRed
                            else -> SoftYellow
                        }, 
                        CircleShape
                    )
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = account.username,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = if (account.note.isNotEmpty()) account.note else "无备注",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Text(
                    text = "打卡: ${account.checkInCount}次 | 最近: ${account.lastCheckInTime}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary.copy(alpha = 0.7f)
                )
            }
        }
        
        // Chevron
        Text("›", color = Color(0xFFCBD5E0), fontSize = 24.sp, fontWeight = FontWeight.Light)
    }
}
