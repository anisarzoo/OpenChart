package app.openchart.android.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import app.openchart.android.data.AppThemeMode

val LocalDvPalette = staticCompositionLocalOf { DarkDvPalette }

private fun dvColorScheme(palette: DvPalette) = if (palette.isDark) {
    darkColorScheme(
        primary = palette.textPrimary,
        onPrimary = palette.bgCanvas,
        primaryContainer = palette.bgElevated,
        onPrimaryContainer = palette.textPrimary,
        secondary = palette.textSecondary,
        onSecondary = palette.bgCanvas,
        secondaryContainer = palette.bgHover,
        onSecondaryContainer = palette.textPrimary,
        background = palette.bgCanvas,
        onBackground = palette.textPrimary,
        surface = palette.bgSurface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.bgElevated,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.hairline,
        outlineVariant = palette.hairline,
        error = palette.bear,
        onError = palette.bgCanvas,
    )
} else {
    lightColorScheme(
        primary = palette.textPrimary,
        onPrimary = palette.bgCanvas,
        primaryContainer = palette.bgElevated,
        onPrimaryContainer = palette.textPrimary,
        secondary = palette.textSecondary,
        onSecondary = palette.bgCanvas,
        secondaryContainer = palette.bgHover,
        onSecondaryContainer = palette.textPrimary,
        background = palette.bgCanvas,
        onBackground = palette.textPrimary,
        surface = palette.bgSurface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.bgElevated,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.hairline,
        outlineVariant = palette.hairline,
        error = palette.bear,
        onError = palette.bgSurface,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpenChartTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    isOled: Boolean = false,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = when {
        !useDark -> LightDvPalette
        isOled -> OledDvPalette
        else -> DarkDvPalette
    }

    val view = LocalView.current
    SideEffect {
        if (DvColors.active != palette) {
            DvColors.active = palette
        }
        if (!view.isInEditMode) {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !useDark
            controller.isAppearanceLightNavigationBars = !useDark
        }
    }

    val rippleConfig = RippleConfiguration(
        color = palette.textPrimary,
        rippleAlpha = RippleAlpha(
            draggedAlpha = 0.08f,
            focusedAlpha = 0.06f,
            hoveredAlpha = 0.04f,
            pressedAlpha = if (palette.isDark) 0.07f else 0.06f,
        ),
    )

    CompositionLocalProvider(
        LocalDvPalette provides palette,
        LocalRippleConfiguration provides rippleConfig,
    ) {
        MaterialTheme(
            colorScheme = dvColorScheme(palette),
            typography = Typography,
            content = content,
        )
    }
}
