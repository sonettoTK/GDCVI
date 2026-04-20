package com.keran.pocketlog.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.keran.pocketlog.ui.theme.BgCard
import com.keran.pocketlog.ui.theme.BorderLight
import com.keran.pocketlog.ui.theme.BrandPrimary
import com.keran.pocketlog.ui.theme.TextPrimary
import com.keran.pocketlog.ui.theme.TextSecondary

@Composable
fun BottomNavBar(navController: NavController) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    Box(
        modifier = Modifier
            .fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Row(
            modifier = Modifier
                .shadow(elevation = 20.dp, spotColor = Color(0x14000000))
                .background(BgCard)
                .drawBehind {
                    drawLine(
                        color = TextPrimary,
                        start = androidx.compose.ui.geometry.Offset(0f, 0f),
                        end = androidx.compose.ui.geometry.Offset(size.width, 0f),
                        strokeWidth = 2.dp.toPx()
                    )
                }
                .fillMaxWidth()
                // 使用 windowInsetsPadding 确保不会被系统手势栏或导航栏遮挡
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavItem(
                label = "概览",
                icon = "▦",
                isSelected = currentRoute == "dashboard",
                modifier = Modifier.weight(1f),
                onClick = { 
                    navController.navigate("dashboard") {
                        // 清除返回栈，使每个标签页都是一级界面
                        popUpTo(navController.graph.startDestinationId) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
            NavItem(
                label = "录入",
                icon = "+",
                isSelected = currentRoute?.startsWith("editor") == true,
                modifier = Modifier.weight(1f),
                onClick = { 
                    navController.navigate("editor/new") {
                        popUpTo(navController.graph.startDestinationId) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
            NavItem(
                label = "日志",
                icon = "☰",
                isSelected = currentRoute == "monitor",
                modifier = Modifier.weight(1f),
                onClick = { 
                    navController.navigate("monitor") {
                        popUpTo(navController.graph.startDestinationId) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
            NavItem(
                label = "设置",
                icon = "⚙",
                isSelected = currentRoute == "settings",
                modifier = Modifier.weight(1f),
                onClick = { 
                    navController.navigate("settings") {
                        popUpTo(navController.graph.startDestinationId) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }
    }
}

@Composable
fun NavItem(
    label: String,
    icon: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(8.dp)
    val iconShape = RoundedCornerShape(2.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // 图标背景 - 选中时显示绿色正方形填充
            Box(
                modifier = Modifier
                    .clip(iconShape)
                    .background(if (isSelected) BrandPrimary else Color.Transparent)
                    .size(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = icon,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSelected) Color.White else TextSecondary
                )
            }

            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isSelected) BrandPrimary else TextSecondary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
