package com.greenloop.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val GreenLoopPrimary = Color(0xFF293711)
val GreenLoopPrimaryContainer = Color(0xFF3F4E26)
val GreenLoopOnPrimaryContainer = Color(0xFFE5F8C1)
val GreenLoopSecondary = Color(0xFF9B4500)
val GreenLoopSecondaryContainer = Color(0xFFFFDBCA)
val GreenLoopOnSecondaryContainer = Color(0xFF532200)
val GreenLoopTertiary = Color(0xFF472843)
val GreenLoopTertiaryContainer = Color(0xFFFFD7F4)
val GreenLoopSuccess = Color(0xFF1E5631)
val GreenLoopSuccessContainer = Color(0xFFE5F8C1)
val GreenLoopOnSuccessContainer = Color(0xFF131F00)
val GreenLoopWarning = Color(0xFF9B4500)
val GreenLoopWarningContainer = Color(0xFFFFEDE5)
val GreenLoopOnWarningContainer = Color(0xFF331200)
val GreenLoopError = Color(0xFFBA1A1A)
val GreenLoopErrorContainer = Color(0xFFFFDAD6)
val GreenLoopSurface = Color(0xFFFBF9F3)
val GreenLoopSurfaceLow = Color(0xFFF5F4ED)
val GreenLoopSurfaceContainer = Color(0xFFF0EEE8)
val GreenLoopSurfaceHigh = Color(0xFFEAE8E2)
val GreenLoopOnSurface = Color(0xFF1B1C18)
val GreenLoopOnSurfaceVariant = Color(0xFF45483E)
val GreenLoopOutlineVariant = Color(0xFFC6C8BA)

private val LightColors = lightColorScheme(
    primary = GreenLoopPrimary,
    onPrimary = Color.White,
    primaryContainer = GreenLoopPrimaryContainer,
    onPrimaryContainer = GreenLoopOnPrimaryContainer,
    secondary = GreenLoopSecondary,
    onSecondary = Color.White,
    secondaryContainer = GreenLoopSecondaryContainer,
    onSecondaryContainer = GreenLoopOnSecondaryContainer,
    tertiary = GreenLoopTertiary,
    onTertiary = Color.White,
    tertiaryContainer = GreenLoopTertiaryContainer,
    error = GreenLoopError,
    onError = Color.White,
    errorContainer = GreenLoopErrorContainer,
    background = GreenLoopSurface,
    onBackground = GreenLoopOnSurface,
    surface = GreenLoopSurface,
    onSurface = GreenLoopOnSurface,
    surfaceVariant = GreenLoopSurfaceContainer,
    onSurfaceVariant = GreenLoopOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = GreenLoopSurfaceLow,
    surfaceContainer = GreenLoopSurfaceContainer,
    surfaceContainerHigh = GreenLoopSurfaceHigh,
    outlineVariant = GreenLoopOutlineVariant
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFBBCD9A),
    onPrimary = Color(0xFF27350F),
    primaryContainer = Color(0xFF3F4E26),
    onPrimaryContainer = Color(0xFFE5F8C1),
    secondary = Color(0xFFFFB68E),
    onSecondary = Color(0xFF532200),
    background = Color(0xFF131410),
    onBackground = Color(0xFFE4E2DC),
    surface = Color(0xFF131410),
    onSurface = Color(0xFFE4E2DC),
    surfaceContainerLow = Color(0xFF1B1C18),
    surfaceContainer = Color(0xFF1F201C),
    outlineVariant = Color(0xFF45483E)
)

private val GreenLoopTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 36.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
)

@Composable
fun GreenLoopTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = GreenLoopTypography,
        content = content
    )
}
