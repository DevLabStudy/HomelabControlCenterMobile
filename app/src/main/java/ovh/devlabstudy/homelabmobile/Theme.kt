package ovh.devlabstudy.homelabmobile

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF3898B8),
    onPrimary = Color(0xFFF1F5F9),
    primaryContainer = Color(0xFF2C7A94),
    onPrimaryContainer = Color(0xFFF1F5F9),
    secondary = Color(0xFF3898B8),
    onSecondary = Color(0xFFF1F5F9),
    background = Color(0xFF0A0B0E),
    surface = Color(0xFF111318),
    surfaceVariant = Color(0xFF161A22),
    onBackground = Color(0xFFF1F5F9),
    onSurface = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF222938),
    outlineVariant = Color(0xFF222938),
    error = Color(0xFFEF4444)
)

@Composable
fun HomelabTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
