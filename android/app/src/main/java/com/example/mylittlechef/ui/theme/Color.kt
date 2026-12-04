// UI ergonomics and theme changes assisted by Codex, 2026-11-03; human review pending.
package com.example.mylittlechef.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

val GreenGray: Color
    @Composable get() = MaterialTheme.colorScheme.outline
val DeepGreen: Color
    @Composable get() = MaterialTheme.colorScheme.primary

val AccentRed: Color
    @Composable get() = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) {
        Color(0xFF992626)
    } else {
        Color(0xFFFF7A70)
    }

val NicknameAccent: Color
    @Composable get() = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) {
        Color(0xFF00614F)
    } else {
        Color(0xFF50D6B2)
    }

val Gray: Color
    @Composable get() = MaterialTheme.colorScheme.surfaceVariant
