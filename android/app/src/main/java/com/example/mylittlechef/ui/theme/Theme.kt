// UI ergonomics and theme changes assisted by Codex, 2026-11-03; human review pending.
package com.example.mylittlechef.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFF2F2F7), onPrimary = Color(0xFF1C1C1E), tertiary=Color(0xFFD1D1D6),
    primaryContainer = Color(0xFF2C2C2E), onPrimaryContainer = Color(0xFFF2F2F7),
    secondary = Color(0xFFD1D1D6), onSecondary = Color(0xFF1C1C1E),
    background = Color(0xFF1C1C1E), onBackground = Color(0xFFF2F2F7),
    surface = Color(0xFF1C1C1E), onSurface = Color(0xFFF2F2F7),
    surfaceVariant = Color(0xFF2C2C2E), onSurfaceVariant = Color(0xFFC7C7CC),
    outline = Color(0xFF8E8E93), outlineVariant = Color(0xFF3A3A3C),
    errorContainer = Color(0xFF5C2B28), onErrorContainer = Color(0xFFFFDAD6),
    secondaryContainer = Color(0xFF3A3A3C), onSecondaryContainer = Color(0xFFF2F2F7),
    surfaceContainerLowest = Color(0xFF0A0A0A), surfaceContainerLow = Color(0xFF161618),
    surfaceContainer = Color(0xFF1C1C1E), surfaceContainerHigh = Color(0xFF242426),
    surfaceContainerHighest = Color(0xFF2C2C2E), surfaceBright = Color(0xFF3A3A3C),
    surfaceDim = Color(0xFF1C1C1E)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF000000), onPrimary = Color.White, tertiary=Color(0xFF70528C),
    primaryContainer = Color(0xFFD8EED1), onPrimaryContainer = Color(0xFF163412),
    secondary = Color(0xFF52634A), onSecondary = Color.White,
    background = Color(0xFFFFFFFF), onBackground = Color(0xFF1A3028),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF1A3028),
    surfaceVariant = Color(0xFFF5F7F2), onSurfaceVariant = Color(0xFF485342),
    outline = Color(0xFF737F6B), outlineVariant = Color(0xFFE3E9E1),
    errorContainer = Color(0xFFF9E7E2), onErrorContainer = Color(0xFF8A3D32),
    // Same reason as the dark scheme: without these, dialogs, menus and selected chips use
    // Material's default lavender in light mode (fresh-clone E2E, 2026-11-20).
    secondaryContainer = Color(0xFFDDEBD5), onSecondaryContainer = Color(0xFF163412),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF7F9F5),
    surfaceContainer = Color(0xFFF1F5EF), surfaceContainerHigh = Color(0xFFEBF0E8),
    surfaceContainerHighest = Color(0xFFE5EBE2), surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFD9DED6)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyLittleChefTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val view=LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            (view.context as? Activity)?.window?.let { window ->
                window.statusBarColor = colorScheme.background.toArgb()
                window.navigationBarColor = colorScheme.background.toArgb()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isStatusBarContrastEnforced = false
                    window.isNavigationBarContrastEnforced = false
                }
                WindowCompat.getInsetsController(window,view).apply {
                    isAppearanceLightStatusBars=!darkTheme
                    isAppearanceLightNavigationBars=!darkTheme
                }
            }
        }
    }
    CompositionLocalProvider(LocalRippleConfiguration provides null) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
