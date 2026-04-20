package com.keran.pocketlog.ui.screens

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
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

    // 在概览页面拦截返回键，退出应用
    BackHandler {
        (context as? Activity)?.finish()
    }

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
        contentPadding = PaddingValues(bottom = 116.dp)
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
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val shape = RoundedCornerShape(8.dp)
            val dx = if (pressed) 2.dp else (-2).dp
            val dy = if (pressed) 2.dp else (-2).dp

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .height(56.dp)
                    .offset(x = dx, y = dy)
                    .hardShadow(shape = shape, color = TextPrimary)
                    .clip(shape)
                    .background(BrandPrimary)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onRunAll
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "立即执行所有任务",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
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
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val shape = RoundedCornerShape(8.dp)
            val dx = if (pressed) 2.dp else 0.dp
            val dy = if (pressed) 2.dp else 0.dp

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .height(56.dp)
                    .offset(x = dx, y = dy)
                    .clip(shape)
                    .background(BgCard)
                    .border(2.dp, BrandPrimary, shape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onAddAccount
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+ 录入新账号",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = BrandPrimary
                )
            }
        }
    }
}

@Composable
fun HeaderSection() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 32.dp, bottom = 24.dp, start = 24.dp, end = 24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column {
            Text(
                text = "概览",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            Text(
                text = "管理你的自动签到任务",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        val avatarShape = RoundedCornerShape(topStart = 28.dp, topEnd = 18.dp, bottomEnd = 32.dp, bottomStart = 22.dp)
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(avatarShape)
                .background(BrandPrimaryLight)
                .border(2.dp, BrandPrimary, avatarShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "P",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = BrandPrimary
            )
        }
    }
}

@Composable
fun StatsSection(activeAccounts: Int, completedTasks: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        StatCard(
            label = "活跃账号",
            value = activeAccounts.toString().padStart(2, '0'),
            valueColor = BrandPrimary,
            borderColor = TextPrimary,
            shadowColor = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        StatCard(
            label = "今日签到",
            value = completedTasks,
            valueColor = BrandAccent,
            borderColor = BrandAccent,
            shadowColor = BrandAccent,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun StatCard(
    label: String, 
    value: String, 
    valueColor: Color,
    borderColor: Color,
    shadowColor: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = modifier
            .hardShadow(shape = shape, color = shadowColor)
            .clip(shape)
            .background(BgCard)
            .border(2.dp, borderColor, shape)
            .padding(vertical = 18.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            lineHeight = 36.sp
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
fun AutoCheckInSection(
    config: AppConfig,
    onToggle: (Boolean) -> Unit,
    onTimeClick: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp)
            .hardShadow(shape = shape, color = TextPrimary)
            .clip(shape)
            .background(BgCard)
            .border(2.dp, TextPrimary, shape)
            .padding(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onTimeClick)
            ) {
                val iconShape = RoundedCornerShape(2.dp)
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(iconShape)
                        .background(BrandPrimaryLight)
                        .border(2.dp, BrandPrimary, iconShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_schedule_24dp),
                        contentDescription = null,
                        tint = BrandPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "每日自动签到",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (config.autoCheckInEnabled) {
                            Text(
                                text = "将在 ${config.autoCheckInTime} 执行",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Set time",
                                tint = BorderMedium,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Text(
                                text = "已关闭",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextTertiary
                            )
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.width(16.dp))

            androidx.compose.material3.Switch(
                checked = config.autoCheckInEnabled,
                onCheckedChange = onToggle,
                colors = androidx.compose.material3.SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = BrandPrimary,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = BorderLight,
                    uncheckedBorderColor = BorderMedium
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
                    .background(BrandPrimaryLight, RoundedCornerShape(2.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_schedule_24dp),
                        contentDescription = null,
                        tint = BrandPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = nextTimeText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrandPrimary,
                        fontWeight = FontWeight.Medium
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
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = TextSecondary,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 8.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AccountItem(account: Account, onClick: () -> Unit, onLongClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = RoundedCornerShape(8.dp)
    val dx = if (pressed) 2.dp else 0.dp
    val dy = if (pressed) 2.dp else 0.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 4.dp)
            .offset(x = dx, y = dy)
            .clip(shape)
            .background(BgCard)
            .border(1.dp, BorderLight, shape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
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
                            AccountStatus.SUCCESS -> Success
                            AccountStatus.FAILURE -> Error
                            else -> TextTertiary
                        }, 
                        CircleShape
                    )
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = account.username,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Text(
                    text = buildString {
                        if (account.note.isNotEmpty()) {
                            append(account.note)
                            append(" | ")
                        }
                        append("打卡: ")
                        append(account.checkInCount)
                        append("次 | 最近: ")
                        append(account.lastCheckInTime)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        
        // Chevron
        Text("›", color = BorderMedium, fontSize = 22.sp, fontWeight = FontWeight.Light)
    }
}
