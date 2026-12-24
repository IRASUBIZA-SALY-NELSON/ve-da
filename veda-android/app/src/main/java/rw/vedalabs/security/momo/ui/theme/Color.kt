package rw.vedalabs.security.momo.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// "Clean bank-grade" palette. Deep indigo carries trust; green, amber and red are reserved
// strictly for safe / caution / danger so their meaning never gets diluted.

/** Colours Material has no slot for: status colours and the hero card. */
@Immutable
data class VedaExtras(
    val safe: Color,
    val safeSoft: Color,
    val caution: Color,
    val cautionSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val dangerDeep: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val onHero: Color,
)

val LightExtras = VedaExtras(
    safe = Color(0xFF0F9D6B), safeSoft = Color(0xFFE3F6EE),
    caution = Color(0xFFB87300), cautionSoft = Color(0xFFFFF3D9),
    danger = Color(0xFFD92D3A), dangerSoft = Color(0xFFFDECEE), dangerDeep = Color(0xFF6E0D16),
    heroStart = Color(0xFF2B3BC8), heroEnd = Color(0xFF5B7BFA), onHero = Color.White,
)

val DarkExtras = VedaExtras(
    safe = Color(0xFF3DD6A0), safeSoft = Color(0xFF12342B),
    caution = Color(0xFFF2B04A), cautionSoft = Color(0xFF3A2D10),
    danger = Color(0xFFFF6B73), dangerSoft = Color(0xFF3A1519), dangerDeep = Color(0xFF7A0F18),
    heroStart = Color(0xFF1B2180), heroEnd = Color(0xFF3B44D8), onHero = Color.White,
)

val LocalVedaExtras = staticCompositionLocalOf { LightExtras }

/** `MaterialTheme.veda.safe`, `MaterialTheme.veda.danger`, ... */
val MaterialTheme.veda: VedaExtras
    @Composable get() = LocalVedaExtras.current

// Fixed colours for the full-screen warning, which looks the same in light and dark.
val AlertRed = Color(0xFFE5222F)
val AlertRedDeep = Color(0xFF5E0A12)
val AlertInk = Color(0xFF14040A)
