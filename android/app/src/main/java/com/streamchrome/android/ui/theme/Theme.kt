package com.streamchrome.android.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.core.view.WindowCompat
import com.streamchrome.android.data.AppLanguage
import com.streamchrome.android.data.AppPreferences
import com.streamchrome.android.data.AppStrings
import com.streamchrome.android.data.AppearanceStyle
import com.streamchrome.android.data.LocalizedStrings
import com.streamchrome.android.data.ThemeMode

data class AppPalette(
    val background: Color,
    val surface: Color,
    val card: Color,
    val cardFocused: Color,
    val accent: Color,
    val onAccent: Color,
    val focusBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val border: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val isDark: Boolean,
    val useSerifDisplay: Boolean = false,
    val cardCornerDp: Int = 12,
)

private fun paletteFor(style: AppearanceStyle, dark: Boolean): AppPalette {
    val success = if (dark) Color(0xFF34D399) else Color(0xFF15803D)
    val warning = if (dark) Color(0xFFFBBF24) else Color(0xFFB45309)
    val danger = if (dark) Color(0xFFF87171) else Color(0xFFDC2626)

    return when (style) {
        AppearanceStyle.CINEMA -> if (dark) {
            AppPalette(
                background = Color(0xFF0D0E10),
                surface = Color(0xFF151618),
                card = Color(0xFF222428),
                cardFocused = Color(0xFF2D3036),
                accent = Color(0xFFDB2928),
                onAccent = Color.White,
                focusBorder = Color(0xFFFF6B6B),
                textPrimary = Color(0xFFF4F4F5),
                textSecondary = Color(0xFFD4D4D8),
                textMuted = Color(0xFF9CA3AF),
                border = Color(0xFF2C2F36),
                success = success,
                warning = warning,
                danger = danger,
                isDark = true,
            )
        } else {
            AppPalette(
                background = Color(0xFFF6F6F5),
                surface = Color(0xFFFFFFFF),
                card = Color(0xFFE9E9E7),
                cardFocused = Color(0xFFDCDCD9),
                accent = Color(0xFFDC2424),
                onAccent = Color.White,
                focusBorder = Color(0xFFB91C1C),
                textPrimary = Color(0xFF111827),
                textSecondary = Color(0xFF374151),
                textMuted = Color(0xFF6B7280),
                border = Color(0xFFD4D4D8),
                success = success,
                warning = warning,
                danger = danger,
                isDark = false,
            )
        }

        AppearanceStyle.CLASSIC -> if (dark) {
            AppPalette(
                background = Color(0xFF1E2024),
                surface = Color(0xFF272A2F),
                card = Color(0xFF343940),
                cardFocused = Color(0xFF3E454E),
                accent = Color(0xFF2C74BD),
                onAccent = Color.White,
                focusBorder = Color(0xFF60A5FA),
                textPrimary = Color(0xFFF8FAFC),
                textSecondary = Color(0xFFCBD5E1),
                textMuted = Color(0xFF94A3B8),
                border = Color(0xFF424852),
                success = success,
                warning = warning,
                danger = danger,
                isDark = true,
                cardCornerDp = 8,
            )
        } else {
            AppPalette(
                background = Color(0xFFE9EAF0),
                surface = Color(0xFFF6F7FA),
                card = Color(0xFFE0E4EB),
                cardFocused = Color(0xFFD0D7E2),
                accent = Color(0xFF2C74BD),
                onAccent = Color.White,
                focusBorder = Color(0xFF1D4ED8),
                textPrimary = Color(0xFF141D2C),
                textSecondary = Color(0xFF334155),
                textMuted = Color(0xFF526075),
                border = Color(0xFFBDC5D2),
                success = success,
                warning = warning,
                danger = danger,
                isDark = false,
                cardCornerDp = 8,
            )
        }

        AppearanceStyle.STUDIO -> if (dark) {
            AppPalette(
                background = Color(0xFF171A1D),
                surface = Color(0xFF202529),
                card = Color(0xFF2B3137),
                cardFocused = Color(0xFF353D45),
                accent = Color(0xFFF5AB24),
                onAccent = Color(0xFF15191C),
                focusBorder = Color(0xFFFFC95C),
                textPrimary = Color(0xFFF4F6F8),
                textSecondary = Color(0xFFD1D8DF),
                textMuted = Color(0xFF9AA5B1),
                border = Color(0xFF3D464E),
                success = success,
                warning = warning,
                danger = danger,
                isDark = true,
            )
        } else {
            AppPalette(
                background = Color(0xFFEEF0F3),
                surface = Color(0xFFFAFBFC),
                card = Color(0xFFE4E8EF),
                cardFocused = Color(0xFFD7DEE8),
                accent = Color(0xFFD98A00),
                onAccent = Color.White,
                focusBorder = Color(0xFFB46900),
                textPrimary = Color(0xFF111820),
                textSecondary = Color(0xFF334155),
                textMuted = Color(0xFF526070),
                border = Color(0xFFC2CAD4),
                success = success,
                warning = warning,
                danger = danger,
                isDark = false,
            )
        }

        AppearanceStyle.LIBRARY -> if (dark) {
            AppPalette(
                background = Color(0xFF221D17),
                surface = Color(0xFF2B251E),
                card = Color(0xFF3A3227),
                cardFocused = Color(0xFF473E31),
                accent = Color(0xFFA3C27E),
                onAccent = Color(0xFF1C1712),
                focusBorder = Color(0xFFC2DE9D),
                textPrimary = Color(0xFFF4ECDD),
                textSecondary = Color(0xFFE0D3BE),
                textMuted = Color(0xFFB8AA93),
                border = Color(0xFF564B38),
                success = success,
                warning = warning,
                danger = danger,
                isDark = true,
                useSerifDisplay = true,
            )
        } else {
            AppPalette(
                background = Color(0xFFF6EDDD),
                surface = Color(0xFFFBF5EB),
                card = Color(0xFFEADFC9),
                cardFocused = Color(0xFFDFD0B4),
                accent = Color(0xFF5F7A42),
                onAccent = Color.White,
                focusBorder = Color(0xFF465C2E),
                textPrimary = Color(0xFF2E291F),
                textSecondary = Color(0xFF4B4335),
                textMuted = Color(0xFF6B6150),
                border = Color(0xFFD2C3A9),
                success = success,
                warning = warning,
                danger = danger,
                isDark = false,
                useSerifDisplay = true,
            )
        }

        AppearanceStyle.GLASS -> if (dark) {
            AppPalette(
                background = Color(0xFF0C0F16),
                surface = Color(0xFF141923),
                card = Color(0xFF1F2736),
                cardFocused = Color(0xFF293448),
                accent = Color(0xFF3569D2),
                onAccent = Color.White,
                focusBorder = Color(0xFF6EA0FF),
                textPrimary = Color(0xFFF8FAFC),
                textSecondary = Color(0xFFD2DCEB),
                textMuted = Color(0xFF93A3BC),
                border = Color(0xFF2B364B),
                success = success,
                warning = warning,
                danger = danger,
                isDark = true,
                cardCornerDp = 14,
            )
        } else {
            AppPalette(
                background = Color(0xFFF1F4F9),
                surface = Color(0xFFFFFFFF),
                card = Color(0xFFE4E9F2),
                cardFocused = Color(0xFFD6DFEE),
                accent = Color(0xFF3569D2),
                onAccent = Color.White,
                focusBorder = Color(0xFF1E4FBF),
                textPrimary = Color(0xFF0F172A),
                textSecondary = Color(0xFF334155),
                textMuted = Color(0xFF5B6B82),
                border = Color(0xFFCBD5E1),
                success = success,
                warning = warning,
                danger = danger,
                isDark = false,
                cardCornerDp = 14,
            )
        }
    }
}

fun stylePreviewAccent(style: AppearanceStyle): Color = when (style) {
    AppearanceStyle.CINEMA -> Color(0xFFDB2928)
    AppearanceStyle.CLASSIC -> Color(0xFF2C74BD)
    AppearanceStyle.STUDIO -> Color(0xFFF5AB24)
    AppearanceStyle.LIBRARY -> Color(0xFFA3C27E)
    AppearanceStyle.GLASS -> Color(0xFF3569D2)
}

val LocalAppPalette = staticCompositionLocalOf { paletteFor(AppearanceStyle.STUDIO, true) }
val LocalStrings = staticCompositionLocalOf { AppStrings.forLang(AppLanguage.EN) }

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun StreamChromeTheme(
    preferences: AppPreferences,
    content: @Composable () -> Unit,
) {
    val useDark = when (preferences.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val palette = paletteFor(preferences.style, useDark)
    val strings: LocalizedStrings = AppStrings.forLang(preferences.language)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !palette.isDark
            controller.isAppearanceLightNavigationBars = !palette.isDark
        }
    }

    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.card,
            onSurfaceVariant = palette.textMuted,
            outline = palette.border,
            error = palette.danger,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.card,
            onSurfaceVariant = palette.textMuted,
            outline = palette.border,
            error = palette.danger,
        )
    }

    val baseTypography = Typography()
    val displayFamily = if (palette.useSerifDisplay) FontFamily.Serif else FontFamily.SansSerif
    val typography = baseTypography.copy(
        headlineMedium = baseTypography.headlineMedium.copy(fontFamily = displayFamily),
        titleLarge = baseTypography.titleLarge.copy(fontFamily = displayFamily),
        titleMedium = baseTypography.titleMedium.copy(fontFamily = displayFamily),
    )

    CompositionLocalProvider(
        LocalAppPalette provides palette,
        LocalStrings provides strings,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content,
        )
    }
}
