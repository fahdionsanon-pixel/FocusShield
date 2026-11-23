package com.focusshield.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val ShieldBackground = Color(0xFF0F0F0F)
val ShieldSurface = Color(0xFF181818)
val ShieldSurfaceVariant = Color(0xFF222222)
val ShieldBorder = Color(0xFF2E2E2E)
val ShieldWhite = Color(0xFFFFFFFF)
val ShieldGrayLight = Color(0xFFB5B5B5)
val ShieldGrayMuted = Color(0xFF7A7A7A)

private val FocusShieldColorScheme = darkColorScheme(
    primary = ShieldWhite,
    onPrimary = ShieldBackground,
    secondary = ShieldGrayLight,
    onSecondary = ShieldBackground,
    background = ShieldBackground,
    onBackground = ShieldWhite,
    surface = ShieldSurface,
    onSurface = ShieldWhite,
    surfaceVariant = ShieldSurfaceVariant,
    onSurfaceVariant = ShieldGrayLight,
    outline = ShieldBorder,
    outlineVariant = ShieldBorder
)

private val FocusShieldTypography = Typography(
    headlineLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.6.sp
    )
)

@Composable
fun FocusShieldTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FocusShieldColorScheme,
        typography = FocusShieldTypography,
        content = content
    )
}
