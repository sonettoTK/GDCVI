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
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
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
    val animatedLogIds = remember { mutableStateListOf<Long>() }
    var lastProcessedIndex by remember { mutableIntStateOf(-1) }
    var isUserScrolling by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.logs.size) {
        if (uiState.logs.size > lastProcessedIndex + 1) {
            for (i in lastProcessedIndex + 1 until uiState.logs.size) {
                delay(120)
                animatedLogIds.add(uiState.logs[i].id)
                lastProcessedIndex = i

                if (!isUserScrolling && i == uiState.logs.size - 1) {
                    listState.scrollToItem(i)
                }
            }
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
            LogHeader(count = uiState.logs.size)

            Box(modifier = Modifier.weight(1f)) {
                if (uiState.logs.isEmpty()) {
                    EmptyLogPlaceholder()
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            bottom = 100.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                            top = 0.dp
                        ),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = uiState.logs,
                            key = { it.id }
                        ) { log ->
                            val isVisible = log.id in animatedLogIds
                            AnimatedLogItem(
                                log = log,
                                isVisible = isVisible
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 32.dp, bottom = 24.dp, start = 24.dp, end = 24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column {
            Text(
                text = "日志",
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary
            )
            Text(
                text = "共 $count 条记录",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        PulsingLiveIndicator()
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
            .background(color = BrandAccentLight, shape = RoundedCornerShape(20.dp))
            .border(1.dp, BrandAccent, RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(BrandAccent.copy(alpha = alpha), RoundedCornerShape(50))
        )
        Text(
            text = "LIVE",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp,
            color = BrandAccent
        )
    }
}

@Composable
private fun AnimatedLogItem(
    log: LogEntry,
    isVisible: Boolean
) {
    val alpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(250, easing = LinearOutSlowInEasing),
        label = "alpha"
    )

    val offsetX by animateFloatAsState(
        targetValue = if (isVisible) 0f else (-30f),
        animationSpec = tween(300, easing = EaseOutCubic),
        label = "offsetX"
    )

    Box(
        modifier = Modifier
            .alpha(alpha)
            .offset(x = offsetX.dp)
    ) {
        TimelineLogItem(log = log)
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
            .height(IntrinsicSize.Min)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(16.dp)
                .fillMaxHeight()
        ) {
            Canvas(modifier = Modifier.width(2.dp).height(8.dp)) {
                drawLine(
                    color = BorderLight,
                    start = Offset(size.width / 2, 0f),
                    end = Offset(size.width / 2, size.height),
                    strokeWidth = 2.dp.toPx()
                )
            }

            Canvas(modifier = Modifier.size(8.dp)) {
                when (log.type) {
                    LogType.INFO -> drawCircle(color = dotColor, style = Stroke(width = 2.dp.toPx()))
                    else -> drawCircle(color = dotColor)
                }
            }

            Canvas(modifier = Modifier.width(2.dp).weight(1f)) {
                drawLine(
                    color = BorderLight,
                    start = Offset(size.width / 2, 0f),
                    end = Offset(size.width / 2, size.height),
                    strokeWidth = 2.dp.toPx()
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier
                .padding(bottom = 16.dp)
                .weight(1f)
        ) {
            Text(
                text = log.formattedTime,
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )

            Spacer(modifier = Modifier.height(4.dp))

            val shape = RoundedCornerShape(4.dp)
            val cardBg = when (log.type) {
                LogType.ERROR -> ErrorBg
                LogType.SUCCESS -> SuccessBg
                LogType.WARNING -> Warning.copy(alpha = 0.1f)
                LogType.INFO -> BgCard
            }
            val leftBorderColor = when (log.type) {
                LogType.ERROR -> Error
                LogType.SUCCESS -> Success
                LogType.WARNING -> Warning
                LogType.INFO -> BorderLight
            }
            val textColor = when (log.type) {
                LogType.ERROR -> Error
                LogType.SUCCESS -> Success
                LogType.WARNING -> Warning
                LogType.INFO -> TextPrimary
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(cardBg)
                    .drawBehind {
                        drawLine(
                            color = leftBorderColor,
                            start = Offset(0f, 0f),
                            end = Offset(0f, size.height),
                            strokeWidth = 3.dp.toPx()
                        )
                    }
                    .padding(10.dp)
            ) {
                Text(
                    text = log.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = textColor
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
            .padding(bottom = 116.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.Transparent)
                .border(2.dp, BorderLight, RoundedCornerShape(50)),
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


