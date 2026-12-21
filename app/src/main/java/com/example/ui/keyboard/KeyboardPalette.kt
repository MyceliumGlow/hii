package com.example.ui.keyboard

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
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

data class ResolvedKeyboardPalette(
    val isDark: Boolean,
    val bgStart: Color,
    val bgEnd: Color,
    val keySurface: Color,
    val keyPressed: Color,
    val specialKey: Color,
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

    // Material You dynamic mode pulls live Android 12+ wallpaper colors from MaterialTheme.colorScheme
    if (settings.themeId == "dynamic_you" || settings.useDynamicColor && preset.isDynamic) {
        val bgBase = when {
            isAmoled -> Color(0xFF000000)
            effectiveDark -> colorScheme.surfaceContainerLowest.let {
                // Soft deep graphite matching Material You Gboard
                if (it.red < 0.06f) Color(0xFF191A1E) else it
            }
            else -> colorScheme.surfaceContainerHigh
        }
        val bgEnd = when {
            isAmoled -> Color(0xFF000000)
            settings.backdropStyle == BackdropStyle.GRADIENT -> Color(settings.customBgEndArgb)
            else -> bgBase
        }
        val rawKey = when {
            isAmoled -> Color(0xFF1F2026)
            effectiveDark -> Color(0xFF35373E)
            else -> colorScheme.surfaceContainerLowest
        }
        val rawSpecial = when {
            isAmoled -> Color(0xFF282D3B)
            effectiveDark -> colorScheme.secondaryContainer.copy(alpha = 0.88f)
            else -> colorScheme.primaryContainer.copy(alpha = 0.82f)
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

        return ResolvedKeyboardPalette(
            isDark = effectiveDark,
            bgStart = bgBase,
            bgEnd = bgEnd,
            keySurface = if (hasPhotoBackdrop) rawKey.copy(alpha = opacity * 0.84f) else rawKey.copy(alpha = opacity),
            keyPressed = colorScheme.primary.copy(alpha = if (effectiveDark) 0.30f else 0.18f),
            specialKey = if (hasPhotoBackdrop) rawSpecial.copy(alpha = opacity * 0.88f) else rawSpecial.copy(alpha = opacity),
            keyText = text,
            keyHint = hint,
            accent = if (hasPhotoBackdrop) colorScheme.primary else accent,
            onAccent = if (hasPhotoBackdrop) colorScheme.onPrimary else onAccent,
            keyBorder = if (effectiveDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f),
            toolbarIcon = colorScheme.onSurface.copy(alpha = 0.86f),
            panelSurface = bgBase,
            backdropResId = backdropRes,
            backdropDimAlpha = if (hasPhotoBackdrop) settings.backdropDimAlpha else 0f,
            fontFamily = fontFamily
        )
    }

    // Custom theme mode
    if (settings.themeId == "custom") {
        val accent = Color(settings.customAccentArgb)
        val onAccent = if (accent.luminance() > 0.45f) Color(0xFF121318) else Color(0xFFFFFFFF)
        val bgStart = if (isAmoled) Color(0xFF000000) else Color(settings.customBgStartArgb)
        val bgEnd = if (isAmoled) Color(0xFF09090D) else Color(settings.customBgEndArgb)
        val darkText = bgStart.luminance() > 0.45f && !effectiveDark
        val keyRaw = if (darkText) Color.White else if (isAmoled) Color(0xFF191B22) else Color(0xFF282D3A)
        val specialRaw = if (darkText) accent.copy(alpha = 0.18f) else accent.copy(alpha = 0.28f)
        val text = if (darkText) Color(0xFF1A1C22) else Color(0xFFF2F4F8)
        val hint = text.copy(alpha = 0.62f)
        return ResolvedKeyboardPalette(
            isDark = !darkText,
            bgStart = bgStart,
            bgEnd = bgEnd,
            keySurface = keyRaw.copy(alpha = opacity),
            keyPressed = accent.copy(alpha = 0.35f),
            specialKey = specialRaw.copy(alpha = opacity.coerceAtLeast(0.45f)),
            keyText = text,
            keyHint = hint,
            accent = accent,
            onAccent = onAccent,
            keyBorder = if (darkText) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.14f),
            toolbarIcon = hint,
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

    return ResolvedKeyboardPalette(
        isDark = preset.isDark || isAmoled,
        bgStart = bgStart,
        bgEnd = bgEnd,
        keySurface = keySurface,
        keyPressed = accent.copy(alpha = 0.28f),
        specialKey = specialKey,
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
