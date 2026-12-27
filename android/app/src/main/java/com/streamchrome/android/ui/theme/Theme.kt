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
    val successDark = Color(0xFF34D399)
    val successLight = Color(0xFF15803D)
    val warningDark = Color(0xFFF5AB24)
    val warningLight = Color(0xFFB45309)
    val dangerDark = Color(0xFFF87171)
    val dangerLight = Color(0xFFDC2626)

    // Daylight Gallery is intentionally light-first; respect explicit dark mode override only when user chooses it.
    return when (style) {
        AppearanceStyle.PRIME -> if (dark) {
            AppPalette(
                background = Color(0xFF050A12),
                surface = Color(0xFF0E1622),
                card = Color(0xFF162132),
                cardFocused = Color(0xFF213047),
                accent = Color(0xFF2D8CFF),
                onAccent = Color.White,
                focusBorder = Color(0xFFF5F7FA),
                textPrimary = Color(0xFFF5F7FA),
                textSecondary = Color(0xFFCBD5E1),
                textMuted = Color(0xFF8B9AB2),
                border = Color(0xFF223044),
                success = Color(0xFF22C55E),
                warning = warningDark,
                danger = dangerDark,
                isDark = true,
                cardCornerDp = 12,
            )
        } else {
            AppPalette(
                background = Color(0xFFF2F6FC),
                surface = Color(0xFFFFFFFF),
                card = Color(0xFFE4ECF7),
                cardFocused = Color(0xFFD6E2F2),
                accent = Color(0xFF1A73E8),
                onAccent = Color.White,
                focusBorder = Color(0xFF0F4DA8),
                textPrimary = Color(0xFF0B1424),
                textSecondary = Color(0xFF334155),
                textMuted = Color(0xFF5A6B82),
                border = Color(0xFFCBD5E1),
                success = successLight,
                warning = warningLight,
                danger = dangerLight,
                isDark = false,
                cardCornerDp = 12,
            )
        }

        AppearanceStyle.NOIR -> if (dark) {
            AppPalette(
                background = Color(0xFF0B0B0D),
                surface = Color(0xFF131316),
                card = Color(0xFF1C1C21),
                cardFocused = Color(0xFF28282F),
                accent = Color(0xFFE5A93C),
                onAccent = Color(0xFF0B0B0D),
                focusBorder = Color(0xFFF4F4F5),
                textPrimary = Color(0xFFF4F4F5),
                textSecondary = Color(0xFFD4D4D8),
                textMuted = Color(0xFF8E8E96),
                border = Color(0xFF24242A),
                success = successDark,
                warning = warningDark,
                danger = dangerDark,
                isDark = true,
                cardCornerDp = 14,
            )
        } else {
            AppPalette(
                background = Color(0xFFF5F5F4),
                surface = Color(0xFFFFFFFF),
                card = Color(0xFFE7E7E4),
                cardFocused = Color(0xFFDADAD6),
                accent = Color(0xFFB47812),
                onAccent = Color.White,
                focusBorder = Color(0xFF18181B),
                textPrimary = Color(0xFF18181B),
                textSecondary = Color(0xFF3F3F46),
                textMuted = Color(0xFF71717A),
                border = Color(0xFFD4D4D8),
                success = successLight,
                warning = warningLight,
                danger = dangerLight,
                isDark = false,
                cardCornerDp = 14,
            )
        }

        AppearanceStyle.AMBER -> if (dark) {
            AppPalette(
                background = Color(0xFF141311),
                surface = Color(0xFF1F1E1B),
                card = Color(0xFF2A2824),
                cardFocused = Color(0xFF38352F),
                accent = Color(0xFFF5AB24),
                onAccent = Color(0xFF141311),
                focusBorder = Color(0xFFF5AB24),
                textPrimary = Color(0xFFF6F4EE),
                textSecondary = Color(0xFFD7D2C7),
                textMuted = Color(0xFF9F998C),
                border = Color(0xFF3B3730),
                success = successDark,
                warning = warningDark,
                danger = dangerDark,
                isDark = true,
                cardCornerDp = 10,
            )
        } else {
            AppPalette(
                background = Color(0xFFF4F1EA),
                surface = Color(0xFFFDFBF7),
                card = Color(0xFFE7E1D5),
                cardFocused = Color(0xFFDAD2C2),
                accent = Color(0xFFD98A00),
                onAccent = Color.White,
                focusBorder = Color(0xFFB46900),
                textPrimary = Color(0xFF1F1D18),
                textSecondary = Color(0xFF474238),
                textMuted = Color(0xFF6F685B),
                border = Color(0xFFD1C9B9),
                success = successLight,
                warning = warningLight,
                danger = dangerLight,
                isDark = false,
                cardCornerDp = 10,
            )
        }

        AppearanceStyle.GLASS -> if (dark) {
            AppPalette(
                background = Color(0xFF0B0E14),
                surface = Color(0xFF151B26),
                card = Color(0xFF1E2636),
                cardFocused = Color(0xFF2A354A),
                accent = Color(0xFF60A5FA),
                onAccent = Color(0xFF0B0E14),
                focusBorder = Color(0xFFE2E8F0),
                textPrimary = Color(0xFFFFFFFF),
                textSecondary = Color(0xFFD5DFEE),
                textMuted = Color(0xFF94A3B8),
                border = Color(0xFF2E3A4F),
                success = successDark,
                warning = warningDark,
                danger = dangerDark,
                isDark = true,
                cardCornerDp = 16,
            )
        } else {
            AppPalette(
                background = Color(0xFFEEF2F8),
                surface = Color(0xFFFFFFFF),
                card = Color(0xFFE1E8F2),
                cardFocused = Color(0xFFD3DCEB),
                accent = Color(0xFF2563EB),
                onAccent = Color.White,
                focusBorder = Color(0xFF1D4ED8),
                textPrimary = Color(0xFF0F172A),
                textSecondary = Color(0xFF334155),
                textMuted = Color(0xFF64748B),
                border = Color(0xFFCBD5E1),
                success = successLight,
                warning = warningLight,
                danger = dangerLight,
                isDark = false,
                cardCornerDp = 16,
            )
        }

        AppearanceStyle.DAYLIGHT -> AppPalette(
            background = Color(0xFFF7F6F2),
            surface = Color(0xFFFFFFFF),
            card = Color(0xFFEAE8E0),
            cardFocused = Color(0xFFDFDDD2),
            accent = Color(0xFFD98A00),
            onAccent = Color.White,
            focusBorder = Color(0xFFD98A00),
            textPrimary = Color(0xFF141518),
            textSecondary = Color(0xFF3C3C37),
            textMuted = Color(0xFF6B6A64),
            border = Color(0xFFE2E0D8),
            success = successLight,
            warning = warningLight,
            danger = dangerLight,
            isDark = false,
            useSerifDisplay = true,
            cardCornerDp = 12,
        )
    }
}

fun stylePreviewAccent(style: AppearanceStyle): Color = when (style) {
    AppearanceStyle.PRIME -> Color(0xFF2D8CFF)
    AppearanceStyle.NOIR -> Color(0xFFE5A93C)
    AppearanceStyle.AMBER -> Color(0xFFF5AB24)
    AppearanceStyle.GLASS -> Color(0xFF60A5FA)
    AppearanceStyle.DAYLIGHT -> Color(0xFFD98A00)
}

val LocalAppPalette = staticCompositionLocalOf { paletteFor(AppearanceStyle.PRIME, true) }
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
    val effectiveDark = if (preferences.style == AppearanceStyle.DAYLIGHT) false else useDark
    val palette = paletteFor(preferences.style, effectiveDark)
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
