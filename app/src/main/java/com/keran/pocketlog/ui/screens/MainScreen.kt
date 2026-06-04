package com.keran.pocketlog.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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

    Scaffold(
        bottomBar = { BottomNavBar(navController) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            NavHost(
                navController = navController,
                startDestination = "dashboard"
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
    }
}
