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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keran.pocketlog.data.model.Account
import com.keran.pocketlog.data.model.Address
import com.keran.pocketlog.ui.theme.PureWhite
import com.keran.pocketlog.ui.theme.SoftBg
import com.keran.pocketlog.ui.theme.SoftBlue
import com.keran.pocketlog.ui.theme.TextPrimary
import com.keran.pocketlog.ui.theme.TextSecondary

@Composable
fun EditorScreen(
    account: Account?,
    onSave: (Account) -> Unit,
    onCancel: () -> Unit
) {
    // State holders
    var username by remember { mutableStateOf(account?.username ?: "") }
    var password by remember { mutableStateOf(account?.password ?: "") }
    var note by remember { mutableStateOf(account?.note ?: "") }
    var sf by remember { mutableStateOf(account?.address?.sf ?: "广东省") }
    var shi by remember { mutableStateOf(account?.address?.shi ?: "") }
    var xian by remember { mutableStateOf(account?.address?.xian ?: "") }
    var xxdz by remember { mutableStateOf(account?.address?.xxdz ?: "") }
    var lat by remember { mutableStateOf(account?.latitude?.toString() ?: "0.0") }
    var lng by remember { mutableStateOf(account?.longitude?.toString() ?: "0.0") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 40.dp)
            .padding(bottom = 100.dp) // Space for navbar
    ) {
        Text(
            text = if (account == null) "添加新账号" else "编辑配置",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Text(
            text = "请完善以下打卡所需信息",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            modifier = Modifier.padding(bottom = 30.dp)
        )
        
        SoftInput(label = "学号", value = username, onValueChange = { username = it })
        SoftInput(
            label = "密码", 
            value = password, 
            onValueChange = { password = it },
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
        )
        
        SoftInput(
            label = "备注 (选填)",
            value = note,
            onValueChange = { note = it }
        )

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            SoftInput(label = "省份", value = sf, onValueChange = { sf = it }, modifier = Modifier.weight(1f))
            SoftInput(label = "城市", value = shi, onValueChange = { shi = it }, modifier = Modifier.weight(1f))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            SoftInput(label = "区县", value = xian, onValueChange = { xian = it }, modifier = Modifier.weight(1f))
            SoftInput(label = "详细地址", value = xxdz, onValueChange = { xxdz = it }, modifier = Modifier.weight(1f))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            SoftInput(
                label = "纬度 (Lat)", 
                value = lat, 
                onValueChange = { lat = it }, 
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            SoftInput(
                label = "经度 (Lng)", 
                value = lng, 
                onValueChange = { lng = it }, 
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        }

        Spacer(modifier = Modifier.height(40.dp))

        // Save Button
        Button(
            onClick = {
                val newAccount = (account ?: Account()).copy(
                    username = username,
                    password = password,
                    note = note,
                    address = Address(sf, shi, xian, xxdz),
                    latitude = lat.toDoubleOrNull() ?: 0.0,
                    longitude = lng.toDoubleOrNull() ?: 0.0
                )
                onSave(newAccount)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .shadow(8.dp, RoundedCornerShape(20.dp), spotColor = SoftBlue.copy(alpha = 0.5f)),
            colors = ButtonDefaults.buttonColors(
                containerColor = SoftBlue,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(20.dp)
        ) {
            Text(text = "保存并应用", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Cancel Button
        Button(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                contentColor = TextSecondary
            ),
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)) // Light border
        ) {
            Text(text = "放弃更改")
        }
    }
}

@Composable
fun SoftInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    Column(modifier = modifier.padding(bottom = 20.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            modifier = Modifier.padding(bottom = 8.dp, start = 4.dp)
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            cursorBrush = SolidColor(SoftBlue),
            modifier = Modifier
                .fillMaxWidth()
                .shadow(2.dp, RoundedCornerShape(12.dp), spotColor = Color(0x05000000))
                .background(PureWhite, RoundedCornerShape(12.dp))
                .padding(horizontal = 16.dp, vertical = 16.dp),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text("请输入...", color = Color(0xFFCBD5E0))
                    }
                    innerTextField()
                }
            }
        )
    }
}
