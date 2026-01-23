package com.keran.pocketlog.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keran.pocketlog.data.model.LogEntry
import com.keran.pocketlog.data.model.LogType
import com.keran.pocketlog.ui.theme.PureWhite
import com.keran.pocketlog.ui.theme.SoftBg
import com.keran.pocketlog.ui.theme.SoftGreen
import com.keran.pocketlog.ui.theme.SoftRed
import com.keran.pocketlog.ui.theme.TextPrimary
import com.keran.pocketlog.ui.theme.TextSecondary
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
            .padding(horizontal = 24.dp, vertical = 40.dp)
            .padding(bottom = 100.dp)
    ) {
        Text(
            text = "执行日志",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            modifier = Modifier.padding(bottom = 20.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(4.dp, RoundedCornerShape(20.dp), spotColor = Color(0x05000000))
                .background(PureWhite, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .padding(20.dp)
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                if (uiState.logs.isEmpty()) {
                    item {
                        Text(
                            text = "暂无日志记录...",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                }
                items(uiState.logs) { log ->
                    LogItem(log)
                }
            }
        }
    }
}

@Composable
fun LogItem(log: LogEntry) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "•",
            color = when (log.type) {
                LogType.ERROR -> SoftRed
                LogType.SUCCESS -> SoftGreen
                else -> Color(0xFFCBD5E0)
            },
            modifier = Modifier.padding(end = 10.dp),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = log.message,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 18.sp
            ),
            color = when (log.type) {
                LogType.ERROR -> SoftRed
                LogType.SUCCESS -> TextPrimary
                else -> TextSecondary
            },
            fontWeight = if (log.type == LogType.SUCCESS) FontWeight.Medium else FontWeight.Normal
        )
    }
}
