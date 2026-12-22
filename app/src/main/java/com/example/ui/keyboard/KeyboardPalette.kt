package com.example.ui.keyboard

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import com.example.R
import com.example.data.model.BackdropStyle
import com.example.data.model.KeyFontChoice
import com.example.data.model.KeyboardSettings
import com.example.data.model.KeyboardThemePresets
import com.example.data.model.ThemeBrightnessMode
import com.example.ui.theme.InterFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.OutfitFamily
import com.example.ui.theme.PlusJakartaSansFamily

@Immutable
data class ResolvedKeyboardPalette(
    val isDark: Boolean,
    val bgStart: Color,
    val bgEnd: Color,
    val keySurface: Color,
    val keyPressed: Color,
    val specialKey: Color,
    val subtleKey: Color,
    val keyText: Color,
    val keyHint: Color,
    val accent: Color,
    val onAccent: Color,
    val keyBorder: Color,
    val toolbarIcon: Color,
    val panelSurface: Color,
    val backdropResId: Int? = null,
    val backdropDimAlpha: Float = 0f,
    val fontFamily: FontFamily = FontFamily.Default
)

@Composable
fun rememberResolvedKeyboardPalette(
    settings: KeyboardSettings,
    colorScheme: ColorScheme = MaterialTheme.colorScheme
): ResolvedKeyboardPalette {
    val systemDark = isSystemInDarkTheme()
    return remember(
        systemDark,
        colorScheme,
        settings.themeId,
        settings.useDynamicColor,
        settings.brightnessMode,
        settings.backdropStyle,
        settings.customBackdropUri,
        settings.keyFontChoice,
        settings.keySurfaceOpacity,
        settings.backdropDimAlpha,
        settings.customAccentArgb,
        settings.customOnAccentArgb,
        settings.customBgStartArgb,
        settings.customBgEndArgb,
        settings.customKeySurfaceArgb,
        settings.customSpecialKeyArgb,
        settings.customKeyTextArgb,
        settings.customKeyHintArgb,
        settings.customThemeIsDark
    ) {
    val preset = KeyboardThemePresets.findById(settings.themeId)

    val effectiveDark = when (settings.brightnessMode) {
        ThemeBrightnessMode.SYSTEM -> if (preset.isDynamic) systemDark else preset.isDark
        ThemeBrightnessMode.LIGHT -> false
        ThemeBrightnessMode.DARK -> true
        ThemeBrightnessMode.AMOLED -> true
    }
    val isAmoled = settings.brightnessMode == ThemeBrightnessMode.AMOLED || (preset.isAmoled && effectiveDark)

    val backdropRes = when (settings.backdropStyle) {
        BackdropStyle.AURORA -> R.drawable.img_theme_backdrop_aurora_1797888478786
        BackdropStyle.DUNES -> R.drawable.img_theme_backdrop_dunes_1797888493296
        BackdropStyle.FOREST -> R.drawable.img_theme_backdrop_forest_1797888494009
        else -> null
    }
    val hasPhotoBackdrop = backdropRes != null ||
        (settings.backdropStyle == BackdropStyle.CUSTOM_PHOTO && !settings.customBackdropUri.isNullOrBlank())

    val fontFamily = when (settings.keyFontChoice) {
        KeyFontChoice.SYSTEM -> FontFamily.Default
        KeyFontChoice.PLUS_JAKARTA -> PlusJakartaSansFamily
        KeyFontChoice.INTER -> InterFamily
        KeyFontChoice.OUTFIT -> OutfitFamily
        KeyFontChoice.JETBRAINS_MONO -> JetBrainsMonoFamily
    }

    val opacity = settings.keySurfaceOpacity.coerceIn(0.18f, 1f)

    val isRandomAdaptive = settings.themeId == "random_adaptive"

    // Material You dynamic mode pulls live Android 12+ wallpaper colors from MaterialTheme.colorScheme
    if (settings.themeId == "dynamic_you" || (settings.useDynamicColor && preset.isDynamic)) {
        val bgBase = when {
            isAmoled -> Color(0xFF000000)
            effectiveDark -> lerpColor(colorScheme.surfaceContainerLowest, colorScheme.surfaceContainerLow, 0.72f)
            else -> colorScheme.surfaceContainerHigh
        }
        val bgEnd = when {
            isAmoled -> Color(0xFF000000)
            settings.backdropStyle == BackdropStyle.GRADIENT -> Color(settings.customBgEndArgb)
            else -> bgBase
        }
        val rawKey = when {
            isAmoled -> lerpColor(Color(0xFF1A1C21), colorScheme.primary, 0.08f)
            effectiveDark -> lerpColor(colorScheme.surfaceContainerHigh, colorScheme.surfaceContainerHighest, 0.75f)
            else -> colorScheme.surfaceContainerLowest
        }
        val rawSpecial = when {
            isAmoled -> lerpColor(Color(0xFF232834), colorScheme.secondaryContainer, 0.45f)
            effectiveDark -> colorScheme.secondaryContainer
            else -> colorScheme.primaryContainer.copy(alpha = 0.9f)
        }
        val rawSubtle = when {
            isAmoled -> Color(0xFF131419)
            effectiveDark -> lerpColor(bgBase, rawKey, 0.45f)
            else -> colorScheme.surfaceContainerHighest.copy(alpha = 0.72f)
        }
        val accent = when {
            effectiveDark -> colorScheme.secondaryContainer
            else -> colorScheme.primaryContainer
        }
        val onAccent = when {
            effectiveDark -> colorScheme.onSecondaryContainer
            else -> colorScheme.onPrimaryContainer
        }
        val text = colorScheme.onSurface
        val hint = colorScheme.onSurfaceVariant

        return@remember ResolvedKeyboardPalette(
            isDark = effectiveDark,
            bgStart = bgBase,
            bgEnd = bgEnd,
            keySurface = if (hasPhotoBackdrop) rawKey.copy(alpha = opacity * 0.84f) else rawKey.copy(alpha = opacity),
            keyPressed = colorScheme.primary.copy(alpha = if (effectiveDark) 0.36f else 0.22f),
            specialKey = if (hasPhotoBackdrop) rawSpecial.copy(alpha = opacity * 0.88f) else rawSpecial.copy(alpha = opacity),
            subtleKey = if (hasPhotoBackdrop) rawSubtle.copy(alpha = opacity * 0.78f) else rawSubtle.copy(alpha = opacity),
            keyText = text,
            keyHint = hint,
            accent = if (hasPhotoBackdrop) colorScheme.primary else accent,
            onAccent = if (hasPhotoBackdrop) colorScheme.onPrimary else onAccent,
            keyBorder = if (effectiveDark) colorScheme.outlineVariant.copy(alpha = 0.3f) else Color.Black.copy(alpha = 0.08f),
            toolbarIcon = text.copy(alpha = 0.9f),
            panelSurface = bgBase,
            backdropResId = backdropRes,
            backdropDimAlpha = if (hasPhotoBackdrop) settings.backdropDimAlpha else 0f,
            fontFamily = fontFamily
        )
    }

    // Custom / Random Adaptive image theme mode
    if (settings.themeId == "custom" || isRandomAdaptive) {
        val accent = Color(settings.customAccentArgb)
        val onAccent = settings.customOnAccentArgb?.let { Color(it) }
            ?: if (accent.luminance() > 0.45f) Color(0xFF121318) else Color(0xFFFFFFFF)
        val bgStart = if (isAmoled) Color(0xFF000000) else Color(settings.customBgStartArgb)
        val bgEnd = if (isAmoled) Color(0xFF09090D) else Color(settings.customBgEndArgb)
        val themeIsDark = settings.customThemeIsDark ?: (bgStart.luminance() < 0.45f || effectiveDark)
        val keyRaw = settings.customKeySurfaceArgb?.let { Color(it) }
            ?: if (!themeIsDark) Color.White else if (isAmoled) Color(0xFF191B22) else lerpColor(bgStart, Color.White, 0.14f)
        val specialRaw = settings.customSpecialKeyArgb?.let { Color(it) }
            ?: if (!themeIsDark) accent.copy(alpha = 0.22f) else lerpColor(bgStart, accent, 0.36f)
        val text = settings.customKeyTextArgb?.let { Color(it) }
            ?: if (!themeIsDark) Color(0xFF1A1C22) else Color(0xFFF2F4F8)
        val hint = settings.customKeyHintArgb?.let { Color(it) } ?: text.copy(alpha = 0.72f)
        val subtleRaw = lerpColor(bgStart, keyRaw, 0.45f)
        return@remember ResolvedKeyboardPalette(
            isDark = themeIsDark,
            bgStart = bgStart,
            bgEnd = bgEnd,
            keySurface = keyRaw.copy(alpha = if (hasPhotoBackdrop) opacity.coerceIn(0.45f, 0.92f) else opacity),
            keyPressed = accent.copy(alpha = 0.44f),
            specialKey = specialRaw.copy(alpha = if (hasPhotoBackdrop) opacity.coerceIn(0.55f, 0.94f) else opacity.coerceAtLeast(0.65f)),
            subtleKey = subtleRaw.copy(alpha = if (hasPhotoBackdrop) opacity.coerceIn(0.4f, 0.85f) else opacity),
            keyText = text,
            keyHint = hint,
            accent = accent,
            onAccent = onAccent,
            keyBorder = if (!themeIsDark) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.12f),
            toolbarIcon = text.copy(alpha = 0.9f),
            panelSurface = bgStart,
            backdropResId = backdropRes,
            backdropDimAlpha = if (hasPhotoBackdrop) settings.backdropDimAlpha else 0f,
            fontFamily = fontFamily
        )
    }

    // Preset theme
    val accent = Color(preset.accentArgb)
    val onAccent = Color(preset.onAccentArgb)
    val bgStart = if (isAmoled) Color(0xFF000000) else Color(preset.bgStartArgb)
    val bgEnd = if (isAmoled) Color(0xFF07070A) else Color(preset.bgEndArgb)
    val keySurface = Color(preset.keySurfaceArgb).copy(alpha = opacity)
    val specialKey = Color(preset.specialKeyArgb).copy(alpha = opacity)
    val text = Color(preset.keyTextArgb)
    val hint = Color(preset.keyHintArgb)

    return@remember ResolvedKeyboardPalette(
        isDark = preset.isDark || isAmoled,
        bgStart = bgStart,
        bgEnd = bgEnd,
        keySurface = keySurface,
        keyPressed = accent.copy(alpha = 0.28f),
        specialKey = specialKey,
        subtleKey = if (preset.isDark || isAmoled) bgStart.copy(alpha = 0.92f).let { Color(preset.keySurfaceArgb).copy(alpha = opacity * 0.65f) } else specialKey.copy(alpha = opacity * 0.72f),
        keyText = text,
        keyHint = hint,
        accent = accent,
        onAccent = onAccent,
        keyBorder = Color(preset.keyBorderArgb),
        toolbarIcon = hint,
        panelSurface = bgStart,
        backdropResId = backdropRes,
        backdropDimAlpha = if (hasPhotoBackdrop) settings.backdropDimAlpha else 0f,
        fontFamily = fontFamily
    )
    }
}

private fun lerpColor(start: Color, end: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * t,
        green = start.green + (end.green - start.green) * t,
        blue = start.blue + (end.blue - start.blue) * t,
        alpha = start.alpha + (end.alpha - start.alpha) * t
    )
}
