package com.keran.pocketlog.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keran.pocketlog.data.model.LogEntry
import com.keran.pocketlog.data.model.LogType
import com.keran.pocketlog.ui.theme.*
import com.keran.pocketlog.ui.viewmodel.MainUiState

@Composable
fun MonitorScreen(uiState: MainUiState) {
    val listState = rememberLazyListState()

    // Auto-scroll to bottom
    LaunchedEffect(uiState.logs.size) {
        if (uiState.logs.isNotEmpty()) {
            listState.animateScrollToItem(uiState.logs.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftBg)
            .padding(horizontal = 24.dp)
            .padding(top = 50.dp, bottom = 100.dp)
    ) {
        // Header with stats
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "执行日志",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "共 ${uiState.logs.size} 条记录",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            
            // Log type legend
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LogTypeIndicator(LogType.INFO, "信息")
                LogTypeIndicator(LogType.SUCCESS, "成功")
                LogTypeIndicator(LogType.WARNING, "警告")
                LogTypeIndicator(LogType.ERROR, "错误")
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(4.dp, RoundedCornerShape(20.dp), spotColor = Color(0x05000000))
                .background(PureWhite, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .padding(16.dp)
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (uiState.logs.isEmpty()) {
                    item {
                        EmptyLogPlaceholder()
                    }
                }
                items(
                    items = uiState.logs,
                    key = { it.id }
                ) { log ->
                    LogItem(log)
                }
            }
        }
    }
}

@Composable
private fun LogTypeIndicator(type: LogType, label: String) {
    val color = when (type) {
        LogType.INFO -> SoftBlue
        LogType.SUCCESS -> SoftGreen
        LogType.WARNING -> SoftYellow
        LogType.ERROR -> SoftRed
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun EmptyLogPlaceholder() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = null,
            tint = Color(0xFFCBD5E0),
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "暂无日志记录",
            color = TextSecondary,
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            text = "执行签到任务后将在此显示日志",
            color = TextSecondary.copy(alpha = 0.7f),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
fun LogItem(log: LogEntry) {
    val (icon, iconColor, bgColor) = when (log.type) {
        LogType.INFO -> Triple(
            Icons.Default.Info,
            SoftBlue,
            IconBgBlue
        )
        LogType.SUCCESS -> Triple(
            Icons.Default.CheckCircle,
            SoftGreen,
            IconBgGreen
        )
        LogType.WARNING -> Triple(
            Icons.Default.Warning,
            SoftYellow,
            IconBgYellow
        )
        LogType.ERROR -> Triple(
            Icons.Default.Close,
            SoftRed,
            IconBgRed
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = bgColor.copy(alpha = 0.3f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Icon
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(bgColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            // Content
            Column(
                modifier = Modifier.weight(1f)
            ) {
                // Time
                Text(
                    text = log.formattedTime,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary.copy(alpha = 0.8f),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                // Message
                Text(
                    text = log.message,
                    style = MaterialTheme.typography.bodySmall.copy(
                        lineHeight = 20.sp
                    ),
                    color = when (log.type) {
                        LogType.ERROR -> SoftRed
                        LogType.WARNING -> Color(0xFF856404)
                        LogType.SUCCESS -> Color(0xFF155724)
                        LogType.INFO -> TextPrimary
                    },
                    fontWeight = when (log.type) {
                        LogType.ERROR, LogType.SUCCESS -> FontWeight.Medium
                        else -> FontWeight.Normal
                    }
                )
            }
        }
    }
}
