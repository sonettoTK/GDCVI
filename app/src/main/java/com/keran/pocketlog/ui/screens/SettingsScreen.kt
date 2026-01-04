package com.keran.pocketlog.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keran.pocketlog.data.model.AppConfig
import com.keran.pocketlog.ui.theme.BorderLine
import com.keran.pocketlog.ui.theme.ErrorBg
import com.keran.pocketlog.ui.theme.ErrorRed
import com.keran.pocketlog.ui.theme.TextDim

@Composable
fun SettingsScreen(
    config: AppConfig,
    onConfigUpdate: (AppConfig) -> Unit
) {
    var offsetRange by remember { mutableStateOf(config.offsetRange.toString()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 30.dp, vertical = 40.dp)
            .padding(bottom = 100.dp)
    ) {
        SectionTitle("系统偏好")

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
                text = "基于高斯分布算法。0.0002 ≈ 10~25米。",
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
