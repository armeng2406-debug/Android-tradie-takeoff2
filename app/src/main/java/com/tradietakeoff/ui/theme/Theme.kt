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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tradietakeoff.R

object TradieColors {
    val Background = Color(0xFF0A0B0C)
    val Card = Color(0xFF141618)
    val Secondary = Color(0xFF1C1E20)
    val Muted = Color(0xFF202225)
    val Foreground = Color(0xFFF5F0E5)
    val MutedForeground = Color(0xFFA9A398)
    val Primary = Color(0xFFD9AD52)
    val PrimaryBright = Color(0xFFE4B95D)
    val PrimaryForeground = Color(0xFF0A0B0C)
    val PrimaryWash = Color(0xFF2B2417)
    val Accent = Color(0xFF26362F)
    val AccentForeground = Color(0xFFD5E6D7)
    val Destructive = Color(0xFFC86054)
    val DestructiveForeground = Color(0xFFFFF8ED)
    val Border = Color(0xFF34312A)
    val InputBorder = Color(0xFF4A4438)
    val Watermark = Color(0xFF181612)

    // Plumbing service overlay colors (matching plan-viewer.tsx)
    val Sewer = Color(0xFFEF4444)
    val Stormwater = Color(0xFF10B981)
    val Water = Color(0xFF3B82F6)
    val Gas = Color(0xFFEAB308)
    val Emerald = Color(0xFF34D399)
    val Amber = Color(0xFFF59E0B)
}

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
    displaySmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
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
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.4.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.8.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 1.0.sp
    )
)

val TradieShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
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
