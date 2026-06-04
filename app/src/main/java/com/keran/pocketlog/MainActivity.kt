package com.keran.pocketlog

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.keran.pocketlog.ui.screens.MainScreen
import com.keran.pocketlog.ui.theme.PocketLogTheme
import com.keran.pocketlog.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleIntent(intent)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    setExcludeFromRecents(state.config.isHideBackgroundCardEnabled)
                }
            }
        }

        setContent {
            PocketLogTheme {
                MainScreen()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        val action = intent.action
        val data = intent.data

        if (action == Intent.ACTION_VIEW && data != null) {
            // 处理deeplink导入
            if (data.scheme == "pocketlog" && data.host == "import") {
                importConfigFromDeeplink(data.toString())
            }
            // 处理文件导入
            else {
                val path = data.path
                if (path != null && (path.endsWith(".yaml") || path.endsWith(".yml"))) {
                    importConfigFromUri(data)
                }
            }
        }
    }

    private fun importConfigFromUri(uri: Uri) {
        try {
            val inputStream = contentResolver.openInputStream(uri)
            if (inputStream != null) {
                viewModel.importConfig(inputStream)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun importConfigFromDeeplink(deeplink: String) {
        try {
            viewModel.importConfigFromDeeplink(deeplink)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun setExcludeFromRecents(exclude: Boolean) {
        try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            am.appTasks?.forEach { task ->
                if (task.taskInfo.id == taskId) {
                    task.setExcludeFromRecents(exclude)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
