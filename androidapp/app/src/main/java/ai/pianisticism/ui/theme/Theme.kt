package ai.pianisticism.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Indigo = Color(0xFF3B4A7A)
private val IndigoLight = Color(0xFF6373AB)
private val Amber = Color(0xFFE0A33B)
private val Teal = Color(0xFF2E8B8B)

private val LightColors = lightColorScheme(
    primary = Indigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE3F5),
    onPrimaryContainer = Color(0xFF14213D),
    secondary = Teal,
    onSecondary = Color.White,
    tertiary = Amber,
    onTertiary = Color(0xFF3A2A00),
    background = Color(0xFFF7F8FC),
    surface = Color.White,
    surfaceVariant = Color(0xFFE8EAF2),
    error = Color(0xFFB3261E),
)

private val DarkColors = darkColorScheme(
    primary = IndigoLight,
    onPrimary = Color(0xFF0B132B),
    primaryContainer = Color(0xFF2A3560),
    onPrimaryContainer = Color(0xFFDDE3F5),
    secondary = Teal,
    tertiary = Amber,
    background = Color(0xFF12141C),
    surface = Color(0xFF1B1E29),
    surfaceVariant = Color(0xFF2A2E3C),
)

@Composable
fun PianisticismTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography(),
        content = content,
    )
}
