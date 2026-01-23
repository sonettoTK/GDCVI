package com.keran.pocketlog.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keran.pocketlog.data.model.AppConfig
import com.keran.pocketlog.data.service.KeepAliveService
import com.keran.pocketlog.ui.theme.PureWhite
import com.keran.pocketlog.ui.theme.SoftBg
import com.keran.pocketlog.ui.theme.SoftBlue
import com.keran.pocketlog.ui.theme.SoftGreen
import com.keran.pocketlog.ui.theme.SoftRed
import com.keran.pocketlog.ui.theme.TextPrimary
import com.keran.pocketlog.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    config: AppConfig,
    onConfigUpdate: (AppConfig) -> Unit,
    onImportConfig: (Uri) -> Unit
) {
    val context = LocalContext.current
    var offsetRange by remember { mutableStateOf(config.offsetRange.toString()) }
    var isIgnoringBatteryOptimizations by remember { mutableStateOf(false) }

    val importConfigLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { onImportConfig(it) }
    }

    LaunchedEffect(Unit) {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        isIgnoringBatteryOptimizations = powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftBg)
            .padding(horizontal = 24.dp, vertical = 40.dp)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 100.dp)
    ) {
        Text(
            text = "系统设置",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            modifier = Modifier.padding(bottom = 20.dp)
        )

        // Group 1: Config & Params
        SettingsGroup(title = "基础配置") {
            Button(
                onClick = {
                    importConfigLauncher.launch(arrayOf("*/*"))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .shadow(4.dp, RoundedCornerShape(16.dp), spotColor = SoftBlue.copy(alpha = 0.3f)),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SoftBlue,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("导入配置文件 (config.yaml)", fontWeight = FontWeight.Bold)
            }
            
            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "坐标随机抖动范围",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                modifier = Modifier.padding(bottom = 8.dp, start = 4.dp)
            )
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
                cursorBrush = SolidColor(SoftBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SoftBg, RoundedCornerShape(12.dp)) // Inner bg darker than card
                    .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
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
        
        Spacer(modifier = Modifier.height(20.dp))

        // Group 2: Keep Alive
        SettingsGroup(title = "保活与隐私") {
            SettingsSwitchItem(
                title = "前台驻留服务",
                desc = "在通知栏显示图标，防止后台被杀。",
                checked = config.isKeepAliveEnabled,
                onCheckedChange = { enabled ->
                    onConfigUpdate(config.copy(isKeepAliveEnabled = enabled))
                    if (enabled) {
                        KeepAliveService.start(context)
                    } else {
                        KeepAliveService.stop(context)
                    }
                }
            )
            
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFF7FAFC)))

            SettingsSwitchItem(
                title = "隐藏后台卡片",
                desc = "在多任务列表中隐藏 App 内容。",
                checked = config.isHideBackgroundCardEnabled,
                onCheckedChange = { enabled ->
                    onConfigUpdate(config.copy(isHideBackgroundCardEnabled = enabled))
                }
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Group 3: Optimization
        SettingsGroup(title = "运行优化") {
            Text(
                text = "为确保定时任务准时触发，建议开启：",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                modifier = Modifier.padding(bottom = 15.dp)
            )

            Button(
                onClick = {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    context.startActivity(intent)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isIgnoringBatteryOptimizations) SoftGreen else TextPrimary,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(16.dp),
                enabled = !isIgnoringBatteryOptimizations
            ) {
                Text(text = if (isIgnoringBatteryOptimizations) "已忽略电池优化" else "申请忽略电池优化")
            }

            Spacer(modifier = Modifier.height(15.dp))

            OutlinedButton(
                onClick = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    context.startActivity(intent)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = TextPrimary
                ),
                border = androidx.compose.foundation.BorderStroke(1.dp, TextPrimary),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("应用详情 (开启自启动)")
            }
        }
        
        Spacer(modifier = Modifier.height(30.dp))

        // Danger Zone
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(4.dp, RoundedCornerShape(20.dp), spotColor = Color(0x05000000))
                .background(Color(0xFFFFF5F5), RoundedCornerShape(20.dp))
                .border(1.dp, SoftRed.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                .padding(20.dp)
        ) {
            Column {
                Text(
                    text = "危险区域",
                    style = MaterialTheme.typography.titleSmall,
                    color = SoftRed,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 15.dp)
                )
                OutlinedButton(
                    onClick = { /* TODO */ },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = SoftRed
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SoftRed.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("清空所有数据")
                }
            }
        }
    }
}

@Composable
fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = TextSecondary,
            modifier = Modifier.padding(start = 10.dp, bottom = 8.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(2.dp, RoundedCornerShape(20.dp), spotColor = Color(0x05000000))
                .background(PureWhite, RoundedCornerShape(20.dp))
                .padding(20.dp)
        ) {
            Column {
                content()
            }
        }
    }
}

@Composable
fun SettingsSwitchItem(
    title: String,
    desc: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureWhite,
                checkedTrackColor = SoftBlue,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFFCBD5E0),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}
