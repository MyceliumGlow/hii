package com.example.data.model

enum class KeyboardLayoutType(val displayName: String, val shortLabel: String) {
    QWERTY("QWERTY", "QWERTY"),
    AZERTY("AZERTY", "AZERTY"),
    QWERTZ("QWERTZ", "QWERTZ"),
    DVORAK("Dvorak", "DVORAK"),
    COLEMAK("Colemak", "COLEMAK")
}

enum class KeyFontChoice(val displayName: String) {
    SYSTEM("System Sans"),
    PLUS_JAKARTA("Plus Jakarta"),
    INTER("Inter"),
    OUTFIT("Outfit"),
    JETBRAINS_MONO("JetBrains Mono")
}

enum class KeyVisualStyle(val displayName: String) {
    ROUNDED("Rounded"),
    PILL("Pill"),
    SHARP("Sharp"),
    GHOST("Borderless"),
    OUTLINED("Outlined")
}

enum class ThemeBrightnessMode(val displayName: String) {
    SYSTEM("Auto"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED")
}

enum class BackdropStyle(val displayName: String) {
    SOLID("Solid"),
    GRADIENT("Gradient"),
    AURORA("Aurora"),
    DUNES("Dunes"),
    FOREST("Forest"),
    CUSTOM_PHOTO("Photo")
}

enum class OneHandedSide {
    OFF,
    LEFT,
    RIGHT
}

enum class EmojiSizeOption(val displayName: String, val spValue: Float) {
    COMPACT("Compact", 22f),
    NORMAL("Normal", 27f),
    LARGE("Large", 32f)
}

enum class BackdropFocus(val displayName: String) {
    TOP("Top"),
    CENTER("Center"),
    BOTTOM("Bottom")
}

enum class ImageApiSource(
    val id: String,
    val displayName: String,
    val subtitle: String
) {
    PICSUM("picsum", "Curated Photos", "Picsum photography"),
    NASA("nasa", "Space & Nebulae", "NASA Image Library"),
    ARTIC("artic", "Fine Art", "Art Institute of Chicago"),
    WIKIMEDIA("wikimedia", "Landscapes", "Wikimedia Commons")
}

enum class ShufflerSiteKind(
    val displayName: String,
    val badge: String,
    val requiresEndpoint: Boolean = false
) {
    WAIFU_PICS("Waifu.pics", "Anime"),
    NEKOS_BEST("Nekos.best", "Anime"),
    WAIFU_IM("Waifu.im", "Anime"),
    SAFEBOORU("Safebooru", "Safe Art"),
    PICSUM("Picsum", "Photos"),
    ARTIC("Art Institute", "Fine Art"),
    NASA("NASA", "Space"),
    WIKIMEDIA("Wikimedia", "Scenery"),
    CUSTOM_JSON("Custom Feed / Web", "Feed", requiresEndpoint = true),
    CUSTOM_IMAGE("Direct Image URL", "Direct", requiresEndpoint = true)
}

data class ShufflerSite(
    val id: String,
    val name: String,
    val kind: ShufflerSiteKind,
    val endpoint: String = "",
    val tags: String = "",
    val jsonFieldHint: String = "",
    val apiKey: String = "",
    val userId: String = "",
    val enabled: Boolean = true,
    val isBuiltIn: Boolean = false
)

object DefaultShufflerSites {
    val all: List<ShufflerSite> = listOf(
        ShufflerSite(
            id = "waifu_pics_anime",
            name = "Waifu.pics",
            kind = ShufflerSiteKind.WAIFU_PICS,
            tags = "waifu,neko,shinobu,megumin",
            enabled = true,
            isBuiltIn = true
        ),
        ShufflerSite(
            id = "nekos_best_anime",
            name = "Nekos.best",
            kind = ShufflerSiteKind.NEKOS_BEST,
            tags = "neko,waifu,kitsune",
            enabled = true,
            isBuiltIn = true
        ),
        ShufflerSite(
            id = "waifu_im_anime",
            name = "Waifu.im",
            kind = ShufflerSiteKind.WAIFU_IM,
            tags = "waifu,maid,uniform",
            enabled = true,
            isBuiltIn = true
        ),
        ShufflerSite(
            id = "safebooru_anime",
            name = "Safebooru",
            kind = ShufflerSiteKind.SAFEBOORU,
            tags = "scenery,sky",
            enabled = true,
            isBuiltIn = true
        ),
        ShufflerSite(
            id = "picsum_photos",
            name = "Curated Photos",
            kind = ShufflerSiteKind.PICSUM,
            enabled = false,
            isBuiltIn = true
        ),
        ShufflerSite(
            id = "artic_fine_art",
            name = "Fine Art",
            kind = ShufflerSiteKind.ARTIC,
            tags = "landscape,ocean,sky",
            enabled = false,
            isBuiltIn = true
        ),
        ShufflerSite(
            id = "nasa_space",
            name = "Space & Nebulae",
            kind = ShufflerSiteKind.NASA,
            tags = "nebula,galaxy,aurora",
            enabled = false,
            isBuiltIn = true
        ),
        ShufflerSite(
            id = "wikimedia_scenery",
            name = "Wikimedia",
            kind = ShufflerSiteKind.WIKIMEDIA,
            tags = "landscape,mountain,lake",
            enabled = false,
            isBuiltIn = true
        )
    )
}

enum class ToolbarTool(val id: String, val label: String) {
    TRANSLATE("translate", "Translate"),
    PINBOARD("pinboard", "Pinboard"),
    EMOJI("emoji", "Emoji"),
    TEXT_EDIT("text_edit", "Text Edit"),
    SHUFFLE_THEME("shuffle_theme", "Shuffle"),
    ONE_HANDED("one_handed", "One-Handed"),
    THEME("theme", "Theme"),
    VOICE("voice", "Voice"),
    NUMPAD("numpad", "Numpad"),
    UNDO("undo", "Undo"),
    SETTINGS("settings", "Settings"),
    INCOGNITO("incognito", "Incognito")
}

enum class TranslateTone(val label: String, val instruction: String) {
    NATURAL("Natural", "natural and fluent everyday phrasing"),
    CASUAL("Casual", "friendly, relaxed conversational tone"),
    FORMAL("Formal", "polite, professional formal register"),
    CONCISE("Concise", "short and direct phrasing")
}

data class LanguageOption(
    val code: String,
    val name: String,
    val nativeLabel: String,
    val flag: String
)

object SupportedLanguages {
    val autoDetect = LanguageOption("auto", "Detect language", "Auto", "🌐")

    val all = listOf(
        LanguageOption("en", "English", "English", "🇺🇸"),
        LanguageOption("es", "Spanish", "Español", "🇪🇸"),
        LanguageOption("tr", "Turkish", "Türkçe", "🇹🇷"),
        LanguageOption("fr", "French", "Français", "🇫🇷"),
        LanguageOption("de", "German", "Deutsch", "🇩🇪"),
        LanguageOption("it", "Italian", "Italiano", "🇮🇹"),
        LanguageOption("pt", "Portuguese", "Português", "🇧🇷"),
        LanguageOption("ja", "Japanese", "日本語", "🇯🇵"),
        LanguageOption("ko", "Korean", "한국어", "🇰🇷"),
        LanguageOption("zh", "Chinese", "中文", "🇨🇳"),
        LanguageOption("ar", "Arabic", "العربية", "🇸🇦"),
        LanguageOption("ru", "Russian", "Русский", "🇷🇺"),
        LanguageOption("hi", "Hindi", "हिन्दी", "🇮🇳"),
        LanguageOption("nl", "Dutch", "Nederlands", "🇳🇱"),
        LanguageOption("pl", "Polish", "Polski", "🇵🇱"),
        LanguageOption("sv", "Swedish", "Svenska", "🇸🇪"),
        LanguageOption("el", "Greek", "Ελληνικά", "🇬🇷"),
        LanguageOption("uk", "Ukrainian", "Українська", "🇺🇦"),
        LanguageOption("vi", "Vietnamese", "Tiếng Việt", "🇻🇳"),
        LanguageOption("id", "Indonesian", "Bahasa", "🇮🇩"),
        LanguageOption("th", "Thai", "ไทย", "🇹🇭"),
        LanguageOption("he", "Hebrew", "עברית", "🇮🇱")
    )

    val sourceOptions = listOf(autoDetect) + all

    fun findByCode(code: String): LanguageOption =
        if (code == "auto") autoDetect else all.firstOrNull { it.code == code } ?: all.first()
}

data class KeyboardSettings(
    // Theme & Appearance (matched closely to modern Material You Gboard)
    val themeId: String = "dynamic_you",
    val useDynamicColor: Boolean = true,
    val brightnessMode: ThemeBrightnessMode = ThemeBrightnessMode.SYSTEM,
    val customAccentArgb: Long = 0xFF424E66,
    val customBgStartArgb: Long = 0xFF1B1C20,
    val customBgEndArgb: Long = 0xFF1B1C20,
    val keyVisualStyle: KeyVisualStyle = KeyVisualStyle.ROUNDED,
    val keyBordersEnabled: Boolean = false,
    val keyShadowEnabled: Boolean = false,
    val accentEnterKey: Boolean = true,
    val accentSpacebarPill: Boolean = false,
    val pillCornerActionKeys: Boolean = true,
    val backdropStyle: BackdropStyle = BackdropStyle.SOLID,
    val backdropFocus: BackdropFocus = BackdropFocus.CENTER,
    val backdropBlurDp: Float = 0f,
    val customBackdropUri: String? = null,
    val customKeySurfaceArgb: Long? = null,
    val customSpecialKeyArgb: Long? = null,
    val customKeyTextArgb: Long? = null,
    val customKeyHintArgb: Long? = null,
    val customOnAccentArgb: Long? = null,
    val customThemeIsDark: Boolean? = null,
    val activeRandomTitle: String = "",
    val activeRandomSource: String = "",
    val imageApiSource: ImageApiSource = ImageApiSource.PICSUM,
    val shufflerSites: List<ShufflerSite> = DefaultShufflerSites.all,
    val preferLandscapeShuffler: Boolean = false,
    val backdropDimAlpha: Float = 0.42f,
    val keySurfaceOpacity: Float = 1.0f,

    // Layout & Dimensions
    val layoutType: KeyboardLayoutType = KeyboardLayoutType.QWERTY,
    val keyHeightDp: Float = 46f,
    val bottomPaddingDp: Float = 8f,
    val keyCornerRadiusDp: Float = 7.5f,
    val keyHorizontalGapDp: Float = 5f,
    val keyVerticalGapDp: Float = 8.5f,
    val keyFontChoice: KeyFontChoice = KeyFontChoice.SYSTEM,
    val keyFontSizeSp: Float = 22.5f,
    val boldKeyLabels: Boolean = false,
    val showNumberRow: Boolean = false,
    val showHintSymbols: Boolean = true,
    val showToolbarStrip: Boolean = true,
    val showEmojiKey: Boolean = true,
    val combinedEmojiCommaKey: Boolean = true,
    val showGlobeKey: Boolean = true,
    val oneHandedSide: OneHandedSide = OneHandedSide.OFF,
    val incognitoMode: Boolean = false,
    val offlineOnlyMode: Boolean = false,

    // Typing & Gestures
    val autoCapitalize: Boolean = true,
    val doubleSpacePeriod: Boolean = true,
    val spacebarCursorControl: Boolean = true,
    val backspaceSwipeDelete: Boolean = true,
    val glideTypingTrail: Boolean = true,
    val keyPopupPreview: Boolean = true,
    val showEmojiSuggestions: Boolean = true,
    val showWordSuggestions: Boolean = true,
    val hapticEnabled: Boolean = true,
    val hapticDurationMs: Float = 10f,
    val soundEnabled: Boolean = false,
    val soundVolume: Float = 0.4f,

    // Emoji & Pinboard & Translator
    val emojiSize: EmojiSizeOption = EmojiSizeOption.NORMAL,
    val emojiColumns: Int = 8,
    val recentEmojis: List<String> = listOf("😊", "😂", "❤️", "🔥", "👍", "✨", "🎉", "🙏", "😎", "🥺", "💯", "🚀"),
    val autoSaveClipboard: Boolean = true,
    val sourceLangCode: String = "auto",
    val targetLangCode: String = "es",
    val translateTone: TranslateTone = TranslateTone.NATURAL,
    val autoSaveTranslations: Boolean = false,
    val pinnedToolbarTools: List<String> = listOf(
        ToolbarTool.TRANSLATE.id,
        ToolbarTool.PINBOARD.id,
        ToolbarTool.EMOJI.id,
        ToolbarTool.TEXT_EDIT.id,
        ToolbarTool.THEME.id
    )
)
