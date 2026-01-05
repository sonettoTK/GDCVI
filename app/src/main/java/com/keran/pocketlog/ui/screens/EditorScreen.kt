package com.keran.pocketlog.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keran.pocketlog.data.model.Account
import com.keran.pocketlog.data.model.Address
import com.keran.pocketlog.ui.theme.BorderLine
import com.keran.pocketlog.ui.theme.InkBlack
import com.keran.pocketlog.ui.theme.TextDim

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
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 30.dp, vertical = 40.dp)
            .padding(bottom = 100.dp) // Space for navbar
    ) {
        Text(
            text = "配置编辑",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(bottom = 30.dp)
        )
        
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(BorderLine))
        Spacer(modifier = Modifier.height(30.dp))

        MinimalInput(label = "学号 (Username)", value = username, onValueChange = { username = it })
        MinimalInput(
            label = "通行密码 (Password)", 
            value = password, 
            onValueChange = { password = it }
        )
        
        MinimalInput(
            label = "备注 (Note)",
            value = note,
            onValueChange = { note = it }
        )

        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            MinimalInput(label = "省份 (sf)", value = sf, onValueChange = { sf = it }, modifier = Modifier.weight(1f))
            MinimalInput(label = "城市 (shi)", value = shi, onValueChange = { shi = it }, modifier = Modifier.weight(1f))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            MinimalInput(label = "区县 (xian)", value = xian, onValueChange = { xian = it }, modifier = Modifier.weight(1f))
            MinimalInput(label = "详细地址 (xxdz)", value = xxdz, onValueChange = { xxdz = it }, modifier = Modifier.weight(1f))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            MinimalInput(
                label = "纬度坐标 (lat)", 
                value = lat, 
                onValueChange = { lat = it }, 
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            MinimalInput(
                label = "经度坐标 (lng)", 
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
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = InkBlack,
                contentColor = Color.White
            ),
            shape = RectangleShape
        ) {
            Text(text = "保存并应用", letterSpacing = 1.sp)
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Cancel Button
        Button(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .border(1.dp, InkBlack, RectangleShape),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                contentColor = InkBlack
            ),
            shape = RectangleShape
        ) {
            Text(text = "放弃更改")
        }
    }
}

@Composable
fun MinimalInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    Column(modifier = modifier.padding(bottom = 25.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextDim,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = InkBlack),
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            cursorBrush = SolidColor(InkBlack),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            decorationBox = { innerTextField ->
                Column {
                    innerTextField()
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(BorderLine))
                }
            }
        )
    }
}
