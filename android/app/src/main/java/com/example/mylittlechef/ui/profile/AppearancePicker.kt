// AI-assisted with Codex, 2026-11-03; human review pending.
package com.example.mylittlechef.ui.profile

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.mylittlechef.domain.ThemeMode
import com.example.mylittlechef.ui.theme.LocalAppearanceSettings

@Composable
fun AppearancePicker() {
    val appearance=LocalAppearanceSettings.current
    var expanded by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(enabled = !appearance.saving, role = Role.Button) { expanded = true }
            .semantics { contentDescription="화면 모드 설정: ${appearance.mode.label}" },
        contentAlignment = Alignment.BottomCenter
    ) {
        // onSurface keeps the thin glyph readable in dark mode (dark-mode review, 2026-11-20).
        Text(if(appearance.mode.isDark(isSystemInDarkTheme())) "☾" else "☀",style=MaterialTheme.typography.headlineMedium,
            color=MaterialTheme.colorScheme.onSurface)
        DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
            ThemeMode.entries.forEach { option ->
                DropdownMenuItem(text={Text(option.label)},onClick={expanded=false; appearance.onSelect(option)},
                    trailingIcon={if(option==appearance.mode) Text("✓")})
            }
        }
    }
}
