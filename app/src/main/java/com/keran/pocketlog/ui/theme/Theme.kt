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

// Minimalist Light Theme Only (Paper Style)
private val LightColorScheme = lightColorScheme(
    primary = InkBlack,
    onPrimary = PureWhite,
    primaryContainer = BorderLine,
    onPrimaryContainer = InkBlack,
    secondary = SageGreen,
    onSecondary = PureWhite,
    secondaryContainer = SageGreen.copy(alpha = 0.2f),
    onSecondaryContainer = InkBlack,
    tertiary = ClayGold,
    onTertiary = PureWhite,
    background = PaperWhite,
    onBackground = InkBlack,
    surface = PureWhite,
    onSurface = InkBlack,
    surfaceVariant = PaperWhite,
    onSurfaceVariant = TextDim,
    outline = BorderLine,
    error = ErrorRed,
    onError = PureWhite,
    errorContainer = ErrorBg,
    onErrorContainer = ErrorRed
)

// We intentionally use the same scheme for Dark mode to preserve the "Paper" aesthetic,
// but we might tweak it slightly if absolutely necessary. For now, let's keep it consistent
// as a specific design choice (Paper doesn't become dark mode easily).
// However, to be safe for system preferences, we can define a slightly dimmer version if needed,
// but the user requested "Modern Editorial" which is typically light.
// Let's stick to the Light Scheme as the brand identity.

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
