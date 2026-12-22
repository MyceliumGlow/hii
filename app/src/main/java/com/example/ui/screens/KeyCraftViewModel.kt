package com.example.ui.screens

import android.app.Application
import android.net.Uri
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.content.WordSuggestions
import com.example.data.db.KeyCraftDatabase
import com.example.data.model.BackdropFocus
import com.example.data.model.BackdropStyle
import com.example.data.model.CustomThemeEntity
import com.example.data.model.DefaultShufflerSites
import com.example.data.model.KeyVisualStyle
import com.example.data.model.KeyboardLayoutType
import com.example.data.model.KeyboardSettings
import com.example.data.model.KeyboardThemePresets
import com.example.data.model.OneHandedSide
import com.example.data.model.PinboardItem
import com.example.data.model.ShufflerSite
import com.example.data.model.ThemeBrightnessMode
import com.example.data.model.ToolbarTool
import com.example.data.repository.PinboardRepository
import com.example.data.repository.RandomThemeRepository
import com.example.data.repository.SettingsRepository
import com.example.data.repository.TranslateUiState
import com.example.data.repository.TranslatorRepository
import com.example.ui.keyboard.KeyPage
import com.example.ui.keyboard.KeyboardFeedback
import com.example.ui.keyboard.KeyboardPanel
import com.example.ui.keyboard.ShiftState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

class KeyCraftViewModel(application: Application) : AndroidViewModel(application) {

    private val database = KeyCraftDatabase.getInstance(application)
    val settingsRepo = SettingsRepository(application)
    val pinboardRepo = PinboardRepository(application, database.keyCraftDao())
    private val translatorRepo = TranslatorRepository(application)
    val randomThemeRepo = RandomThemeRepository(application)
    private val feedback = KeyboardFeedback(application)

    val settings: StateFlow<KeyboardSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, KeyboardSettings())

    val pinboardItems: StateFlow<List<PinboardItem>> = pinboardRepo.itemsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customThemes: StateFlow<List<CustomThemeEntity>> = pinboardRepo.customThemesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val initialPlaygroundSample =
        "Tap keys below, drag spacebar to move cursor, or open Translate ✨"
    private val _playgroundText = MutableStateFlow(
        TextFieldValue(
            text = initialPlaygroundSample,
            selection = TextRange(initialPlaygroundSample.length)
        )
    )
    val playgroundText: StateFlow<TextFieldValue> = _playgroundText.asStateFlow()

    private val undoStack = ArrayDeque<TextFieldValue>()

    private val _activePanel = MutableStateFlow(KeyboardPanel.KEYS)
    val activePanel: StateFlow<KeyboardPanel> = _activePanel.asStateFlow()

    private val _shiftState = MutableStateFlow(ShiftState.OFF)
    val shiftState: StateFlow<ShiftState> = _shiftState.asStateFlow()

    private val _keyPage = MutableStateFlow(KeyPage.LETTERS)
    val keyPage: StateFlow<KeyPage> = _keyPage.asStateFlow()

    private val _isSelectMode = MutableStateFlow(false)
    val isSelectMode: StateFlow<Boolean> = _isSelectMode.asStateFlow()

    private val _translatorQuery = MutableStateFlow("")
    val translatorQuery: StateFlow<String> = _translatorQuery.asStateFlow()

    private val _translateState = MutableStateFlow<TranslateUiState>(TranslateUiState.Idle)
    val translateState: StateFlow<TranslateUiState> = _translateState.asStateFlow()

    private val _suggestions = MutableStateFlow(listOf("I", "The", "Hey"))
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    private val _isTypingWord = MutableStateFlow(false)
    val isTypingWord: StateFlow<Boolean> = _isTypingWord.asStateFlow()

    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()

    private val _isShufflingTheme = MutableStateFlow(false)
    val isShufflingTheme: StateFlow<Boolean> = _isShufflingTheme.asStateFlow()

    private var translationJob: Job? = null
    private var shuffleJob: Job? = null
    private var lastSpaceTapTime = 0L

    init {
        refreshSuggestions()
    }

    fun updateSettings(transform: (KeyboardSettings) -> KeyboardSettings) {
        viewModelScope.launch { settingsRepo.saveSettings(transform) }
    }

    fun resetSettings() {
        viewModelScope.launch {
            settingsRepo.resetToDefaults()
            showMessage("Settings reset to defaults")
        }
    }

    fun setActivePanel(panel: KeyboardPanel) {
        if (panel == KeyboardPanel.PINBOARD) captureClipboard()
        _activePanel.value = panel
    }

    fun setKeyPage(page: KeyPage) {
        feedback.performKeyFeedback(settings.value, isSpecial = true, includeHaptic = false)
        _keyPage.value = page
    }

    fun toggleShift() {
        feedback.performKeyFeedback(settings.value, isSpecial = true, includeHaptic = false)
        _shiftState.value = when (_shiftState.value) {
            ShiftState.OFF -> ShiftState.SHIFTED
            ShiftState.SHIFTED -> ShiftState.OFF
            ShiftState.CAPS_LOCK -> ShiftState.OFF
        }
    }

    fun toggleCapsLock() {
        feedback.performKeyFeedback(settings.value, isSpecial = true, includeHaptic = false)
        _shiftState.value = if (_shiftState.value == ShiftState.CAPS_LOCK) {
            ShiftState.OFF
        } else {
            ShiftState.CAPS_LOCK
        }
    }

    fun cycleLayout() {
        feedback.performKeyFeedback(settings.value, isSpecial = true, includeHaptic = false)
        val all = KeyboardLayoutType.entries
        val next = all[(all.indexOf(settings.value.layoutType) + 1) % all.size]
        updateSettings { it.copy(layoutType = next) }
        showMessage("Layout: ${next.displayName}")
    }

    fun onPlaygroundValueChanged(value: TextFieldValue) {
        _playgroundText.value = value
        refreshSuggestions()
    }

    fun commitText(chunk: String) {
        val curSettings = settings.value
        feedback.performKeyFeedback(curSettings, isSpecial = false, includeHaptic = false)

        if (_activePanel.value == KeyboardPanel.TRANSLATOR) {
            _translatorQuery.value = _translatorQuery.value + chunk
            if (_shiftState.value == ShiftState.SHIFTED) _shiftState.value = ShiftState.OFF
            return
        }

        pushUndo()
        val cur = _playgroundText.value
        val start = cur.selection.min.coerceIn(0, cur.text.length)
        val end = cur.selection.max.coerceIn(0, cur.text.length)
        val nextText = cur.text.replaceRange(start, end, chunk)
        _playgroundText.value = TextFieldValue(nextText, TextRange(start + chunk.length))

        if (_shiftState.value == ShiftState.SHIFTED) _shiftState.value = ShiftState.OFF
        if (curSettings.autoCapitalize && chunk in listOf(".", "!", "?")) {
            _shiftState.value = ShiftState.SHIFTED
        }
        refreshSuggestions()
    }

    fun commitEmoji(emoji: String) {
        feedback.performKeyFeedback(settings.value, isSpecial = false, includeHaptic = false)
        commitText(emoji)
        if (!settings.value.incognitoMode) {
            viewModelScope.launch { settingsRepo.recordRecentEmoji(emoji) }
        }
    }

    fun onSpace() {
        val curSettings = settings.value
        feedback.performKeyFeedback(curSettings, isSpecial = true, includeHaptic = false)

        if (_activePanel.value == KeyboardPanel.TRANSLATOR) {
            _translatorQuery.value = _translatorQuery.value + " "
            return
        }

        val currentWord = extractCurrentWord(_playgroundText.value)
        if (currentWord.startsWith("/") && currentWord.length >= 2) {
            viewModelScope.launch {
                val snippet = pinboardRepo.findSnippetByShortcut(currentWord)
                if (snippet != null) {
                    replaceCurrentWord(snippet.content + " ")
                    showMessage("Expanded ${snippet.shortcut}")
                } else {
                    performStandardSpace(curSettings)
                }
            }
            return
        }

        performStandardSpace(curSettings)
    }

    private fun performStandardSpace(curSettings: KeyboardSettings) {
        val now = System.currentTimeMillis()
        val cur = _playgroundText.value
        val start = cur.selection.min.coerceIn(0, cur.text.length)
        val end = cur.selection.max.coerceIn(0, cur.text.length)

        if (curSettings.doubleSpacePeriod &&
            now - lastSpaceTapTime < 350L &&
            start == end &&
            start > 0 &&
            cur.text[start - 1] == ' ' &&
            (start < 2 || !cur.text[start - 2].isWhitespace())
        ) {
            pushUndo()
            val updated = cur.text.replaceRange(start - 1, start, ". ")
            _playgroundText.value = TextFieldValue(updated, TextRange(start + 1))
            if (curSettings.autoCapitalize) _shiftState.value = ShiftState.SHIFTED
            lastSpaceTapTime = 0L
            refreshSuggestions()
            return
        }

        pushUndo()
        val updated = cur.text.replaceRange(start, end, " ")
        _playgroundText.value = TextFieldValue(updated, TextRange(start + 1))
        lastSpaceTapTime = now
        refreshSuggestions()
    }

    fun onEnter() {
        val curSettings = settings.value
        feedback.performKeyFeedback(curSettings, isSpecial = true, includeHaptic = false)
        if (_activePanel.value == KeyboardPanel.TRANSLATOR) {
            triggerTranslation()
            return
        }
        pushUndo()
        val cur = _playgroundText.value
        val start = cur.selection.min.coerceIn(0, cur.text.length)
        val end = cur.selection.max.coerceIn(0, cur.text.length)
        _playgroundText.value = TextFieldValue(
            cur.text.replaceRange(start, end, "\n"),
            TextRange(start + 1)
        )
        if (curSettings.autoCapitalize) _shiftState.value = ShiftState.SHIFTED
        refreshSuggestions()
    }

    fun onBackspace() {
        feedback.performKeyFeedback(settings.value, isSpecial = true, includeHaptic = false)
        if (_activePanel.value == KeyboardPanel.TRANSLATOR) {
            if (_translatorQuery.value.isNotEmpty()) {
                _translatorQuery.value = dropLastCodePoint(_translatorQuery.value)
            }
            return
        }
        val cur = _playgroundText.value
        if (cur.text.isEmpty()) return
        pushUndo()
        val start = cur.selection.min.coerceIn(0, cur.text.length)
        val end = cur.selection.max.coerceIn(0, cur.text.length)
        if (start != end) {
            _playgroundText.value = TextFieldValue(cur.text.removeRange(start, end), TextRange(start))
        } else if (start > 0) {
            val prevIdx = prevGraphemeIndex(cur.text, start)
            _playgroundText.value = TextFieldValue(cur.text.removeRange(prevIdx, start), TextRange(prevIdx))
        }
        if (settings.value.autoCapitalize && _playgroundText.value.selection.min == 0) {
            _shiftState.value = ShiftState.SHIFTED
        }
        refreshSuggestions()
    }

    fun onDeleteWord() {
        feedback.performKeyFeedback(settings.value, isSpecial = true, includeHaptic = false)
        if (_activePanel.value == KeyboardPanel.TRANSLATOR) {
            _translatorQuery.value = _translatorQuery.value.trimEnd().substringBeforeLast(" ", "")
            return
        }
        val cur = _playgroundText.value
        val start = cur.selection.min.coerceIn(0, cur.text.length)
        if (start == 0) return
        pushUndo()
        var idx = start
        while (idx > 0 && cur.text[idx - 1].isWhitespace()) idx--
        while (idx > 0 && !cur.text[idx - 1].isWhitespace()) idx--
        _playgroundText.value = TextFieldValue(cur.text.removeRange(idx, start), TextRange(idx))
        refreshSuggestions()
    }

    fun onSuggestionTap(suggestion: String) {
        feedback.performKeyFeedback(settings.value, isSpecial = false)
        replaceCurrentWord("$suggestion ")
        if (suggestion.any { Character.isHighSurrogate(it) }) {
            viewModelScope.launch { settingsRepo.recordRecentEmoji(suggestion) }
        }
    }

    private fun replaceCurrentWord(replacement: String) {
        pushUndo()
        val cur = _playgroundText.value
        val cursor = cur.selection.max.coerceIn(0, cur.text.length)
        var wordStart = cursor
        while (wordStart > 0 && !cur.text[wordStart - 1].isWhitespace()) wordStart--
        val updated = cur.text.replaceRange(wordStart, cursor, replacement)
        _playgroundText.value = TextFieldValue(updated, TextRange(wordStart + replacement.length))
        refreshSuggestions()
    }

    fun moveCursor(dx: Int, dy: Int) {
        val cur = _playgroundText.value
        val len = cur.text.length
        var newEnd = cur.selection.end
        if (dx != 0) newEnd = (newEnd + dx).coerceIn(0, len)
        if (dy != 0) {
            val lines = cur.text.split("\n")
            var running = 0
            var lineIdx = 0
            var col = 0
            for (i in lines.indices) {
                val lineLen = lines[i].length
                if (newEnd <= running + lineLen) {
                    lineIdx = i
                    col = newEnd - running
                    break
                }
                running += lineLen + 1
            }
            val targetLine = (lineIdx + dy).coerceIn(0, lines.lastIndex)
            var targetOffset = 0
            for (i in 0 until targetLine) targetOffset += lines[i].length + 1
            newEnd = (targetOffset + col.coerceAtMost(lines[targetLine].length)).coerceIn(0, len)
        }
        val nextSelection = if (_isSelectMode.value) TextRange(cur.selection.start, newEnd) else TextRange(newEnd)
        _playgroundText.value = cur.copy(selection = nextSelection)
        refreshSuggestions()
    }

    fun moveCursorHome() {
        val cur = _playgroundText.value
        val pos = cur.text.lastIndexOf('\n', (cur.selection.end - 1).coerceAtLeast(0))
            .let { if (it < 0) 0 else it + 1 }
        _playgroundText.value = cur.copy(
            selection = if (_isSelectMode.value) TextRange(cur.selection.start, pos) else TextRange(pos)
        )
    }

    fun moveCursorEnd() {
        val cur = _playgroundText.value
        val pos = cur.text.indexOf('\n', cur.selection.end)
            .let { if (it < 0) cur.text.length else it }
        _playgroundText.value = cur.copy(
            selection = if (_isSelectMode.value) TextRange(cur.selection.start, pos) else TextRange(pos)
        )
    }

    fun toggleSelectMode() {
        _isSelectMode.value = !_isSelectMode.value
    }

    fun selectAll() {
        val cur = _playgroundText.value
        _playgroundText.value = cur.copy(selection = TextRange(0, cur.text.length))
    }

    fun copySelection() {
        val cur = _playgroundText.value
        val selected = if (cur.selection.collapsed) cur.text else cur.text.substring(cur.selection.min, cur.selection.max)
        if (selected.isNotBlank()) {
            pinboardRepo.copyToSystemClipboard(selected)
            if (settings.value.autoSaveClipboard && !settings.value.incognitoMode) {
                viewModelScope.launch { pinboardRepo.saveClip(selected) }
            }
            showMessage("Copied to Pinboard")
        }
    }

    fun cutSelection() {
        val cur = _playgroundText.value
        if (cur.selection.collapsed) return
        val selected = cur.text.substring(cur.selection.min, cur.selection.max)
        pinboardRepo.copyToSystemClipboard(selected)
        if (settings.value.autoSaveClipboard && !settings.value.incognitoMode) {
            viewModelScope.launch { pinboardRepo.saveClip(selected) }
        }
        pushUndo()
        _playgroundText.value = TextFieldValue(
            cur.text.removeRange(cur.selection.min, cur.selection.max),
            TextRange(cur.selection.min)
        )
        showMessage("Cut to Pinboard")
    }

    fun pasteSystemClipboard() {
        val clip = pinboardRepo.readCurrentSystemClipboard()
        if (!clip.isNullOrBlank()) commitText(clip) else showMessage("Clipboard is empty")
    }

    fun undo() {
        if (undoStack.isNotEmpty()) {
            _playgroundText.value = undoStack.removeLast()
            refreshSuggestions()
            showMessage("Undone")
        } else {
            showMessage("Nothing to undo")
        }
    }

    fun clearPlaygroundText() {
        pushUndo()
        _playgroundText.value = TextFieldValue("", TextRange(0))
        if (settings.value.autoCapitalize) _shiftState.value = ShiftState.SHIFTED
        refreshSuggestions()
    }

    fun captureClipboard() {
        viewModelScope.launch {
            pinboardRepo.captureSystemClipboardIfPresent(
                autoSave = settings.value.autoSaveClipboard && !settings.value.incognitoMode
            )
        }
    }

    fun addPinItem(content: String, shortcut: String = "", isSnippet: Boolean = false, label: String = "") {
        viewModelScope.launch {
            pinboardRepo.saveClip(content, isPinned = true, isSnippet = isSnippet, shortcut = shortcut, label = label)
            showMessage("Saved to Pinboard")
        }
    }

    fun updatePinItem(item: PinboardItem) {
        viewModelScope.launch {
            pinboardRepo.updateItem(item)
            showMessage("Updated clip")
        }
    }

    fun togglePinItem(item: PinboardItem) {
        viewModelScope.launch { pinboardRepo.togglePin(item) }
    }

    fun deletePinItem(id: Long) {
        viewModelScope.launch { pinboardRepo.deleteItem(id) }
    }

    fun clearUnpinnedClips() {
        viewModelScope.launch {
            pinboardRepo.clearUnpinnedHistory()
            showMessage("Cleared unpinned history")
        }
    }

    fun addImagePinFromUri(uri: Uri) {
        viewModelScope.launch {
            val saved = pinboardRepo.saveImageClipFromUri(uri, isPinned = true, label = "Saved image")
            if (saved != null) {
                showMessage("Image added to Pinboard")
            } else {
                showMessage("Could not import selected image")
            }
        }
    }

    fun copyImageClipToClipboard(item: PinboardItem) {
        val ok = pinboardRepo.copyImageToSystemClipboard(item)
        showMessage(if (ok) "Image copied to clipboard" else "Image file unavailable")
    }

    fun pastePinboardItem(item: PinboardItem) {
        if (item.isImage) {
            val ok = pinboardRepo.copyImageToSystemClipboard(item)
            showMessage(
                if (ok) "Image copied — paste directly in any app via KeyCraft IME"
                else "Image file unavailable"
            )
        } else {
            commitText(item.content)
        }
    }

    fun setTranslatorQuery(text: String) {
        _translatorQuery.value = text
    }

    fun pullEditorTextIntoTranslator() {
        val cur = _playgroundText.value
        val candidate = if (!cur.selection.collapsed) {
            cur.text.substring(cur.selection.min, cur.selection.max)
        } else {
            cur.text
        }
        _translatorQuery.value = candidate.trim()
        if (_translatorQuery.value.isNotBlank()) triggerTranslation()
    }

    fun swapTranslatorLanguages() {
        val cur = settings.value
        if (cur.sourceLangCode == "auto") {
            updateSettings { it.copy(sourceLangCode = cur.targetLangCode, targetLangCode = "en") }
        } else {
            updateSettings { it.copy(sourceLangCode = cur.targetLangCode, targetLangCode = cur.sourceLangCode) }
        }
    }

    fun triggerTranslation() {
        val query = _translatorQuery.value.trim()
        if (query.isEmpty()) {
            _translateState.value = TranslateUiState.Idle
            return
        }
        val curSettings = settings.value
        if (curSettings.offlineOnlyMode) {
            _translateState.value = TranslateUiState.Error(
                "Offline-Only Mode is on. Disable it in Customize → Privacy to translate."
            )
            return
        }
        translationJob?.cancel()
        translationJob = viewModelScope.launch {
            translatorRepo.streamTranslation(
                text = query,
                sourceLangCode = curSettings.sourceLangCode,
                targetLangCode = curSettings.targetLangCode,
                tone = curSettings.translateTone
            ).collect { state ->
                _translateState.value = state
                if (state is TranslateUiState.Success && curSettings.autoSaveTranslations && !curSettings.incognitoMode) {
                    pinboardRepo.saveClip(
                        content = state.text,
                        label = "${curSettings.sourceLangCode.uppercase()}→${curSettings.targetLangCode.uppercase()}"
                    )
                }
            }
        }
    }

    fun wipeAllLocalData() {
        viewModelScope.launch {
            pinboardRepo.wipeAllLocalData()
            settingsRepo.resetToDefaults()
            undoStack.clear()
            _translatorQuery.value = ""
            _translateState.value = TranslateUiState.Idle
            showMessage("All local data wiped")
        }
    }

    fun insertTranslationResult(text: String) {
        _activePanel.value = KeyboardPanel.KEYS
        commitText(text)
    }

    fun saveCustomBackdropFromUri(uri: Uri) {
        viewModelScope.launch {
            val preferDark = settings.value.brightnessMode != ThemeBrightnessMode.LIGHT
            val result = randomThemeRepo.importGalleryBackdropAndPalette(uri, preferDark)
            result.onSuccess { (path, palette) ->
                updateSettings {
                    it.copy(
                        backdropStyle = BackdropStyle.CUSTOM_PHOTO,
                        customBackdropUri = path,
                        themeId = "random_adaptive",
                        useDynamicColor = false,
                        customAccentArgb = palette.accentArgb,
                        customOnAccentArgb = palette.onAccentArgb,
                        customBgStartArgb = palette.bgStartArgb,
                        customBgEndArgb = palette.bgEndArgb,
                        customKeySurfaceArgb = palette.keySurfaceArgb,
                        customSpecialKeyArgb = palette.specialKeyArgb,
                        customKeyTextArgb = palette.keyTextArgb,
                        customKeyHintArgb = palette.keyHintArgb,
                        customThemeIsDark = palette.isDark,
                        activeRandomTitle = "Gallery photo",
                        activeRandomSource = "Local gallery",
                        backdropDimAlpha = palette.recommendedDimAlpha,
                        keySurfaceOpacity = palette.recommendedKeyOpacity
                    )
                }
                showMessage("Photo applied with adaptive colors")
            }.onFailure {
                showMessage("Could not load selected image")
            }
        }
    }

    fun shuffleRandomTheme() {
        val cur = settings.value
        if (cur.offlineOnlyMode) {
            val saved = customThemes.value
            if (saved.isNotEmpty()) {
                val curIdx = saved.indexOfFirst { it.customBackdropUri != null && it.customBackdropUri == cur.customBackdropUri }
                val next = saved[(curIdx + 1) % saved.size]
                applyCustomTheme(next)
            } else {
                val presets = KeyboardThemePresets.all
                val curIdx = presets.indexOfFirst { it.id == cur.themeId }
                val next = presets[(curIdx + 1) % presets.size]
                updateSettings {
                    it.copy(
                        themeId = next.id,
                        useDynamicColor = next.isDynamic,
                        backdropStyle = next.backdropStyle,
                        keyVisualStyle = next.keyVisualStyle,
                        keySurfaceOpacity = next.keyOpacity,
                        backdropDimAlpha = next.dimAlpha,
                        customAccentArgb = next.accentArgb,
                        customBgStartArgb = next.bgStartArgb,
                        customBgEndArgb = next.bgEndArgb,
                        customKeySurfaceArgb = null,
                        customSpecialKeyArgb = null,
                        customKeyTextArgb = null,
                        customKeyHintArgb = null,
                        customOnAccentArgb = null,
                        customThemeIsDark = null,
                        activeRandomTitle = "",
                        activeRandomSource = ""
                    )
                }
                showMessage("Offline-Only: switched to ${next.name}")
            }
            return
        }

        if (_isShufflingTheme.value) return
        shuffleJob?.cancel()
        shuffleJob = viewModelScope.launch {
            _isShufflingTheme.value = true
            try {
                val preferDark = cur.brightnessMode != ThemeBrightnessMode.LIGHT
                val result = randomThemeRepo.fetchFromSites(
                    sites = cur.shufflerSites,
                    preferDark = preferDark,
                    preferLandscape = cur.preferLandscapeShuffler
                )
                result.onSuccess { data ->
                    val p = data.palette
                    updateSettings {
                        it.copy(
                            themeId = "random_adaptive",
                            useDynamicColor = false,
                            backdropStyle = BackdropStyle.CUSTOM_PHOTO,
                            customBackdropUri = data.localImagePath,
                            customAccentArgb = p.accentArgb,
                            customOnAccentArgb = p.onAccentArgb,
                            customBgStartArgb = p.bgStartArgb,
                            customBgEndArgb = p.bgEndArgb,
                            customKeySurfaceArgb = p.keySurfaceArgb,
                            customSpecialKeyArgb = p.specialKeyArgb,
                            customKeyTextArgb = p.keyTextArgb,
                            customKeyHintArgb = p.keyHintArgb,
                            customThemeIsDark = p.isDark,
                            activeRandomTitle = data.title,
                            activeRandomSource = data.sourceLabel,
                            backdropDimAlpha = p.recommendedDimAlpha,
                            keySurfaceOpacity = p.recommendedKeyOpacity
                        )
                    }
                    showMessage("Theme: ${data.sourceLabel}")
                }.onFailure { err ->
                    showMessage(err.message ?: "Could not fetch random image")
                }
            } finally {
                _isShufflingTheme.value = false
            }
        }
    }

    fun toggleShufflerSite(siteId: String) {
        updateSettings { cur ->
            val updated = cur.shufflerSites.map { site ->
                if (site.id == siteId) site.copy(enabled = !site.enabled) else site
            }
            cur.copy(shufflerSites = updated)
        }
    }

    fun upsertShufflerSite(site: ShufflerSite) {
        updateSettings { cur ->
            val exists = cur.shufflerSites.any { it.id == site.id }
            val updated = if (exists) {
                cur.shufflerSites.map { if (it.id == site.id) site else it }
            } else {
                listOf(site) + cur.shufflerSites
            }
            cur.copy(shufflerSites = updated)
        }
        showMessage("Saved site \"${site.name}\"")
    }

    fun deleteShufflerSite(siteId: String) {
        updateSettings { cur ->
            cur.copy(shufflerSites = cur.shufflerSites.filterNot { it.id == siteId })
        }
        showMessage("Site removed")
    }

    fun restoreDefaultShufflerSites() {
        updateSettings { cur ->
            cur.copy(shufflerSites = DefaultShufflerSites.all)
        }
        showMessage("Restored default anime & art sites")
    }

    suspend fun testShufflerSite(site: ShufflerSite): Result<Int> {
        if (settings.value.offlineOnlyMode) {
            return Result.failure(IllegalStateException("Offline-Only Mode is enabled"))
        }
        return randomThemeRepo.testSite(site, settings.value.preferLandscapeShuffler)
    }

    fun saveCurrentAsCustomTheme(name: String) {
        val s = settings.value
        val defaultName = s.activeRandomTitle.takeIf { it.isNotBlank() }?.take(28) ?: "My Theme"
        val cleanName = name.trim().ifEmpty { defaultName }
        viewModelScope.launch {
            val persistedPath = if (s.backdropStyle == BackdropStyle.CUSTOM_PHOTO && !s.customBackdropUri.isNullOrBlank()) {
                randomThemeRepo.persistBackdropForSavedTheme(s.customBackdropUri) ?: s.customBackdropUri
            } else {
                s.customBackdropUri
            }
            pinboardRepo.saveCustomTheme(
                CustomThemeEntity(
                    name = cleanName,
                    isDark = s.customThemeIsDark ?: (s.brightnessMode != ThemeBrightnessMode.LIGHT),
                    accentArgb = s.customAccentArgb,
                    bgStartArgb = s.customBgStartArgb,
                    bgEndArgb = s.customBgEndArgb,
                    backdropStyleName = s.backdropStyle.name,
                    keyStyleName = s.keyVisualStyle.name,
                    keyCornerRadiusDp = s.keyCornerRadiusDp,
                    keyBordersEnabled = s.keyBordersEnabled,
                    keyOpacity = s.keySurfaceOpacity,
                    customBackdropUri = persistedPath,
                    keySurfaceArgb = s.customKeySurfaceArgb,
                    specialKeyArgb = s.customSpecialKeyArgb,
                    keyTextArgb = s.customKeyTextArgb,
                    keyHintArgb = s.customKeyHintArgb,
                    onAccentArgb = s.customOnAccentArgb,
                    sourceLabel = s.activeRandomSource,
                    attribution = s.activeRandomTitle,
                    backdropFocus = s.backdropFocus.name
                )
            )
            val savedMsg = if (persistedPath != null && s.backdropStyle == BackdropStyle.CUSTOM_PHOTO) {
                "Saved \"$cleanName\" for offline use"
            } else {
                "Saved theme \"$cleanName\""
            }
            showMessage(savedMsg)
        }
    }

    fun applyCustomTheme(theme: CustomThemeEntity) {
        val hasCustomImageOrPalette = !theme.customBackdropUri.isNullOrBlank() || theme.keySurfaceArgb != null
        updateSettings {
            it.copy(
                themeId = if (hasCustomImageOrPalette) "random_adaptive" else "custom",
                useDynamicColor = false,
                customAccentArgb = theme.accentArgb,
                customOnAccentArgb = theme.onAccentArgb,
                customBgStartArgb = theme.bgStartArgb,
                customBgEndArgb = theme.bgEndArgb,
                customKeySurfaceArgb = theme.keySurfaceArgb,
                customSpecialKeyArgb = theme.specialKeyArgb,
                customKeyTextArgb = theme.keyTextArgb,
                customKeyHintArgb = theme.keyHintArgb,
                customThemeIsDark = theme.isDark,
                backdropStyle = runCatching { BackdropStyle.valueOf(theme.backdropStyleName) }.getOrDefault(BackdropStyle.SOLID),
                backdropFocus = runCatching { BackdropFocus.valueOf(theme.backdropFocus) }.getOrDefault(BackdropFocus.CENTER),
                keyVisualStyle = runCatching { KeyVisualStyle.valueOf(theme.keyStyleName) }.getOrDefault(KeyVisualStyle.ROUNDED),
                keyCornerRadiusDp = theme.keyCornerRadiusDp,
                keyBordersEnabled = theme.keyBordersEnabled,
                keySurfaceOpacity = theme.keyOpacity,
                customBackdropUri = theme.customBackdropUri,
                activeRandomSource = theme.sourceLabel,
                activeRandomTitle = theme.attribution
            )
        }
        showMessage("Applied \"${theme.name}\"")
    }

    fun deleteCustomTheme(id: Long) {
        viewModelScope.launch { pinboardRepo.deleteCustomTheme(id) }
    }

    fun toggleToolbarTool(tool: ToolbarTool) {
        updateSettings { current ->
            val list = current.pinnedToolbarTools.toMutableList()
            if (tool.id in list) {
                if (list.size > 2) list.remove(tool.id)
            } else {
                list.add(tool.id)
            }
            current.copy(pinnedToolbarTools = list)
        }
    }

    fun toggleOneHandedMode() {
        updateSettings { current ->
            val next = if (current.oneHandedSide == OneHandedSide.OFF) OneHandedSide.RIGHT else OneHandedSide.OFF
            current.copy(oneHandedSide = next)
        }
    }

    fun switchOneHandedSide() {
        updateSettings { current ->
            val next = if (current.oneHandedSide == OneHandedSide.LEFT) OneHandedSide.RIGHT else OneHandedSide.LEFT
            current.copy(oneHandedSide = next)
        }
    }

    fun toggleIncognitoMode() {
        updateSettings { current ->
            val next = !current.incognitoMode
            showMessage(if (next) "Incognito enabled" else "Incognito disabled")
            current.copy(incognitoMode = next)
        }
    }

    fun consumeStatusMessage() {
        _statusBannerMessage.value = null
    }

    private fun showMessage(msg: String) {
        _statusBannerMessage.value = msg
    }

    private fun pushUndo() {
        undoStack.addLast(_playgroundText.value)
        if (undoStack.size > 25) undoStack.removeFirst()
    }

    private fun refreshSuggestions() {
        val cur = _playgroundText.value
        val curWord = extractCurrentWord(cur)
        val beforeWord = cur.text.substring(0, (cur.selection.max - curWord.length).coerceIn(0, cur.text.length)).trimEnd()
        val prevWord = beforeWord.substringAfterLast(' ', beforeWord.substringAfterLast('\n', beforeWord))
        _isTypingWord.value = curWord.isNotEmpty()
        _suggestions.value = WordSuggestions.suggest(curWord, prevWord, settings.value.showEmojiSuggestions)
    }

    private fun extractCurrentWord(value: TextFieldValue): String {
        val cursor = value.selection.max.coerceIn(0, value.text.length)
        var start = cursor
        while (start > 0 && !value.text[start - 1].isWhitespace()) start--
        return value.text.substring(start, cursor)
    }

    private fun dropLastCodePoint(text: String): String {
        if (text.isEmpty()) return text
        return text.substring(0, prevGraphemeIndex(text, text.length))
    }

    private fun prevGraphemeIndex(text: String, cursor: Int): Int {
        if (cursor <= 0) return 0
        val cpBefore = Character.codePointBefore(text, cursor)
        return (cursor - Character.charCount(cpBefore)).coerceAtLeast(0)
    }
}
