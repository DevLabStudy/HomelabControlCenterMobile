package ovh.devlabstudy.homelabmobile

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF5500),
    onPrimary = Color.White,
    secondary = Color(0xFF00A3FF),
    background = Color(0xFF06090E),
    surface = Color(0xFF0A0F18),
    surfaceVariant = Color(0xFF101726),
    onBackground = Color(0xFFF5F7FA),
    onSurface = Color(0xFFF5F7FA),
    onSurfaceVariant = Color(0xFFA7B1C2),
    outline = Color(0xFF243047),
    error = Color(0xFFFF5A67)
)

@Composable
fun HomelabTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
