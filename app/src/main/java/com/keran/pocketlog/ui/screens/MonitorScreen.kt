package com.keran.pocketlog.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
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
            .padding(top = 24.dp, bottom = 16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "运行日志",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                    letterSpacing = (-0.5).sp
                ),
                color = TextPrimary
            )
            
            // Live Indicator with Pulse Animation
            PulsingLiveIndicator()
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Text(
            text = "Total Events: $count",
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp
            ),
            color = TextSecondary.copy(alpha = 0.6f)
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
            .background(
                color = SoftBlue.copy(alpha = 0.1f),
                shape = RoundedCornerShape(50)
            )
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(SoftBlue.copy(alpha = alpha), MaterialTheme.shapes.small)
        )
        Text(
            text = "LIVE",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            ),
            color = SoftBlue
        )
    }
}

@Composable
private fun TimelineLogItem(
    log: LogEntry,
    modifier: Modifier = Modifier
) {
    val (color, bgColor) = when (log.type) {
        LogType.INFO -> SoftBlue to Color.Transparent
        LogType.SUCCESS -> SoftGreen to SoftGreen.copy(alpha = 0.08f)
        LogType.WARNING -> SoftYellow to SoftYellow.copy(alpha = 0.08f)
        LogType.ERROR -> SoftRed to SoftRed.copy(alpha = 0.1f)
    }

    val isImportant = log.type == LogType.ERROR || log.type == LogType.WARNING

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
                    color = TextSecondary.copy(alpha = 0.1f),
                    start = Offset(size.width / 2, 0f),
                    end = Offset(size.width / 2, size.height),
                    strokeWidth = 2.dp.toPx()
                )
            }
            
            // Node
            Canvas(modifier = Modifier.size(10.dp)) {
                if (isImportant) {
                    drawCircle(color = color)
                } else {
                    drawCircle(color = color, style = Stroke(width = 2.dp.toPx()))
                }
            }
            
            // Bottom Line (fills the rest)
            Canvas(modifier = Modifier.width(2.dp).weight(1f)) {
                drawLine(
                    color = TextSecondary.copy(alpha = 0.1f),
                    start = Offset(size.width / 2, 0f),
                    end = Offset(size.width / 2, size.height),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = if (!isImportant) PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f) else null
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
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                ),
                color = TextSecondary.copy(alpha = 0.5f)
            )
            
            Spacer(modifier = Modifier.height(6.dp))
            
            // Message Card/Text
            if (isImportant || log.type == LogType.SUCCESS) {
                Surface(
                    color = bgColor,
                    shape = RoundedCornerShape(
                        topStart = 2.dp,
                        topEnd = 12.dp,
                        bottomEnd = 12.dp,
                        bottomStart = 12.dp
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = log.message,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            lineHeight = 1.5.em
                        ),
                        color = if (log.type == LogType.ERROR) SoftRed else TextPrimary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                // Info style: Clean text
                Text(
                    text = log.message,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        lineHeight = 1.5.em
                    ),
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun EmptyLogPlaceholder() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 100.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Geometric abstract icon
        Canvas(modifier = Modifier.size(80.dp)) {
            drawCircle(
                color = TextSecondary.copy(alpha = 0.05f),
                radius = size.minDimension / 2
            )
            drawCircle(
                color = TextSecondary.copy(alpha = 0.1f),
                radius = size.minDimension / 3,
                style = Stroke(width = 2.dp.toPx())
            )
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Text(
            text = "Waiting for events...",
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = FontFamily.Serif,
                color = TextSecondary.copy(alpha = 0.4f)
            )
        )
        Text(
            text = "Tasks will appear here when running",
            style = MaterialTheme.typography.bodySmall.copy(
                color = TextSecondary.copy(alpha = 0.3f)
            ),
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}
