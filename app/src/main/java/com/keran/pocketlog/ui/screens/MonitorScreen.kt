package com.keran.pocketlog.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keran.pocketlog.data.model.LogEntry
import com.keran.pocketlog.data.model.LogType
import com.keran.pocketlog.ui.theme.BorderLine
import com.keran.pocketlog.ui.theme.InkBlack
import com.keran.pocketlog.ui.theme.PaperWhite
import com.keran.pocketlog.ui.theme.SageGreen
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
            .padding(horizontal = 30.dp, vertical = 40.dp)
            .padding(bottom = 100.dp)
    ) {
        SectionTitle("执行记录")

        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(1.dp, BorderLine)
                .background(PaperWhite) // Could use slightly different shade #F9F8F4 if defined
                .padding(20.dp)
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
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
            .padding(bottom = 8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "•",
            color = SageGreen,
            modifier = Modifier.padding(end = 10.dp),
            fontSize = 14.sp
        )
        Text(
            text = log.message,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 18.sp
            ),
            color = when (log.type) {
                LogType.ERROR -> MaterialTheme.colorScheme.error
                LogType.SUCCESS -> InkBlack // Bold or standard?
                else -> InkBlack
            },
            fontWeight = if (log.type == LogType.SUCCESS) FontWeight.Bold else FontWeight.Normal
        )
    }
}
