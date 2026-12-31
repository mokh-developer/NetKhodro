package com.m.netkhodro.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val NkColorScheme = lightColorScheme(
    primary = NkColors.Primary,
    onPrimary = Color.White,
    primaryContainer = NkColors.PrimaryLight,
    onPrimaryContainer = NkColors.PrimaryDark,
    secondary = NkColors.Secondary,
    onSecondary = Color.White,
    secondaryContainer = NkColors.SecondaryLight,
    onSecondaryContainer = NkColors.Secondary,
    tertiary = NkColors.Accent,
    onTertiary = Color.White,
    tertiaryContainer = NkColors.AccentLight,
    onTertiaryContainer = Color(0xFF7A4200),
    background = NkColors.Background,
    onBackground = NkColors.TextPrimary,
    surface = NkColors.Surface,
    onSurface = NkColors.TextPrimary,
    surfaceVariant = NkColors.SurfaceVariant,
    onSurfaceVariant = NkColors.TextSecondary,
    outline = NkColors.Outline,
    outlineVariant = NkColors.Outline,
    error = NkColors.Danger,
    onError = Color.White,
    errorContainer = NkColors.DangerSoft,
    onErrorContainer = NkColors.Danger
)

private val NkShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/**
 * Application theme. The app is Persian-only and always RTL,
 * regardless of the device language.
 */
@Composable
fun NetKhodroTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = NkColorScheme,
            typography = NkTypography as Typography,
            shapes = NkShapes,
            content = content
        )
    }
}
