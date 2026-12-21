package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val FallbackDarkColorScheme = darkColorScheme(
    primary = SeedPrimaryDark,
    onPrimary = SeedOnPrimaryDark,
    primaryContainer = SeedPrimaryContainerDark,
    onPrimaryContainer = SeedOnPrimaryContainerDark,
    secondary = SeedSecondaryDark,
    onSecondary = SeedOnSecondaryDark,
    secondaryContainer = SeedSecondaryContainerDark,
    onSecondaryContainer = SeedOnSecondaryContainerDark,
    tertiary = SeedTertiaryDark,
    background = SeedBackgroundDark,
    onBackground = SeedOnSurfaceDark,
    surface = SeedSurfaceDark,
    onSurface = SeedOnSurfaceDark,
    surfaceVariant = SeedSurfaceContainerDark,
    onSurfaceVariant = SeedOnSurfaceVariantDark,
    surfaceContainerLowest = Color(0xFF0B0E12),
    surfaceContainerLow = Color(0xFF151921),
    surfaceContainer = SeedSurfaceContainerDark,
    surfaceContainerHigh = SeedSurfaceContainerHighDark,
    surfaceContainerHighest = Color(0xFF2F3541),
    outline = SeedOutlineDark,
    outlineVariant = SeedOutlineVariantDark
)

private val FallbackLightColorScheme = lightColorScheme(
    primary = SeedPrimaryLight,
    onPrimary = SeedOnPrimaryLight,
    primaryContainer = SeedPrimaryContainerLight,
    onPrimaryContainer = SeedOnPrimaryContainerLight,
    secondary = SeedSecondaryLight,
    onSecondary = SeedOnSecondaryLight,
    secondaryContainer = SeedSecondaryContainerLight,
    onSecondaryContainer = SeedOnSecondaryContainerLight,
    tertiary = SeedTertiaryLight,
    background = SeedBackgroundLight,
    onBackground = SeedOnSurfaceLight,
    surface = SeedSurfaceLight,
    onSurface = SeedOnSurfaceLight,
    surfaceVariant = SeedSurfaceContainerLight,
    onSurfaceVariant = SeedOnSurfaceVariantLight,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F4FA),
    surfaceContainer = SeedSurfaceContainerLight,
    surfaceContainerHigh = SeedSurfaceContainerHighLight,
    surfaceContainerHighest = Color(0xFFDCE1EC),
    outline = SeedOutlineLight,
    outlineVariant = SeedOutlineVariantLight
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KeyCraftTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    amoledBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> FallbackDarkColorScheme
        else -> FallbackLightColorScheme
    }

    val colorScheme = if (darkTheme && amoledBlack) {
        baseScheme.copy(
            background = Color(0xFF000000),
            surface = Color(0xFF000000),
            surfaceContainerLowest = Color(0xFF000000),
            surfaceContainerLow = Color(0xFF0A0A0D),
            surfaceContainer = Color(0xFF121216),
            surfaceContainerHigh = Color(0xFF1C1C22),
            surfaceContainerHighest = Color(0xFF26262E)
        )
    } else {
        baseScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
