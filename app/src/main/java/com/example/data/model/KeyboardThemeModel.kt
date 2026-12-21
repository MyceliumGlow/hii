package com.example.data.model

data class KeyboardThemePreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val isDynamic: Boolean = false,
    val isDark: Boolean = false,
    val isAmoled: Boolean = false,
    val bgStartArgb: Long,
    val bgEndArgb: Long,
    val keySurfaceArgb: Long,
    val specialKeyArgb: Long,
    val keyTextArgb: Long,
    val keyHintArgb: Long,
    val accentArgb: Long,
    val onAccentArgb: Long,
    val keyBorderArgb: Long,
    val backdropStyle: BackdropStyle = BackdropStyle.SOLID,
    val keyVisualStyle: KeyVisualStyle = KeyVisualStyle.ROUNDED,
    val keyOpacity: Float = 1.0f,
    val dimAlpha: Float = 0.35f
)

object KeyboardThemePresets {
    val dynamicYou = KeyboardThemePreset(
        id = "dynamic_you",
        name = "Material You",
        subtitle = "Matches your Android wallpaper",
        isDynamic = true,
        bgStartArgb = 0xFFECEFF6,
        bgEndArgb = 0xFFE4E8F1,
        keySurfaceArgb = 0xFFFFFFFF,
        specialKeyArgb = 0xFFDCE4FF,
        keyTextArgb = 0xFF191C22,
        keyHintArgb = 0xFF5A6170,
        accentArgb = 0xFF2855C5,
        onAccentArgb = 0xFFFFFFFF,
        keyBorderArgb = 0x1A000000
    )

    val all = listOf(
        dynamicYou,
        KeyboardThemePreset(
            id = "pixel_mist",
            name = "Pixel Mist",
            subtitle = "Crisp Google light slate",
            isDark = false,
            bgStartArgb = 0xFFEEF2F7,
            bgEndArgb = 0xFFE6ECF4,
            keySurfaceArgb = 0xFFFFFFFF,
            specialKeyArgb = 0xFFD3E3FD,
            keyTextArgb = 0xFF1F1F1F,
            keyHintArgb = 0xFF5F6368,
            accentArgb = 0xFF1A73E8,
            onAccentArgb = 0xFFFFFFFF,
            keyBorderArgb = 0x16000000
        ),
        KeyboardThemePreset(
            id = "midnight_oled",
            name = "Midnight OLED",
            subtitle = "Pure black battery saver",
            isDark = true,
            isAmoled = true,
            bgStartArgb = 0xFF000000,
            bgEndArgb = 0xFF000000,
            keySurfaceArgb = 0xFF191A1F,
            specialKeyArgb = 0xFF23252D,
            keyTextArgb = 0xFFF2F3F7,
            keyHintArgb = 0xFF8A8E9B,
            accentArgb = 0xFF6EA8FE,
            onAccentArgb = 0xFF061B3A,
            keyBorderArgb = 0x26FFFFFF
        ),
        KeyboardThemePreset(
            id = "aurora_silk",
            name = "Aurora Silk",
            subtitle = "Glowing indigo waves",
            isDark = true,
            bgStartArgb = 0xFF101830,
            bgEndArgb = 0xFF1E1338,
            keySurfaceArgb = 0xFF1B243D,
            specialKeyArgb = 0xFF283459,
            keyTextArgb = 0xFFF0F4FF,
            keyHintArgb = 0xFFB0C0E8,
            accentArgb = 0xFF64D8CB,
            onAccentArgb = 0xFF042622,
            keyBorderArgb = 0x389CB8FF,
            backdropStyle = BackdropStyle.AURORA,
            keyOpacity = 0.68f,
            dimAlpha = 0.25f
        ),
        KeyboardThemePreset(
            id = "sunset_dunes",
            name = "Warm Dunes",
            subtitle = "Golden coral twilight",
            isDark = false,
            bgStartArgb = 0xFFF7C9B4,
            bgEndArgb = 0xFFE6A598,
            keySurfaceArgb = 0xFFFFF8F5,
            specialKeyArgb = 0xFFF2D4C6,
            keyTextArgb = 0xFF3A1E16,
            keyHintArgb = 0xFF7B4C3E,
            accentArgb = 0xFFC85B43,
            onAccentArgb = 0xFFFFFFFF,
            keyBorderArgb = 0x227B4C3E,
            backdropStyle = BackdropStyle.DUNES,
            keyOpacity = 0.80f,
            dimAlpha = 0.14f
        ),
        KeyboardThemePreset(
            id = "alpine_sage",
            name = "Alpine Sage",
            subtitle = "Calm botanical mist",
            isDark = false,
            bgStartArgb = 0xFFCFE6DC,
            bgEndArgb = 0xFF9EC5B5,
            keySurfaceArgb = 0xFFF4FBF7,
            specialKeyArgb = 0xFFC8E2D6,
            keyTextArgb = 0xFF132C22,
            keyHintArgb = 0xFF3F6A59,
            accentArgb = 0xFF1B7A58,
            onAccentArgb = 0xFFFFFFFF,
            keyBorderArgb = 0x221B7A58,
            backdropStyle = BackdropStyle.FOREST,
            keyOpacity = 0.82f,
            dimAlpha = 0.16f
        ),
        KeyboardThemePreset(
            id = "nord_frost",
            name = "Nord Frost",
            subtitle = "Arctic blue-gray calm",
            isDark = true,
            bgStartArgb = 0xFF242933,
            bgEndArgb = 0xFF2E3440,
            keySurfaceArgb = 0xFF3B4252,
            specialKeyArgb = 0xFF434C5E,
            keyTextArgb = 0xFFECEFF4,
            keyHintArgb = 0xFFA4B1C5,
            accentArgb = 0xFF88C0D0,
            onAccentArgb = 0xFF1D2830,
            keyBorderArgb = 0x22FFFFFF
        ),
        KeyboardThemePreset(
            id = "lavender_dusk",
            name = "Lavender Dusk",
            subtitle = "Soft velvet violet",
            isDark = true,
            bgStartArgb = 0xFF221C30,
            bgEndArgb = 0xFF2D2240,
            keySurfaceArgb = 0xFF342B47,
            specialKeyArgb = 0xFF43365C,
            keyTextArgb = 0xFFF3ECFF,
            keyHintArgb = 0xFFB8A9D4,
            accentArgb = 0xFFCBA6F7,
            onAccentArgb = 0xFF231338,
            keyBorderArgb = 0x24FFFFFF,
            backdropStyle = BackdropStyle.GRADIENT
        ),
        KeyboardThemePreset(
            id = "matcha_latte",
            name = "Matcha Latte",
            subtitle = "Creamy green organic",
            isDark = false,
            bgStartArgb = 0xFFE9EFE2,
            bgEndArgb = 0xFFDCE6D2,
            keySurfaceArgb = 0xFFFCFFF8,
            specialKeyArgb = 0xFFCFDDC1,
            keyTextArgb = 0xFF23301A,
            keyHintArgb = 0xFF5A6D4D,
            accentArgb = 0xFF557A3B,
            onAccentArgb = 0xFFFFFFFF,
            keyBorderArgb = 0x1D23301A
        ),
        KeyboardThemePreset(
            id = "cyber_neon",
            name = "Cyber Neon",
            subtitle = "Electric obsidian glow",
            isDark = true,
            isAmoled = true,
            bgStartArgb = 0xFF0A0A14,
            bgEndArgb = 0xFF140B24,
            keySurfaceArgb = 0xFF151428,
            specialKeyArgb = 0xFF22183A,
            keyTextArgb = 0xFF00F0FF,
            keyHintArgb = 0xFFFF5EC4,
            accentArgb = 0xFFFF2E97,
            onAccentArgb = 0xFFFFFFFF,
            keyBorderArgb = 0x5500F0FF,
            backdropStyle = BackdropStyle.GRADIENT,
            keyVisualStyle = KeyVisualStyle.OUTLINED
        ),
        KeyboardThemePreset(
            id = "warm_sand",
            name = "Warm Sand",
            subtitle = "Tactile espresso paper",
            isDark = false,
            bgStartArgb = 0xFFF2EAE0,
            bgEndArgb = 0xFFE8DCCD,
            keySurfaceArgb = 0xFFFFFBF6,
            specialKeyArgb = 0xFFDFCEBC,
            keyTextArgb = 0xFF2F241A,
            keyHintArgb = 0xFF725F4D,
            accentArgb = 0xFF9C5221,
            onAccentArgb = 0xFFFFFFFF,
            keyBorderArgb = 0x1F2F241A
        ),
        KeyboardThemePreset(
            id = "rose_quartz",
            name = "Rose Quartz",
            subtitle = "Airy blush porcelain",
            isDark = false,
            bgStartArgb = 0xFFFCE9EE,
            bgEndArgb = 0xFFF5D8E1,
            keySurfaceArgb = 0xFFFFFBFD,
            specialKeyArgb = 0xFFF0C6D3,
            keyTextArgb = 0xFF3E1C28,
            keyHintArgb = 0xFF8A5467,
            accentArgb = 0xFFC23B6B,
            onAccentArgb = 0xFFFFFFFF,
            keyBorderArgb = 0x1CC23B6B,
            backdropStyle = BackdropStyle.GRADIENT,
            keyVisualStyle = KeyVisualStyle.PILL
        )
    )

    val accentSwatches = listOf(
        0xFF2855C5L, // Pixel Sapphire
        0xFF1A73E8L, // Google Blue
        0xFF00897BL, // Teal
        0xFF2E7D32L, // Emerald
        0xFF557A3BL, // Matcha
        0xFFE65100L, // Amber Flame
        0xFFC85B43L, // Terracotta
        0xFFC23B6BL, // Rose
        0xFF7C4DFFL, // Electric Violet
        0xFF00ACC1L, // Cyan
        0xFFFF2E97L, // Neon Pink
        0xFF546E7AL  // Slate Steel
    )

    fun findById(id: String): KeyboardThemePreset =
        all.firstOrNull { it.id == id } ?: dynamicYou
}
