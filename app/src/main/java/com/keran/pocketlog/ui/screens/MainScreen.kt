package com.keran.pocketlog.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.keran.pocketlog.ui.components.BottomNavBar
import com.keran.pocketlog.ui.theme.PaperWhite
import com.keran.pocketlog.ui.viewmodel.MainViewModel

@Composable
fun MainScreen(
    viewModel: MainViewModel = viewModel()
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        NavHost(
            navController = navController,
            startDestination = "dashboard",
            modifier = Modifier.fillMaxSize(),
            enterTransition = {
                fadeIn(animationSpec = tween(250)) +
                slideInHorizontally(animationSpec = tween(300)) { it / 8 }
            },
            exitTransition = {
                fadeOut(animationSpec = tween(250)) +
                slideOutHorizontally(animationSpec = tween(300)) { -it / 8 }
            },
            popEnterTransition = {
                fadeIn(animationSpec = tween(250)) +
                slideInHorizontally(animationSpec = tween(300)) { -it / 8 }
            },
            popExitTransition = {
                fadeOut(animationSpec = tween(250)) +
                slideOutHorizontally(animationSpec = tween(300)) { it / 8 }
            }
        ) {
                composable("dashboard") {
                    DashboardScreen(
                        uiState = uiState,
                        onRunAll = {
                            viewModel.runAllTasks()
                            navController.navigate("monitor")
                        },
                        onEditAccount = { accountId ->
                            navController.navigate("editor/$accountId") {
                                popUpTo("dashboard")
                            }
                        },
                        onAddAccount = {
                            navController.navigate("editor/new") {
                                popUpTo("dashboard")
                            }
                        },
                        onDeleteAccount = { accountId ->
                            viewModel.deleteAccount(accountId)
                        },
                        onConfigUpdate = { config -> viewModel.updateConfig(config) }
                    )
                }
                composable("monitor") {
                    MonitorScreen(uiState = uiState)
                }
                composable("editor/{accountId}") { backStackEntry ->
                    val accountId = backStackEntry.arguments?.getString("accountId")
                    val account = if (accountId == "new") null else uiState.accounts.find { it.id == accountId }
                    EditorScreen(
                        account = account,
                        onSave = { acc ->
                            if (accountId == "new") viewModel.addAccount(acc) else viewModel.updateAccount(acc)
                            navController.popBackStack()
                        },
                        onCancel = { navController.popBackStack() }
                    )
                }
                composable("settings") {
                    SettingsScreen(
                        config = uiState.config,
                        onConfigUpdate = { viewModel.updateConfig(it) },
                        onImportConfig = { uri ->
                            try {
                                val inputStream = context.contentResolver.openInputStream(uri)
                                if (inputStream != null) {
                                    viewModel.importConfig(inputStream)
                                }
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        },
                        onExportConfig = { viewModel.exportConfigToDeeplink() },
                        onImportFromDeeplink = { viewModel.importConfigFromDeeplink(it) },
                        onClearAllData = { viewModel.clearAllData() }
                    )
                }
            }
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter
        ) {
            BottomNavBar(navController = navController)
        }
    }
