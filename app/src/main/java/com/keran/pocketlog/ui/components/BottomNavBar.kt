package com.keran.pocketlog.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.keran.pocketlog.ui.theme.ClayGold
import com.keran.pocketlog.ui.theme.InkBlack
import com.keran.pocketlog.ui.theme.TextDim

@Composable
fun BottomNavBar(navController: NavController) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // Floating Dock Style
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 30.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .shadow(elevation = 15.dp, shape = RoundedCornerShape(40.dp), spotColor = Color(0x10000000))
                .background(Color.White, RoundedCornerShape(40.dp))
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .fillMaxWidth(0.85f),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavItem(
                label = "概览",
                isSelected = currentRoute == "dashboard",
                onClick = { navController.navigate("dashboard") { launchSingleTop = true } }
            )
            NavItem(
                label = "录入",
                isSelected = currentRoute?.startsWith("editor") == true,
                onClick = { navController.navigate("editor/new") { launchSingleTop = true } } // Default to new for quick access
            )
            NavItem(
                label = "日志",
                isSelected = currentRoute == "monitor",
                onClick = { navController.navigate("monitor") { launchSingleTop = true } }
            )
            NavItem(
                label = "设置",
                isSelected = currentRoute == "settings",
                onClick = { navController.navigate("settings") { launchSingleTop = true } }
            )
        }
    }
}

@Composable
fun NavItem(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(8.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) InkBlack else TextDim,
            letterSpacing = 1.sp
        )
        if (isSelected) {
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(4.dp)
                    .background(ClayGold, CircleShape)
            )
        }
    }
}
