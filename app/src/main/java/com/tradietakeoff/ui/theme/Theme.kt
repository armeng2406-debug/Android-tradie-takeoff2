package com.tradietakeoff.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tradietakeoff.R

object TradieColors {
    // Warm Obsidian & Champagne Gold (matching editorial showcase)
    val Background = Color(0xFF0B0A08)
    val Card = Color(0xFF14120E)
    val Secondary = Color(0xFF1B1914)
    val Muted = Color(0xFF23201A)
    val Foreground = Color(0xFFF6F1E7)
    val MutedForeground = Color(0xFFB1A898)

    val Primary = Color(0xFFE5CFA5)          // Warm champagne gold
    val PrimaryBright = Color(0xFFF0DFBC)
    val PrimaryDeep = Color(0xFFC5A263)      // Rich brass accent
    val PrimaryForeground = Color(0xFF12100C)
    val PrimaryWash = Color(0xFF251F14)

    // Warm Cream Parchment contrast surfaces
    val Cream = Color(0xFFF3ECE0)
    val CreamSurface = Color(0xFFECE2D2)
    val CreamBorder = Color(0xFFD5C8B2)
    val CreamInk = Color(0xFF181510)
    val CreamMuted = Color(0xFF6B6151)
    val CreamGold = Color(0xFFA98242)

    val Accent = Color(0xFF24342C)
    val AccentForeground = Color(0xFFD4E6D9)
    val Destructive = Color(0xFFCF6458)
    val DestructiveForeground = Color(0xFFFFF8ED)
    val Border = Color(0xFF2E2A22)
    val InputBorder = Color(0xFF453E31)
    val Watermark = Color(0xFF181612)

    // Pipework drawing & trace overlay colors
    val ColdWater = Color(0xFF4D9CF5)
    val HotWater = Color(0xFFEB5757)
    val Gas = Color(0xFFE8B44C)
    val Sewer = Color(0xFF4AC28B)
    val Vent = Color(0xFF9B82E8)
    val Stormwater = Color(0xFF34C1A8)
    val Rainwater = Color(0xFF3FA6D6)
    val Water = ColdWater
    val Emerald = Color(0xFF4AC28B)
    val Amber = Color(0xFFE0A44B)
}

val CormorantGaramond = FontFamily(
    Font(R.font.cormorant_garamond, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.cormorant_garamond, FontWeight.Medium, FontStyle.Normal),
    Font(R.font.cormorant_garamond, FontWeight.SemiBold, FontStyle.Normal),
    Font(R.font.cormorant_garamond, FontWeight.Bold, FontStyle.Normal)
)

val PlusJakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans, FontWeight.ExtraBold)
)

val SplineSansMono = FontFamily(
    Font(R.font.spline_sans_mono, FontWeight.Normal),
    Font(R.font.spline_sans_mono, FontWeight.Medium),
    Font(R.font.spline_sans_mono, FontWeight.Bold)
)

private val FieldDarkColorScheme = darkColorScheme(
    primary = TradieColors.Primary,
    onPrimary = TradieColors.PrimaryForeground,
    primaryContainer = TradieColors.PrimaryWash,
    onPrimaryContainer = TradieColors.PrimaryBright,
    secondary = TradieColors.Secondary,
    onSecondary = TradieColors.Foreground,
    secondaryContainer = TradieColors.Muted,
    onSecondaryContainer = TradieColors.Foreground,
    tertiary = TradieColors.Accent,
    onTertiary = TradieColors.AccentForeground,
    background = TradieColors.Background,
    onBackground = TradieColors.Foreground,
    surface = TradieColors.Card,
    onSurface = TradieColors.Foreground,
    surfaceVariant = TradieColors.Muted,
    onSurfaceVariant = TradieColors.MutedForeground,
    outline = TradieColors.Border,
    outlineVariant = TradieColors.InputBorder,
    error = TradieColors.Destructive,
    onError = TradieColors.DestructiveForeground
)

val TradieTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = CormorantGaramond,
        fontWeight = FontWeight.Normal,
        fontSize = 56.sp,
        lineHeight = 56.sp,
        letterSpacing = (-1.2).sp
    ),
    displayMedium = TextStyle(
        fontFamily = CormorantGaramond,
        fontWeight = FontWeight.Normal,
        fontSize = 42.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.8).sp
    ),
    displaySmall = TextStyle(
        fontFamily = CormorantGaramond,
        fontWeight = FontWeight.Medium,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.8.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 1.1.sp
    )
)

val TradieShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun TradieTakeoffTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FieldDarkColorScheme,
        typography = TradieTypography,
        shapes = TradieShapes,
        content = content
    )
}
