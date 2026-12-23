package app.musicapp.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** The colors come from the icon: pink for buttons, night violet behind the covers. See docs/design.md. */
private val darkColors = darkColorScheme(
    primary = Color(0xFFFF6B95),
    onPrimary = Color(0xFF3D0518),
    primaryContainer = Color(0xFF7A1F42),
    onPrimaryContainer = Color(0xFFFFD9E2),
    secondary = Color(0xFFFFD23F),
    onSecondary = Color(0xFF3A2D00),
    secondaryContainer = Color(0xFF4A3880),
    onSecondaryContainer = Color(0xFFECE4FF),
    background = Color(0xFF17102B),
    onBackground = Color(0xFFF1ECFF),
    surface = Color(0xFF17102B),
    onSurface = Color(0xFFF1ECFF),
    surfaceVariant = Color(0xFF3A2D66),
    onSurfaceVariant = Color(0xFFC6BAE6),
    surfaceContainerLowest = Color(0xFF110B21),
    surfaceContainerLow = Color(0xFF1D1536),
    surfaceContainer = Color(0xFF231A40),
    surfaceContainerHigh = Color(0xFF2E2352),
    surfaceContainerHighest = Color(0xFF3A2D66),
    outline = Color(0xFF9386B8),
    outlineVariant = Color(0xFF4A3D75),
)

private val lightColors = lightColorScheme(
    primary = Color(0xFFB81F54),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFD9E2),
    onPrimaryContainer = Color(0xFF3D0518),
    secondary = Color(0xFF735C00),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE5DBFF),
    onSecondaryContainer = Color(0xFF231152),
    background = Color(0xFFFCF9FF),
    onBackground = Color(0xFF1E1833),
    surface = Color(0xFFFCF9FF),
    onSurface = Color(0xFF1E1833),
    surfaceVariant = Color(0xFFE8E0F5),
    onSurfaceVariant = Color(0xFF4C4368),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F2FD),
    surfaceContainer = Color(0xFFF2ECFB),
    surfaceContainerHigh = Color(0xFFEDE6F8),
    surfaceContainerHighest = Color(0xFFE8E0F5),
    outline = Color(0xFF7C7299),
    outlineVariant = Color(0xFFCEC4E2),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) darkColors else lightColors
    MaterialTheme(colors, content = content)
}
