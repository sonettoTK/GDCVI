package com.keran.pocketlog.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Composable
fun CustomTimePicker(
    initialTime: String, // HH:mm
    onTimeSelected: (String) -> Unit
) {
    val initialHour = initialTime.split(":")[0].toIntOrNull() ?: 7
    val initialMinute = initialTime.split(":")[1].toIntOrNull() ?: 0

    var selectedHour by remember { mutableStateOf(initialHour) }
    var selectedMinute by remember { mutableStateOf(initialMinute) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        WheelPicker(
            range = 0..23,
            initialValue = initialHour,
            onValueChange = { 
                selectedHour = it 
                onTimeSelected(String.format("%02d:%02d", selectedHour, selectedMinute))
            },
            modifier = Modifier.width(80.dp)
        )
        Text(
            text = ":",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        WheelPicker(
            range = 0..59,
            initialValue = initialMinute,
            onValueChange = { 
                selectedMinute = it
                onTimeSelected(String.format("%02d:%02d", selectedHour, selectedMinute))
            },
            modifier = Modifier.width(80.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WheelPicker(
    range: IntRange,
    initialValue: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialValue)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val itemHeight = 40.dp
    
    // Calculate the centered item index
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .map { index -> index } // In a real infinite list, this would be index % count
            .distinctUntilChanged()
            .collect { index ->
                onValueChange(index)
            }
    }

    Box(
        modifier = modifier.height(itemHeight * 3), // Show 3 items (prev, current, next)
        contentAlignment = Alignment.Center
    ) {
        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            modifier = Modifier.height(itemHeight * 3),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Padding to center the first and last items
            item { Box(modifier = Modifier.height(itemHeight)) }
            
            items(range.count()) { index ->
                val value = range.first + index
                val isSelected = listState.firstVisibleItemIndex == index
                
                Box(
                    modifier = Modifier.height(itemHeight),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = String.format("%02d", value),
                        fontSize = if (isSelected) 24.sp else 18.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.alpha(if (isSelected) 1f else 0.5f),
                        textAlign = TextAlign.Center
                    )
                }
            }
            
            item { Box(modifier = Modifier.height(itemHeight)) }
        }
    }
}
