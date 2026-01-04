package com.keran.pocketlog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.keran.pocketlog.ui.screens.MainScreen
import com.keran.pocketlog.ui.theme.PocketLogTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PocketLogTheme {
                MainScreen()
            }
        }
    }
}
