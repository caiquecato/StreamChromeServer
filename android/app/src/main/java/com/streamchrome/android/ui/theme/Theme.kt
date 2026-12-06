package com.streamchrome.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object AppColors {
    val Background = Color(0xFF0B0F17)
    val Surface = Color(0xFF141B29)
    val CardElevated = Color(0xFF1E293B)
    val CardFocused = Color(0xFF26354D)
    val Accent = Color(0xFF3B82F6)
    val FocusBorder = Color(0xFF60A5FA)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextMuted = Color(0xFF94A3B8)
    val Success = Color(0xFF22C55E)
    val Warning = Color(0xFFF59E0B)
    val Danger = Color(0xFFEF4444)
    val BorderSubtle = Color(0xFF273449)
}

private val StreamChromeDarkScheme = darkColorScheme(
    primary = AppColors.Accent,
    onPrimary = AppColors.TextPrimary,
    background = AppColors.Background,
    onBackground = AppColors.TextPrimary,
    surface = AppColors.Surface,
    onSurface = AppColors.TextPrimary,
    surfaceVariant = AppColors.CardElevated,
    onSurfaceVariant = AppColors.TextMuted,
    outline = AppColors.BorderSubtle,
    error = AppColors.Danger,
)

@Composable
fun StreamChromeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StreamChromeDarkScheme,
        typography = Typography(),
        content = content,
    )
}
