package com.keran.pocketlog.ui.screens

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keran.pocketlog.data.model.Account
import com.keran.pocketlog.data.model.Address
import com.keran.pocketlog.ui.theme.SoftBg
import com.keran.pocketlog.ui.theme.BgCard
import com.keran.pocketlog.ui.theme.BorderLight
import com.keran.pocketlog.ui.theme.BrandPrimary
import com.keran.pocketlog.ui.theme.Error
import com.keran.pocketlog.ui.theme.TextPrimary
import com.keran.pocketlog.ui.theme.TextSecondary
import com.keran.pocketlog.ui.theme.TextTertiary
import com.keran.pocketlog.ui.theme.hardShadow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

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
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    
    val scope = rememberCoroutineScope()
    val client = remember { OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).build() }
    
    fun fetchCoordinates() {
        val fullAddress = "$sf$shi$xian$xxdz"
        if (fullAddress.isBlank() || fullAddress == "广东省") {
            errorMsg = "请先填写完整地址"
            return
        }
        
        errorMsg = null
        isLoading = true
        
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val encodedAddress = URLEncoder.encode(fullAddress, "UTF-8")
                    val tk = "90cd6311a647be465bb4a21a35c36da6"
                    val url = "https://api.tianditu.gov.cn/geocoder?ds=%7B%22keyWord%22:%22$encodedAddress%22%7D&tk=$tk"
                    
                    Log.d("Geocoder", "URL: $url")
                    
                    val request = Request.Builder()
                        .url(url)
                        .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                        .addHeader("Referer", "https://www.bchrt.com/")
                        .get()
                        .build()
                    
                    val response = client.newCall(request).execute()
                    val body = response.body?.string() ?: throw Exception("Empty response")
                    
                    Log.d("Geocoder", "Response: $body")
                    
                    val latRegex = "\"lat\":\"([^\"]+)\"".toRegex()
                    val lonRegex = "\"lon\":\"([^\"]+)\"".toRegex()
                    
                    val latMatch = latRegex.find(body)
                    val lonMatch = lonRegex.find(body)
                    
                    if (latMatch != null && lonMatch != null) {
                        Pair(latMatch.groupValues[1], lonMatch.groupValues[1])
                    } else {
                        throw Exception("无法解析坐标")
                    }
                }
                
                lat = result.first
                lng = result.second
            } catch (e: Exception) {
                Log.e("Geocoder", "Error: ${e.message}")
                errorMsg = "获取坐标失败: ${e.message}"
            } finally {
                isLoading = false
            }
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
            text = if (account == null) "添加新账号" else "编辑配置",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Text(
            text = "请完善以下打卡所需信息",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            modifier = Modifier.padding(bottom = 24.dp)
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

        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SoftInput(
                label = "纬度 (Lat) 例: 39.9", 
                value = lat, 
                onValueChange = { lat = it }, 
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            SoftInput(
                label = "经度 (Lng) 例: 116.4", 
                value = lng, 
                onValueChange = { lng = it }, 
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val shape = RoundedCornerShape(2.dp)
            val dx = if (pressed) 2.dp else 0.dp
            val dy = if (pressed) 2.dp else 0.dp

            Row(
                modifier = Modifier
                    .height(44.dp)
                    .offset(x = dx, y = dy)
                    .clip(shape)
                    .background(Color.Transparent)
                    .border(1.dp, BorderLight, shape)
                    .clickable(
                        enabled = !isLoading,
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { fetchCoordinates() }
                    )
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = BrandPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = if (isLoading) "获取中..." else "自动获取坐标",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary
                )
            }
            
            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    color = Error,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(40.dp))

        // Save Button
        run {
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val shape = RoundedCornerShape(8.dp)
            val dx = if (pressed) 2.dp else (-2).dp
            val dy = if (pressed) 2.dp else (-2).dp

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .offset(x = dx, y = dy)
                    .hardShadow(shape = shape, color = TextPrimary)
                    .clip(shape)
                    .background(BrandPrimary)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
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
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "保存并应用",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Cancel Button
        run {
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val shape = RoundedCornerShape(2.dp)
            val dx = if (pressed) 2.dp else 0.dp
            val dy = if (pressed) 2.dp else 0.dp

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .offset(x = dx, y = dy)
                    .clip(shape)
                    .background(Color.Transparent)
                    .border(1.dp, BorderLight, shape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onCancel
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "放弃更改",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary
                )
            }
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
    var focused by remember { mutableStateOf(false) }
    Column(modifier = modifier.padding(bottom = 24.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        val shape = RoundedCornerShape(2.dp)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            cursorBrush = SolidColor(BrandPrimary),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused }
                .then(
                    if (focused) Modifier.hardShadow(shape = shape, color = BrandPrimary, offsetX = 3.dp, offsetY = 3.dp) else Modifier
                )
                .clip(shape)
                .background(BgCard)
                .border(2.dp, if (focused) BrandPrimary else BorderLight, shape)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text("请输入...", color = TextTertiary)
                    }
                    innerTextField()
                }
            }
        )
    }
}
