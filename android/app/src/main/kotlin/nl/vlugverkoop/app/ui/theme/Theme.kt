package nl.vlugverkoop.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Blue = Color(0xFF0D4F8B)
private val Orange = Color(0xFFB35C00)

private val LightColors = lightColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E4F8),
    onPrimaryContainer = Color(0xFF06213D),
    secondary = Orange,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3E4F8),
    onSecondaryContainer = Color(0xFF06213D)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA3C9F5),
    onPrimary = Color(0xFF06315C),
    primaryContainer = Color(0xFF15456F),
    onPrimaryContainer = Color(0xFFD3E4F8),
    secondary = Color(0xFFFFB77C),
    onSecondary = Color(0xFF4A2500),
    secondaryContainer = Color(0xFF15456F),
    onSecondaryContainer = Color(0xFFD3E4F8)
)

@Composable
fun VlugVerkoopTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors, content = content)
}
