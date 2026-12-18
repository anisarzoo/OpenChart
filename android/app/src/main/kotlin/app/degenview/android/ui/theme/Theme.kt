package app.degenview.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DegenDarkScheme = darkColorScheme(
    primary = DvColors.TextPrimary,
    onPrimary = DvColors.BgCanvas,
    primaryContainer = DvColors.BgElevated,
    onPrimaryContainer = DvColors.TextPrimary,
    secondary = DvColors.TextSecondary,
    onSecondary = DvColors.BgCanvas,
    secondaryContainer = DvColors.BgHover,
    onSecondaryContainer = DvColors.TextPrimary,
    background = DvColors.BgCanvas,
    onBackground = DvColors.TextPrimary,
    surface = DvColors.BgSurface,
    onSurface = DvColors.TextPrimary,
    surfaceVariant = DvColors.BgElevated,
    onSurfaceVariant = DvColors.TextSecondary,
    outline = DvColors.Hairline,
    outlineVariant = DvColors.Hairline,
    error = DvColors.Bear,
    onError = DvColors.TextPrimary,
)

@Composable
fun DegenViewTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = DegenDarkScheme,
        typography = Typography,
        content = content,
    )
}
