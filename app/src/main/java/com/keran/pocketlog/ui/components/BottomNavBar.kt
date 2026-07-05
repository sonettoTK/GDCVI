package com.keran.pocketlog.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.keran.pocketlog.ui.theme.BgCard
import com.keran.pocketlog.ui.theme.BrandPrimary
import com.keran.pocketlog.ui.theme.BrandPrimaryLight
import com.keran.pocketlog.ui.theme.TextTertiary

private data class TabItem(
    val label: String,
    val icon: String,
    val route: String
)

private val tabs = listOf(
    TabItem("概览", "▦", "dashboard"),
    TabItem("录入", "+", "editor"),
    TabItem("日志", "☰", "monitor"),
    TabItem("设置", "⚙", "settings")
)

private val PillShape = RoundedCornerShape(50)
private val BarHeight = 64.dp
private val IndicatorHeight = 48.dp
private val IndicatorPadding = PaddingValues(horizontal = 4.dp)
private val TabContentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)

@Composable
fun BottomNavBar(navController: NavController, modifier: Modifier = Modifier) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: "dashboard"

    val selectedIndex = tabs.indexOfFirst { tab ->
        when (tab.route) {
            "editor" -> currentRoute.startsWith("editor")
            else -> currentRoute == tab.route
        }
    }.coerceAtLeast(0)

    val indicatorFraction by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 400f),
        label = "indicator"
    )

    Box(
        modifier = modifier
            .padding(horizontal = 32.dp, vertical = 12.dp)
            .shadow(
                elevation = 10.dp,
                shape = PillShape,
                ambientColor = BrandPrimary.copy(alpha = 0.08f),
                spotColor = BrandPrimary.copy(alpha = 0.15f)
            )
            .clip(PillShape)
            .background(BgCard.copy(alpha = 0.95f))
            .height(BarHeight),
        contentAlignment = Alignment.Center
    ) {
        DockLayout(
            tabs = tabs,
            selectedIndex = selectedIndex,
            indicatorFraction = indicatorFraction,
            onTabClick = { navigateTo(navController, it, currentRoute) }
        )
    }
}

@Composable
private fun DockLayout(
    tabs: List<TabItem>,
    selectedIndex: Int,
    indicatorFraction: Float,
    onTabClick: (TabItem) -> Unit
) {
    Layout(
        content = {
            Box(
                modifier = Modifier
                    .padding(IndicatorPadding)
                    .clip(PillShape)
                    .background(BrandPrimaryLight)
            )

            tabs.forEachIndexed { index, tab ->
                val isSelected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onTabClick(tab) }
                        .padding(TabContentPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = tab.icon,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isSelected) BrandPrimary else TextTertiary
                        )
                        Text(
                            text = tab.label,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) BrandPrimary else TextTertiary,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        }
    ) { measurables, constraints ->
        val indicatorMeasurable = measurables.first()
        val tabMeasurables = measurables.drop(1)

        val totalWidth = constraints.maxWidth
        val tabWidth = totalWidth / tabs.size

        val indicatorWidth = (tabWidth * 0.9f).toInt()
        val indicatorPlaceable = indicatorMeasurable.measure(
            constraints.copy(
                minWidth = indicatorWidth,
                maxWidth = indicatorWidth,
                minHeight = IndicatorHeight.roundToPx(),
                maxHeight = IndicatorHeight.roundToPx()
            )
        )

        val tabPlaceables = tabMeasurables.map { measurable ->
            measurable.measure(
                constraints.copy(
                    minWidth = tabWidth,
                    maxWidth = tabWidth,
                    minHeight = 0,
                    maxHeight = constraints.maxHeight
                )
            )
        }

        val barHeight = constraints.maxHeight
        layout(totalWidth, barHeight) {
            val selectedTabCenterX = (indicatorFraction * tabWidth + tabWidth / 2f).toInt()
            val indicatorX = selectedTabCenterX - indicatorPlaceable.width / 2
            val indicatorY = (barHeight - indicatorPlaceable.height) / 2

            indicatorPlaceable.placeRelative(indicatorX, indicatorY)

            tabPlaceables.forEachIndexed { index, placeable ->
                val x = index * tabWidth + (tabWidth - placeable.width) / 2
                val y = (barHeight - placeable.height) / 2
                placeable.placeRelative(x, y)
            }
        }
    }
}

private fun navigateTo(navController: NavController, tab: TabItem, currentRoute: String) {
    if (tab.route == "dashboard") {
        if (currentRoute != "dashboard") {
            navController.popBackStack("dashboard", inclusive = false)
        }
    } else {
        val route = if (tab.route == "editor") "editor/new" else tab.route
        navController.navigate(route) {
            popUpTo(navController.graph.startDestinationId) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }
}
