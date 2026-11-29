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
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFB6D6A5), onPrimary = Color(0xFF12320F), tertiary=Color(0xFFD7B9EA),
    primaryContainer = Color(0xFF284A24), onPrimaryContainer = Color(0xFFD0EDC7),
    secondary = Color(0xFFB7CEAC), onSecondary = Color(0xFF253420),
    background = Color(0xFF18231F), onBackground = Color(0xFFE3E9DE),
    surface = Color(0xFF18231F), onSurface = Color(0xFFE3E9DE),
    surfaceVariant = Color(0xFF223129), onSurfaceVariant = Color(0xFFC1CAB9),
    outline = Color(0xFF899580), outlineVariant = Color(0xFF304137),
    errorContainer = Color(0xFF5B2B25), onErrorContainer = Color(0xFFFFDAD4),
    // Containers on the green palette: dialogs, menus and selected chips otherwise fall back to
    // Material's default purple-grey in dark mode (dark-mode review, 2026-11-20).
    secondaryContainer = Color(0xFF3A5233), onSecondaryContainer = Color(0xFFD9EBCF),
    surfaceContainerLowest = Color(0xFF111A16), surfaceContainerLow = Color(0xFF1C2823),
    surfaceContainer = Color(0xFF202D27), surfaceContainerHigh = Color(0xFF2A3832),
    surfaceContainerHighest = Color(0xFF34433C), surfaceBright = Color(0xFF3B4A43),
    surfaceDim = Color(0xFF18231F)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF205A3F), onPrimary = Color.White, tertiary=Color(0xFF70528C),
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
