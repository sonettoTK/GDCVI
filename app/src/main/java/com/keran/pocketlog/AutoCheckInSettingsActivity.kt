package com.keran.pocketlog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.keran.pocketlog.data.local.AppConfigManager
import com.keran.pocketlog.data.service.CheckInScheduler
import com.keran.pocketlog.ui.components.CustomTimePicker
import com.keran.pocketlog.ui.theme.PocketLogTheme
import com.keran.pocketlog.ui.theme.SoftBlue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class AutoCheckInSettingsActivity : ComponentActivity() {
    private lateinit var configManager: AppConfigManager
    private lateinit var scheduler: CheckInScheduler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        configManager = AppConfigManager(application)
        scheduler = CheckInScheduler(application)

        setContent {
            PocketLogTheme {
                AutoCheckInScreen(
                    configManager = configManager,
                    scheduler = scheduler,
                    onBack = { finish() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoCheckInScreen(
    configManager: AppConfigManager,
    scheduler: CheckInScheduler,
    onBack: () -> Unit
) {
    val config by configManager.configFlow.collectAsState(initial = runBlocking { configManager.configFlow.first() })
    val scope = rememberCoroutineScope()

    var tempTime by remember(config.autoCheckInTime) { mutableStateOf(config.autoCheckInTime) }
    var tempIsCustomDelayEnabled by remember(config.isCustomDelayEnabled) { mutableStateOf(config.isCustomDelayEnabled) }
    var tempCustomDelayMinutes by remember(config.customDelayMinutes) { mutableStateOf(config.customDelayMinutes.toString()) }
    var tempIsRandomDelayEnabled by remember(config.isRandomDelayEnabled) { mutableStateOf(config.isRandomDelayEnabled) }

    Scaffold(
        topBar = {
             CenterAlignedTopAppBar(
                title = { Text("设置自动签到时间", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        },
        bottomBar = {
             Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .navigationBarsPadding(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Button(
                    onClick = onBack,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(50.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp)
                ) {
                    Text("取消", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        val newDelay = tempCustomDelayMinutes.toIntOrNull() ?: 0
                        scope.launch {
                            val updatedConfig = config.copy(
                                autoCheckInTime = tempTime,
                                isCustomDelayEnabled = tempIsCustomDelayEnabled,
                                customDelayMinutes = newDelay,
                                isRandomDelayEnabled = tempIsRandomDelayEnabled,
                                autoCheckInEnabled = true,
                                nextScheduledCheckInTime = 0L,
                                randomDelayMillis = 0L
                            )
                            configManager.updateConfig(updatedConfig)
                            scheduler.scheduleDailyCheckIn(updatedConfig)
                        }
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(50.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp)
                ) {
                    Text("确认并开启", fontWeight = FontWeight.Bold)
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .padding(horizontal = 24.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            
            CustomTimePicker(
                initialTime = tempTime,
                onTimeSelected = { newTime -> tempTime = newTime }
            )

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("自定义延迟", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
                Switch(
                    checked = tempIsCustomDelayEnabled,
                    onCheckedChange = { tempIsCustomDelayEnabled = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                        uncheckedBorderColor = Color.Transparent
                    )
                )
            }

            if (tempIsCustomDelayEnabled) {
                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = tempCustomDelayMinutes,
                    onValueChange = { if (it.all { char -> char.isDigit() }) tempCustomDelayMinutes = it },
                    label = { Text("延迟时间 (分钟)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                        focusedLabelColor = MaterialTheme.colorScheme.primary,
                        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    )
                )
                
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("随机延迟", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
                    Switch(
                        checked = tempIsRandomDelayEnabled,
                        onCheckedChange = { tempIsRandomDelayEnabled = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                            uncheckedBorderColor = Color.Transparent
                        )
                    )
                }

                Text(
                    text = if (tempIsRandomDelayEnabled)
                        "将在 0 到 ${tempCustomDelayMinutes.ifEmpty { "0" }} 分钟内随机延迟"
                    else
                        "将固定延迟 ${tempCustomDelayMinutes.ifEmpty { "0" }} 分钟",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
