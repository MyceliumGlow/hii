package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BackdropFocus
import com.example.data.model.BackdropStyle
import com.example.data.model.DefaultShufflerSites
import com.example.data.model.EmojiSizeOption
import com.example.data.model.ImageApiSource
import com.example.data.model.KeyFontChoice
import com.example.data.model.KeyVisualStyle
import com.example.data.model.KeyboardLayoutType
import com.example.data.model.KeyboardSettings
import com.example.data.model.OneHandedSide
import com.example.data.model.ShufflerSite
import com.example.data.model.ShufflerSiteKind
import com.example.data.model.ThemeBrightnessMode
import com.example.data.model.TranslateTone
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.keyCraftDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "keycraft_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val BRIGHTNESS_MODE = stringPreferencesKey("brightness_mode")
        val CUSTOM_ACCENT = longPreferencesKey("custom_accent")
        val CUSTOM_BG_START = longPreferencesKey("custom_bg_start")
        val CUSTOM_BG_END = longPreferencesKey("custom_bg_end")
        val KEY_VISUAL_STYLE = stringPreferencesKey("key_visual_style")
        val KEY_BORDERS = booleanPreferencesKey("key_borders")
        val KEY_SHADOW = booleanPreferencesKey("key_shadow")
        val ACCENT_ENTER = booleanPreferencesKey("accent_enter")
        val ACCENT_SPACE = booleanPreferencesKey("accent_space")
        val PILL_CORNER_KEYS = booleanPreferencesKey("pill_corner_keys")
        val BACKDROP_STYLE = stringPreferencesKey("backdrop_style")
        val BACKDROP_FOCUS = stringPreferencesKey("backdrop_focus")
        val BACKDROP_BLUR = floatPreferencesKey("backdrop_blur")
        val CUSTOM_BACKDROP_URI = stringPreferencesKey("custom_backdrop_uri")
        val CUSTOM_KEY_SURFACE = longPreferencesKey("custom_key_surface")
        val CUSTOM_SPECIAL_KEY = longPreferencesKey("custom_special_key")
        val CUSTOM_KEY_TEXT = longPreferencesKey("custom_key_text")
        val CUSTOM_KEY_HINT = longPreferencesKey("custom_key_hint")
        val CUSTOM_ON_ACCENT = longPreferencesKey("custom_on_accent")
        val CUSTOM_THEME_DARK = booleanPreferencesKey("custom_theme_dark")
        val ACTIVE_RANDOM_TITLE = stringPreferencesKey("active_random_title")
        val ACTIVE_RANDOM_SOURCE = stringPreferencesKey("active_random_source")
        val IMAGE_API_SOURCE = stringPreferencesKey("image_api_source")
        val SHUFFLER_SITES_JSON = stringPreferencesKey("shuffler_sites_json")
        val PREFER_LANDSCAPE_SHUFFLER = booleanPreferencesKey("prefer_landscape_shuffler")
        val BACKDROP_DIM = floatPreferencesKey("backdrop_dim")
        val KEY_OPACITY = floatPreferencesKey("key_opacity")

        val LAYOUT_TYPE = stringPreferencesKey("layout_type")
        val KEY_HEIGHT = floatPreferencesKey("key_height")
        val BOTTOM_PADDING = floatPreferencesKey("bottom_padding")
        val KEY_CORNER_RADIUS = floatPreferencesKey("key_corner_radius")
        val KEY_H_GAP = floatPreferencesKey("key_h_gap")
        val KEY_V_GAP = floatPreferencesKey("key_v_gap")
        val KEY_FONT = stringPreferencesKey("key_font")
        val KEY_FONT_SIZE = floatPreferencesKey("key_font_size")
        val BOLD_LABELS = booleanPreferencesKey("bold_labels")
        val SHOW_NUMBER_ROW = booleanPreferencesKey("show_number_row")
        val SHOW_HINTS = booleanPreferencesKey("show_hints")
        val SHOW_TOOLBAR = booleanPreferencesKey("show_toolbar")
        val SHOW_EMOJI_KEY = booleanPreferencesKey("show_emoji_key")
        val COMBINED_EMOJI_COMMA = booleanPreferencesKey("combined_emoji_comma")
        val SHOW_GLOBE_KEY = booleanPreferencesKey("show_globe_key")
        val ONE_HANDED_SIDE = stringPreferencesKey("one_handed_side")
        val INCOGNITO = booleanPreferencesKey("incognito")
        val OFFLINE_ONLY = booleanPreferencesKey("offline_only")

        val AUTO_CAP = booleanPreferencesKey("auto_cap")
        val DOUBLE_SPACE_PERIOD = booleanPreferencesKey("double_space_period")
        val SPACE_CURSOR = booleanPreferencesKey("space_cursor")
        val BACKSPACE_SWIPE = booleanPreferencesKey("backspace_swipe")
        val GLIDE_TRAIL = booleanPreferencesKey("glide_trail")
        val POPUP_PREVIEW = booleanPreferencesKey("popup_preview")
        val EMOJI_SUGGESTIONS = booleanPreferencesKey("emoji_suggestions")
        val WORD_SUGGESTIONS = booleanPreferencesKey("word_suggestions")
        val HAPTIC_ENABLED = booleanPreferencesKey("haptic_enabled")
        val HAPTIC_MS = floatPreferencesKey("haptic_ms")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val SOUND_VOLUME = floatPreferencesKey("sound_volume")

        val EMOJI_SIZE = stringPreferencesKey("emoji_size")
        val EMOJI_COLUMNS = intPreferencesKey("emoji_columns")
        val RECENT_EMOJIS = stringPreferencesKey("recent_emojis")
        val AUTO_SAVE_CLIPBOARD = booleanPreferencesKey("auto_save_clipboard")
        val SOURCE_LANG = stringPreferencesKey("source_lang")
        val TARGET_LANG = stringPreferencesKey("target_lang")
        val TRANSLATE_TONE = stringPreferencesKey("translate_tone")
        val AUTO_SAVE_TRANSLATIONS = booleanPreferencesKey("auto_save_translations")
        val PINNED_TOOLS = stringPreferencesKey("pinned_tools")
    }

    val settingsFlow: Flow<KeyboardSettings> = context.keyCraftDataStore.data.map { prefs ->
        prefsToSettings(prefs)
    }

    suspend fun saveSettings(transform: (KeyboardSettings) -> KeyboardSettings) {
        context.keyCraftDataStore.edit { prefs ->
            val current = prefsToSettings(prefs)
            val updated = transform(current)
            writeSettings(prefs, updated)
        }
    }

    suspend fun recordRecentEmoji(emoji: String) {
        saveSettings { current ->
            val next = (listOf(emoji) + current.recentEmojis.filterNot { it == emoji }).take(32)
            current.copy(recentEmojis = next)
        }
    }

    suspend fun resetToDefaults() {
        context.keyCraftDataStore.edit { prefs ->
            prefs.clear()
        }
    }

    private fun prefsToSettings(prefs: Preferences): KeyboardSettings {
        val defaults = KeyboardSettings()
        return KeyboardSettings(
            themeId = prefs[Keys.THEME_ID] ?: defaults.themeId,
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: defaults.useDynamicColor,
            brightnessMode = prefs[Keys.BRIGHTNESS_MODE]?.let { runCatching { ThemeBrightnessMode.valueOf(it) }.getOrNull() }
                ?: defaults.brightnessMode,
            customAccentArgb = prefs[Keys.CUSTOM_ACCENT] ?: defaults.customAccentArgb,
            customBgStartArgb = prefs[Keys.CUSTOM_BG_START] ?: defaults.customBgStartArgb,
            customBgEndArgb = prefs[Keys.CUSTOM_BG_END] ?: defaults.customBgEndArgb,
            keyVisualStyle = prefs[Keys.KEY_VISUAL_STYLE]?.let { runCatching { KeyVisualStyle.valueOf(it) }.getOrNull() }
                ?: defaults.keyVisualStyle,
            keyBordersEnabled = prefs[Keys.KEY_BORDERS] ?: defaults.keyBordersEnabled,
            keyShadowEnabled = prefs[Keys.KEY_SHADOW] ?: defaults.keyShadowEnabled,
            accentEnterKey = prefs[Keys.ACCENT_ENTER] ?: defaults.accentEnterKey,
            accentSpacebarPill = prefs[Keys.ACCENT_SPACE] ?: defaults.accentSpacebarPill,
            pillCornerActionKeys = prefs[Keys.PILL_CORNER_KEYS] ?: defaults.pillCornerActionKeys,
            backdropStyle = prefs[Keys.BACKDROP_STYLE]?.let { runCatching { BackdropStyle.valueOf(it) }.getOrNull() }
                ?: defaults.backdropStyle,
            backdropFocus = prefs[Keys.BACKDROP_FOCUS]?.let { runCatching { BackdropFocus.valueOf(it) }.getOrNull() }
                ?: defaults.backdropFocus,
            backdropBlurDp = prefs[Keys.BACKDROP_BLUR] ?: defaults.backdropBlurDp,
            customBackdropUri = prefs[Keys.CUSTOM_BACKDROP_URI]?.takeIf { it.isNotBlank() },
            customKeySurfaceArgb = prefs[Keys.CUSTOM_KEY_SURFACE],
            customSpecialKeyArgb = prefs[Keys.CUSTOM_SPECIAL_KEY],
            customKeyTextArgb = prefs[Keys.CUSTOM_KEY_TEXT],
            customKeyHintArgb = prefs[Keys.CUSTOM_KEY_HINT],
            customOnAccentArgb = prefs[Keys.CUSTOM_ON_ACCENT],
            customThemeIsDark = prefs[Keys.CUSTOM_THEME_DARK],
            activeRandomTitle = prefs[Keys.ACTIVE_RANDOM_TITLE] ?: "",
            activeRandomSource = prefs[Keys.ACTIVE_RANDOM_SOURCE] ?: "",
            imageApiSource = prefs[Keys.IMAGE_API_SOURCE]?.let { runCatching { ImageApiSource.valueOf(it) }.getOrNull() }
                ?: defaults.imageApiSource,
            shufflerSites = prefs[Keys.SHUFFLER_SITES_JSON]?.let { decodeShufflerSites(it) }
                ?: defaults.shufflerSites,
            preferLandscapeShuffler = prefs[Keys.PREFER_LANDSCAPE_SHUFFLER] ?: defaults.preferLandscapeShuffler,
            backdropDimAlpha = prefs[Keys.BACKDROP_DIM] ?: defaults.backdropDimAlpha,
            keySurfaceOpacity = prefs[Keys.KEY_OPACITY] ?: defaults.keySurfaceOpacity,
            layoutType = prefs[Keys.LAYOUT_TYPE]?.let { runCatching { KeyboardLayoutType.valueOf(it) }.getOrNull() }
                ?: defaults.layoutType,
            keyHeightDp = prefs[Keys.KEY_HEIGHT] ?: defaults.keyHeightDp,
            bottomPaddingDp = prefs[Keys.BOTTOM_PADDING] ?: defaults.bottomPaddingDp,
            keyCornerRadiusDp = prefs[Keys.KEY_CORNER_RADIUS] ?: defaults.keyCornerRadiusDp,
            keyHorizontalGapDp = prefs[Keys.KEY_H_GAP] ?: defaults.keyHorizontalGapDp,
            keyVerticalGapDp = prefs[Keys.KEY_V_GAP] ?: defaults.keyVerticalGapDp,
            keyFontChoice = prefs[Keys.KEY_FONT]?.let { runCatching { KeyFontChoice.valueOf(it) }.getOrNull() }
                ?: defaults.keyFontChoice,
            keyFontSizeSp = prefs[Keys.KEY_FONT_SIZE] ?: defaults.keyFontSizeSp,
            boldKeyLabels = prefs[Keys.BOLD_LABELS] ?: defaults.boldKeyLabels,
            showNumberRow = prefs[Keys.SHOW_NUMBER_ROW] ?: defaults.showNumberRow,
            showHintSymbols = prefs[Keys.SHOW_HINTS] ?: defaults.showHintSymbols,
            showToolbarStrip = prefs[Keys.SHOW_TOOLBAR] ?: defaults.showToolbarStrip,
            showEmojiKey = prefs[Keys.SHOW_EMOJI_KEY] ?: defaults.showEmojiKey,
            combinedEmojiCommaKey = prefs[Keys.COMBINED_EMOJI_COMMA] ?: defaults.combinedEmojiCommaKey,
            showGlobeKey = prefs[Keys.SHOW_GLOBE_KEY] ?: defaults.showGlobeKey,
            oneHandedSide = prefs[Keys.ONE_HANDED_SIDE]?.let { runCatching { OneHandedSide.valueOf(it) }.getOrNull() }
                ?: defaults.oneHandedSide,
            incognitoMode = prefs[Keys.INCOGNITO] ?: defaults.incognitoMode,
            offlineOnlyMode = prefs[Keys.OFFLINE_ONLY] ?: defaults.offlineOnlyMode,
            autoCapitalize = prefs[Keys.AUTO_CAP] ?: defaults.autoCapitalize,
            doubleSpacePeriod = prefs[Keys.DOUBLE_SPACE_PERIOD] ?: defaults.doubleSpacePeriod,
            spacebarCursorControl = prefs[Keys.SPACE_CURSOR] ?: defaults.spacebarCursorControl,
            backspaceSwipeDelete = prefs[Keys.BACKSPACE_SWIPE] ?: defaults.backspaceSwipeDelete,
            glideTypingTrail = prefs[Keys.GLIDE_TRAIL] ?: defaults.glideTypingTrail,
            keyPopupPreview = prefs[Keys.POPUP_PREVIEW] ?: defaults.keyPopupPreview,
            showEmojiSuggestions = prefs[Keys.EMOJI_SUGGESTIONS] ?: defaults.showEmojiSuggestions,
            showWordSuggestions = prefs[Keys.WORD_SUGGESTIONS] ?: defaults.showWordSuggestions,
            hapticEnabled = prefs[Keys.HAPTIC_ENABLED] ?: defaults.hapticEnabled,
            hapticDurationMs = prefs[Keys.HAPTIC_MS] ?: defaults.hapticDurationMs,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: defaults.soundEnabled,
            soundVolume = prefs[Keys.SOUND_VOLUME] ?: defaults.soundVolume,
            emojiSize = prefs[Keys.EMOJI_SIZE]?.let { runCatching { EmojiSizeOption.valueOf(it) }.getOrNull() }
                ?: defaults.emojiSize,
            emojiColumns = prefs[Keys.EMOJI_COLUMNS] ?: defaults.emojiColumns,
            recentEmojis = prefs[Keys.RECENT_EMOJIS]
                ?.split("|")
                ?.filter { it.isNotBlank() }
                ?.takeIf { it.isNotEmpty() }
                ?: defaults.recentEmojis,
            autoSaveClipboard = prefs[Keys.AUTO_SAVE_CLIPBOARD] ?: defaults.autoSaveClipboard,
            sourceLangCode = prefs[Keys.SOURCE_LANG] ?: defaults.sourceLangCode,
            targetLangCode = prefs[Keys.TARGET_LANG] ?: defaults.targetLangCode,
            translateTone = prefs[Keys.TRANSLATE_TONE]?.let { runCatching { TranslateTone.valueOf(it) }.getOrNull() }
                ?: defaults.translateTone,
            autoSaveTranslations = prefs[Keys.AUTO_SAVE_TRANSLATIONS] ?: defaults.autoSaveTranslations,
            pinnedToolbarTools = prefs[Keys.PINNED_TOOLS]
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?.takeIf { it.isNotEmpty() }
                ?: defaults.pinnedToolbarTools
        )
    }

    private fun writeSettings(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        s: KeyboardSettings
    ) {
        prefs[Keys.THEME_ID] = s.themeId
        prefs[Keys.USE_DYNAMIC_COLOR] = s.useDynamicColor
        prefs[Keys.BRIGHTNESS_MODE] = s.brightnessMode.name
        prefs[Keys.CUSTOM_ACCENT] = s.customAccentArgb
        prefs[Keys.CUSTOM_BG_START] = s.customBgStartArgb
        prefs[Keys.CUSTOM_BG_END] = s.customBgEndArgb
        prefs[Keys.KEY_VISUAL_STYLE] = s.keyVisualStyle.name
        prefs[Keys.KEY_BORDERS] = s.keyBordersEnabled
        prefs[Keys.KEY_SHADOW] = s.keyShadowEnabled
        prefs[Keys.ACCENT_ENTER] = s.accentEnterKey
        prefs[Keys.ACCENT_SPACE] = s.accentSpacebarPill
        prefs[Keys.PILL_CORNER_KEYS] = s.pillCornerActionKeys
        prefs[Keys.BACKDROP_STYLE] = s.backdropStyle.name
        prefs[Keys.BACKDROP_FOCUS] = s.backdropFocus.name
        prefs[Keys.BACKDROP_BLUR] = s.backdropBlurDp
        if (s.customBackdropUri != null) {
            prefs[Keys.CUSTOM_BACKDROP_URI] = s.customBackdropUri
        } else {
            prefs.remove(Keys.CUSTOM_BACKDROP_URI)
        }
        if (s.customKeySurfaceArgb != null) prefs[Keys.CUSTOM_KEY_SURFACE] = s.customKeySurfaceArgb else prefs.remove(Keys.CUSTOM_KEY_SURFACE)
        if (s.customSpecialKeyArgb != null) prefs[Keys.CUSTOM_SPECIAL_KEY] = s.customSpecialKeyArgb else prefs.remove(Keys.CUSTOM_SPECIAL_KEY)
        if (s.customKeyTextArgb != null) prefs[Keys.CUSTOM_KEY_TEXT] = s.customKeyTextArgb else prefs.remove(Keys.CUSTOM_KEY_TEXT)
        if (s.customKeyHintArgb != null) prefs[Keys.CUSTOM_KEY_HINT] = s.customKeyHintArgb else prefs.remove(Keys.CUSTOM_KEY_HINT)
        if (s.customOnAccentArgb != null) prefs[Keys.CUSTOM_ON_ACCENT] = s.customOnAccentArgb else prefs.remove(Keys.CUSTOM_ON_ACCENT)
        if (s.customThemeIsDark != null) prefs[Keys.CUSTOM_THEME_DARK] = s.customThemeIsDark else prefs.remove(Keys.CUSTOM_THEME_DARK)
        prefs[Keys.ACTIVE_RANDOM_TITLE] = s.activeRandomTitle
        prefs[Keys.ACTIVE_RANDOM_SOURCE] = s.activeRandomSource
        prefs[Keys.IMAGE_API_SOURCE] = s.imageApiSource.name
        prefs[Keys.SHUFFLER_SITES_JSON] = encodeShufflerSites(s.shufflerSites)
        prefs[Keys.PREFER_LANDSCAPE_SHUFFLER] = s.preferLandscapeShuffler
        prefs[Keys.BACKDROP_DIM] = s.backdropDimAlpha
        prefs[Keys.KEY_OPACITY] = s.keySurfaceOpacity
        prefs[Keys.LAYOUT_TYPE] = s.layoutType.name
        prefs[Keys.KEY_HEIGHT] = s.keyHeightDp
        prefs[Keys.BOTTOM_PADDING] = s.bottomPaddingDp
        prefs[Keys.KEY_CORNER_RADIUS] = s.keyCornerRadiusDp
        prefs[Keys.KEY_H_GAP] = s.keyHorizontalGapDp
        prefs[Keys.KEY_V_GAP] = s.keyVerticalGapDp
        prefs[Keys.KEY_FONT] = s.keyFontChoice.name
        prefs[Keys.KEY_FONT_SIZE] = s.keyFontSizeSp
        prefs[Keys.BOLD_LABELS] = s.boldKeyLabels
        prefs[Keys.SHOW_NUMBER_ROW] = s.showNumberRow
        prefs[Keys.SHOW_HINTS] = s.showHintSymbols
        prefs[Keys.SHOW_TOOLBAR] = s.showToolbarStrip
        prefs[Keys.SHOW_EMOJI_KEY] = s.showEmojiKey
        prefs[Keys.COMBINED_EMOJI_COMMA] = s.combinedEmojiCommaKey
        prefs[Keys.SHOW_GLOBE_KEY] = s.showGlobeKey
        prefs[Keys.ONE_HANDED_SIDE] = s.oneHandedSide.name
        prefs[Keys.INCOGNITO] = s.incognitoMode
        prefs[Keys.OFFLINE_ONLY] = s.offlineOnlyMode
        prefs[Keys.AUTO_CAP] = s.autoCapitalize
        prefs[Keys.DOUBLE_SPACE_PERIOD] = s.doubleSpacePeriod
        prefs[Keys.SPACE_CURSOR] = s.spacebarCursorControl
        prefs[Keys.BACKSPACE_SWIPE] = s.backspaceSwipeDelete
        prefs[Keys.GLIDE_TRAIL] = s.glideTypingTrail
        prefs[Keys.POPUP_PREVIEW] = s.keyPopupPreview
        prefs[Keys.EMOJI_SUGGESTIONS] = s.showEmojiSuggestions
        prefs[Keys.WORD_SUGGESTIONS] = s.showWordSuggestions
        prefs[Keys.HAPTIC_ENABLED] = s.hapticEnabled
        prefs[Keys.HAPTIC_MS] = s.hapticDurationMs
        prefs[Keys.SOUND_ENABLED] = s.soundEnabled
        prefs[Keys.SOUND_VOLUME] = s.soundVolume
        prefs[Keys.EMOJI_SIZE] = s.emojiSize.name
        prefs[Keys.EMOJI_COLUMNS] = s.emojiColumns
        prefs[Keys.RECENT_EMOJIS] = s.recentEmojis.joinToString("|")
        prefs[Keys.AUTO_SAVE_CLIPBOARD] = s.autoSaveClipboard
        prefs[Keys.SOURCE_LANG] = s.sourceLangCode
        prefs[Keys.TARGET_LANG] = s.targetLangCode
        prefs[Keys.TRANSLATE_TONE] = s.translateTone.name
        prefs[Keys.AUTO_SAVE_TRANSLATIONS] = s.autoSaveTranslations
        prefs[Keys.PINNED_TOOLS] = s.pinnedToolbarTools.joinToString(",")
    }

    private fun encodeShufflerSites(sites: List<ShufflerSite>): String {
        val arr = JSONArray()
        sites.forEach { site ->
            arr.put(
                JSONObject().apply {
                    put("id", site.id)
                    put("name", site.name)
                    put("kind", site.kind.name)
                    put("endpoint", site.endpoint)
                    put("tags", site.tags)
                    put("jsonFieldHint", site.jsonFieldHint)
                    put("apiKey", site.apiKey)
                    put("userId", site.userId)
                    put("enabled", site.enabled)
                    put("isBuiltIn", site.isBuiltIn)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeShufflerSites(raw: String): List<ShufflerSite>? {
        return runCatching {
            val arr = JSONArray(raw)
            val out = mutableListOf<ShufflerSite>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val kind = runCatching { ShufflerSiteKind.valueOf(obj.optString("kind")) }.getOrNull()
                    ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                val name = obj.optString("name").ifBlank { kind.displayName }
                out.add(
                    ShufflerSite(
                        id = id,
                        name = name,
                        kind = kind,
                        endpoint = obj.optString("endpoint"),
                        tags = obj.optString("tags"),
                        jsonFieldHint = obj.optString("jsonFieldHint"),
                        apiKey = obj.optString("apiKey"),
                        userId = obj.optString("userId"),
                        enabled = obj.optBoolean("enabled", true),
                        isBuiltIn = obj.optBoolean("isBuiltIn", false)
                    )
                )
            }
            out
        }.getOrNull()
    }
}
