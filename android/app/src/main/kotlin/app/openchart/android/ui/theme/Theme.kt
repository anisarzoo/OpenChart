package app.openchart.android.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import app.openchart.android.data.AppThemeMode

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
        onError = palette.textPrimary,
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

@Composable
fun OpenChartTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = if (useDark) DarkDvPalette else LightDvPalette
    DvColors.active = palette

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !useDark
            controller.isAppearanceLightNavigationBars = !useDark
        }
    }

    MaterialTheme(
        colorScheme = dvColorScheme(palette),
        typography = Typography,
        content = content,
    )
}
