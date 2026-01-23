package com.keran.pocketlog.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// Soft Clean Theme (Light Only)
private val LightColorScheme = lightColorScheme(
    primary = SoftBlue,
    onPrimary = PureWhite,
    primaryContainer = IconBgBlue,
    onPrimaryContainer = SoftBlue,
    secondary = SoftGreen,
    onSecondary = PureWhite,
    secondaryContainer = IconBgGreen,
    onSecondaryContainer = SoftGreen,
    tertiary = SoftYellow,
    onTertiary = PureWhite,
    background = SoftBg,
    onBackground = TextPrimary,
    surface = PureWhite,
    onSurface = TextPrimary,
    surfaceVariant = SoftBg,
    onSurfaceVariant = TextSecondary,
    outline = BorderLine,
    error = SoftRed,
    onError = PureWhite,
    errorContainer = ErrorBg,
    onErrorContainer = SoftRed
)

@Composable
fun PocketLogTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = false, // Disable dynamic color to enforce our specific aesthetic
    content: @Composable () -> Unit
) {
    val colorScheme = LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = true
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
