package com.rev.onenumber.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class OneNumberSemanticColors(
    val credit: Color,
    val onCredit: Color,
    val debit: Color,
    val isDark: Boolean
)

private val LightSemanticColors = OneNumberSemanticColors(
    credit = Color(0xFF196B40),
    onCredit = Color(0xFFF6FAF7),
    debit = Color(0xFFA62821),
    isDark = false
)

private val DarkSemanticColors = OneNumberSemanticColors(
    credit = Color(0xFF5AD192),
    onCredit = Color(0xFF062113),
    debit = Color(0xFFF28B82),
    isDark = true
)

val LocalOneNumberColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF1E1E1C),
    onPrimary = Color(0xFFF3F1ED),
    primaryContainer = Color(0xFFD4D2CB),
    onPrimaryContainer = Color(0xFF1C1C1A),
    secondary = Color(0xFF52504C),
    onSecondary = Color(0xFFF3F1ED),
    secondaryContainer = Color(0xFFDDDCD6),
    onSecondaryContainer = Color(0xFF1E1E1C),
    background = Color(0xFFE9E7E2),
    onBackground = Color(0xFF1C1C1A),
    surface = Color(0xFFE9E7E2),
    onSurface = Color(0xFF1C1C1A),
    surfaceContainerLowest = Color(0xFFF2F0EC),
    surfaceContainerLow = Color(0xFFE3E1DC),
    surfaceContainer = Color(0xFFDCDAD4),
    surfaceContainerHigh = Color(0xFFD5D3CC),
    surfaceContainerHighest = Color(0xFFCCCAC3),
    surfaceVariant = Color(0xFFDDDCD6),
    onSurfaceVariant = Color(0xFF55534E),
    outline = Color(0xFF83817A),
    outlineVariant = Color(0xFFC8C6BE)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFF5F5F5),
    onPrimary = Color(0xFF0D0D0D),
    primaryContainer = Color(0xFF242424),
    onPrimaryContainer = Color(0xFFF5F5F5),
    secondary = Color(0xFFB0B0B0),
    onSecondary = Color(0xFF141414),
    secondaryContainer = Color(0xFF1E1E1E),
    onSecondaryContainer = Color(0xFFE8E8E8),
    background = Color(0xFF0D0D0D),
    onBackground = Color(0xFFF5F5F5),
    surface = Color(0xFF0D0D0D),
    onSurface = Color(0xFFF5F5F5),
    surfaceContainerLowest = Color(0xFF080808),
    surfaceContainerLow = Color(0xFF141414),
    surfaceContainer = Color(0xFF1A1A1A),
    surfaceContainerHigh = Color(0xFF222222),
    surfaceContainerHighest = Color(0xFF2C2C2C),
    surfaceVariant = Color(0xFF1A1A1A),
    onSurfaceVariant = Color(0xFF9A9A9A),
    outline = Color(0xFF666666),
    outlineVariant = Color(0xFF2A2A2A)
)

private val CalmTypography = Typography(
    displayLarge = TextStyle(
        fontSize = 52.sp,
        lineHeight = 58.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-1.2).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum"
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Medium
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Medium
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    )
)

object OneNumberTheme {
    val colors: OneNumberSemanticColors
        @Composable
        get() = LocalOneNumberColors.current
}

@Composable
fun OneNumberTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors
    CompositionLocalProvider(LocalOneNumberColors provides semanticColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = CalmTypography,
            content = content
        )
    }
}
