package top.netgozar.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Dark = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF04231F),
    primaryContainer = Color(0xFF134E4A),
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = Color(0xFF60A5FA),
    onSecondary = Color(0xFF071A33),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFE6EDF7),
    surface = Color(0xFF121C2E),
    onSurface = Color(0xFFE6EDF7),
    surfaceVariant = Color(0xFF1A2740),
    onSurfaceVariant = Color(0xFFA9B8CE),
    outline = Color(0xFF2A3B58),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2A0000)
)

private val Light = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color.White,
    background = Color(0xFFF4F7FB),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF101828),
    surfaceVariant = Color(0xFFE8EEF7),
    onSurfaceVariant = Color(0xFF45556C),
    outline = Color(0xFFCBD5E1)
)

@Composable
fun NgTheme(forceDark: Boolean = true, content: @Composable () -> Unit) {
    val dark = forceDark || isSystemInDarkTheme()
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
