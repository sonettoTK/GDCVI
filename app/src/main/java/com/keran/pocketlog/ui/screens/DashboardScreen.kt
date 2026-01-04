package com.keran.pocketlog.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keran.pocketlog.data.model.Account
import com.keran.pocketlog.data.model.AccountStatus
import com.keran.pocketlog.ui.theme.BorderLine
import com.keran.pocketlog.ui.theme.ClayGold
import com.keran.pocketlog.ui.theme.InkBlack
import com.keran.pocketlog.ui.theme.SageGreen
import com.keran.pocketlog.ui.theme.TextDim
import com.keran.pocketlog.ui.viewmodel.MainUiState

@Composable
fun DashboardScreen(
    uiState: MainUiState,
    onRunAll: () -> Unit,
    onEditAccount: (String) -> Unit,
    onAddAccount: () -> Unit,
    onDeleteAccount: (String) -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf<String?>(null) }

    if (showDeleteDialog != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDeleteDialog = null },
            title = { Text("确认删除") },
            text = { Text("您确定要删除此账号吗？此操作无法撤销。") },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        onDeleteAccount(showDeleteDialog!!)
                        showDeleteDialog = null
                    }
                ) {
                    Text("删除", color = com.keran.pocketlog.ui.theme.ErrorRed)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showDeleteDialog = null }) {
                    Text("取消", color = com.keran.pocketlog.ui.theme.InkBlack)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        // Header
        item {
            HeaderSection()
        }

        // Stats
        item {
            StatsSection(
                activeAccounts = uiState.accounts.size,
                completedTasks = "${uiState.config.todaySuccessCount}/${uiState.totalTasks}"
            )
        }

        // Run Button
        item {
            Button(
                onClick = onRunAll,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 30.dp)
                    .height(56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = InkBlack,
                    contentColor = Color.White
                ),
                shape = RectangleShape // Minimalist sharp corners
            ) {
                Text(
                    text = "执行所有待办任务",
                    style = MaterialTheme.typography.labelLarge,
                    letterSpacing = 1.sp
                )
            }
        }

        // Section Title
        item {
            SectionTitle("账号名录")
        }

        // Account List
        items(uiState.accounts) { account ->
            AccountItem(
                account = account,
                onClick = { onEditAccount(account.id) },
                onLongClick = { showDeleteDialog = account.id }
            )
        }
        
        // Add Button
        item {
             Button(
                onClick = onAddAccount,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 30.dp, vertical = 20.dp)
                    .height(50.dp)
                    .border(1.dp, InkBlack, RectangleShape),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = InkBlack
                ),
                shape = RectangleShape
            ) {
                Text(text = "+ 录入新账号")
            }
        }
    }
}

@Composable
fun HeaderSection() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 40.dp, bottom = 20.dp, start = 30.dp, end = 30.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(width = 0.dp, color = Color.Transparent) // Placeholder
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = "PocketLog",
                style = MaterialTheme.typography.displaySmall, // Using Serif font from theme
                fontSize = 32.sp
            )
            Text(
                text = "VOL. 01 / 2026",
                style = MaterialTheme.typography.labelSmall,
                color = TextDim,
                letterSpacing = 2.sp
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(InkBlack))
    }
}

@Composable
fun StatsSection(activeAccounts: Int, completedTasks: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 30.dp, vertical = 30.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        StatCard(
            label = "活跃账号",
            value = activeAccounts.toString().padStart(2, '0'),
            modifier = Modifier.weight(1f)
        )
        StatCard(
            label = "今日签到",
            value = completedTasks,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .border(1.dp, BorderLine)
            .background(Color.White)
            .padding(20.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextDim,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.displaySmall,
            fontSize = 32.sp
        )
    }
}

@Composable
fun SectionTitle(title: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 30.dp, end = 30.dp, top = 30.dp, bottom = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontSize = 18.sp
        )
        Spacer(modifier = Modifier.width(15.dp))
        Box(modifier = Modifier.weight(1f).height(1.dp).background(BorderLine))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AccountItem(account: Account, onClick: () -> Unit, onLongClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 30.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "${account.username} / ${if(account.note.isNotEmpty()) account.note else "无备注"}", 
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (account.lastCheckInTime == "从未执行") "待执行签到" else "上一次更新: ${account.lastCheckInTime}",
                style = MaterialTheme.typography.bodySmall,
                color = TextDim
            )
        }
        
        // Status Dot
        val dotColor = when(account.status) {
            AccountStatus.SUCCESS -> SageGreen
            AccountStatus.FAILURE, AccountStatus.ERROR -> Color(0xFFA04040)
            AccountStatus.RUNNING -> ClayGold
            else -> BorderLine
        }
        
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(dotColor, CircleShape)
        )
    }
    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 30.dp).height(1.dp).background(BorderLine))
}
