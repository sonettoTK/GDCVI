package com.keran.pocketlog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keran.pocketlog.data.local.AppConfigManager
import com.keran.pocketlog.data.service.CheckInScheduler
import com.keran.pocketlog.ui.components.CustomTimePicker
import com.keran.pocketlog.ui.theme.PocketLogTheme
import com.keran.pocketlog.ui.theme.BgCard
import com.keran.pocketlog.ui.theme.BorderLight
import com.keran.pocketlog.ui.theme.BrandPrimary
import com.keran.pocketlog.ui.theme.SoftBg
import com.keran.pocketlog.ui.theme.TextPrimary
import com.keran.pocketlog.ui.theme.TextSecondary
import com.keran.pocketlog.ui.theme.TextTertiary
import com.keran.pocketlog.ui.theme.hardShadow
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftBg)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 24.dp, top = 24.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val backShape = RoundedCornerShape(2.dp)
            Box(
                modifier = Modifier
                    .clip(backShape)
                    .background(Color.Transparent)
                    .border(1.dp, BorderLight, backShape)
                    .clickable(onClick = onBack)
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Back",
                    tint = TextSecondary
                )
            }

            Text(
                text = "设置自动签到时间",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                modifier = Modifier.padding(start = 12.dp)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CustomTimePicker(
                initialTime = tempTime,
                onTimeSelected = { newTime -> tempTime = newTime }
            )

            Spacer(modifier = Modifier.height(24.dp))

            SettingsCard {
                SettingsSwitchRow(
                    title = "自定义延迟",
                    checked = tempIsCustomDelayEnabled,
                    onCheckedChange = { tempIsCustomDelayEnabled = it }
                )

                if (tempIsCustomDelayEnabled) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LabeledNumberField(
                        label = "延迟时间 (分钟)",
                        value = tempCustomDelayMinutes,
                        onValueChange = { if (it.all { ch -> ch.isDigit() }) tempCustomDelayMinutes = it }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    SettingsSwitchRow(
                        title = "随机延迟",
                        checked = tempIsRandomDelayEnabled,
                        onCheckedChange = { tempIsRandomDelayEnabled = it }
                    )

                    Text(
                        text = if (tempIsRandomDelayEnabled)
                            "将在 0 到 ${tempCustomDelayMinutes.ifEmpty { "0" }} 分钟内随机延迟"
                        else
                            "将固定延迟 ${tempCustomDelayMinutes.ifEmpty { "0" }} 分钟",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .navigationBarsPadding(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SecondaryBottomButton(
                text = "取消",
                onClick = onBack,
                modifier = Modifier.weight(1f)
            )

            PrimaryBottomButton(
                text = "确认并开启",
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
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .hardShadow(shape = shape, color = TextPrimary)
            .clip(shape)
            .background(BgCard)
            .border(2.dp, TextPrimary, shape)
            .padding(16.dp),
        content = content
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge, color = TextPrimary, fontWeight = FontWeight.Medium)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = BrandPrimary,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = BorderLight,
                uncheckedBorderColor = BorderLight
            )
        )
    }
}

@Composable
private fun LabeledNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = TextSecondary,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp
    )
    val shape = RoundedCornerShape(2.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(BrandPrimary),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(shape)
            .background(BgCard)
            .border(2.dp, BorderLight, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text("请输入...", color = TextTertiary)
                inner()
            }
        }
    )
}

@Composable
private fun PrimaryBottomButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = RoundedCornerShape(8.dp)
    val dx = if (pressed) 2.dp else (-2).dp
    val dy = if (pressed) 2.dp else (-2).dp

    Box(
        modifier = modifier
            .height(56.dp)
            .offset(x = dx, y = dy)
            .hardShadow(shape = shape, color = TextPrimary)
            .clip(shape)
            .background(BrandPrimary)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

@Composable
private fun SecondaryBottomButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = RoundedCornerShape(8.dp)
    val dx = if (pressed) 2.dp else 0.dp
    val dy = if (pressed) 2.dp else 0.dp

    Box(
        modifier = modifier
            .height(56.dp)
            .offset(x = dx, y = dy)
            .clip(shape)
            .background(BgCard)
            .border(2.dp, BrandPrimary, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = BrandPrimary)
    }
}
