package com.keran.pocketlog.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keran.pocketlog.ui.theme.BgCard
import com.keran.pocketlog.ui.theme.BorderLight
import com.keran.pocketlog.ui.theme.BrandPrimary
import com.keran.pocketlog.ui.theme.BrandPrimaryLight
import com.keran.pocketlog.ui.theme.TextPrimary
import com.keran.pocketlog.ui.theme.TextSecondary
import com.keran.pocketlog.ui.theme.TextTertiary
import com.keran.pocketlog.ui.theme.hardShadow

@Composable
fun CustomTimePicker(
    initialTime: String, // HH:mm
    onTimeSelected: (String) -> Unit
) {
    // 输入缓冲区，例如 "0730"
    var inputBuffer by remember(initialTime) { 
        mutableStateOf(initialTime.replace(":", "")) 
    }

    val quickTimes = listOf("07:00", "07:30", "08:00", "08:30", "09:00", "12:00", "18:00")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. 大尺寸时间显示区域
        val displayShape = RoundedCornerShape(8.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .hardShadow(shape = displayShape, color = TextPrimary)
                .clip(displayShape)
                .background(BgCard)
                .border(2.dp, TextPrimary, displayShape)
                .padding(vertical = 18.dp)
                .padding(bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "执行时间",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondary,
                letterSpacing = 1.2.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            val displayTime = formatBuffer(inputBuffer)
            Text(
                text = displayTime,
                fontSize = 64.sp,
                fontWeight = FontWeight.ExtraBold,
                color = BrandPrimary,
                letterSpacing = 1.sp
            )
        }

        // 2. 快捷时间芯片栏
        Spacer(modifier = Modifier.height(24.dp))

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 4.dp)
        ) {
            items(quickTimes) { time ->
                val chipShape = RoundedCornerShape(20.dp)
                Box(
                    modifier = Modifier
                        .clip(chipShape)
                        .background(BgCard)
                        .border(1.dp, BorderLight, chipShape)
                        .clickable {
                            inputBuffer = time.replace(":", "")
                            onTimeSelected(time)
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(text = time, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                }
            }
        }

        // 3. 数字键盘 (4x3)
        val keys = listOf(
            "1", "2", "3",
            "4", "5", "6",
            "7", "8", "9",
            "C", "0", "DEL"
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            for (i in 0 until 4) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (j in 0 until 3) {
                        val key = keys[i * 3 + j]
                        KeyButton(
                            text = key,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                when (key) {
                                    "C" -> {
                                        inputBuffer = ""
                                    }
                                    "DEL" -> {
                                        if (inputBuffer.isNotEmpty()) {
                                            inputBuffer = inputBuffer.dropLast(1)
                                        }
                                    }
                                    else -> {
                                        // 如果已经满4位，重新开始输入
                                        if (inputBuffer.length == 4) {
                                            val newBuffer = key
                                            if (isValidPartialBuffer(newBuffer)) {
                                                inputBuffer = newBuffer
                                            }
                                        } else if (inputBuffer.length < 4) {
                                            val newBuffer = inputBuffer + key
                                            if (isValidPartialBuffer(newBuffer)) {
                                                inputBuffer = newBuffer
                                                if (inputBuffer.length == 4) {
                                                    onTimeSelected(formatBuffer(inputBuffer))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun KeyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSpecial = text == "C" || text == "DEL"
    val shape = RoundedCornerShape(8.dp)
    
    Box(
        modifier = modifier
            .height(54.dp)
            .clip(shape)
            .background(if (isSpecial) Color.Transparent else BgCard)
            .border(1.dp, if (isSpecial) BorderLight else BorderLight, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (text == "DEL") {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Delete",
                tint = TextSecondary,
                modifier = Modifier.size(24.dp)
            )
        } else {
            Text(
                text = text,
                fontSize = if (isSpecial) 14.sp else 22.sp,
                fontWeight = FontWeight.Bold,
                color = if (isSpecial) TextSecondary else TextPrimary
            )
        }
    }
}

// 格式化缓冲区为 HH:mm
private fun formatBuffer(buffer: String): String {
    val padded = buffer.padEnd(4, '0')
    return "${padded.substring(0, 2)}:${padded.substring(2, 4)}"
}

// 校验部分输入是否合法（防止输入 25:00 等）
private fun isValidPartialBuffer(buffer: String): Boolean {
    if (buffer.isEmpty()) return true
    
    // 校验小时
    if (buffer.length >= 1) {
        val h1 = buffer[0].digitToInt()
        if (h1 > 2) return false
    }
    if (buffer.length >= 2) {
        val hour = buffer.substring(0, 2).toInt()
        if (hour >= 24) return false
    }
    
    // 校验分钟
    if (buffer.length >= 3) {
        val m1 = buffer[2].digitToInt()
        if (m1 >= 6) return false
    }
    
    return true
}
