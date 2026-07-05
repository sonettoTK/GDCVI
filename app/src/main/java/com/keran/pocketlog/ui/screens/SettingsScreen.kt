package com.keran.pocketlog.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.keran.pocketlog.data.model.AppConfig
import com.keran.pocketlog.data.service.KeepAliveService
import com.keran.pocketlog.ui.theme.SoftBg
import com.keran.pocketlog.ui.theme.BgCard
import com.keran.pocketlog.ui.theme.BgSecondary
import com.keran.pocketlog.ui.theme.BorderLight
import com.keran.pocketlog.ui.theme.BorderMedium
import com.keran.pocketlog.ui.theme.BrandPrimary
import com.keran.pocketlog.ui.theme.BrandPrimaryLight
import com.keran.pocketlog.ui.theme.Error
import com.keran.pocketlog.ui.theme.ErrorBg
import com.keran.pocketlog.ui.theme.Success
import com.keran.pocketlog.ui.theme.TextPrimary
import com.keran.pocketlog.ui.theme.TextSecondary
import com.keran.pocketlog.ui.theme.TextTertiary

@Composable
fun SettingsScreen(
    config: AppConfig,
    onConfigUpdate: (AppConfig) -> Unit,
    onImportConfig: (Uri) -> Unit,
    onExportConfig: () -> String,
    onImportFromDeeplink: (String) -> Unit,
    onClearAllData: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var offsetRange by remember { mutableStateOf(config.offsetRange.toString()) }
    var isIgnoringBatteryOptimizations by remember { mutableStateOf(false) }
    var deeplinkInput by remember { mutableStateOf("") }

    val importConfigLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { onImportConfig(it) }
    }

    fun checkBatteryOptimization() {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        isIgnoringBatteryOptimizations = powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    LaunchedEffect(Unit) {
        checkBatteryOptimization()
    }

    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                // 延迟检查，给系统一点时间处理
                kotlinx.coroutines.GlobalScope.launch {
                    delay(500)
                    checkBatteryOptimization()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftBg)
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 116.dp)
    ) {
        Text(
            text = "设置",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary,
            modifier = Modifier.padding(bottom = 24.dp)
        )

        // Group 1: Config & Params
        SettingsGroup(title = "基础配置") {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                PrimaryButton(
                    text = "导入配置文件 (config.yaml)",
                    onClick = { importConfigLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                PrimaryButton(
                    text = "导出配置链接",
                    onClick = {
                        val deeplink = onExportConfig()
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = ClipData.newPlainText("配置链接", deeplink)
                        clipboard.setPrimaryClip(clip)
                        Toast.makeText(context, "配置链接已复制到剪贴板", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "从链接导入配置",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                val linkInputShape = RoundedCornerShape(4.dp)
                BasicTextField(
                    value = deeplinkInput,
                    onValueChange = { deeplinkInput = it },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                    cursorBrush = SolidColor(BrandPrimary),
                    singleLine = true,
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(linkInputShape)
                                .background(BgCard)
                                .border(1.dp, BorderLight, linkInputShape)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (deeplinkInput.isEmpty()) {
                                Text(
                                    text = "粘贴配置链接 (pocketlog://...)",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextTertiary
                                )
                            }
                            innerTextField()
                        }
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                SecondaryButton(
                    text = "导入",
                    onClick = {
                        if (deeplinkInput.isNotEmpty()) {
                            onImportFromDeeplink(deeplinkInput)
                            deeplinkInput = ""
                            Toast.makeText(context, "正在导入配置...", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = deeplinkInput.isNotEmpty()
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "坐标随机抖动范围",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                val inputShape = RoundedCornerShape(4.dp)
                BasicTextField(
                    value = offsetRange,
                    onValueChange = {
                        offsetRange = it
                        it.toDoubleOrNull()?.let { newOffset ->
                            onConfigUpdate(config.copy(offsetRange = newOffset))
                        }
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    cursorBrush = SolidColor(BrandPrimary),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(inputShape)
                                .background(BgCard)
                                .border(1.dp, BorderLight, inputShape)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            innerTextField()
                        }
                    }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "0.0002 ≈ 10~25米",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "当前: $offsetRange",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Group 2: Keep Alive
        SettingsGroup(title = "保活与隐私") {
            Column {
                SettingsSwitchItem(
                    title = "前台驻留服务",
                    desc = "在通知栏显示图标，防止后台被杀",
                    checked = config.isKeepAliveEnabled,
                    showDivider = true,
                    onCheckedChange = { enabled ->
                        onConfigUpdate(config.copy(isKeepAliveEnabled = enabled))
                        if (enabled) {
                            KeepAliveService.start(context)
                        } else {
                            KeepAliveService.stop(context)
                        }
                    }
                )

                SettingsSwitchItem(
                    title = "隐藏后台卡片",
                    desc = "在多任务列表中隐藏 App 内容",
                    checked = config.isHideBackgroundCardEnabled,
                    showDivider = false,
                    onCheckedChange = { enabled ->
                        onConfigUpdate(config.copy(isHideBackgroundCardEnabled = enabled))
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Group 3: Optimization
        SettingsGroup(title = "运行优化") {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "为确保定时任务准时触发，建议：",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                PrimaryButton(
                    text = if (isIgnoringBatteryOptimizations) "已忽略电池优化" else "申请忽略电池优化",
                    enabled = !isIgnoringBatteryOptimizations,
                    onClick = {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        context.startActivity(intent)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = if (isIgnoringBatteryOptimizations) Success else BrandPrimary
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "部分系统还需要在应用详情中手动开启自启动和后台运行权限",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                SecondaryButton(
                    text = "打开应用详情设置",
                    onClick = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        context.startActivity(intent)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Danger Zone
        DangerZone(onClearAllData = onClearAllData)
    }
}

@Composable
fun SettingsGroup(
    title: String,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(4.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(BgCard)
            .border(1.dp, BorderLight, shape)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .height(0.5.dp)
                .background(BorderLight)
        )
        content()
    }
}

@Composable
fun SettingsSwitchItem(
    title: String,
    desc: String,
    checked: Boolean,
    showDivider: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (showDivider) {
                    Modifier.border(0.dp, Color.Transparent)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = BrandPrimary,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = BorderLight
            )
        )
    }

    if (showDivider) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(BorderLight)
        )
    }
}

@Composable
private fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = BrandPrimary
) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(if (enabled) containerColor else BorderLight)
            .clickable(
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(BgCard)
            .border(1.dp, BrandPrimary, shape)
            .clickable(
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = BrandPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DangerZone(onClearAllData: () -> Unit) {
    val context = LocalContext.current
    var showDialog by remember { mutableStateOf(false) }

    if (showDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("确认清空所有数据？") },
            text = { Text("此操作将删除所有账号信息和配置，且无法恢复。") },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        onClearAllData()
                        showDialog = false
                        Toast.makeText(context, "数据已清空", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("确认", color = Error)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ErrorBg)
            .border(1.dp, Error, shape)
            .padding(18.dp)
    ) {
        Column {
            Text(
                text = "危险区域",
                style = MaterialTheme.typography.titleSmall,
                color = Error,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            val ghostShape = RoundedCornerShape(4.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(ghostShape)
                    .background(Color.Transparent)
                    .border(1.dp, Error, ghostShape)
                    .clickable { showDialog = true },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "清空所有数据",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = Error
                )
            }
        }
    }
}
