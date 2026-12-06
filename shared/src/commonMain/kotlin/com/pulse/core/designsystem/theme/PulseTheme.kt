package com.pulse.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object PulseColors {
    val IndigoPrimary = Color(0xFF5B5FEF)
    val IndigoBright = Color(0xFF8C8FFF)
    val IndigoContainerDark = Color(0xFF232559)
    val IndigoContainerLight = Color(0xFFE7E8FF)

    val CoralAccent = Color(0xFFFF6B4A)
    val CoralContainerDark = Color(0xFF4A1F16)
    val CoralContainerLight = Color(0xFFFFE6DF)

    val EmeraldOnline = Color(0xFF10B981)
    val EmeraldContainerDark = Color(0xFF0E3A2C)
    val EmeraldContainerLight = Color(0xFFD7F7EA)

    val AmberWarn = Color(0xFFF59E0B)
    val CrimsonEnd = Color(0xFFEF4444)

    val DarkBackground = Color(0xFF0B0E17)
    val DarkSurface = Color(0xFF121726)
    val DarkSurfaceElevated = Color(0xFF1A2136)
    val DarkOutline = Color(0xFF2B3552)

    val LightBackground = Color(0xFFF7F8FC)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceElevated = Color(0xFFEEF1F8)
    val LightOutline = Color(0xFFD9DFEE)
}

private val DarkColorScheme = darkColorScheme(
    primary = PulseColors.IndigoBright,
    onPrimary = Color(0xFF0E1038),
    primaryContainer = PulseColors.IndigoContainerDark,
    onPrimaryContainer = Color(0xFFE1E2FF),
    secondary = PulseColors.CoralAccent,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = PulseColors.CoralContainerDark,
    onSecondaryContainer = Color(0xFFFFDAD1),
    tertiary = PulseColors.EmeraldOnline,
    onTertiary = Color(0xFF04261B),
    tertiaryContainer = PulseColors.EmeraldContainerDark,
    onTertiaryContainer = Color(0xFFA7F3D0),
    background = PulseColors.DarkBackground,
    onBackground = Color(0xFFF3F5FC),
    surface = PulseColors.DarkSurface,
    onSurface = Color(0xFFF3F5FC),
    surfaceVariant = PulseColors.DarkSurfaceElevated,
    onSurfaceVariant = Color(0xFFA8B3CF),
    outline = Color(0xFF475375),
    outlineVariant = PulseColors.DarkOutline,
    error = PulseColors.CrimsonEnd,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = PulseColors.IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = PulseColors.IndigoContainerLight,
    onPrimaryContainer = Color(0xFF16185E),
    secondary = PulseColors.CoralAccent,
    onSecondary = Color.White,
    secondaryContainer = PulseColors.CoralContainerLight,
    onSecondaryContainer = Color(0xFF4B1508),
    tertiary = PulseColors.EmeraldOnline,
    onTertiary = Color.White,
    tertiaryContainer = PulseColors.EmeraldContainerLight,
    onTertiaryContainer = Color(0xFF064E3B),
    background = PulseColors.LightBackground,
    onBackground = Color(0xFF101524),
    surface = PulseColors.LightSurface,
    onSurface = Color(0xFF101524),
    surfaceVariant = PulseColors.LightSurfaceElevated,
    onSurfaceVariant = Color(0xFF525D7A),
    outline = Color(0xFF9AA5C2),
    outlineVariant = PulseColors.LightOutline,
    error = PulseColors.CrimsonEnd,
    onError = Color.White
)

val PulseTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

val PulseShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PulseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = PulseTypography,
        shapes = PulseShapes,
        content = content
    )
}
