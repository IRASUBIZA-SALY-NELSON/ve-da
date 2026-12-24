package rw.vedalabs.security.momo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = Color(0xFF3344D9), onPrimary = Color.White,
    primaryContainer = Color(0xFFE7E9FD), onPrimaryContainer = Color(0xFF141A6B),
    secondary = Color(0xFF141A6B), onSecondary = Color.White,
    background = Color(0xFFF5F6FB), onBackground = Color(0xFF0B1033),
    surface = Color.White, onSurface = Color(0xFF0B1033),
    surfaceVariant = Color(0xFFEEF0FA), onSurfaceVariant = Color(0xFF596086),
    outline = Color(0xFFE0E3F1), outlineVariant = Color(0xFFE0E3F1),
    error = Color(0xFFD92D3A), onError = Color.White,
    errorContainer = Color(0xFFFDECEE), onErrorContainer = Color(0xFF6E0D16),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8C94FF), onPrimary = Color(0xFF090C22),
    primaryContainer = Color(0xFF242B6B), onPrimaryContainer = Color(0xFFE4E6FF),
    secondary = Color(0xFF8C94FF), onSecondary = Color(0xFF090C22),
    background = Color(0xFF090C22), onBackground = Color(0xFFEDEFFF),
    surface = Color(0xFF12163A), onSurface = Color(0xFFEDEFFF),
    surfaceVariant = Color(0xFF1B2050), onSurfaceVariant = Color(0xFF9AA2D6),
    outline = Color(0xFF262C63), outlineVariant = Color(0xFF262C63),
    error = Color(0xFFFF6B73), onError = Color(0xFF090C22),
    errorContainer = Color(0xFF3A1519), onErrorContainer = Color(0xFFFFDADC),
)

// Crisper radii than a "friendly" app: bank-grade means precise, not pillowy.
private val VedaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun VedaTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalVedaExtras provides if (darkTheme) DarkExtras else LightExtras) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = VedaTypography,
            shapes = VedaShapes,
            content = content,
        )
    }
}
