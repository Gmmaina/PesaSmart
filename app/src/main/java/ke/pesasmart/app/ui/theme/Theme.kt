package ke.pesasmart.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ─── Colors ───────────────────────────────────────────────────────────────────

object PesaColors {
    val Green800  = Color(0xFF1B4332)
    val Green700  = Color(0xFF2D6A4F)
    val Green500  = Color(0xFF40916C)
    val Green300  = Color(0xFF52B788)
    val Green100  = Color(0xFFD8F3DC)
    val Green50   = Color(0xFFECF9EE)

    val Red500    = Color(0xFFC1121F)
    val Red100    = Color(0xFFFFE5E7)

    val Amber500  = Color(0xFFF59E0B)
    val Blue500   = Color(0xFF3B82F6)

    val Neutral900 = Color(0xFF111827)
    val Neutral800 = Color(0xFF1F2937)
    val Neutral700 = Color(0xFF374151)
    val Neutral500 = Color(0xFF6B7280)
    val Neutral300 = Color(0xFFD1D5DB)
    val Neutral100 = Color(0xFFF3F4F6)
    val Neutral50  = Color(0xFFF9FAFB)

    val Surface   = Color(0xFFF5F2ED)
    val Card      = Color(0xFFFFFFFF)

    // Category colors
    val CatFood       = Color(0xFF22C55E)
    val CatTransport  = Color(0xFF3B82F6)
    val CatRent       = Color(0xFFF59E0B)
    val CatBills      = Color(0xFF8B5CF6)
    val CatShopping   = Color(0xFFEC4899)
    val CatAirtime    = Color(0xFF06B6D4)
    val CatTransfers  = Color(0xFF14B8A6)
    val CatReceived   = Color(0xFF16A34A)
    val CatOther      = Color(0xFF6B7280)
}

private val LightColorScheme = lightColorScheme(
    primary          = PesaColors.Green700,
    onPrimary        = Color.White,
    primaryContainer = PesaColors.Green100,
    onPrimaryContainer = PesaColors.Green800,
    secondary        = PesaColors.Green500,
    onSecondary      = Color.White,
    secondaryContainer = PesaColors.Green50,
    background       = PesaColors.Surface,
    onBackground     = PesaColors.Neutral900,
    surface          = PesaColors.Card,
    onSurface        = PesaColors.Neutral900,
    surfaceVariant   = PesaColors.Neutral100,
    onSurfaceVariant = PesaColors.Neutral700,
    error            = PesaColors.Red500,
    outline          = PesaColors.Neutral300
)

private val DarkColorScheme = darkColorScheme(
    primary          = PesaColors.Green300,
    onPrimary        = PesaColors.Green800,
    primaryContainer = PesaColors.Green700,
    onPrimaryContainer = PesaColors.Green100,
    secondary        = PesaColors.Green300,
    background       = Color(0xFF0F1A14),
    onBackground     = Color(0xFFE8F5E9),
    surface          = Color(0xFF1A2E22),
    onSurface        = Color(0xFFE8F5E9),
    surfaceVariant   = Color(0xFF253B2D),
    error            = Color(0xFFFF8A80),
    outline          = Color(0xFF4A7C59)
)

// ─── Typography ───────────────────────────────────────────────────────────────

// Note: In a real app, embed these font files in res/font/
// Using system fonts as fallback here
val PesaTypography = Typography(
    displayLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-1).sp
    ),
    displayMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    )
)

// ─── Theme ────────────────────────────────────────────────────────────────────

@Composable
fun PesaSmartTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PesaTypography,
        content = content
    )
}

// ─── Category color helper ────────────────────────────────────────────────────

fun ke.pesasmart.app.domain.model.Category.color(): Color = when (this) {
    ke.pesasmart.app.domain.model.Category.FOOD         -> PesaColors.CatFood
    ke.pesasmart.app.domain.model.Category.TRANSPORT    -> PesaColors.CatTransport
    ke.pesasmart.app.domain.model.Category.RENT         -> PesaColors.CatRent
    ke.pesasmart.app.domain.model.Category.BILLS        -> PesaColors.CatBills
    ke.pesasmart.app.domain.model.Category.SHOPPING     -> PesaColors.CatShopping
    ke.pesasmart.app.domain.model.Category.AIRTIME_DATA -> PesaColors.CatAirtime
    ke.pesasmart.app.domain.model.Category.TRANSFERS    -> PesaColors.CatTransfers
    ke.pesasmart.app.domain.model.Category.RECEIVED     -> PesaColors.CatReceived
    ke.pesasmart.app.domain.model.Category.OTHER        -> PesaColors.CatOther
}
