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
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keran.pocketlog.data.model.AppConfig
import com.keran.pocketlog.data.service.KeepAliveService
import com.keran.pocketlog.ui.theme.*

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
            .padding(horizontal = 30.dp, vertical = 40.dp)
            .verticalScroll(rememberScrollState())
    ) {
        SectionTitle("系统偏好")

        Button(
            onClick = {
                importConfigLauncher.launch(arrayOf("*/*"))
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 15.dp)
                .height(50.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SageGreen,
                contentColor = Color.White
            ),
            shape = RectangleShape
        ) {
            Text("导入配置文件 (config.yaml)")
        }

        MinimalInput(
            label = "坐标随机抖动范围 (offset_range)",
            value = offsetRange,
            onValueChange = { 
                offsetRange = it
                it.toDoubleOrNull()?.let { newOffset ->
                    onConfigUpdate(config.copy(offsetRange = newOffset))
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "0.0002 ≈ 10~25米。",
                style = MaterialTheme.typography.labelSmall,
                color = TextDim,
                fontSize = 10.sp
            )
            Text(
                text = "当前: $offsetRange",
                style = MaterialTheme.typography.labelSmall,
                color = TextDim,
                fontSize = 10.sp
            )
        }
        
        Spacer(modifier = Modifier.height(30.dp))

        SectionTitle("超级保活模式")
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "开启前台驻留服务", style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = "在通知栏显示常驻图标，极大提升后台存活能力，防止定时签到失效。",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextDim
                )
            }
            Switch(
                checked = config.isKeepAliveEnabled,
                onCheckedChange = { enabled ->
                    onConfigUpdate(config.copy(isKeepAliveEnabled = enabled))
                    if (enabled) {
                        KeepAliveService.start(context)
                    } else {
                        KeepAliveService.stop(context)
                    }
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = SageGreen
                )
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "隐藏后台卡片", style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = "开启后，App 将不会出现在系统的多任务切换列表中，保护隐私。",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextDim
                )
            }
            Switch(
                checked = config.isHideBackgroundCardEnabled,
                onCheckedChange = { enabled ->
                    onConfigUpdate(config.copy(isHideBackgroundCardEnabled = enabled))
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = SageGreen
                )
            )
        }

        Spacer(modifier = Modifier.height(30.dp))

        SectionTitle("后台运行优化")
        
        Text(
            text = "为确保定时签到在后台能准时触发，建议完成以下配置：",
            style = MaterialTheme.typography.labelSmall,
            color = TextDim,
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
                containerColor = if (isIgnoringBatteryOptimizations) SageGreen else InkBlack,
                contentColor = Color.White
            ),
            shape = RectangleShape,
            enabled = !isIgnoringBatteryOptimizations
        ) {
            Text(text = if (isIgnoringBatteryOptimizations) "1. 已忽略电池优化" else "1. 申请忽略电池优化")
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
                contentColor = InkBlack
            ),
            border = androidx.compose.foundation.BorderStroke(1.dp, InkBlack),
            shape = RectangleShape
        ) {
            Text("2. 开启自启动/后台弹出 (应用详情)")
        }

        Text(
            text = "注意：部分机型（如小米/华为）需在“应用详情”中手动开启“自启动”和“后台弹出界面”权限，否则杀死后台后无法被唤醒。",
            style = MaterialTheme.typography.labelSmall,
            color = TextDim,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            modifier = Modifier.padding(top = 10.dp)
        )
        
        // Danger Zone
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 50.dp)
                .background(ErrorBg)
                .border(1.dp, Color(0xFFF0D0D0))
                .padding(20.dp)
        ) {
            Column {
                Text(
                    text = "危险操作",
                    style = MaterialTheme.typography.labelSmall,
                    color = ErrorRed,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                OutlinedButton(
                    onClick = { /* TODO */ },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = ErrorRed
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF0D0D0)),
                    shape = RectangleShape
                ) {
                    Text("抹除所有本地档案")
                }
            }
        }
    }
}
