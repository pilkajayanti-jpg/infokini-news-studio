package id.infokini.news.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val InfoKiniColorScheme = darkColorScheme(
    primary = CyanBroadcast,
    onPrimary = NavyDeep,
    secondary = CyanLight,
    onSecondary = NavyDeep,
    tertiary = GraySurfaceMuted,
    background = NavyDeep,
    onBackground = GrayTextPrimary,
    surface = NavyPrimary,
    onSurface = GrayTextPrimary,
    surfaceVariant = NavySurface,
    onSurfaceVariant = GrayTextSecondary,
    outline = NavyBorder,
    error = BroadcastRed
)

@Composable
fun InfoKiniTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = InfoKiniColorScheme,
        typography = InfoKiniTypography,
        content = content
    )
}
