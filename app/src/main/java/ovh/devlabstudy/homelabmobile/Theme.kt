package ovh.devlabstudy.homelabmobile

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF5500),
    onPrimary = Color.White,
    secondary = Color(0xFF3898B8),
    background = Color(0xFF0A0B0E),
    surface = Color(0xFF111318),
    surfaceVariant = Color(0xFF181C24),
    onBackground = Color(0xFFF1F5F9),
    onSurface = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF283040),
    error = Color(0xFFFF5A67)
)

@Composable
fun HomelabTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
