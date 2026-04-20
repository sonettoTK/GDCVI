package com.keran.pocketlog.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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

    // Auto-scroll to bottom when new logs arrive
    LaunchedEffect(uiState.logs.size) {
        if (uiState.logs.isNotEmpty()) {
            listState.animateScrollToItem(uiState.logs.size - 1)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = SoftBg
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Header Section with status bar padding
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                LogHeader(count = uiState.logs.size)
            }

            // Timeline Content
            Box(modifier = Modifier.weight(1f)) {
                if (uiState.logs.isEmpty()) {
                    EmptyLogPlaceholder()
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            bottom = 100.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                            top = 8.dp
                        ),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = uiState.logs,
                            key = { it.id }
                        ) { log ->
                            TimelineLogItem(
                                log = log,
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LogHeader(count: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 32.dp, bottom = 16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "运行日志",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            
            // Live Indicator with Pulse Animation
            PulsingLiveIndicator()
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Text(
            text = "Total Events: $count",
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary
        )
    }
}

@Composable
private fun PulsingLiveIndicator() {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .background(color = BrandPrimaryLight, shape = RoundedCornerShape(20.dp))
            .border(1.dp, BrandPrimary, RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(BrandPrimary.copy(alpha = alpha), RoundedCornerShape(50))
        )
        Text(
            text = "LIVE",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp,
            color = BrandPrimary
        )
    }
}

@Composable
private fun TimelineLogItem(
    log: LogEntry,
    modifier: Modifier = Modifier
) {
    val dotColor = when (log.type) {
        LogType.INFO -> Info
        LogType.SUCCESS -> Success
        LogType.WARNING -> Warning
        LogType.ERROR -> Error
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min) // Important for timeline continuity
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Timeline Column
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(20.dp)
                .fillMaxHeight()
        ) {
            // Top Line
            Canvas(modifier = Modifier.width(2.dp).height(12.dp)) {
                drawLine(
                    color = BorderLight,
                    start = Offset(size.width / 2, 0f),
                    end = Offset(size.width / 2, size.height),
                    strokeWidth = 2.dp.toPx()
                )
            }
            
            // Node
            Canvas(modifier = Modifier.size(10.dp)) {
                when (log.type) {
                    LogType.INFO -> drawCircle(color = dotColor, style = Stroke(width = 2.dp.toPx()))
                    else -> drawCircle(color = dotColor)
                }
            }
            
            // Bottom Line (fills the rest)
            Canvas(modifier = Modifier.width(2.dp).weight(1f)) {
                drawLine(
                    color = BorderLight,
                    start = Offset(size.width / 2, 0f),
                    end = Offset(size.width / 2, size.height),
                    strokeWidth = 2.dp.toPx()
                )
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        // Content Column
        Column(
            modifier = Modifier
                .padding(bottom = 24.dp)
                .weight(1f)
        ) {
            // Time Label
            Text(
                text = log.formattedTime,
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
            
            Spacer(modifier = Modifier.height(6.dp))
            
            // Message Card/Text
            run {
                val shape = RoundedCornerShape(
                    topStart = 2.dp,
                    topEnd = 12.dp,
                    bottomEnd = 12.dp,
                    bottomStart = 12.dp
                )
                val cardBg = if (log.type == LogType.ERROR) ErrorBg else BgCard
                val border = if (log.type == LogType.ERROR) ErrorBg else BorderLight

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(cardBg)
                        .border(1.dp, border, shape)
                        .padding(12.dp)
                ) {
                    Text(
                        text = log.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (log.type == LogType.ERROR) Error else TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLogPlaceholder() {
    val iconShape = RoundedCornerShape(topStart = 28.dp, topEnd = 18.dp, bottomEnd = 32.dp, bottomStart = 22.dp)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 116.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(iconShape)
                .background(Color.Transparent)
                .border(2.dp, BorderLight, iconShape),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "○", fontSize = 32.sp, color = TextTertiary)
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Waiting for events...",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = TextSecondary
        )
        Text(
            text = "Tasks will appear here when running",
            style = MaterialTheme.typography.bodySmall,
            color = TextTertiary,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

private fun Modifier.animateItem(): Modifier = this
